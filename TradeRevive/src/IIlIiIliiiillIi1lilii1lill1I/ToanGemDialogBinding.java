package IIlIiIliiiillIi1lilii1lill1I;

import java.lang.reflect.Field;
import java.text.Normalizer;
import java.util.Locale;

/** Native V7.20 UI binding for the private test runtime.
 * Call only on the original serialized game UI tick. No network command construction.
 * Caller must independently verify trade mode, death identity and exclusive revive ownership.
 */
public final class ToanGemDialogBinding {
    private static final String EXPECTED = "bạn muốn hồi sinh tại chỗ mất 2 ngọc?";
    private static String norm(String s) {
        return s == null ? "" : Normalizer.normalize(s, Normalizer.Form.NFC)
            .trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
    // Resolve the actual death-screen command. The screen accessor creates a
    // screen on a miss, so use only the already displayed instance.
    private static I1IlllilIIiIIII1l1i11i1 reviveButton(i1i11I1iil1lIl player) {
        i1liIIii1IlIl1illlIIilIl screen = IIIiilililIilIli.llil11il1iII1lI;
        I1IlllilIIiIIII1l1i11i1 button = i1i11I1iil1lIl.i1liIIii1IlIl1illlIIilIl;
        if (player == null || player != i1liIIii1IlIl1illlIIilIl.i1iiIi11IIilI1IiiIl11
                || player.IlIIl1I1IIIililIil1iiI != 4 || player.ilIII1111l1i1liIil11 > 0
                || screen == null || screen != IIIiilililIilIli.IIlIiIliiiillIi1lilii1lill1I
                || button == null || !clearForNewDialog()
                || (screen.IIlIiIliiiillIi1lilii1lill1I != button && screen.llil11il1iII1lI != button)
                || button.IliIl1i11Ilii1li1II1iIl != player || button.llil11il1iII1lI != null
                || button.lIlIIIIIiiiiII1l1l1iII1l1 != 1
                || !"hồi sinh".equals(norm(button.IIlIiIliiiillIi1lilii1lill1I))) return null;
        return button;
    }

    public static boolean hasReviveButton(i1i11I1iil1lIl player) {
        return reviveButton(player) != null;
    }

    /** Caller must latch the attempt before entering the native UI. */
    public static boolean openRevive(i1i11I1iil1lIl player) {
        I1IlllilIIiIIII1l1i11i1 button = reviveButton(player);
        if (button == null || button != reviveButton(player)) return false;
        button.IIlIiIliiiillIi1lilii1lill1I();
        return true;
    }

    public static final class Selection {
        private final I11I11lI11liliIli1 dialog;
        private final I1IlllilIIiIIII1l1i11i1 ok, cancel;
        private boolean attempted;
        private Selection(I11I11lI11liliIli1 dialog, I1IlllilIIiIIII1l1i11i1 ok,
                I1IlllilIIiIIII1l1i11i1 cancel) {
            this.dialog=dialog; this.ok=ok; this.cancel=cancel;
        }
    }
    // An ambiguous dialog or failed inspection is not evidence of an empty UI.
    public static boolean clearForNewDialog() {
        return IIIiilililIilIli.Ili1ililIII1liII1liiil1iii1I == null
            && IIIiilililIilIli.liliIl1li11l1IIilIlI1l1l == null;
    }
    /** Captures only an exact matching native two-button dialog. Returns null on ambiguity. */
    public static Selection inspect() {
        try {
            iIIiiiiii11lII1II1iilli active=IIIiilililIilIli.Ili1ililIII1liII1liiil1iii1I;
            if (!(active instanceof I11I11lI11liliIli1) ||
                IIIiilililIilIli.liliIl1li11l1IIilIlI1l1l != null || active.strinfo == null) return null;
            StringBuilder text=new StringBuilder();
            for(String line:active.strinfo) { if(line==null)return null; text.append(line).append(' '); }
            if(!EXPECTED.equals(norm(text.toString())))return null;
            I11I11lI11liliIli1 dialog=(I11I11lI11liliIli1)active;
            Field field=I11I11lI11liliIli1.class.getDeclaredField("cmdList");
            field.setAccessible(true);
            Object value=field.get(dialog);
            if(!(value instanceof llI1iiIIill1l111iIiI))return null;
            llI1iiIIill1l111iIiI buttons=(llI1iiIIill1l111iIiI)value;
            if(buttons.llil11il1iII1lI()!=2)return null;
            I1IlllilIIiIIII1l1i11i1 ok=null,cancel=null;
            for(int i=0;i<2;i++) {
                Object item=buttons.IIlIiIliiiillIi1lilii1lill1I(i);
                if(!(item instanceof I1IlllilIIiIIII1l1i11i1))return null;
                I1IlllilIIiIIII1l1i11i1 cmd=(I1IlllilIIiIIII1l1i11i1)item;
                String label=norm(cmd.IIlIiIliiiillIi1lilii1lill1I);
                if("ok".equals(label)&&ok==null)ok=cmd;
                else if("hủy".equals(label)&&cancel==null)cancel=cmd;
                else return null;
            }
            return ok!=null&&cancel!=null ? new Selection(dialog,ok,cancel):null;
        } catch(ReflectiveOperationException|RuntimeException e) { return null; }
    }
    /** Real native OK dispatch candidate, guarded by exact object identity and the outer bridge.
     * Not a standalone entrypoint. The outer host must verify same death and mark it sent before calling.
     * Exceptions propagate; never retry an attempted payment automatically.
     */
    public static boolean confirmIfSame(Selection expected, boolean verifiedSameTradeDeath) {
        if(!verifiedSameTradeDeath||expected==null||expected.attempted)return false;
        Selection current=inspect();
        if(current==null||current.dialog!=expected.dialog||current.ok!=expected.ok||current.cancel!=expected.cancel)return false;
        expected.attempted=true;
        expected.ok.IIlIiIliiiillIi1lilii1lill1I();
        return true;
    }
}
