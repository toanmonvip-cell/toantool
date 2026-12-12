package local.compat;

/** Adapter contract for one session, on the existing serialized game tick.
 * No real game adapter is shipped. Host must supply a fresh, authoritative snapshot.
 * It must also atomically revalidate and execute only the specified original UI callback.
 */
public final class GemReviveBridge {
    public interface Host {
        Snapshot snapshot();
        /** Must return false without side effects unless current state matches expected.
         * OPEN_REVIVE must only open the native confirmation, not purchase or revive.
         * CONFIRM_GEM must invoke exactly the OK of expected.dialogId, once.
         * Never use generic clicks, packet guesses, or another dialog's callback.
         */
        boolean applyIfCurrent(Snapshot expected, GemReviveFlow.Action action);
    }
    public static final class Snapshot {
        public final long nowMs, deathId, dialogId;
        public final GemReviveFlow.Mode mode;
        public final boolean trading, autoEnabled, connected, stateKnown, dead, canOpen, canConfirm;
        public final int gems;
        public final String dialog;
        public Snapshot(long nowMs,long deathId,long dialogId,GemReviveFlow.Mode mode,
                boolean trading,boolean autoEnabled,boolean connected,boolean stateKnown,
                boolean dead,int gems,String dialog,boolean canOpen,boolean canConfirm) {
            this.nowMs=nowMs; this.deathId=deathId; this.dialogId=dialogId; this.mode=mode;
            this.trading=trading; this.autoEnabled=autoEnabled; this.connected=connected;
            this.stateKnown=stateKnown; this.dead=dead; this.gems=gems; this.dialog=dialog;
            this.canOpen=canOpen; this.canConfirm=canConfirm;
        }
    }
    private final GemReviveFlow flow=new GemReviveFlow();
    private long ownedId;
    private long lastNow=Long.MIN_VALUE;
    private boolean owned;
    /** Return HOLD to suppress the old death branch. RESUME_LEGACY returns control,
     * not a command to restart trade or buy another animal. Never call concurrently.
     */
    public GemReviveFlow.Action tick(Host host) {
        final GemReviveFlow.Action H=GemReviveFlow.Action.HOLD;
        final Snapshot s;
        try { s=host.snapshot(); } catch(RuntimeException e) { flow.actionFailed(); return H; }
        if(s==null || s.nowMs<lastNow) {flow.actionFailed();return H;}
        lastNow=s.nowMs;
        boolean authoritative=s.connected&&s.stateKnown;
        boolean selected=s.trading&&s.mode!=null&&s.mode!=GemReviveFlow.Mode.LEGACY;
        if(!owned&&!selected)return s.autoEnabled?GemReviveFlow.Action.LEGACY:H;
        if(authoritative&&s.dead&&s.deathId<=0){flow.actionFailed();return H;}
        if(owned&&authoritative&&s.dead&&s.deathId!=ownedId){flow.actionFailed();return H;}
        if(!owned&&authoritative&&s.dead&&selected&&s.autoEnabled){owned=true;ownedId=s.deathId;}
        if(!s.autoEnabled&&!owned)return H;
        GemReviveFlow.Action a=flow.tick(s.nowMs,s.mode,s.trading&&s.autoEnabled,s.connected,
                s.stateKnown,s.dead,s.gems,s.dialog,s.canOpen&&s.autoEnabled,
                s.canConfirm&&s.autoEnabled&&s.dialogId>0);
        if(authoritative&&!s.dead){owned=false;ownedId=0;return s.autoEnabled?a:H;}
        if(a==GemReviveFlow.Action.OPEN_REVIVE||a==GemReviveFlow.Action.CONFIRM_GEM){
            try { if(!host.applyIfCurrent(s,a))flow.actionFailed(); }
            catch(RuntimeException e){flow.actionFailed();}
            return H; // latch already set; never fall through to old revive branch
        }
        // Do not let legacy auto consume an item or go to town for a selected gem death.
        return owned||selected?H:a;
    }
}
