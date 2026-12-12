package local.compat;

import IIlIiIliiiillIi1lilii1lill1I.ToanGemDialogBinding;

/** Source-level integration boundary for both trade modules. One instance per live game session.
 * Must be called on the verified serialized game tick. Not installed in Runtime.dat.
 * Does not initiate an unverified revive request; only handles an already-present exact dialog.
 */
public final class TradeGemHooks {
    public enum Owner { NONE, TRADE, TRADE_V3 }
    /** Native shared revive branch. Mode zero has no verified payment semantics. */
    public enum FarmRevive { UNKNOWN, DISABLED, MODE_0, ITEM }
    public interface StateSource { State current(); }
    /**
     * Local V3 observation only. Neither the entity number nor phase identifies
     * a server trip. No live game objects are kept across ticks.
     */
    public static final class Escort {
        public final int entityId, map, zone, phase;
        public final long observedAtMs;

        Escort(int entityId, int map, int zone, int phase, long observedAtMs) {
            this.entityId = entityId;
            this.map = map;
            this.zone = zone;
            this.phase = phase;
            this.observedAtMs = observedAtMs;
        }
    }
    public static final class State {
        public final Owner owner;
        public final GemReviveFlow.Mode mode;
        public final boolean enabled, connected, known, dead;
        public final long nowMs, deathId;
        /** Displayed wallet value. Does not grant spending authority. */
        public final long displayedGems;
        /** Raw V3 phase for comparison only. -1 means unavailable, never a trip ID. */
        public final int tradeV3Phase;
        /** Local scheduler grant, zero if unverified. May change during the same trip. */
        public final long tradeV3LeaseId;
        /** Native Farm settings only. Neither field indicates a completed action. */
        public final FarmRevive farmRevive;
        public final long farmReviveDelayMs;
        /** Optional observations, never a signal to buy, resume or confirm. */
        public final Escort escort, escortBeforeDeath;
        /** Verified spendable balance, or -1 if unknown. */
        public final int gems;
        public State(Owner owner, GemReviveFlow.Mode mode, boolean enabled,
                     boolean connected, boolean known, boolean dead,
                     long nowMs, long deathId, int gems) {
            this(owner, mode, enabled, connected, known, dead, nowMs, deathId, gems,
                 -1L, -1, 0, FarmRevive.UNKNOWN, -1L, null, null);
        }
        State(Owner owner, GemReviveFlow.Mode mode, boolean enabled,
              boolean connected, boolean known, boolean dead,
              long nowMs, long deathId, int gems, long displayedGems, int tradeV3Phase,
              long tradeV3LeaseId, FarmRevive farmRevive, long farmReviveDelayMs,
              Escort escort, Escort escortBeforeDeath) {
            this.tradeV3LeaseId = tradeV3LeaseId;
            this.farmRevive = farmRevive;
            this.farmReviveDelayMs = farmReviveDelayMs;
            this.escort = escort;
            this.escortBeforeDeath = escortBeforeDeath;
            this.tradeV3Phase = tradeV3Phase;
            this.displayedGems = displayedGems;
            this.owner=owner; this.mode=mode; this.enabled=enabled;
            this.connected=connected; this.known=known; this.dead=dead;
            this.nowMs=nowMs; this.deathId=deathId; this.gems=gems;
        }
        boolean selected() {return owner!=null && owner!=Owner.NONE && mode!=null && mode!=GemReviveFlow.Mode.LEGACY;}
        boolean ready() {return connected&&known;}
        boolean eligible() {return selected()&&enabled&&ready()&&dead&&deathId>0&&gems>=2;}
    }
    interface DialogPort { boolean clear(); Object inspect(); boolean confirm(Object selected); }
    private static final String TEXT="Bạn muốn hồi sinh tại chỗ mất 2 ngọc?";
    private final StateSource source;
    private final DialogPort dialog;
    private final GemReviveBridge bridge=new GemReviveBridge();
    private final Thread thread;
    private boolean ownsDeath, blocked, dialogArmed;
    // Cross-thread/error path must not suppress legacy Farm before a gem selection is observed.
    // Only the owner thread updates this published guard.
    private volatile boolean gemGuard;
    private Owner pinnedOwner;
    private GemReviveFlow.Mode pinnedMode;
    private long pinnedDeath;
    private long token;
    public TradeGemHooks(StateSource source) {
        this(source,new DialogPort() {
            public boolean clear() {return ToanGemDialogBinding.clearForNewDialog();}
            public Object inspect() {return ToanGemDialogBinding.inspect();}
            public boolean confirm(Object value) {
                return ToanGemDialogBinding.confirmIfSame((ToanGemDialogBinding.Selection)value,true);
            }
        });
    }
    TradeGemHooks(StateSource source,DialogPort dialog) {
        if(source==null||dialog==null)throw new IllegalArgumentException();
        // Observation cannot establish spending authority or suppress legacy actions.
        if (source instanceof BrandKeyStateSource)
            throw new IllegalArgumentException("Brand Key balance and dialog origin unverified");
        this.source=source;this.dialog=dialog;this.thread=Thread.currentThread();
    }
    /** true = skip only legacy revive branch for this tick, not an instruction to restart trade. */
    public boolean tickFromTrade() {return tick(Owner.TRADE);}
    public boolean tickFromTradeV3() {return tick(Owner.TRADE_V3);}
    private State read() {return source.current();}
    private boolean sameThread(){return Thread.currentThread()==thread;}
    private boolean sameEpisode(State s) {
        return s.eligible() && s.owner == pinnedOwner && s.mode == pinnedMode
            && s.deathId == pinnedDeath;
    }
    private boolean tick(Owner caller) {
        if(!sameThread())return gemGuard;
        final State s;
        try{s=read();}catch(RuntimeException ex){if(ownsDeath)blocked=true;return gemGuard;}
        if(s==null){if(ownsDeath)blocked=true;return gemGuard;}
        if(s.ready()&&!s.dead) {
            // Inform bridge of recovery even when user has changed modes.
            GemReviveFlow.Action a=bridge.tick(new Host(s,false));
            ownsDeath=false;blocked=false;dialogArmed=false;pinnedOwner=null;pinnedMode=null;pinnedDeath=0;gemGuard=false;
            return a==GemReviveFlow.Action.HOLD && s.selected() && !s.enabled;
        }
        gemGuard=ownsDeath || (s.selected()&&s.enabled);
        if(!s.selected()&&!ownsDeath)return false;
        // Neither inactive trade implementation nor Farm may confirm on behalf of the active owner.
        if (ownsDeath && !sameEpisode(s)) blocked = true;
        if(blocked||s.owner!=caller)return true;
        if(!ownsDeath&&s.ready()&&s.dead&&s.selected()&&s.enabled){
            ownsDeath=true;pinnedOwner=s.owner;pinnedMode=s.mode;pinnedDeath=s.deathId;
        }
        GemReviveFlow.Action result=bridge.tick(new Host(s,true));
        return result!=GemReviveFlow.Action.LEGACY && result!=GemReviveFlow.Action.RESUME_LEGACY;
    }
    /** Call before the shared Farm death handler, not its other functions. No UI dispatch here. */
    public boolean suppressSharedFarmRevive() {
        if(!sameThread())return gemGuard;
        final State s;
        try{s=read();}catch(RuntimeException ex){if(ownsDeath)blocked=true;return gemGuard;}
        if(s==null){if(ownsDeath)blocked=true;return gemGuard;}
        if(s.ready()&&!s.dead){gemGuard=false;return false;}
        // A disconnect, owner switch or Auto cancellation observed only by Farm
        // must invalidate the pending confirmation even if Trade misses that tick.
        if (ownsDeath && !sameEpisode(s)) blocked = true;
        gemGuard=ownsDeath || (s.selected()&&s.enabled);
        return gemGuard;
    }
    private final class Host implements GemReviveBridge.Host {
        final State initial;
        final boolean allowDialog;
        Object selection;
        GemReviveBridge.Snapshot snapshot;
        Host(State initial,boolean allowDialog){this.initial=initial;this.allowDialog=allowDialog;}
        public GemReviveBridge.Snapshot snapshot() {
            if (allowDialog && initial.eligible()) {
                // Require an observed gap before accepting an OK. A matching dialog
                // already visible at death detection can belong to the previous death.
                if (dialog.clear()) dialogArmed = true;
                else if (dialogArmed) {
                    selection = dialog.inspect();
                    if (selection == null) dialogArmed = false;
                }
            }
            snapshot=new GemReviveBridge.Snapshot(initial.nowMs,initial.deathId,selection==null?0:++token,
                initial.mode,initial.selected(),initial.enabled,initial.connected,initial.known,
                initial.dead,initial.gems,selection==null?null:TEXT,false,selection!=null);
            return snapshot;
        }
        public boolean applyIfCurrent(GemReviveBridge.Snapshot expected,GemReviveFlow.Action action) {
            if(blocked||!sameThread()||action!=GemReviveFlow.Action.CONFIRM_GEM||expected!=snapshot||selection==null)return false;
            State fresh=read();
            if(fresh==null||!fresh.eligible()||fresh.owner!=initial.owner||fresh.mode!=initial.mode||
                fresh.deathId!=initial.deathId||fresh.nowMs<initial.nowMs)return false;
            return dialog.confirm(selection);
        }
    }
}
