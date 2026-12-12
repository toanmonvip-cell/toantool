package local.compat;

import IIlIiIliiiillIi1lilii1lill1I.i1liII11l1IIi1l11III1;
import IIlIiIliiiillIi1lilii1lill1I.i1liIIii1IlIl1illlIIilIl;
import IIlIiIliiiillIi1lilii1lill1I.i1i11I1iil1lIl;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import local.compat.GemReviveFlow.Mode;
import local.compat.TradeGemHooks.Owner;
import local.compat.TradeGemHooks.State;
import mod.ModAutoTrade;
import mod.ModAutoTradeV3;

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
    private long episode;

    private BrandKeyStateSource(i1liII11l1IIi1l11III1 session, Thread reader,
            i1i11I1iil1lIl player, Field legacyEnabled, Field v3Phase) {
        this.v3Phase = v3Phase;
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

    // New optional field for the Windows producer. Never infer consent from
    // cfg_revive, db_hs, or db_hs_sec. The codec merges scoped updates.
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

    // Logout can precede replacement of the socket, reader or player.
    // Close only this binding. The codec belongs to the Client and may already
    // hold a newer login's settings when an old logout callback arrives.
    @Override public synchronized void close() {
        invalid = true;
        sawAlive = wasDead = false;
    }

    @Override public synchronized State current() {
        if (Thread.currentThread() != thread) return null;
        long now = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        if (invalid || !sameSession()) return retire(now);
        boolean old;
        int phase;
        try {
            old = legacyEnabled.getBoolean(null);
            phase = v3Phase.getInt(null);
        } catch (IllegalAccessException e) {
            return retire(now);
        }
        boolean v3 = ModAutoTradeV3.IIlIiIliiiillIi1lilii1lill1I;
        Owner owner = old == v3 ? Owner.NONE : old ? Owner.TRADE : Owner.TRADE_V3;
        Mode mode;
        boolean enabled;
        synchronized (LoginCodec.class) {
            mode = configuredMode();
            enabled = owner != Owner.NONE && LoginCodec.automationEnabled();
        }
        long displayed = player.I1lIl1l11lilIll111I11IIiIi;
        int status = player.IlIIl1I1IIIililIil1iiI;
        boolean dead = status == 4;
        boolean hasHealth = player.ilIII1111l1i1liIil11 > 0;
        boolean alive = !dead && hasHealth;
        // The client stores this as a long. Preserve its width, and do not
        // report an unstable read as a balance on the 32-bit client.
        if (displayed < 0 || displayed != player.I1lIl1l11lilIll111I11IIiIi) displayed = -1L;
        try {
            if (old != legacyEnabled.getBoolean(null)
                    || v3 != ModAutoTradeV3.IIlIiIliiiillIi1lilii1lill1I
                    || (v3 && phase != v3Phase.getInt(null)))
                return sameSession() ? new State(Owner.NONE, null, false, true, false, false, now, 0, -1)
                                     : retire(now);
        } catch (IllegalAccessException e) {
            return retire(now);
        }
        if (!sameSession()) return retire(now);
        if (mode == null || status != player.IlIIl1I1IIIililIil1iiI
                || dead == hasHealth || (old && v3))
            return new State(owner, null, false, true, false, false, now, 0, -1);
        if (alive) sawAlive = true;
        if (dead && !wasDead && sawAlive) episode++;
        wasDead = dead;
        // LoginCodec.current survives scoped merges and carries no session
        // provenance. Never project a cached GEM choice onto a new binding.
        Mode effective = mode == Mode.LEGACY ? Mode.LEGACY : null;
        return new State(owner, effective, enabled, true, sawAlive, dead, now,
            dead ? episode : 0, -1, displayed, owner == Owner.TRADE_V3 ? phase : -1);
    }

    private State retire(long now) {
        invalid = true;
        return new State(Owner.NONE, null, false, false, false, false, now, 0, -1);
    }
}
