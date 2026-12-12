package local.compat;
import local.compat.TradeGemHooks.Owner;
import local.compat.TradeGemHooks.State;
import local.compat.GemReviveFlow.Mode;
public final class TradeGemHooksTest {
    static int checks;
    static void check(boolean condition){++checks;if(!condition)throw new AssertionError("assertion "+checks);}
    static final class Fixture implements TradeGemHooks.StateSource,TradeGemHooks.DialogPort {
        State s; Object current; int inspections,confirms; boolean stale,broken;
        TradeGemHooks hooks=new TradeGemHooks(this,this);
        public State current(){if(broken)throw new IllegalStateException("unavailable");return s;}
        public boolean clear(){return current==null;}
        public Object inspect(){inspections++; if(stale){s=new State(s.owner,s.mode,s.enabled,s.connected,s.known,s.dead,s.nowMs,s.deathId+1,s.gems);} return current;}
        public boolean confirm(Object selection){if(selection!=current)return false;confirms++;return true;}
        void set(Owner o,Mode m,long ms,long id,boolean dead,int gems){s=new State(o,m,true,true,true,dead,ms,id,gems);}
    }
    // Run in a fresh process. These calls exercise the supplied core.jar directly.
    private static void checkClientConfig() throws Exception {
        if (BrandKeyStateSource.bind() != null) throw new AssertionError("bound without login");
        // Resolve actual client symbols without creating or changing a character.
        Class<?> player = IIlIiIliiiillIi1lilii1lill1I.i1i11I1iil1lIl.class;
        if (player.getField("I1lIl1l11lilIll111I11IIiIi").getType() != long.class)
            throw new AssertionError("unexpected gem display type");
        java.lang.reflect.Method display = mod.i1IllilII11ilIlIIIi1llil1lii.class
            .getDeclaredMethod("l1iIiilIIII1I1llilI11Ili");
        display.setAccessible(true);
        if (!"0".equals(display.invoke(null))) throw new AssertionError("offline display changed");
        System.out.println("PASS: native gem display returns zero offline, observer remains unbound");
        LoginCodec.frame("MODS_BOOT|db_hs=1;db_hs_sec=5;cfg_revive_seconds=5");
        requireMode(Mode.LEGACY);
        if (LoginCodec.reviveDelayMillis() != 5000) throw new AssertionError("Farm delay");
        LoginCodec.frame("MODS_SCOPED|autobuon|cfg_trade_gem_revive=GEM_5");
        requireMode(Mode.LEGACY); // incomplete record
        LoginCodec.frame("MODS|cfg_trade_gem_revive=GEM_10;db_hs_sec=10;db_hs=2;cfg_trade_village=0");
        requireMode(Mode.GEM_10);
        LoginCodec.frame("MODS_SCOPED|buon|db_hs_sec=5");
        requireMode(Mode.LEGACY); // mismatched delay
        LoginCodec.frame("MODS_SCOPED|buon|db_hs_sec=10;cfg_trade_village=1");
        requireMode(Mode.LEGACY);
        LoginCodec.frame("MODS_BOOT|db_hs_sec=10");
        requireMode(Mode.LEGACY);
        System.out.println("PASS: disconnected binding and real LoginCodec full/scoped config in memory");
    }

    private static void requireMode(Mode expected) {
        if (BrandKeyStateSource.configuredMode() != expected) throw new AssertionError(expected);
    }

    private static void readWinForms(String path) throws Exception {
        java.util.List<String> records = java.nio.file.Files.readAllLines(java.nio.file.Paths.get(path));
        Mode[] modes = {Mode.LEGACY,Mode.LEGACY,Mode.LEGACY,Mode.LEGACY,Mode.GEM_1,Mode.GEM_5,Mode.GEM_10};
        if (records.size() != modes.length) throw new AssertionError("expected seven choices");
        // Only accept the four settings emitted by the WinForms export. Never
        // send unrelated user-supplied commands to the native configuration reader.
        int[] seconds = {1,5,10,1,1,5,10};
        int[] slots = {0,1,2,0,0,1,2};
        for (int i = 0; i < records.size(); i++) {
            String expected = "db_hs=" + slots[i] + ";db_hs_sec=" + seconds[i]
                + ";cfg_trade_gem_revive=" + modes[i] + ";cfg_trade_village=" + (i == 3 ? 1 : 0);
            if (!expected.equals(records.get(i))) throw new AssertionError("Invalid WinForms record " + i);
        }
        if (BrandKeyStateSource.bind() != null) throw new AssertionError("Offline JVM required");
        long farmDelay = LoginCodec.reviveDelayMillis();
        for (String prefix : new String[]{"MODS_BOOT|","MODS|","MODS_SCOPED|autobuon|","MODS_SCOPED|buon|"}) {
            // Alternate durations to detect a parser that left the previous value in place.
            for (int i : new int[]{5,2,4,1,6,3,0}) {
                String frame = LoginCodec.frame(prefix + "cfg_master_auto=1;" + records.get(i));
                requireMode(modes[i]);
                if (!frame.startsWith("MODS_BOOT|") && !frame.startsWith("MODS|"))
                    throw new AssertionError("Unexpected configuration output");
                // Real settings consumer after LoginCodec, without starting a login or game tick.
                mod.iIililIIl1iIli.IIlIiIliiiillIi1lilii1lill1I(frame.substring(frame.indexOf('|') + 1));
                if (mod.ModAutoTrade.IIlIiIliiiillIi1lilii1lill1I() != seconds[i] * 1000L)
                    throw new AssertionError("Trade delay mismatch at " + prefix + i);
                if (LoginCodec.reviveDelayMillis() != farmDelay)
                    throw new AssertionError("Trade options changed the Farm delay");
            }
        }
        System.out.println("PASS: 7 saved WinForms records through LoginCodec and native ModAutoTrade on 4 routes, Farm delay unchanged");
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 2 && args[0].equals("--winforms")) {
            readWinForms(args[1]);
            return;
        }
        if (args.length == 1 && args[0].equals("--client-config")) {
            checkClientConfig();
            return;
        }
        for(Owner o:new Owner[]{Owner.TRADE,Owner.TRADE_V3})for(Mode m:new Mode[]{Mode.GEM_1,Mode.GEM_5,Mode.GEM_10}){
            Fixture f=new Fixture();long d=m==Mode.GEM_1?1000:m==Mode.GEM_5?5000:10000;
            f.set(o,Mode.LEGACY,0,1,true,9);check(!f.hooks.tickFromTrade()&&!f.hooks.tickFromTradeV3());check(!f.hooks.suppressSharedFarmRevive()&&f.inspections==0);
            f.set(o,m,0,1,true,9);check(f.hooks.suppressSharedFarmRevive());check(call(f,o));
            f.current=new Object();f.set(o,m,d-1,1,true,9);check(call(f,o)&&f.confirms==0);
            f.set(o,m,d,1,true,9);check(call(f,o==Owner.TRADE?Owner.TRADE_V3:Owner.TRADE)&&f.confirms==0);
            check(call(f,o)&&f.confirms==1);check(call(f,o)&&f.confirms==1);check(f.hooks.suppressSharedFarmRevive());
            f.set(o,Mode.LEGACY,d+1,1,true,9);check(call(f,o)&&f.confirms==1);check(f.hooks.suppressSharedFarmRevive());
            f.set(o,Mode.LEGACY,d+2,1,false,7);check(!call(f,o)&&!f.hooks.suppressSharedFarmRevive());
            f.current=null;f.set(o,m,d+3,2,true,7);check(call(f,o));f.current=new Object();f.set(o,m,2*d+3,2,true,7);check(call(f,o)&&f.confirms==2);
        }
        Fixture f=new Fixture();f.set(Owner.TRADE,Mode.GEM_1,0,1,true,2);check(call(f,Owner.TRADE));
        f.set(Owner.TRADE,Mode.GEM_1,1000,1,true,2);check(call(f,Owner.TRADE)&&f.confirms==0); // no verified opener
        f.current=new Object();f.stale=true;check(call(f,Owner.TRADE)&&f.confirms==0); // stale death, fail closed
        f.stale=false;check(call(f,Owner.TRADE)&&f.confirms==0);
        Fixture b=new Fixture();b.current=new Object();b.set(Owner.TRADE,Mode.GEM_1,0,1,true,1);check(call(b,Owner.TRADE));b.set(Owner.TRADE,Mode.GEM_1,1000,1,true,1);check(call(b,Owner.TRADE)&&b.confirms==0&&b.inspections==0);
        Fixture c=new Fixture();c.current=new Object();c.set(Owner.TRADE,Mode.GEM_1,0,1,true,2);check(call(c,Owner.TRADE));
        c.set(Owner.TRADE_V3,Mode.GEM_1,1000,1,true,2);check(call(c,Owner.TRADE_V3)&&c.confirms==0);
        c.set(Owner.TRADE,Mode.GEM_1,1001,1,true,2);check(call(c,Owner.TRADE)&&c.confirms==0);
        c.set(Owner.TRADE,Mode.GEM_1,1002,1,false,2);check(!call(c,Owner.TRADE));
        c.current=null;c.set(Owner.TRADE_V3,Mode.GEM_1,2000,2,true,2);check(call(c,Owner.TRADE_V3));
        c.current=new Object();c.set(Owner.TRADE_V3,Mode.GEM_1,3000,2,true,2);check(call(c,Owner.TRADE_V3)&&c.confirms==1);
        Fixture e=new Fixture();e.current=new Object();e.set(Owner.TRADE,Mode.GEM_1,0,1,true,2);check(call(e,Owner.TRADE));
        e.set(Owner.TRADE,Mode.GEM_10,1000,1,true,2);check(call(e,Owner.TRADE)&&e.confirms==0);
        e.set(Owner.TRADE,Mode.GEM_1,1001,1,true,2);check(call(e,Owner.TRADE)&&e.confirms==0);
        // Error and wrong-thread calls must not suppress legacy Farm before an explicit gem selection.
        Fixture g=new Fixture();check(!g.hooks.suppressSharedFarmRevive());check(!g.hooks.tickFromTrade());
        g.broken=true;check(!g.hooks.suppressSharedFarmRevive());check(!g.hooks.tickFromTradeV3());g.broken=false;
        g.set(Owner.TRADE,Mode.LEGACY,0,1,true,2);check(!call(g,Owner.TRADE));check(!foreign(g));
        g.set(Owner.TRADE,Mode.GEM_1,0,1,true,2);check(call(g,Owner.TRADE));check(foreign(g));
        g.broken=true;check(g.hooks.suppressSharedFarmRevive());check(call(g,Owner.TRADE));g.broken=false;
        g.s=null;check(g.hooks.suppressSharedFarmRevive());check(call(g,Owner.TRADE));
        g.set(Owner.TRADE,Mode.LEGACY,1000,1,false,2);check(!call(g,Owner.TRADE));check(!foreign(g));
        Fixture lost = new Fixture();
        lost.set(Owner.TRADE,Mode.GEM_1,0,1,true,2);
        check(lost.hooks.tickFromTrade());
        lost.s = new State(Owner.TRADE,Mode.GEM_1,true,false,true,true,500,1,2);
        check(lost.hooks.suppressSharedFarmRevive());
        lost.current = new Object();
        lost.set(Owner.TRADE,Mode.GEM_1,1000,1,true,2);
        check(lost.hooks.tickFromTrade() && lost.confirms == 0);
        System.out.println("PASS: "+checks+" trade hook assertions; mock StateSource and DialogPort; no live game calls");
    }
    static boolean foreign(final Fixture f){
        final boolean[] result=new boolean[2];
        Thread t=new Thread(new Runnable(){public void run(){result[0]=f.hooks.suppressSharedFarmRevive();result[1]=f.hooks.tickFromTrade();}});
        t.start();try{t.join();}catch(InterruptedException x){throw new AssertionError(x);}
        check(result[0]==result[1]);return result[0];
    }
    static boolean call(Fixture f,Owner o){return o==Owner.TRADE?f.hooks.tickFromTrade():f.hooks.tickFromTradeV3();}
}
