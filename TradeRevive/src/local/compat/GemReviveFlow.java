package local.compat;

import java.text.Normalizer;
import java.util.Locale;

/** Integration candidate for existing trade tick; no networking or game API assumptions. */
public final class GemReviveFlow {
    public enum Mode { LEGACY, GEM_1, GEM_5, GEM_10, GEM_CUSTOM }
    public enum Action { LEGACY, HOLD, OPEN_REVIVE, CONFIRM_GEM, RESUME_LEGACY }
    static long delayMillis(Mode mode) {
        if (mode == Mode.GEM_1) return 1000L;
        if (mode == Mode.GEM_5) return 5000L;
        if (mode == Mode.GEM_10) return 10000L;
        throw new IllegalArgumentException("Expected gem mode");
    }
    private enum Phase { IDLE, DELAY, WAIT_DIALOG, SENT, BLOCKED }
    private Phase phase = Phase.IDLE;
    private long started;
    private long delay;
    private boolean ownedDeath;
    private static final long DIALOG_TIMEOUT = 15000;
    private long opened;

    /** One instance per session, called serially on the game's own automation tick.
     * nowMs must be monotonic. alive/dead must be authoritative, not inferred from disconnect.
     * A true canOpen/canConfirm means the integration verified the original game callback,
     * including dialog identity and that the exact enabled button is OK, in the current tick.
     * The legacy gems argument is ignored. The game decides payment eligibility.
     * Caller must revalidate conditions immediately before invoking the native callback.
     */
    public Action tick(long nowMs, Mode mode, boolean trading, boolean connected,
                       boolean stateKnown, boolean dead, int gems, String dialog,
                       boolean canOpen, boolean canConfirm) {
        if (!connected || !stateKnown) {
            if (ownedDeath) phase = Phase.BLOCKED;
            return ownedDeath ? Action.HOLD : Action.LEGACY;
        }
        if (!dead) {
            boolean resume = ownedDeath;
            phase = Phase.IDLE; ownedDeath = false;
            return resume ? Action.RESUME_LEGACY : Action.LEGACY;
        }
        // Only the bound V3 client knows the custom delay for this character.
        if (mode == Mode.GEM_CUSTOM) {
            if (ownedDeath) phase = Phase.BLOCKED;
            return Action.HOLD;
        }
        if (!trading || mode == Mode.LEGACY || mode == null) {
            // Never fall back to an item/town request after a gem request during this death.
            if (ownedDeath) { phase = Phase.BLOCKED; return Action.HOLD; }
            return Action.LEGACY;
        }
        if (!ownedDeath) {
            ownedDeath = true; phase = Phase.DELAY; started = nowMs;
            delay = delayMillis(mode);
        }
        if (phase == Phase.SENT || phase == Phase.BLOCKED) return Action.HOLD;
        if (nowMs - started < delay) return Action.HOLD;
        if (phase == Phase.WAIT_DIALOG && nowMs - opened >= DIALOG_TIMEOUT) {
            phase = Phase.BLOCKED; return Action.HOLD;
        }
        if (isGemDialog(dialog) && canConfirm) {
            // Latch BEFORE callback; exceptions or repeated frames cannot double-confirm.
            phase = Phase.SENT; return Action.CONFIRM_GEM;
        }
        if (phase == Phase.DELAY && (dialog == null || dialog.trim().isEmpty()) && canOpen) {
            phase = Phase.WAIT_DIALOG; opened = nowMs; return Action.OPEN_REVIVE;
        }
        return Action.HOLD;
    }
    public static boolean isGemDialog(String dialog) {
        if (dialog == null) return false;
        String s = Normalizer.normalize(dialog, Normalizer.Form.NFC)
            .trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        return s.equals("bạn muốn hồi sinh tại chỗ mất 2 ngọc?");
    }
    /** If an original callback throws or the server rejects the action, hold until alive. */
    public void actionFailed() { if (ownedDeath) phase = Phase.BLOCKED; }
}
