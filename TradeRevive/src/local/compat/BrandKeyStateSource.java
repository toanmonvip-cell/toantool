package local.compat;

import IIlIiIliiiillIi1lilii1lill1I.i1liII11l1IIi1l11III1;
import IIlIiIliiiillIi1lilii1lill1I.i1liIIii1IlIl1illlIIilIl;
import IIlIiIliiiillIi1lilii1lill1I.i1i11I1iil1lIl;
import IIlIiIliiiillIi1lilii1lill1I.IIIiilililIilIli;
import IIlIiIliiiillIi1lilii1lill1I.lilIl1i1l1I1Iili;
import IIlIiIliiiillIi1lilii1lill1I.l1l11llilI1lllIi11;
import IIlIiIliiiillIi1lilii1lill1I.llI1iiIIill1l111iIiI;
import java.lang.reflect.Field;
import IIlIiIliiiillIi1lilii1lill1I.ToanGemDialogBinding;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import local.compat.GemReviveFlow.Mode;
import local.compat.TradeGemHooks.Escort;
import local.compat.TradeGemHooks.FarmRevive;
import local.compat.TradeGemHooks.Owner;
import local.compat.TradeGemHooks.State;
import mod.ModAutoFarm;
import mod.ModAutoTrade;
import mod.ModAutoTradeV3;
import mod.l1lli1lIliIiiiIliIilII;

/**
 * Read-only V7.20 observer. Bind once on the client thread after login.
 * Discard both observer and hooks on session replacement. No payment authority:
 * gems=-1 until spendable balance and transaction provenance are verified.
 */
public final class BrandKeyStateSource implements TradeGemHooks.StateSource, AutoCloseable {
    private final Thread thread = Thread.currentThread();
    private final long start = System.nanoTime();
    private final i1liII11l1IIi1l11III1 session;
    private final Thread reader;
    private final i1i11I1iil1lIl player;
    private final Field legacyEnabled, v3Phase;
    private boolean invalid, sawAlive, wasDead;
    private long episode, lastEscortLeaseId;
    private Escort lastLivingEscort, waitingForEscort;
    private final Field followingPlayer, followingMap, followingPet, cachedPetId, replacing;
    private static final Field V3_LEASE = optionalField(ModAutoTradeV3.class, "IiillI1Ill1IiIll");
    private static final Field ACTIVE_LEASE = optionalField(mod.lilIl1i1l1I1Iili.class, "liliIl1li11l1IIilIlI1l1l");

    // These fields are diagnostic only. Missing support must not invalidate
    // unrelated player status or leave a previous pet attached to a new tick.
    private static Field optionalField(Class<?> type, String name) {
        try {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException | RuntimeException unavailable) {
            return null;
        }
    }

    private BrandKeyStateSource(i1liII11l1IIi1l11III1 session, Thread reader,
            i1i11I1iil1lIl player, Field legacyEnabled, Field v3Phase) {
        this.v3Phase = v3Phase;
        followingPlayer = optionalField(TradeEscort.class, "followingPlayer");
        followingMap = optionalField(TradeEscort.class, "followingMap");
        followingPet = optionalField(TradeEscort.class, "followingPet");
        cachedPetId = optionalField(ModAutoTrade.class, "ill111lIli1ll1Ii1i11iIilli");
        replacing = optionalField(ModAutoTradeV3.class, "lliIIiIi1IIl1iil111111l1");
        this.session = session;
        this.reader = reader;
        this.player = player;
        this.legacyEnabled = legacyEnabled;
    }

    private static boolean ready(i1liII11l1IIi1l11III1 session, Thread reader) {
        return session != null && session.llil11il1iII1lI && !session.IliIl1i11Ilii1li1II1iIl
            && reader != null && reader == session.lIlIIIIIiiiiII1l1l1iII1l1 && reader.isAlive();
    }

    public static BrandKeyStateSource bind() throws NoSuchFieldException {
        i1liII11l1IIi1l11III1 session = i1liII11l1IIi1l11III1.IIlIiIliiiillIi1lilii1lill1I();
        Thread reader = session == null ? null : session.lIlIIIIIiiiiII1l1l1iII1l1;
        if (!ready(session, reader)) return null;
        i1i11I1iil1lIl player = i1liIIii1IlIl1illlIIilIl.i1iiIi11IIilI1IiiIl11;
        if (player == null) return null;
        Field legacy = ModAutoTrade.class.getDeclaredField("i1iIi1lI1lii1i1lll1iil11");
        legacy.setAccessible(true);
        // Same raw field as TradeSupport.phase(). Do not invoke beforeTick()
        // or the pet lookup: both can change the trip while inspecting it.
        Field phase = ModAutoTradeV3.class.getDeclaredField("lI1i1ll1iIIlll1IIiii");
        phase.setAccessible(true);
        return new BrandKeyStateSource(session, reader, player, legacy, phase);
    }

    private boolean sameSession() {
        return session == i1liII11l1IIi1l11III1.IIlIiIliiiillIi1lilii1lill1I()
            && ready(session, reader)
            && player == i1liIIii1IlIl1illlIIilIl.i1iiIi11IIilI1IiiIl11;
    }

    // A V3 toggle survives preemption. The native ownership helpers can renew
    // a grant or remove an expired one, so only use the token's plain getters.
    private static long activeTradeLeaseId() {
        if (V3_LEASE == null || ACTIVE_LEASE == null) return 0;
        try {
            Object held = V3_LEASE.get(null);
            if (!(held instanceof l1lli1lIliIiiiIliIilII) || held != ACTIVE_LEASE.get(null)) return 0;
            l1lli1lIliIiiiIliIilII lease = (l1lli1lIliIiiiIliIilII) held;
            if (!"di_buon".equals(lease.IIlIiIliiiillIi1lilii1lill1I())) return 0;
            long id = lease.IliIl1i11Ilii1li1II1iIl();
            // The scheduler stores a wall-clock deadline, unlike nowMs.
            if (id <= 0 || System.currentTimeMillis() >= lease.llliilIillilIiiIi()) return 0;
            return held == V3_LEASE.get(null) && held == ACTIVE_LEASE.get(null) ? id : 0;
        } catch (IllegalAccessException | RuntimeException unavailable) {
            return 0;
        }
    }

    // The shared revive branch has its own switch even while V3 pauses farming.
    // Read the applied fields. The item branch can change its mode at runtime.
    static FarmRevive farmRevive() {
        if (!ModAutoFarm.i1l1IIll111IIi1iI111lil1i1) return FarmRevive.DISABLED;
        switch (ModAutoFarm.l1lllIIIiIliil1Ii11ililIl) {
            case 0: return FarmRevive.MODE_0;
            case 1: return FarmRevive.ITEM;
            default: return FarmRevive.UNKNOWN;
        }
    }

    // Each class loader receives its own marker. No player or frame is retained.
    private static volatile Object receipt;
    private final Object atBind = receipt;
    private Object livingReceipt;

    // Called under the native codec lock. No session or UI locks here.
    public static void onConfigFrame(String raw, boolean merged) {
        if (raw == null) return;
        boolean full = raw.startsWith("MODS|");
        boolean scoped = raw.startsWith("MODS_SCOPED|");
        if (raw.startsWith("MODS_BOOT|")) { receipt = null; return; }
        if (!full && !scoped) return;
        boolean trade = full || raw.startsWith("MODS_SCOPED|buon|")
            || raw.startsWith("MODS_SCOPED|autobuon|");
        if (!full && !raw.contains("cfg_trade_") && !raw.contains("db_hs")
                && !raw.contains("cfg_master_auto") && !raw.contains("db_on")) return;
        receipt = null;
        if (!merged || !trade || !LoginCodec.automationEnabled()) return;
        int start = full ? 5 : raw.indexOf('|', 12) + 1;
        if (start <= 0) return;
        int seen = 0;
        for (String part : raw.substring(start).split(";")) {
            int eq = part.indexOf('=');
            if (eq < 1) continue;
            int bit;
            switch (part.substring(0, eq).trim()) {
                case "cfg_trade_gem_revive": bit = 1; break;
                case "cfg_trade_village": bit = 2; break;
                case "db_hs": bit = 4; break;
                case "db_hs_sec": bit = 8; break;
                default: continue;
            }
            if ((seen & bit) != 0) return;
            seen |= bit;
        }
        Mode mode = configuredMode();
        if (seen == 15 && mode != null && mode != Mode.LEGACY) receipt = new Object();
    }

    static Mode configuredMode() {
        synchronized (LoginCodec.class) {
            try {
                Field field = LoginCodec.class.getDeclaredField("current");
                field.setAccessible(true);
                Map<?, ?> fields = (Map<?, ?>) field.get(null);
                if (!"0".equals(fields.get("cfg_trade_village"))) return Mode.LEGACY;
                Object value = fields.get("cfg_trade_gem_revive");
                Object delay = fields.get("db_hs_sec");
                Object slot = fields.get("db_hs");
                if ("GEM_1".equals(value) && "1".equals(delay) && "0".equals(slot)) return Mode.GEM_1;
                if ("GEM_5".equals(value) && "5".equals(delay) && "1".equals(slot)) return Mode.GEM_5;
                if ("GEM_10".equals(value) && "10".equals(delay) && "2".equals(slot)) return Mode.GEM_10;
                return Mode.LEGACY;
            } catch (ReflectiveOperationException | RuntimeException unavailable) {
                return null;
            }
        }
    }

    // Never call the native pet finder. It may select a nearby candidate and
    // overwrite the cached id. A stale followingPet may also outlive map removal.
    private Escort observeEscort(int phase, long now) {
        if (followingPlayer == null || followingMap == null || followingPet == null
                || cachedPetId == null || replacing == null) return null;
        try {
            lilIl1i1l1I1Iili map = IIIiilililIilIli.IIIiiiiliIl1Iiiii11;
            llI1iiIIill1l111iIiI entities = i1liIIii1IlIl1illlIIilIl.II11IlIiI11i1lillllIllI1I;
            if (map == null || entities == null) return null;
            int mapId = map.IliIl1i11Ilii1li1II1iIl;
            int zone = lilIl1i1l1I1Iili.lIIi1iii1l1l1I11I;
            int id = cachedPetId.getInt(null);
            if (mapId < 0 || zone < 0 || id < 0 || replacing.getBoolean(null)) return null;
            Object tracked;
            synchronized (TradeEscort.class) {
                if (followingPlayer.get(null) != player || followingMap.getInt(null) != mapId) return null;
                tracked = followingPet.get(null);
            }
            if (tracked == player || !(tracked instanceof l1l11llilI1lllIi11)) return null;
            l1l11llilI1lllIi11 pet = (l1l11llilI1lllIi11) tracked;
            int index = entities.llil11il1iII1lI(pet);
            if (index < 0 || entities.IIlIiIliiiillIi1lilii1lill1I(index) != pet
                    || pet.IiIll1ii1lIll1i != id || pet.iIlii1I1Ili1iIIllIiI1IiIliI
                    || pet.IlIIl1I1IIIililIil1iiI == 4 || pet.ilIII1111l1i1liIil11 <= 0) return null;
            synchronized (TradeEscort.class) {
                if (followingPlayer.get(null) != player || followingMap.getInt(null) != mapId
                        || followingPet.get(null) != pet) return null;
            }
            if (map != IIIiilililIilIli.IIIiiiiliIl1Iiiii11 || mapId != map.IliIl1i11Ilii1li1II1iIl
                    || zone != lilIl1i1l1I1Iili.lIIi1iii1l1l1I11I
                    || entities != i1liIIii1IlIl1illlIIilIl.II11IlIiI11i1lillllIllI1I
                    || cachedPetId.getInt(null) != id || replacing.getBoolean(null)) return null;
            observedPet = pet;
            return new Escort(id, mapId, zone, phase, now);
        } catch (IllegalAccessException | RuntimeException unavailable) {
            return null;
        }
    }

    private boolean sameEscortContext(Escort prior, int phase) {
        if (prior == null || prior.phase != phase || replacing == null) return false;
        try {
            lilIl1i1l1I1Iili map = IIIiilililIilIli.IIIiiiiliIl1Iiiii11;
            return map != null && prior.map == map.IliIl1i11Ilii1li1II1iIl
                && prior.zone == lilIl1i1l1I1Iili.lIIi1iii1l1l1I11I && !replacing.getBoolean(null);
        } catch (IllegalAccessException | RuntimeException unavailable) {
            return false;
        }
    }

    // Logout can precede replacement of the socket, reader or player.
    // Close only this binding. The codec belongs to the Client and may already
    // hold a newer login's settings when an old logout callback arrives.
    @Override public synchronized void close() {
        invalid = true;
        clearReviveBinding();
        sawAlive = wasDead = false;
        lastLivingEscort = waitingForEscort = null;
        lastEscortLeaseId = 0;
    }

    @Override public synchronized State current() { return sample(true); }

    // Called on the same client thread before the shared item handler.
    // Require a living observation on this binding and the current V3 grant.
    synchronized boolean holdItemRevive() {
        if (invalid || Thread.currentThread() != thread || !sawAlive || !sameSession())
            return false;
        if (player.IlIIl1I1IIIililIil1iiI != 4 || player.ilIII1111l1i1liIil11 > 0)
            return false;
        if (livingMode == null || livingMode == Mode.LEGACY || livingLease == 0) return false;
        try {
            Object active = ACTIVE_LEASE.get(null);
            Object held = V3_LEASE.get(null);
            // An expired grant can be removed during a slow response. Keep the
            // item hold only while V3 retains the same token and no rival owns it.
            if (!(held instanceof l1lli1lIliIiiiIliIilII)
                    || ((l1lli1lIliIiiiIliIilII) held).IliIl1i11Ilii1li1II1iIl() != livingLease
                    || (active != null && active != held)
                    || (!holdingItems && activeTradeLeaseId() != livingLease)
                    || legacyEnabled.getBoolean(null)
                    || !ModAutoTradeV3.IIlIiIliiiillIi1lilii1lill1I
                    || !LoginCodec.automationEnabled() || configuredMode() != livingMode
                    || livingReceipt == null || livingReceipt != receipt) {
                clearReviveBinding();
                return false;
            }
        } catch (IllegalAccessException | RuntimeException unavailable) {
            clearReviveBinding();
            return false;
        }
        if (!holdingItems) {
            // Farm can observe death before the first V3 tick.
            deathStartMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            holdingItems = true;
        }
        return true;
    }

    private boolean holdingItems;
    private Mode livingMode;
    private long livingLease, deathStartMs;

    private void clearReviveBinding() {
        holdingItems = false;
        livingMode = null;
        livingReceipt = null;
        livingLease = deathStartMs = 0;
    }

    synchronized long firstDeathMs(long observedMs) {
        return holdingItems ? Math.min(deathStartMs, observedMs) : observedMs;
    }

    private boolean openingAttempted, confirmed, cancelled;
    private long openedMs;
    private Escort pinnedEscort;
    private l1l11llilI1lllIi11 observedPet, pinnedPet;

    // The original tracker can be cleared on death. Only accept the same
    // object still present in this map, never a replacement with a reused ID.
    private boolean originalPetPresent() {
        try {
            llI1iiIIill1l111iIiI entities = i1liIIii1IlIl1illlIIilIl.II11IlIiI11i1lillllIllI1I;
            if (entities == null || pinnedPet == null || pinnedEscort == null) return false;
            int index = entities.llil11il1iII1lI(pinnedPet);
            return index >= 0 && entities.IIlIiIliiiillIi1lilii1lill1I(index) == pinnedPet
                && pinnedPet.IiIll1ii1lIll1i == pinnedEscort.entityId
                && !pinnedPet.iIlii1I1Ili1iIIllIiI1IiIliI
                && pinnedPet.IlIIl1I1IIIililIil1iiI != 4 && pinnedPet.ilIII1111l1i1liIil11 > 0
                && sameEscortContext(pinnedEscort, v3Phase.getInt(null))
                && entities == i1liIIii1IlIl1illlIIilIl.II11IlIiI11i1lillllIllI1I;
        } catch (IllegalAccessException | RuntimeException unavailable) {
            return false;
        }
    }

    synchronized boolean waitingForEscort(State s) {
        if (pinnedEscort == null) return false;
        if (!sameSession() || !LoginCodec.automationEnabled() || configuredMode() == Mode.LEGACY
                || !ModAutoTradeV3.IIlIiIliiiillIi1lilii1lill1I) {
            pinnedEscort = null;
            return false;
        }
        if (!s.known || s.dead || player.ilIII1111l1i1liIil11 <= 0
                || player.IlIIl1I1IIIililIil1iiI == 4 || !originalPetPresent()
                || (s.escort != null && observedPet != pinnedPet)) return true;
        pinnedPet = null;
        pinnedEscort = null;
        return false;
    }

    private boolean stillCurrent(State s) {
        try {
            return !cancelled && s.known && s.dead && s.deathId == episode && episode > 0
                && wasDead && holdItemRevive() && livingLease == s.tradeV3LeaseId
                && activeTradeLeaseId() == livingLease && originalPetPresent()
                && v3Phase.getInt(null) == pinnedEscort.phase
                && sameEscortContext(pinnedEscort, s.tradeV3Phase);
        } catch (IllegalAccessException unavailable) {
            return false;
        }
    }

    synchronized void reviveTick(State s) {
        if (confirmed || cancelled) return;
        if (!s.dead || !s.known || !s.enabled) { cancelled = true; return; }
        if (pinnedEscort == null) {
            pinnedEscort = s.escortBeforeDeath;
            pinnedPet = observedPet;
        }
        if (!stillCurrent(s)) { cancelled = true; return; }
        try {
            if (!openingAttempted) {
                // Never adopt a manual or pre-existing prompt.
                if (!ToanGemDialogBinding.clearForNewDialog()) { cancelled = true; return; }
                if (s.nowMs - firstDeathMs(s.nowMs) < GemReviveFlow.delayMillis(livingMode)
                        || !ToanGemDialogBinding.hasReviveButton(player)) return;
                openingAttempted = true;
                openedMs = s.nowMs;
                if (!stillCurrent(s) || !ToanGemDialogBinding.openRevive(player)) cancelled = true;
                return;
            }
            if (s.nowMs - openedMs >= 15000) { cancelled = true; return; }
            ToanGemDialogBinding.Selection dialog = ToanGemDialogBinding.inspect();
            if (dialog == null) {
                if (!ToanGemDialogBinding.clearForNewDialog()) cancelled = true;
                return;
            }
            if (!stillCurrent(s)) { cancelled = true; return; }
            confirmed = true;
            ToanGemDialogBinding.confirmIfSame(dialog, true);
        } catch (RuntimeException | LinkageError uncertain) {
            cancelled = true;
        }
    }

    synchronized State currentWithoutWallet() { return sample(false); }

    private State sample(boolean readWallet) {
        if (Thread.currentThread() != thread) return null;
        long now = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        if (invalid || !sameSession()) return retire(now);
        Escort previous = lastLivingEscort, before = waitingForEscort;
        long previousLeaseId = lastEscortLeaseId;
        // A gap or an inconsistent sample must discard both observations.
        lastLivingEscort = waitingForEscort = null;
        lastEscortLeaseId = 0;
        boolean old;
        int phase;
        try {
            old = legacyEnabled.getBoolean(null);
            phase = v3Phase.getInt(null);
        } catch (IllegalAccessException e) {
            return retire(now);
        }
        boolean v3 = ModAutoTradeV3.IIlIiIliiiillIi1lilii1lill1I;
        // Only V3 has a verified scheduler binding on this build. The old
        // module's boolean alone does not establish ownership.
        long leaseId = v3 && !old ? activeTradeLeaseId() : 0;
        Owner owner = leaseId > 0 ? Owner.TRADE_V3 : Owner.NONE;
        if (leaseId == 0 || previousLeaseId != leaseId) previous = before = null;
        FarmRevive farm = farmRevive();
        long farmDelay = LoginCodec.reviveDelayMillis();
        Mode mode;
        Object observedReceipt;
        boolean enabled;
        synchronized (LoginCodec.class) {
            observedReceipt = receipt;
            mode = configuredMode();
            enabled = owner != Owner.NONE && LoginCodec.automationEnabled();
        }
        long displayed = readWallet ? player.I1lIl1l11lilIll111I11IIiIi : -1L;
        int status = player.IlIIl1I1IIIililIil1iiI;
        boolean dead = status == 4;
        boolean hasHealth = player.ilIII1111l1i1liIil11 > 0;
        boolean alive = !dead && hasHealth;
        boolean transporting = enabled && owner == Owner.TRADE_V3 && (phase == 2 || phase == 3);
        Escort escort = transporting && alive ? observeEscort(phase, now) : null;
        // The client stores this as a long. Preserve its width, and do not
        // report an unstable read as a balance on the 32-bit client.
        if (displayed < 0 || displayed != player.I1lIl1l11lilIll111I11IIiIi) displayed = -1L;
        try {
            if (old != legacyEnabled.getBoolean(null)
                    || v3 != ModAutoTradeV3.IIlIiIliiiillIi1lilii1lill1I
                    || (v3 && (phase != v3Phase.getInt(null) || (!old && leaseId != activeTradeLeaseId())))
                    || (owner != Owner.NONE && enabled != LoginCodec.automationEnabled()))
                return sameSession() ? new State(Owner.NONE, null, false, true, false, false, now, 0, -1)
                                     : retire(now);
        } catch (IllegalAccessException e) {
            return retire(now);
        }
        if (!sameSession()) return retire(now);
        if (farm != farmRevive() || farmDelay != LoginCodec.reviveDelayMillis()) {
            farm = FarmRevive.UNKNOWN;
            farmDelay = -1L;
        }
        if (mode == null || status != player.IlIIl1I1IIIililIil1iiI
                || hasHealth != (player.ilIII1111l1i1liIil11 > 0)
                || dead == hasHealth || (old && v3))
            return new State(owner, null, false, true, false, false, now, 0, -1);
        if (alive) {
            sawAlive = true;
            clearReviveBinding();
            if (enabled && owner == Owner.TRADE_V3 && observedReceipt != null
                    && observedReceipt != atBind && observedReceipt == receipt) {
                livingReceipt = observedReceipt;
                livingMode = mode;
                livingLease = leaseId;
            }
        }
        if (dead && !wasDead && sawAlive) {
            episode++;
            openingAttempted = confirmed = false;
            cancelled = pinnedEscort != null;
            before = previous;
        }
        // beforeTravel clears its tracker on death. The first living frame
        // can precede reacquisition. Never carry a sample into a second death.
        if (!transporting || !sameEscortContext(before, phase)) before = null;
        if (escort == null) waitingForEscort = before;
        lastLivingEscort = escort;
        if (transporting) lastEscortLeaseId = leaseId;
        wasDead = dead;
        // LoginCodec.current survives scoped merges and carries no session
        // provenance. Never project a cached GEM choice onto a new binding.
        Mode effective = mode == Mode.LEGACY ? Mode.LEGACY : null;
        return new State(owner, effective, enabled, true, sawAlive, dead, now,
            dead ? episode : 0, -1, displayed, owner == Owner.TRADE_V3 ? phase : -1,
            leaseId, farm, farmDelay, escort, before);
    }

    private State retire(long now) {
        close();
        return new State(Owner.NONE, null, false, false, false, false, now, 0, -1);
    }
}
