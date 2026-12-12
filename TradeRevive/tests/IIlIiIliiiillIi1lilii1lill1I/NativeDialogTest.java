package IIlIiIliiiillIi1lilii1lill1I;

import local.compat.TradeGemHooks;
import java.lang.reflect.Field;
import local.compat.GemReviveFlow.Mode;
import local.compat.TradeGemHooks.Owner;
import local.compat.TradeGemHooks.State;

// Real client dialog and command objects, with a local counting callback only.
public class NativeDialogTest {
    private final l1iIiilIIII1I1llilI11Ili counter = new l1iIiilIIII1I1llilI11Ili() {
        @Override public void llil11il1iII1lI(int button, int unused) {
            if (button != 1) throw new AssertionError("cancel dispatched");
            calls++;
        }
    };
    private int calls;
    private State state;
    private void show(String question) throws Exception {
        I11I11lI11liliIli1 dialog = new I11I11lI11liliIli1();
        dialog.strinfo = new String[]{question};
        llI1iiIIill1l111iIiI buttons = new llI1iiIIill1l111iIiI();
        buttons.IIlIiIliiiillIi1lilii1lill1I(new I1IlllilIIiIIII1l1i11i1("OK",1,counter));
        buttons.IIlIiIliiiillIi1lilii1lill1I(new I1IlllilIIiIIII1l1i11i1("Hủy",2,counter));
        Field list = dialog.getClass().getDeclaredField("cmdList");
        list.setAccessible(true);
        list.set(dialog, buttons);
        IIIiilililIilIli.Ili1ililIII1liII1liiil1iii1I = dialog;
    }
    private static final String QUESTION = "Bạn muốn hồi sinh tại chỗ mất 2 ngọc?";
    private final TradeGemHooks hooks = new TradeGemHooks(() -> state);

    private boolean tick(Owner owner, Mode mode, long now, long id, boolean dead) {
        state = new State(owner, mode, true, true, true, dead, now, id, 2);
        return owner == Owner.TRADE ? hooks.tickFromTrade() : hooks.tickFromTradeV3();
    }

    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }

    private void run(Owner owner, Mode mode, int delay) throws Exception {
        show("Bạn muốn mua thú mất 2 ngọc?");
        check(tick(owner, mode, 0, 1, true), "legacy conflict");
        check(ToanGemDialogBinding.inspect() == null, "unrelated prompt");
        IIIiilililIilIli.Ili1ililIII1liII1liiil1iii1I = null;
        tick(owner, mode, 1, 1, true);
        show(QUESTION);
        ToanGemDialogBinding.Selection old = ToanGemDialogBinding.inspect();
        check(old != null, "missing selection");
        show(QUESTION);
        check(!ToanGemDialogBinding.confirmIfSame(old, true), "replaced dialog");
        tick(owner, mode, delay - 1, 1, true);
        check(calls == 0, "early");
        tick(owner, mode, delay, 1, true);
        check(calls == 1, "no dispatch");
        tick(owner, mode, delay + 1, 1, true);
        check(calls == 1, "duplicate");
        check(!tick(owner, mode, delay + 2, 1, false), "legacy not resumed");

        // Same native dialog still visible across the alive -> dead boundary.
        tick(owner, mode, delay + 3, 2, true);
        tick(owner, mode, delay * 2 + 3, 2, true);
        check(calls == 1, "stale OK reused after recovery");
        tick(owner, mode, delay * 2 + 4, 2, false);
        IIIiilililIilIli.Ili1ililIII1liII1liiil1iii1I = null;
        tick(owner, mode, delay * 2 + 5, 3, true);
        show(QUESTION);
        tick(owner, mode, delay * 3 + 5, 3, true);
        check(calls == 2, "new episode not handled");
    }

    public static void main(String[] args) throws Exception {
        // Resolve the exact methods without starting a game or invoking a trade.
        ClassLoader loader = NativeDialogTest.class.getClassLoader();
        for (String name : new String[]{"mod.ModAutoTrade", "mod.ModAutoTradeV3"}) {
            Class.forName(name,false,loader).getDeclaredMethod("l1iIiilIIII1I1llilI11Ili");
        }
        Class.forName("mod.ModAutoFarm",false,loader).getDeclaredMethod("iIl11ii1ilIilIliI1i");
        for (Owner owner : new Owner[]{Owner.TRADE, Owner.TRADE_V3}) {
            new NativeDialogTest().run(owner, Mode.GEM_1, 1000);
            new NativeDialogTest().run(owner, Mode.GEM_5, 5000);
            new NativeDialogTest().run(owner, Mode.GEM_10, 10000);
        }
        System.out.println("PASS: 6 native dialog cases, synthetic game state and counting callback");
    }
}
