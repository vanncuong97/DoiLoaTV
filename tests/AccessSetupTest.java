package vn.cuong.doiloa;

import java.io.IOException;
import static vn.cuong.doiloa.AccessSetup.Result.*;

public final class AccessSetupTest {
    private static final String OTHER="org.example/.Reader:com.tv/other.Side$Keys";
    private static final String MINE="vn.cuong.doiloa/.VoiceService";
    private static final String DENIED="ACCESS_RESTRICTED_SETTINGS: deny; rejectTime=+12m";
    private static final String ALLOWED="ACCESS_RESTRICTED_SETTINGS: allow; time=+2s";
    private static int checks;
    private static void check(boolean value){
        if(!value)throw new AssertionError("access check "+(checks+1));
        checks++;
    }

    private static final class Fake implements AccessSetup.Device,AccessSetup.Owner {
        String who="0", list="null", mode=DENIED, edits="";
        boolean foreground=true, bound, binds=true, cancelAfterAllow, lost, race, refuse, cancelledDuringRead;
        int reads;
        public boolean connected(){return bound;}
        public boolean present(){return foreground;}
        public String snapshot()throws Exception{
            reads++;
            if(lost && !edits.isEmpty())throw new IOException();
            if(cancelledDuringRead)foreground=false;
            return who+"\r\n"+list+"\r\n"+mode+"\r\n";
        }
        public boolean allow(){
            edits+="A";
            if(refuse)return false;
            mode=ALLOWED;
            if(cancelAfterAllow)foreground=false;
            return true;
        }
        public boolean append(String previous){
            check(list.equals(previous));
            edits+="+";
            list=AccessSetup.added(previous);
            return true;
        }
        public boolean awaitBinding(){
            if(race)list+=":org.example/.NewService";
            bound=binds;
            return bound;
        }
        public boolean undoAppend(String before){
            if(!list.equals(AccessSetup.added(before)))throw new AssertionError("unrelated service lost");
            edits+="-";
            list=before;
            return true;
        }
        public boolean undoAllow(){
            edits+="D";
            mode=DENIED;
            return true;
        }
        void expect(AccessSetup.Result expected,String writes,String after){
            check(AccessSetup.activate(this,this)==expected);
            check(edits.equals(writes));
            check(list.equals(after));
        }
    }
    public static void main(String[] args){
        Fake f=new Fake();
        f.expect(ACTIVE,"A+",MINE);
        f.expect(ACTIVE,"A+",MINE);
        for(String data:new String[]{"", "null",OTHER}){
            f=new Fake();f.list=data;
            f.mode="Default mode: allow";
            f.expect(ACTIVE,"+",data.equals(OTHER)?OTHER+":"+MINE:MINE);
            f=new Fake();f.list=data;f.binds=false;
            f.expect(FAILED,"A+-D",data);
            check(f.mode.equals(DENIED));
        }
        for(String data:new String[]{MINE,"vn.cuong.doiloa/vn.cuong.doiloa.VoiceService",OTHER+":"+MINE,
                "weird/Name;other", "p/S'","p/S\nxxx", "p/S:shell|bad","p/S::q/S","error", "p/"+new String(new char[1200]).replace('\0','A')}){
            f=new Fake();f.list=data;
            f.expect(CHECK,"",data);
        }
        f=new Fake();f.mode=ALLOWED;f.binds=false;
        f.expect(FAILED,"+-","null");check(f.mode.equals(ALLOWED));
        f=new Fake();f.who="10";f.expect(CHECK,"","null");
        f=new Fake();f.mode="unknown";f.expect(CHECK,"","null");
        f=new Fake();f.foreground=false;f.expect(CANCELLED,"","null");check(f.reads==0);
        f=new Fake();f.cancelledDuringRead=true;f.expect(CANCELLED,"","null");
        f=new Fake();f.cancelAfterAllow=true;f.expect(CANCELLED,"AD","null");
        f=new Fake();f.lost=true;f.expect(UNCERTAIN,"A","null");
        f=new Fake();f.refuse=true;f.expect(FAILED,"A","null");
        f=new Fake();f.race=true;f.binds=false;
        f.expect(UNCERTAIN,"A+",MINE+":org.example/.NewService");
        System.out.println(checks+" checks passed for consent, binding, failure and rollback");
    }
}
