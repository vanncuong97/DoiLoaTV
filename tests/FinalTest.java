package vn.cuong.doiloa;

public class FinalTest {
    static int count;
    static void check(boolean ok){if(!ok)throw new AssertionError("case "+count);count++;}
    static final long time=1797246850179L;
    static String line(String words){return "         1797246850.179  1537  1537 I katniss_interactor_StreamingTextView: setFinalRecognizedText("+words+")\r\n";}
    static FinalQuery parse(String words){return FinalQuery.read(line(words),time-50,time+50);}
    static void reject(String text){check(FinalQuery.read(text,time-50,time+50)==null);}
    public static void main(String[] args){
        check(parse("Loa TV").action==Protocol.TV);
        check(parse("Chuyển ra loa ngoài").action==Protocol.OPTICAL);
        check(parse("đổi loa").action==Protocol.TOGGLE);
        check(parse("Đổi qua loa ti vi.").action==Protocol.TV);
        check(FinalQuery.read("--------- beginning of main\r\n"+line("Loa ngoài"),time,time).pid==1537);
        for(String x:new String[]{"","mở YouTube","tìm loa TV","thời tiết hôm nay","mở VTV1",
                "loa ngoài…","loa ngoài...","loa TV và loa ngoài","Đổi loa xong mở phim",
                "tăng âm lượng","loa ngoài ở đâu","loa TV; echo test","loa TV\n","loa TV)","(loa TV"}){
            check(parse(x)==null);
        }
        reject(line("loa TV")+line("loa TV"));
        reject(line("loa TV").replace("setFinal","setPartial"));
        reject(line("loa TV").replace("katniss","app"));
        reject(line("loa TV").replace("1537","0"));
        reject(line("loa TV").replace(" I "," D "));
        reject("error\n"+line("loa TV"));
        reject(line("loa TV")+"not valid");
        reject("--------- beginning of main\n");
        reject(null);
        check(FinalQuery.read(line("loa TV"),time+1,time+3)==null);
        check(FinalQuery.read(line("loa TV"),time-10,time-1)==null);
        check(FinalQuery.read(line("loa TV"),time-400,time+801)==null);
        FinalQuery q=parse("Loa TV");
        check(q.matches(0,0,1,1,true,45,time+128,250));
        check(!q.matches(0,1,1,1,true,45,time+128,250));
        check(!q.matches(1,0,1,1,true,45,time+128,250));
        check(!q.matches(0,0,1,2,true,45,time+128,250));
        check(!q.matches(0,0,1,1,false,45,time+128,250));
        check(!q.matches(0,0,1,1,true,351,time+128,250));
        check(!q.matches(0,0,1,1,true,100,time+820,250));
        check(!q.matches(0,0,1,1,true,100,time+128,4000));
        String read=FinalQuery.request(10073,time);
        check(read.contains("--uid=10073") && read.contains("1797246850.179") && read.contains("-m 1"));
        check(!read.contains(" -c ") && !read.contains("force-stop"));
        for(int uid:new int[]{-1,0,1000,9999,100000}){
            try{FinalQuery.request(uid,time);throw new AssertionError();}catch(IllegalArgumentException ok){check(true);}
        }
        check(q.stopRequest().equals(parse("loa ngoài").stopRequest()));
        check(q.stopRequest().contains("pidof com.google.android.katniss:interactor"));
        check(q.stopRequest().contains("stop-app --user current com.google.android.katniss"));
        check(!q.stopRequest().contains("force-stop") && !q.stopRequest().contains("settings"));
        VoiceGate g=new VoiceGate();
        g.earlyClose(true);
        g.start(0,1,false);g.sample(100,1,1,false);
        check(g.takeVerified(150,2,1)==-1);
        check(g.takeVerified(150,1,0)==-1);
        check(g.takeVerified(150,1,1)==1);
        check(g.takeVerified(151,1,1)==-1);
        g.start(200,1,false);g.sample(220,1,1,false);
        check(g.takeVerified(450,1,1)==-1);
        g.reset();check(g.takeVerified(3200,1,1)==-1);
        System.out.println("Final recognition gates: "+count+" checks passed");
    }
}
