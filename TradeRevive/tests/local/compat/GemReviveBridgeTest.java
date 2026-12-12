package local.compat;

public final class GemReviveBridgeTest {
    static final String D="Bạn muốn hồi sinh tại chỗ mất 2 ngọc?";
    static final GemReviveFlow.Mode G=GemReviveFlow.Mode.GEM_1;
    static final GemReviveFlow.Action H=GemReviveFlow.Action.HOLD,L=GemReviveFlow.Action.LEGACY,R=GemReviveFlow.Action.RESUME_LEGACY;
    static int checks;
    static void check(boolean b){checks++;if(!b)throw new AssertionError("check "+checks);}
    static GemReviveBridge.Snapshot s(long t,long id,boolean dead,String dialog,long dlg,int gems,boolean enabled,boolean conn){
        return new GemReviveBridge.Snapshot(t,id,dlg,G,true,enabled,conn,conn,dead,gems,dialog,true,true);
    }
    static class Fake implements GemReviveBridge.Host {
        GemReviveBridge.Snapshot current; int opens, confirms; boolean reject, fail;
        public GemReviveBridge.Snapshot snapshot(){return current;}
        public boolean applyIfCurrent(GemReviveBridge.Snapshot expected,GemReviveFlow.Action a){
            if(reject||current!=expected)return false;
            if(a==GemReviveFlow.Action.OPEN_REVIVE)opens++;
            if(a==GemReviveFlow.Action.CONFIRM_GEM){check(expected.dialogId>0&&D.equals(expected.dialog)&&expected.gems>=2);confirms++;}
            if(fail)throw new IllegalStateException("synthetic callback failure after effect");
            return true;
        }
    }
    static GemReviveFlow.Action tick(GemReviveBridge b,Fake f,GemReviveBridge.Snapshot s){f.current=s;return b.tick(f);}
    public static void main(String[] args){
        GemReviveBridge b=new GemReviveBridge();Fake f=new Fake();
        check(tick(b,f,s(0,1,true,null,0,2,true,true))==H);
        check(tick(b,f,s(999,1,true,null,0,2,true,true))==H&&f.opens==0);
        check(tick(b,f,s(1000,1,true,null,0,2,true,true))==H&&f.opens==1);
        check(tick(b,f,s(1001,1,true,D,0,2,true,true))==H&&f.confirms==0);
        check(tick(b,f,s(1002,1,true,D,10,2,true,true))==H&&f.confirms==1);
        check(tick(b,f,s(1003,1,true,D,10,2,true,true))==H&&f.confirms==1);
        check(tick(b,f,s(1004,1,true,D,10,2,true,false))==H);
        check(tick(b,f,s(1005,2,true,D,11,2,true,true))==H&&f.confirms==1);
        check(tick(b,f,s(1006,2,false,null,0,0,true,true))==R);
        check(tick(b,f,s(2000,3,true,D,12,2,true,true))==H);
        f.reject=true;check(tick(b,f,s(3000,3,true,D,12,2,true,true))==H&&f.confirms==1);
        f.reject=false;check(tick(b,f,s(3001,3,true,D,12,2,true,true))==H&&f.confirms==1);
        check(tick(b,f,s(3002,3,false,null,0,0,true,true))==R);
        check(tick(b,f,s(4000,4,true,D,13,2,true,true))==H);
        f.fail=true;check(tick(b,f,s(5000,4,true,D,13,2,true,true))==H&&f.confirms==2);
        f.fail=false;check(tick(b,f,s(5001,4,true,D,13,2,true,true))==H&&f.confirms==2);
        check(tick(b,f,s(5002,4,false,null,0,0,false,true))==H);
        check(tick(b,f,s(6000,5,true,D,14,2,true,true))==H);
        check(tick(b,f,s(7000,5,true,D,14,2,false,true))==H&&f.confirms==2);
        check(tick(b,f,s(7001,5,true,D,14,2,true,true))==H&&f.confirms==2);
        check(tick(b,f,s(7002,5,false,null,0,0,true,true))==R);
        check(tick(b,f,s(8000,0,true,D,15,2,true,true))==H&&f.confirms==2);
        check(tick(b,f,s(7999,6,true,D,15,2,true,true))==H&&f.confirms==2);
        GemReviveBridge other=new GemReviveBridge();Fake otherHost=new Fake();
        check(tick(other,otherHost,s(0,1,true,D,20,2,true,true))==H);
        check(tick(other,otherHost,s(1000,1,true,D,20,2,true,true))==H&&otherHost.confirms==1&&f.confirms==2);
        System.out.println("PASS: "+checks+" bridge assertions (synthetic host only; no game calls)");
    }
}
