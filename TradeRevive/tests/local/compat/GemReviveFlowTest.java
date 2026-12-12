package local.compat;

public final class GemReviveFlowTest {
    static final String D = "Bạn muốn hồi sinh tại chỗ mất 2 ngọc?";
    static int checks;
    static void eq(GemReviveFlow.Action want, GemReviveFlow.Action got) {
        checks++; if(want!=got) throw new AssertionError(want+" != "+got);
    }
    static GemReviveFlow.Action t(GemReviveFlow f,long now,GemReviveFlow.Mode m,boolean dead,int gems,String d) {
        return f.tick(now,m,true,true,true,dead,gems,d,true,true);
    }
    public static void main(String[] args) {
        GemReviveFlow.Action H=GemReviveFlow.Action.HOLD,O=GemReviveFlow.Action.OPEN_REVIVE,C=GemReviveFlow.Action.CONFIRM_GEM,L=GemReviveFlow.Action.LEGACY,R=GemReviveFlow.Action.RESUME_LEGACY;
        GemReviveFlow.Mode[] modes={GemReviveFlow.Mode.GEM_1,GemReviveFlow.Mode.GEM_5,GemReviveFlow.Mode.GEM_10};
        int[] delays={1000,5000,10000};
        for(int i=0;i<modes.length;i++) {
            GemReviveFlow f=new GemReviveFlow(); GemReviveFlow.Mode m=modes[i]; long d=delays[i];
            eq(H,t(f,0,m,true,2,null)); eq(H,t(f,d-1,m,true,2,D));
            eq(O,t(f,d,m,true,2,null)); eq(H,t(f,d+1,m,true,2,null));
            eq(H,t(f,d+2,m,true,2,"Bạn muốn mua vật phẩm mất 2 ngọc?"));
            eq(C,t(f,d+3,m,true,2,D)); eq(H,t(f,d+4,m,true,2,D));
            eq(H,t(f,d+30000,m,true,2,D)); eq(R,t(f,d+30001,m,false,0,null));
            eq(L,t(f,d+30002,m,false,0,null));
        }
        GemReviveFlow.Mode m=modes[0]; GemReviveFlow a=new GemReviveFlow(), b=new GemReviveFlow();
        eq(H,t(a,0,m,true,2,D)); eq(C,t(a,1000,m,true,2,D)); eq(H,t(b,1000,m,true,2,D)); eq(C,t(b,2000,m,true,2,D));
        eq(H,a.tick(2001,m,true,false,false,false,0,null,true,true)); eq(H,t(a,2002,m,true,2,D));
        eq(H,t(a,2003,GemReviveFlow.Mode.LEGACY,true,2,D)); eq(R,t(a,2004,m,false,0,null));
        eq(L,a.tick(3000,m,false,true,true,true,2,D,true,true));
        eq(H,t(a,3001,m,true,1,D)); eq(H,t(a,4001,m,true,100,D)); eq(R,t(a,4002,m,false,0,null));
        eq(H,t(a,5000,m,true,2,null)); eq(O,t(a,6000,m,true,2,null)); eq(H,t(a,21000,m,true,2,D)); eq(H,t(a,22000,m,true,2,D)); eq(R,t(a,22001,m,false,0,null));
        eq(H,t(a,23000,m,true,2,D)); eq(H,a.tick(24000,m,true,true,true,true,2,D,true,false)); eq(C,t(a,24001,m,true,2,D)); a.actionFailed(); eq(H,t(a,24002,m,true,2,D)); eq(R,t(a,24003,m,false,0,null));
        eq(H,t(a,25000,m,true,2,"Bạn muốn hồi sinh tại chỗ mất 20 ngọc?")); eq(H,t(a,26000,m,true,2,"Bạn muốn hồi sinh tại chỗ mất 20 ngọc?")); eq(R,t(a,26001,m,false,0,null));
        // No daily or lifetime cap, independent death episodes.
        for(int i=0;i<1000;i++){long start=30000L+3000L*i;eq(H,t(a,start,m,true,2,D));eq(C,t(a,start+1000,m,true,2,D));eq(H,t(a,start+1001,m,true,2,D));eq(R,t(a,start+1002,m,false,0,null));}
        System.out.println("PASS: "+checks+" state assertions; 1000 consecutive independent death episodes; no actual game calls.");
    }
}
