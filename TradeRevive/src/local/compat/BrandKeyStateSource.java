package local.compat;

import IIlIiIliiiillIi1lilii1lill1I.i1liII11l1IIi1l11III1;
import IIlIiIliiiillIi1lilii1lill1I.i1liIIii1IlIl1illlIIilIl;
import IIlIiIliiiillIi1lilii1lill1I.i1i11I1iil1lIl;
import IIlIiIliiiillIi1lilii1lill1I.IIIiilililIilIli;
import IIlIiIliiiillIi1lilii1lill1I.lilIl1i1l1I1Iili;
import IIlIiIliiiillIi1lilii1lill1I.l1l11llilI1lllIi11;
import IIlIiIliiiillIi1lilii1lill1I.llI1iiIIill1l111iIiI;
import java.lang.reflect.Field;
import IIlIiIliiiillIi1lilii1lill1I.iiIi11ll11i1Il1iII1I1Ii;
import IIlIiIliiiillIi1lilii1lill1I.ii1lI11l1IIIiiiiilIili;
import IIlIiIliiiillIi1lilii1lill1I.lII1i11iIlIililIli;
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
    // Reference IDs from AutoThuongNhanConfig.setAnimalVoi. These are
    // inventory IDs, never indices for the Xiang action dispatcher.
    static final int ELEPHANT_USE = 238, ELEPHANT_SHOP = 240, BLACK_PEARL = 4653;
    // Selected by an explicit per-character trade frame. The watch setting
    // is independent. Never silently revert to normal purchases on a reconnect.
    private static volatile boolean guildRoute;
    private static volatile Object routeReceipt;
    private final Object routeAtBind = routeReceipt;

    public static boolean guildSelected() { return guildRoute; }

    static boolean guildHours(long utcMillis) {
        long minute = ((utcMillis / 60000L) + 420L) % 1440L;
        return minute >= 600 && minute < 960;
    }

    // The UI callback may be on another thread. Publish an immutable observation
    // only. The V3 thread owns the route state and rechecks player, zone and pet.
    private static final class Selection {
        final Object token, player, map;
        final int zone, id;
        final long time;
        // 0 pending, 1 fresh full notice, -1 rejected. Never reuse an old HUD string.
        volatile int cargoReply;
        boolean current() {
            return token != null && token == (guildRoute ? routeReceipt : guildFrame)
                && player != null && player == i1liIIii1IlIl1illlIIilIl.i1iiIi11IIilI1IiiIl11
                && map != null && map == IIIiilililIilIli.IIIiiiiliIl1Iiiii11
                && zone == lilIl1i1l1I1Iili.lIIi1iii1l1l1I11I;
        }
        Selection(Object token, int id) {
            this.token = token;
            this.id = id;
            player = i1liIIii1IlIl1illlIIilIl.i1iiIi11IIilI1IiiIl11;
            map = IIIiilililIilIli.IIIiiiiliIl1Iiiii11;
            zone = lilIl1i1l1I1Iili.lIIi1iii1l1l1I11I;
            time = System.nanoTime();
        }
    }
    private static volatile Selection selection;
    private static final ThreadLocal<Selection> pendingRow = new ThreadLocal<Selection>();
    private static final ThreadLocal<Selection> dispatched = new ThreadLocal<Selection>();

    // Diagnostic mode records only fixed categories, never message text or player identifiers.
    private static volatile Selection watched;
    private static final String traceId = Integer.toHexString(System.identityHashCode(BrandKeyStateSource.class));
    private static void traceGuild(String category) {
        if (guildFrame != null) writeEvent("TOAN-GuildWatch.log", category);
    }
    private static void writeEvent(String filename, String category) {
        try {
            java.nio.file.Path file = java.nio.file.Paths.get(System.getProperty("user.home"), filename);
            if (java.nio.file.Files.exists(file) && java.nio.file.Files.size(file) >= 1048576L) return;
            String line = System.currentTimeMillis() + " " + traceId + " " + category + "\r\n";
            java.nio.file.Files.write(file, line.getBytes(java.nio.charset.StandardCharsets.US_ASCII),
                java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND,
                java.nio.file.LinkOption.NOFOLLOW_LINKS);
        } catch (Exception | LinkageError ignored) { }
    }

    public static void observeGuildNotice(String text) {
        Selection row = guildRoute ? selection : watched;
        if (row == null || text == null || text.isEmpty()) return;
        try {
            if (!row.current() || System.nanoTime() - row.time > TimeUnit.SECONDS.toNanos(15)) {
                if (watched == row) watched = null;
                return;
            }
            String value = foldTradeText(text);
            if (guildRoute && row.id == BLACK_PEARL && row == selection
                    && System.nanoTime() - row.time <= TimeUnit.SECONDS.toNanos(10)) {
                if (value.contains("het hang") || value.contains("khong the mua")
                        || value.contains("khong du") || value.contains("chua day")
                        || value.contains("mua that bai")) row.cargoReply = -1;
                else if (row.cargoReply == 0 && fullCargoNotice(value)) row.cargoReply = 1;
            }
            if (guildFrame == null) return;
            if (value.contains("het hang")) traceGuild("OUT_OF_STOCK");
            else if (value.contains("khong the mua")) traceGuild("BUY_REFUSED");
            else if (fullCargoNotice(value)) traceGuild("FULL_NOTICE");
            else if (value.contains("ngoc trai den")) traceGuild("PEARL_NOTICE");
            else if (value.contains("voi vang")) traceGuild("ELEPHANT_NOTICE");
        } catch (RuntimeException | LinkageError ignored) { }
    }

    public static void checkUseRow(int id) {
        validateRow(id, 1, ELEPHANT_USE);
    }

    public static void checkTradeRow(int id, int quantity) {
        validateRow(id, quantity, BLACK_PEARL);
    }

    private static void validateRow(int id, int quantity, int expected) {
        Selection row = pendingRow.get();
        pendingRow.remove();
        dispatched.remove();
        if (row != null && row.current() && row.id == id && id == expected
                && quantity > 0 && System.nanoTime() - row.time < TimeUnit.SECONDS.toNanos(5))
            dispatched.set(row);
    }

    public static void tradeCallReturned() {
        Selection row = dispatched.get();
        dispatched.remove();
        if (row == null || !row.current()) return;
        if (guildRoute) selection = row;
        if (guildFrame != null) {
            watched = row;
            traceGuild(row.id == ELEPHANT_USE ? "USE_RETURNED_238" : "BUY_RETURNED_4653");
        }
    }

    private Selection consumed;
    private boolean useSelected;
    private long useAt, petAt, buyAt;
    public static void onTradeSelection(int index, int command, Object rows, int tab) {
        Object token = guildRoute ? routeReceipt : guildFrame;
        pendingRow.remove();
        dispatched.remove();
        if (token == null || (command != 6 && command != 2
                && command != 3 && command != 31 && command != 34)) return;
        selection = watched = null;
        try {
            if (IIIiilililIilIli.IIIiiiiliIl1Iiiii11 == null
                    || IIIiilililIilIli.IIIiiiiliIl1Iiiii11.IliIl1i11Ilii1li1II1iIl != 52) return;
            if (!(rows instanceof llI1iiIIill1l111iIiI) || index < 0) return;
            llI1iiIIill1l111iIiI list = (llI1iiIIill1l111iIiI)rows;
            if (index >= list.llil11il1iII1lI()) return;
            Object row = list.IIlIiIliiiillIi1lilii1lill1I(index);
            if (!(row instanceof ii1lI11l1IIIiiiiilIili)) return;
            int id = ((ii1lI11l1IIIiiiiilIili)row).i1Iill11iIIiilI11l;
            boolean bag = rows == lII1i11iIlIililIli.IIiiI11llI11lll1;
            if (bag && id == ELEPHANT_USE) traceGuild("SELECT_238");
            if (!bag && id == BLACK_PEARL) traceGuild("SELECT_4653_TAB_" + tab);
            if (command == 6 ? !bag || id != ELEPHANT_USE : bag || tab != 1 || id != BLACK_PEARL) return;
            traceGuild("NATIVE_ACTION_" + command + "_ITEM_" + id);
            if (row != list.IIlIiIliiiillIi1lilii1lill1I(index)) return;
            Selection observed = new Selection(token, id);
            if (observed.current()) pendingRow.set(observed);
        } catch (RuntimeException | LinkageError ignored) {
            selection = null;
        }
    }

    // A new route frame or player requires a new witnessed loading sequence.
    private Object loadingToken;
    private l1l11llilI1lllIi11 loadingPet;
    private int loadingId, loadingZone;
    private boolean witnessedEmpty, escortStarted;

    private static String foldTradeText(String value) {
        if (value == null) return "";
        return java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "").toLowerCase(java.util.Locale.ROOT)
            .replace('đ', 'd').trim().replaceAll("\\s+", " ");
    }

    private static boolean elephant(l1l11llilI1lllIi11 pet) {
        // Inventory ID 238 is not the spawned entity's ID. Require both the
        // native owner lookup and an unambiguous type label on the entity.
        return pet != null && pet.IiIll1ii1lIll1i >= 0 && !pet.iIlii1I1Ili1iIIllIiI1IiIliI
            && pet.ilIII1111l1i1liIil11 > 0 && pet.IlIIl1I1IIIililIil1iiI != 4
            && "voi vang".equals(foldTradeText(pet.lil11iIIiII111l1iI1ili1I));
    }

    // V3 tests these two phrases after excluding unrelated prompts. The
    // product identity comes from the observed shop row, not the message.
    private static boolean fullCargoNotice(String notice) {
        if (ModAutoTrade.IliIl1i11Ilii1li1II1iIl(notice)
                || notice.contains("khong") || notice.contains("het hang")
                || notice.contains("chua day") || notice.contains("kho da day")
                || notice.contains("kim cuong") || notice.contains("ruby")
                || notice.contains("rubi") || notice.contains("saphia")) return false;
        return notice.contains("hanh trang day") || notice.contains("da day");
    }

    // One client class loader per tab. Never retain a session, entity,
    // payment receipt or death across reconnect.
    private static final class Trip {
        final String name;
        final int actor, kind;
        final long slotKey;
        int last, previous = -1;
        volatile boolean saleReady;
        long seen = System.nanoTime();
        Trip(String name, int actor, long slotKey, int kind, int map) {
            this.name = name;
            this.actor = actor;
            this.slotKey = slotKey;
            this.kind = kind;
            last = map;
        }
    }
    private static volatile Trip trip;
    private Trip active;
    private int scannedMap = -1, misses;
    private long missingSince;
    private boolean returning;
    private static final ThreadLocal<Integer> returnMap = new ThreadLocal<Integer>();

    public static int guildReturnMap() {
        Integer target = returnMap.get();
        returnMap.remove();
        return target == null ? -1 : target;
    }

    private static int kind(l1l11llilI1lllIi11 pet) {
        return pet instanceof iiIi11ll11i1Il1iII1I1Ii
            ? ((iiIi11ll11i1Il1iII1I1Ii)pet).i1iiIi11IIilI1IiiIl11 : -1;
    }

    private static long slotKey() throws Exception {
        // Same two numeric components as TradeSupport.loadIdentity().
        String cls = "mod.iIililIIl1iIli";
        int a = ((Number)TaskBridge.s(cls, "IliIl1i11Ilii1li1II1iIl")).intValue();
        int b = ((Number)TaskBridge.s(cls, "lIlIIIIIiiiiII1l1l1iII1l1")).intValue();
        return ((long)a << 32) | (b & 0xffffffffL);
    }

    private boolean owned(l1l11llilI1lllIi11 pet) {
        String name = player.lil11iIIiII111l1iI1ili1I;
        if (pet == null || name == null || name.isEmpty() || !name.equalsIgnoreCase(petOwner(pet))
                || pet.IiIll1ii1lIll1i < 0 || pet.iIlii1I1Ili1iIIllIiI1IiIliI
                || pet.IlIIl1I1IIIililIil1iiI == 4 || pet.ilIII1111l1i1liIil11 <= 0
                || !pet.IIIiiiiliIl1Iiiii11()) return false;
        llI1iiIIill1l111iIiI list = i1liIIii1IlIl1illlIIilIl.II11IlIiI11i1lillllIllI1I;
        if (list == null) return false;
        boolean found = false;
        for (int i = 0; i < list.llil11il1iII1lI(); i++) {
            Object entry = list.IIlIiIliiiillIi1lilii1lill1I(i);
            if (entry == pet) { found = true; continue; }
            if (!(entry instanceof l1l11llilI1lllIi11)) continue;
            l1l11llilI1lllIi11 other = (l1l11llilI1lllIi11)entry;
            if (!other.iIlii1I1Ili1iIIllIiI1IiIliI && other.IIIiiiiliIl1Iiiii11()
                    && (other.IiIll1ii1lIll1i == pet.IiIll1ii1lIll1i
                        || name.equalsIgnoreCase(petOwner(other)))) return false;
        }
        return found && list == i1liIIii1IlIl1illlIIilIl.II11IlIiI11i1lillllIllI1I;
    }

    private int scanTrip(int map, int phase, Object token) throws Exception {
        Trip t = active;
        if (t == null || t != trip || map < 0 || (phase != 0 && phase != 2)
                || !t.name.equals(player.lil11iIIiII111l1iI1ili1I)
                || t.actor != player.IiIll1ii1lIll1i) return 0;
        if (map != scannedMap) {
            ModAutoTrade.iIililIIl1iIli();
            scannedMap = map;
            fetching = false;
            waitingAtSale = 0;
            misses = 0;
            missingSince = System.nanoTime();
        }
        l1l11llilI1lllIi11 pet = ModAutoTrade.llIIilIiiiIl1lII11();
        long now = System.nanoTime();
        if (token != routeReceipt || !sameSession() || activeTradeLeaseId() == 0) return 0;
        if (pet == null || !owned(pet) || kind(pet) != t.kind) {
            if (pet != null || i1liIIii1IlIl1illlIIilIl.II11IlIiI11i1lillllIllI1I == null) {
                guildSighting = null;
                return 0;
            }
            if (misses++ == 0) missingSince = now;
            if (now - missingSince < TimeUnit.SECONDS.toNanos(2)) return 0;
            if (!returning && map == t.last && misses < 60) return 0;
            int target = map == t.last ? t.previous : t.last;
            if (returning && map == recoveryGoal) return 0;
            if (!returning) recoveryGoal = target;
            if (recoveryGoal < 0 || recoveryGoal == map) return 0;
            if (!returning) traceGuild("RETURN_FOR_ESCORT");
            returning = true;
            returnMap.set(recoveryGoal);
            return 6;
        }
        if (misses > 0 || loadingPet != pet) traceGuild("OWNED_ESCORT_FOUND");
        misses = 0;
        returning = false;
        if (map != t.last) { t.previous = t.last; t.last = map; }
        t.seen = now;
        loadingPet = pet;
        loadingId = pet.IiIll1ii1lIll1i;

        if (phase == 0) return 3;
        rememberElephant(pet, map, token);
        return map == 8 ? approachSale(pet, now) : 4;
    }
    private int recoveryGoal = -1;
    private long waitingAtSale;
    private boolean fetching;
    private static final ThreadLocal<int[]> saleTarget = new ThreadLocal<int[]>();

    public static int[] takeSaleTarget() {
        int[] point = saleTarget.get();
        saleTarget.remove();
        return point;
    }

    // Mirror V3 positioning only. Loss of an entity is not a sale receipt.
    private int approachSale(l1l11llilI1lllIi11 pet, long now) {
        int x = TradeEscort.saleX(), y = TradeEscort.saleY();
        int px = player.l1IilIi1ilil1lli1I1lii1Ill, py = player.l11iliIII1ii1lilI1IlIl;
        int vx = pet.l1IilIi1ilil1lli1I1lii1Ill, vy = pet.l11iliIII1ii1lilI1IlIl;
        if (x <= 0 || y <= 0 || vx < 0 || vy < 0 || px < 0 || py < 0) return 0;
        int gap = Math.abs(px - vx) + Math.abs(py - vy);
        if (gap <= 60) fetching = false;
        if (!fetching && Math.abs(px - x) + Math.abs(py - y) <= 15) {
            if (gap <= 60) {
                active.saleReady = true;
                guildSighting = null;
                traceGuild("AT_SALE_WITH_ESCORT");
                return 0;
            }
            if (waitingAtSale == 0) waitingAtSale = now;
            if (now - waitingAtSale < TimeUnit.SECONDS.toNanos(2)) return 0;
            fetching = true;
        }
        waitingAtSale = 0;
        saleTarget.set(fetching ? new int[]{vx, vy} : new int[]{x, y});
        return 7;
    }

    // 0 stops travel, 1/2 use native routing, 3 starts phase 2 once,
    // 4 runs the V3 escort, 6 returns to a verified map, 7 approaches the sale NPC.
    synchronized int guildDestination() {
        Object token = routeReceipt;
        try {
            if (token == null || token == routeAtBind || invalid || !sameSession()
                    || Thread.currentThread() != thread || !LoginCodec.automationEnabled()
                    || !guildHours(System.currentTimeMillis()) || activeTradeLeaseId() == 0
                    || legacyEnabled.getBoolean(null)
                    || player.IlIIl1I1IIIililIil1iiI == 4 || player.ilIII1111l1i1liIil11 <= 0) return 0;
            lilIl1i1l1I1Iili map = IIIiilililIilIli.IIIiiiiliIl1Iiiii11;
            if (map == null || token != routeReceipt || !guildRoute) return 0;
            Trip pending = trip;
            if (pending != null && pending.saleReady) return 0;
            if (loadingToken != token) {
                fetching = false;
                waitingAtSale = 0;
                guildSighting = null;
                loadingToken = token;
                witnessedEmpty = escortStarted = useSelected = false;
                consumed = selection;
                useAt = petAt = buyAt = 0;
                loadingPet = null;
            }
            int phase = v3Phase.getInt(null);
            if (!escortStarted && trip != null) {
                Trip t = trip;
                if (t == null || !t.name.equals(player.lil11iIIiII111l1iI1ili1I)
                        || t.actor != player.IiIll1ii1lIll1i || t.slotKey != slotKey()
                        || System.nanoTime() - t.seen > TimeUnit.MINUTES.toNanos(5)) return 0;
                active = t;
                escortStarted = true;
            }
            if (escortStarted) return scanTrip(map.IliIl1i11Ilii1li1II1iIl, phase, token);
            l1l11llilI1lllIi11 pet = ModAutoTrade.llIIilIiiiIl1lII11();
            if (phase != 0) return 0;
            int distance = Math.abs(player.l1IilIi1ilil1lli1I1lii1Ill - 336)
                + Math.abs(player.l11iliIII1ii1lilI1IlIl - 432);
            int zone = lilIl1i1l1I1Iili.lIIi1iii1l1l1I11I;
            if (map.IliIl1i11Ilii1li1II1iIl != 52 || distance > 40) {
                witnessedEmpty = useSelected = false;
                consumed = selection;
                if (pet != null || loadingPet != null) return 0;
                return map.IliIl1i11Ilii1li1II1iIl != 52 ? 1 : 2;
            }
            Selection event = selection;
            long now = System.nanoTime();
            if (event != null && event != consumed && event.token == token && event.map == map
                    && event.player == player && event.zone == zone && zone == loadingZone
                    && witnessedEmpty && now - event.time >= 0 && now - event.time < TimeUnit.SECONDS.toNanos(5)) {
                consumed = event;
                if (event.id == ELEPHANT_USE && loadingPet == null) {
                    useSelected = true;
                    useAt = event.time;
                }
                if (event.id == BLACK_PEARL && pet != null && pet == loadingPet && event.time - petAt > 0) {
                    buyAt = event.time;
                }
            }
            if (useSelected && loadingPet == null && (zone != loadingZone || event != consumed
                    || now - useAt > TimeUnit.SECONDS.toNanos(15))) useSelected = false;
            if (pet == null) {
                // A short visibility gap during loading must not erase a
                // verified use or authorize a second one.
                if (loadingPet != null) return 0;
                witnessedEmpty = zone >= 0;
                loadingZone = zone;
                return 0;
            }
            if (!useSelected || !witnessedEmpty || zone != loadingZone) {
                witnessedEmpty = false;
                return 0;
            }
            if (loadingPet == null) {
                // Owner and type can arrive a tick after the spawn. Wait for
                // the full native record without consuming another elephant.
                if (!elephant(pet) || !owned(pet) || kind(pet) < 0) return 0;
                petAt = now;
                loadingPet = pet;
                loadingId = pet.IiIll1ii1lIll1i;
                traceGuild("OWNED_238_SPAWNED");
                return 0;
            }
            if (pet != loadingPet || pet.IiIll1ii1lIll1i != loadingId) {
                witnessedEmpty = false;
                return 0;
            }
            if (event == null || event != consumed || event != selection || event.id != BLACK_PEARL
                    || buyAt == 0 || buyAt != event.time || now - buyAt > TimeUnit.SECONDS.toNanos(10)
                    || !event.current() || event.cargoReply != 1
                    || mod.liliIl1li11l1IIilIlI1l1l.l1lli1lIliIiiiIliIilII
                    || token != routeReceipt || !sameSession()) return 0;
            long slot = slotKey();
            if (!owned(pet) || kind(pet) < 0 || token != routeReceipt || event != selection
                    || event.cargoReply != 1 || !event.current() || !sameSession()
                    || player.ilIII1111l1i1liIil11 <= 0 || player.IlIIl1I1IIIililIil1iiI == 4
                    || activeTradeLeaseId() == 0) return 0;
            trip = active = new Trip(player.lil11iIIiII111l1iI1ili1I,
                player.IiIll1ii1lIll1i, slot, kind(pet), 52);
            traceGuild("HANDOFF_4653_TO_V3");
            scannedMap = 52;
            returning = false;
            misses = 0;
            escortStarted = true;
            return 3;
        } catch (Exception | LinkageError unavailable) { return 0; }
    }

    private static volatile Object guildFrame;
    private static int guildThreshold;
    private final Object guildAtBind = guildFrame;
    private long lastStock = System.currentTimeMillis();

    private static void guildOptions(String options) {
        int threshold = -1;
        boolean watch = false, limit = false;
        for (String option : options.split(";")) {
            String[] pair = option.trim().split("=", 2);
            if (pair.length != 2) continue;
            if ("cfg_trade_guild_watch".equals(pair[0])) {
                if (watch || !"1".equals(pair[1])) return;
                watch = true;
            } else if ("cfg_trade_guild_threshold".equals(pair[0])) {
                if (limit || !pair[1].matches("-1|[0-9]{1,5}")) return;
                threshold = Integer.parseInt(pair[1]);
                limit = true;
            }
        }
        if (watch && limit) {
            guildThreshold = threshold;
            guildFrame = new Object();
            traceGuild("WATCH_ON");
        }
    }

    private static final java.util.regex.Pattern PEARLS = java.util.regex.Pattern.compile(
        "\\bngoc trai den\\s*(?:[:=-]\\s*)?(?:con lai|con|chi con)?\\s*([0-9]{1,6})(?![0-9]|[.,][0-9])");
    private void observePearls() {
        try {
            Object frame = guildFrame;
            if (frame == null || frame == guildAtBind) return;
            long stamp = mod.liliIl1li11l1IIilIlI1l1l.Ili1ililIII1liII1liiil1iii1I;
            if (stamp <= lastStock) return;
            lastStock = stamp;
            long now = System.currentTimeMillis();
            int hour = (int)((now / 3600000L + 7) % 24);
            if (hour < 10 || hour >= 16 || stamp > now || now - stamp > 60000) return;
            lilIl1i1l1I1Iili map = IIIiilililIilIli.IIIiiiiliIl1Iiiii11;
            if (map == null || map.IliIl1i11Ilii1li1II1iIl != 52) return;
            String text = mod.liliIl1li11l1IIilIlI1l1l.iIililIIl1iIli;
            if (text == null || stamp != mod.liliIl1li11l1IIilIlI1l1l.Ili1ililIII1liII1liiil1iii1I) return;
            java.util.regex.Matcher match = PEARLS.matcher(text);
            if (!match.find()) return;
            int count = Integer.parseInt(match.group(1));
            if (match.find() || (guildThreshold >= 0 && count > guildThreshold)
                    || guildFrame != frame || !sameSession()) return;
            mod.liliIl1li11l1IIilIlI1l1l.IIlIiIliiiillIi1lilii1lill1I("Bang: Ngọc Trai Đen còn " + count);
        } catch (RuntimeException | LinkageError unavailable) {
            // Observation must never interrupt native trading or revival.
        }
    }

    private final Object atBind = receipt;
    private Object livingReceipt;

    // Called under the native codec lock. No session or UI locks here.
    public static void onConfigFrame(String raw, boolean merged) {
        if (raw == null) return;
        boolean full = raw.startsWith("MODS|");
        boolean scoped = raw.startsWith("MODS_SCOPED|");
        if (raw.startsWith("MODS_BOOT|")) {
            selection = null;
            receipt = guildFrame = routeReceipt = watched = null;
            for (String key : raw.substring(10).split(";")) {
                if (key.startsWith("cfg_trade_guild_route=") && !key.equals("cfg_trade_guild_route=0"))
                    guildRoute = true;
            }
            return;
        }
        if (!full && !scoped) return;
        boolean trade = full || raw.startsWith("MODS_SCOPED|buon|")
            || raw.startsWith("MODS_SCOPED|autobuon|");
        if (!full && !raw.contains("cfg_trade_") && !raw.contains("db_hs")
                && !raw.contains("cfg_master_auto") && !raw.contains("db_on")) return;
        selection = null;
        receipt = guildFrame = routeReceipt = watched = null;
        if (!merged || !trade || !LoginCodec.automationEnabled()) return;
        int start = full ? 5 : raw.indexOf('|', 12) + 1;
        if (start <= 0) return;
        String choice = null;
        for (String entry : raw.substring(start).split(";")) {
            if (!entry.startsWith("cfg_trade_guild_route=")) continue;
            if (choice != null) { guildRoute = true; return; }
            choice = entry.substring("cfg_trade_guild_route=".length()).trim();
        }
        if (choice != null) {
            guildRoute = !"0".equals(choice);
            if (!guildRoute) trip = null;
            if ("1".equals(choice)) routeReceipt = new Object();
        }
        guildOptions(raw.substring(start));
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
        if (seen != 0) writeEvent("TOAN-Revive.log", seen == 15 ? "FRAME_" + mode : "FRAME_PARTIAL");
    }

    // This is only an item veto. It cannot grant permission to spend.
    // A valid GEM setting may still be waiting for a fresh live binding.
    public static boolean v3GemSelected() {
        return configuredGemSeconds() > 0;
    }

    static boolean farmItemVeto() {
        if (!ModAutoTradeV3.IIlIiIliiiillIi1lilii1lill1I || activeTradeLeaseId() == 0
                || !LoginCodec.automationEnabled()) return false;
        i1i11I1iil1lIl actor = i1liIIii1IlIl1illlIIilIl.i1iiIi11IIilI1IiiIl11;
        return actor != null && actor.IlIIl1I1IIIililIil1iiI == 4
            && actor.ilIII1111l1i1liIil11 <= 0 && v3GemSelected();
    }

    static Mode configuredMode() {
        return modeForSeconds(configuredGemSeconds());
    }

    private static Mode modeForSeconds(int seconds) {
        if (seconds < 0) return null;
        if (seconds == 0) return Mode.LEGACY;
        if (seconds == 1) return Mode.GEM_1;
        if (seconds == 5) return Mode.GEM_5;
        if (seconds == 10) return Mode.GEM_10;
        return Mode.GEM_CUSTOM;
    }

    // A plain db_hs_sec value is also used by item revival. Require explicit
    // consent for exactly that duration and the corresponding native slot.
    private static int configuredGemSeconds() {
        synchronized (LoginCodec.class) {
            try {
                Field field = LoginCodec.class.getDeclaredField("current");
                field.setAccessible(true);
                Map<?, ?> fields = (Map<?, ?>) field.get(null);
                if (!"0".equals(fields.get("cfg_trade_village"))) return 0;
                Object raw = fields.get("db_hs_sec");
                if (!(raw instanceof String)) return 0;
                String delay = (String)raw;
                if (delay.isEmpty() || delay.length() > 3 || delay.charAt(0) == '0') return 0;
                int seconds = 0;
                for (int i = 0; i < delay.length(); ++i) {
                    int digit = delay.charAt(i) - '0';
                    if (digit < 0 || digit > 9) return 0;
                    seconds = seconds * 10 + digit;
                }
                String slot = seconds == 5 ? "1" : seconds == 10 ? "2" : "0";
                return slot.equals(fields.get("db_hs"))
                    && ("GEM_" + delay).equals(fields.get("cfg_trade_gem_revive")) ? seconds : 0;
            } catch (ReflectiveOperationException | RuntimeException unavailable) {
                return -1;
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
        guildSighting = null;
        sightedPet = null;
        releaseEscort();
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
        if (livingSeconds <= 0 || livingLease == 0) return false;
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
                    || !LoginCodec.automationEnabled() || configuredGemSeconds() != livingSeconds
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
    private int livingSeconds;
    private long livingLease, deathStartMs;

    private void clearReviveBinding() {
        holdingItems = false;
        livingSeconds = 0;
        livingReceipt = null;
        livingLease = deathStartMs = 0;
    }

    synchronized long firstDeathMs(long observedMs) {
        return holdingItems ? Math.min(deathStartMs, observedMs) : observedMs;
    }

    // The V3 escort tracker may clear before the first stable death sample.
    // Never extend this observation while the player or the pet is absent.
    private static final long GUILD_SIGHTING_MS = 2000L;
    private Escort guildSighting;
    private long sightingLease;
    private Object sightingToken, pinnedGuildToken;
    private l1l11llilI1lllIi11 sightedPet;
    private String sightedOwner;

    private static String petOwner(l1l11llilI1lllIi11 pet) {
        String owner = pet.lIlI11lIIl1ll1II1IIill();
        if ((owner == null || owner.trim().isEmpty()) && pet instanceof iiIi11ll11i1Il1iII1I1Ii)
            owner = ((iiIi11ll11i1Il1iII1I1Ii)pet).lIll11iill11iI1;
        return owner == null ? "" : owner.trim();
    }

    private void rememberElephant(l1l11llilI1lllIi11 pet, int map, Object token) {
        long lease = activeTradeLeaseId();
        int zone = lilIl1i1l1I1Iili.lIIi1iii1l1l1I11I;
        if (zone < 0 || map < 0 || lease == 0 || token != routeReceipt || !sameSession()
                || player.ilIII1111l1i1liIil11 <= 0 || player.IlIIl1I1IIIililIil1iiI == 4) return;
        long now = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        Escort seen = new Escort(loadingId, map, zone, 2, now);
        if (!sameEscortContext(seen, 2)) return;
        sightedOwner = petOwner(pet);
        sightingLease = lease;
        sightingToken = token;
        sightedPet = pet;
        guildSighting = seen;
    }

    private boolean pinGuildDeath(State s) {
        Escort seen = guildSighting;
        guildSighting = null; // One observation cannot authorize a second death.
        if (!escortStarted || seen == null || sightedPet == null || loadingToken == null
                || sightingToken != loadingToken || loadingToken != routeReceipt
                || s.tradeV3LeaseId != sightingLease || s.tradeV3Phase != 2
                || seen.entityId != loadingId || !sameEscortContext(seen, 2)
                || s.nowMs < seen.observedAtMs || s.nowMs - seen.observedAtMs > GUILD_SIGHTING_MS
                || (s.escortBeforeDeath != null && s.escortBeforeDeath.entityId != loadingId)) return false;
        pinnedGuildToken = sightingToken;
        pinnedEscort = seen;
        pinnedPet = sightedPet;
        traceGuild("DEATH_ESCORT_PINNED");
        return true;
    }

    private boolean guildPetMatchesAtDeath() {
        if (active == null || active != trip || !guildRoute || !escortStarted || pinnedGuildToken == null
                || pinnedGuildToken != loadingToken || pinnedGuildToken != routeReceipt
                || pinnedEscort == null || pinnedEscort.entityId != loadingId
                || !sameEscortContext(pinnedEscort, 2)) return false;
        try {
            l1l11llilI1lllIi11 current = ModAutoTrade.llIIilIiiiIl1lII11();
            if (current == null) {
                // Absence is tolerable during death only. A visible conflict is not.
                llI1iiIIill1l111iIiI entities = i1liIIii1IlIl1illlIIilIl.II11IlIiI11i1lillllIllI1I;
                if (entities == null || entities.llil11il1iII1lI(pinnedPet) >= 0)
                    return false;
                // An entity with the same ID but unknown ownership is a conflict.
                for (int i = 0; i < entities.llil11il1iII1lI(); i++) {
                    Object entry = entities.IIlIiIliiiillIi1lilii1lill1I(i);
                    if (entry instanceof l1l11llilI1lllIi11
                            && ((l1l11llilI1lllIi11)entry).IiIll1ii1lIll1i == loadingId) return false;
                }
                return entities == i1liIIii1IlIl1illlIIilIl.II11IlIiI11i1lillllIllI1I;
            }
            if (!owned(current) || kind(current) != active.kind || current.IiIll1ii1lIll1i != loadingId) return false;
            String owner = petOwner(current);
            if (!sightedOwner.isEmpty() && !sightedOwner.equalsIgnoreCase(owner)) return false;
            return current == pinnedPet && originalPetPresent();
        } catch (RuntimeException | LinkageError unavailable) { return false; }
    }

    private void releaseEscort() {
        pinnedPet = null;
        pinnedEscort = null;
        pinnedGuildToken = null;
    }

    // The first click uses the configured delay. After OK, wait for actual
    // life or a new native prompt cycle. Never confirm the old prompt twice.
    private static final long REVIVE_RETRY_MS = 5000L;
    private boolean openingAttempted, awaitingLife, cancelled;
    private long openedMs, retryAtMs;

    private boolean firstAttemptDue(long nowMs) {
        return livingSeconds > 0 && nowMs - firstDeathMs(nowMs) >= livingSeconds * 1000L;
    }

    private boolean retryDue(long nowMs) {
        // A lost opening request can also leave the native button visible.
        // A visible dialog always goes through inspection, never another click.
        boolean elapsed = awaitingLife ? nowMs >= retryAtMs
            : openingAttempted && nowMs - openedMs >= REVIVE_RETRY_MS;
        return elapsed && player.IlIIl1I1IIIililIil1iiI == 4
            && player.ilIII1111l1i1liIil11 == 0 && ToanGemDialogBinding.clearForNewDialog()
            && ToanGemDialogBinding.hasReviveButton(player);
    }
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
            releaseEscort();
            return false;
        }
        if (!s.known || s.dead || player.ilIII1111l1i1liIil11 <= 0
                || player.IlIIl1I1IIIililIil1iiI == 4) return true;
        if (pinnedGuildToken != null && (!guildRoute || pinnedGuildToken != routeReceipt)) {
            releaseEscort();
            return false;
        }
        // Once alive, hand off to the same guarded V3 scan as a map change.
        // No purchase path is reachable while this trip remains pending.
        if (pinnedGuildToken != null) {
            if (active == null || active != trip || !escortStarted) return true;
            traceGuild("ALIVE_SCAN_ESCORT");
        } else if (!originalPetPresent() || (s.escort != null && observedPet != pinnedPet)) {
            return true;
        }
        releaseEscort();
        return false;
    }

    private boolean stillCurrent(State s) {
        try {
            return !cancelled && s.known && s.dead && s.deathId == episode && episode > 0
                && wasDead && holdItemRevive() && livingLease == s.tradeV3LeaseId
                && activeTradeLeaseId() == livingLease && pinnedEscort != null
                && (pinnedGuildToken == null ? !guildRoute && originalPetPresent()
                    : guildHours(System.currentTimeMillis()) && guildPetMatchesAtDeath())
                && v3Phase.getInt(null) == pinnedEscort.phase
                && sameEscortContext(pinnedEscort, s.tradeV3Phase);
        } catch (IllegalAccessException unavailable) {
            return false;
        }
    }

    private String lastEvent;
    private Object announced;
    private void reviveEvent(String code) {
        if (code.equals(lastEvent)) return;
        lastEvent = code;
        writeEvent("TOAN-Revive.log", code);
    }

    // beforeTick returns before V3's normal scheduler heartbeat during a
    // paid revive. Renew only the original, still active grant, never acquire.
    private boolean maintainGrant() {
        try {
            if (livingLease == 0 || activeTradeLeaseId() != livingLease) return false;
            Object held = V3_LEASE.get(null);
            return held instanceof l1lli1lIliIiiiIliIilII
                && ((l1lli1lIliIiiiIliIilII)held).IliIl1i11Ilii1li1II1iIl() == livingLease
                && mod.lilIl1i1l1I1Iili.IIlIiIliiiillIi1lilii1lill1I((l1lli1lIliIiiiIliIilII)held)
                && activeTradeLeaseId() == livingLease;
        } catch (IllegalAccessException | RuntimeException | LinkageError unavailable) {
            return false;
        }
    }

    synchronized void reviveTick(State s) {
        if (cancelled) return;
        if (!s.dead || !s.known || !s.enabled) { cancelled = true; return; }
        if (pinnedEscort == null && guildRoute) {
            if (!pinGuildDeath(s)) {
                reviveEvent("NO_GUILD_ESCORT");
                traceGuild("DEATH_NO_RECENT_ESCORT");
                cancelled = true;
                return;
            }
        } else if (pinnedEscort == null) {
            pinnedEscort = s.escortBeforeDeath;
            pinnedPet = observedPet;
        }
        if (pinnedEscort == null) { reviveEvent("NO_ESCORT"); cancelled = true; return; }
        if (!stillCurrent(s)) { reviveEvent("CONTEXT_LOST"); cancelled = true; return; }
        if (!maintainGrant()) { reviveEvent("GRANT_LOST"); cancelled = true; return; }
        try {
            // Keep the V3 heartbeat above running while the server responds.
            if (retryDue(s.nowMs)) {
                reviveEvent(awaitingLife ? "RETRY_DEAD_HP0" : "RETRY_NO_DIALOG");
                awaitingLife = openingAttempted = false;
            } else if (awaitingLife) {
                return;
            }
            if (!openingAttempted) {
                // Never adopt a manual or pre-existing prompt.
                if (!firstAttemptDue(s.nowMs)) {
                    reviveEvent("WAIT_GEM_" + livingSeconds);
                    return;
                }
                if (!ToanGemDialogBinding.clearForNewDialog()) {
                    reviveEvent("DIALOG_ALREADY_OPEN");
                    cancelled = true;
                    return;
                }
                if (!ToanGemDialogBinding.hasReviveButton(player)) {
                    reviveEvent("NO_NATIVE_BUTTON");
                    return;
                }
                openingAttempted = true;
                openedMs = s.nowMs;
                if (!stillCurrent(s) || !ToanGemDialogBinding.openRevive(player)) cancelled = true;
                reviveEvent(cancelled ? "OPEN_SKIPPED" : "OPEN_CALLED");
                return;
            }
            if (s.nowMs - openedMs >= 15000) { reviveEvent("DIALOG_TIMEOUT"); cancelled = true; return; }
            ToanGemDialogBinding.Selection dialog = ToanGemDialogBinding.inspect();
            if (dialog == null) {
                if (!ToanGemDialogBinding.clearForNewDialog()) { reviveEvent("DIALOG_MISMATCH"); cancelled = true; }
                return;
            }
            if (!stillCurrent(s)) { cancelled = true; return; }
            // Latch before calling the native handler, including reentrant ticks.
            // Anchor the next attempt to the return of OK, never to the death
            // timestamp. A slow tick must not cause a burst of catch-up clicks.
            awaitingLife = true;
            retryAtMs = Long.MAX_VALUE;
            boolean sent = ToanGemDialogBinding.confirmIfSame(dialog, true);
            if (sent) {
                retryAtMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start) + REVIVE_RETRY_MS;
            } else {
                cancelled = true;
            }
            reviveEvent(sent ? "OK_CALLED" : "OK_SKIPPED");
            if (pinnedGuildToken != null) traceGuild(sent ? "REVIVE_OK_CALLED" : "REVIVE_OK_SKIPPED");
        } catch (RuntimeException | LinkageError uncertain) {
            reviveEvent("UI_ERROR");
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
        int seconds;
        Object observedReceipt;
        boolean enabled;
        synchronized (LoginCodec.class) {
            observedReceipt = receipt;
            seconds = configuredGemSeconds();
            mode = modeForSeconds(seconds);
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
            awaitingLife = false;
            if (!readWallet && wasDead && v3) reviveEvent("ALIVE");
            if (!readWallet && enabled) observePearls();
            sawAlive = true;
            clearReviveBinding();
            if (enabled && owner == Owner.TRADE_V3 && observedReceipt != null
                    && observedReceipt != atBind && observedReceipt == receipt) {
                livingReceipt = observedReceipt;
                livingSeconds = seconds;
                livingLease = leaseId;
                if (!readWallet && announced != observedReceipt) {
                    announced = observedReceipt;
                    reviveEvent("ARMED_GEM_" + seconds);
                }
            }
        }
        if (dead && !wasDead && sawAlive) {
            if (!readWallet && v3) reviveEvent("DEAD_" + mode + "_P" + phase
                + (leaseId == 0 ? "_NO_GRANT" : livingReceipt != receipt || livingReceipt == null
                    ? "_NOT_ARMED" : "_BOUND"));
            episode++;
            openingAttempted = awaitingLife = false;
            retryAtMs = 0;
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
