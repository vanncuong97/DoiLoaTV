package vn.cuong.doiloa;

import java.text.Normalizer;

public final class VoiceTest {
    private static int count;
    private static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
        ++count;
    }
    private static void expect(int code,String... phrases) {
        for (String phrase : phrases)
            check(VoiceCommands.parse(phrase)==code, "Unexpected match for " + phrase);
    }
    public static void main(String[] args) {
        final int none = VoiceCommands.NONE, tv=Protocol.TV, opt=Protocol.OPTICAL, toggle=Protocol.TOGGLE;
        expect(tv,"\u200FLoa\u00A0TV\u200E", "Loa T.V.", "Loa TV","đổi sang loa TV","chuyển loa TV","Đổi loa Ti Vi","chuyển sang loa tivi",
                "loa ti-vi","LOA T V.","đổi\u00a0sang   loa tv"," Chuyen loa TV! ");
        expect(opt," \u200BLoa ngoài…\u200E ", "Loa ngoài","đổi sang loa ngoài","chuyển loa ngoài","đổi loa ngoài",
                "Chuyển sang loa ngoài.","  loa   ngoài!","doi sang loa ngoai",
                Normalizer.normalize("ĐỔI SANG LOA NGOÀI",Normalizer.Form.NFD));
        for (String prefix : new String[]{"chuyển qua", "chuyển về", "chuyển ra", "đổi qua", "đổi về", "đổi ra",
                "chuyen qua", "chuyen ve", "chuyen ra", "doi qua", "doi ve", "doi ra"}) {
            expect(tv, prefix + " loa TV");
            expect(opt, prefix + " loa ngoài", prefix + " loa ngoai");
            expect(none, prefix, prefix + " loa", prefix + " loa ngoài và loa TV", prefix + " loa TV giúp tôi");
        }
        expect(tv, "CHUYỂN  VỀ  LOA TIVI!", "Đổi qua loa Ti Vi.");
        expect(opt, Normalizer.normalize("Đổi ra loa ngoài", Normalizer.Form.NFD));
        expect(none, "về loa TV", "qua loa ngoài", "ra loa TV", "chuyển quà loa TV", "đổi về ra loa TV",
                "chuyển sang qua loa ngoài", "đừng chuyển về loa TV", "doi ra loa ngoai bluetooth");
        expect(toggle,"Đổi loa","ĐỔI LOA.","doi loa");
        expect(none,null,""," ","Tìm mua loa ngoài","đừng đổi loa","tắt loa TV","đổi","loa",
                "đổi sang loa","chuyển loa","loa ngoài bluetooth","loa ngoài và loa TV",
                "Đổi loa TV được không?","loa tv | test","loa tv\nloa ngoài","âm lượng loa TV",
                "mở YouTube","loa tv; reboot","muốn mua loa ngoài ở đâu","đổi loa ngoài cho anh đi");
        VoiceGate g=new VoiceGate();
        g.start(0,1,false);
        g.sample(100,1,toggle,false);
        check(g.take(1050,1,toggle)==none,"partial toggle");
        g.sample(1070,1,tv,false);
        check(g.take(1500,1,tv)==none,"refined command needs its own delay");
        check(g.take(2300,2,tv)==none,"other window");
        check(g.take(2300,1,opt)==none,"text changed on reread");
        check(g.take(2300,1,tv)==tv,"final command");
        g.sample(2400,1,tv,true);
        check(g.take(4500,1,tv)==none && g.done(),"only once");
        g.start(2600,2,false);
        g.sample(2700,2,opt,true);
        check(g.take(3400,2,opt)==none,"cooldown after previous window");
        check(g.take(4200,2,opt)==opt,"new command");
        g.start(5000,3,true);
        g.sample(5100,3,toggle,true);
        check(g.take(8000,3,toggle)==none,"still speaking");
        g.sample(8100,3,none,false);
        g.endSpeech();
        check(g.take(9050,3,toggle)==none && g.delay(9050)<0,"reject longer non-command");
        g.start(9500,3,true);
        g.sample(9600,3,opt,false);
        g.endSpeech();
        check(g.take(9700,3,opt)==none,"too early");
        check(g.take(10000,3,opt)==opt,"speech end");
        g.start(12000,4,false);
        g.sample(12100,4,tv,false);
        g.reset();
        check(g.take(14000,4,tv)==none,"manual key cancels");
        g.start(15000,4,false);
        g.sample(15100,4,tv,false);
        check(g.take(30000,4,tv)==none,"session expired");
        g.start(31000,5,false);
        g.sample(31100,5,toggle,true);
        check(g.take(32250,5,toggle)==none,"short prefix");
        check(g.take(32600,5,toggle)==toggle,"standalone toggle");
        g.start(35000,6,true);
        g.sample(35100,6,tv,true);
        check(g.take(37000,6,tv)==none,"result container must not override active speech");
        g.endSpeech();
        check(g.take(37300,6,tv)==tv,"explicit end of speech");
        g.start(40000,7,false);
        g.sample(40100,7,opt,false);
        check(g.takeOnClose(40200,7)==none,"single unsafe sample");
        g.sample(40210,7,opt,false);
        check(g.takeOnClose(40280,7)==opt,"Google closes after confirmed target");
        check(g.takeOnClose(40500,7)==none,"no duplicate after close");
        g.start(43000,8,false);
        g.sample(43100,8,tv,false);
        g.sample(43200,8,tv,false);
        g.sample(43250,8,none,false);
        check(g.takeOnClose(43300,8)==none,"text revised before close");
        g.start(45000,9,false);
        g.sample(45200,9,toggle,false);
        g.sample(45400,9,toggle,false);
        check(g.takeOnClose(45500,9)==none,"toggle may be a prefix");
        g.start(47000,10,false);
        g.sample(47100,10,opt,false);
        g.sample(47200,10,opt,false);
        check(g.takeOnClose(48000,10)==none,"old last sample rejected");
        g.earlyClose(true);
        g.start(51000,11,false);
        g.sample(51100,11,opt,false);
        check(g.take(51200,11,opt)==none,"an early single frame cannot issue a command");
        g.sample(51210,11,none,false);
        check(g.take(51500,11,opt)==none,"a longer phrase is not a command");
        g.sample(51800,11,tv,false);
        g.sample(51900,11,tv,false);
        check(g.take(52030,11,tv)==tv,"fast absolute target");
        check(g.take(52300,11,tv)==none,"do not close twice");
        g.start(55000,12,false);
        g.sample(55100,12,toggle,true);
        check(g.take(56100,12,toggle)==none,"still protect ambiguous prefix");
        g.sample(56110,12,opt,true);
        check(g.take(56270,12,opt)==opt,"resolved absolute command");
        g.start(60000,13,true);
        g.sample(60100,13,tv,true);
        check(g.take(61000,13,tv)==none,"active dictation");
        g.endSpeech();
        check(g.take(61100,13,tv)==tv,"confirmed end");
        check(VoiceCommands.unfinished(" Loa ngoài…\u200E  "),"pending dots with bidi mark");
        check(VoiceCommands.unfinished("Loa tv..."),"partial dots");
        check(!VoiceCommands.unfinished("Loa TV."),"normal punctuation");
        g.start(65000,15,false);
        g.sample(65100,15,tv,false);
        g.input(65100,1,false,false);
        g.sample(65400,15,tv,false);
        g.input(65400,1,false,false);
        check(g.take(65500,15,tv)==none && g.held(),"still recognizing");
        check(g.takeOnClose(65500,15)==none,"panel lost while capturing");
        g.input(65500,-1,false,false);
        check(g.take(65600,15,tv)==none,"lost signal is not release");
        g.input(65620,0,false,false);
        check(g.take(65645,15,tv)==none,"brief release not enough");
        g.sample(65700,15,tv,false);
        g.input(65700,0,false,false);
        check(g.take(65700,15,tv)==tv,"stable on reread after release");
        g.start(70000,16,false);
        g.sample(70100,16,opt,false);
        g.input(70100,0,true,false);
        check(g.take(70600,16,opt)==none,"composing is not final");
        g.sample(70700,16,none,false);
        check(g.take(71000,16,opt)==none && g.takeOnClose(71000,16)==none,"longer search wins");
        g.start(74000,17,false);
        g.sample(74100,17,tv,false);
        g.input(74100,0,false,true);
        g.sample(74300,17,tv,false);
        check(g.take(74400,17,tv)==none && g.takeOnClose(74400,17)==none,"possible trailing word");
        g.input(74400,0,false,false);
        check(g.take(74400,17,tv)==tv,"final punctuation arrived");
        g.start(78000,19,false);
        g.sample(78100,19,tv,false);
        g.input(78100,1,false,false);
        g.sample(80200,19,opt,false);
        g.input(80200,0,false,false);
        check(g.take(80250,19,opt)==none,"revised target needs confirmation");
        check(g.take(80450,19,opt)==opt,"revised command after long hold");
        check(!PlateGuard.allow(tv,tv,19,19,true,true,true,true,10,2100),"never back on stale plate");
        g.start(84000,20,false);
        g.sample(84100,20,opt,false);
        g.input(84100,-1,false,false);
        check(g.take(84300,20,opt)==opt,"no audio metadata, fallback to text");
        g.start(86500,21,false);
        g.sample(86600,21,tv,false);
        g.input(86600,1,false,false);
        g.input(86800,0,false,false);
        g.input(86850,1,false,false);
        check(g.take(86900,21,tv)==none,"recognition resumed");
        g.reset();
        check(g.delay(86950)<0 && !g.held(),"manual command clears pending input");
        g.start(90000,22,false);
        g.sample(90100,22,toggle,true);
        g.input(90100,1,false,false);
        g.input(90200,0,false,false);
        check(g.take(90600,22,toggle)==none,"release never accelerates a prefix");
        check(g.take(91500,22,toggle)==toggle,"toggle after confirmation");
        g.earlyClose(false);
        g.start(96000,23,false);
        g.sample(96100,23,tv,false);
        g.input(96100,1,true,true);
        check(g.take(96350,23,tv)==none && g.take(96800,23,tv)==tv,"original no-close behavior");
        g.earlyClose(true);
        g.start(100000,24,false);
        g.sample(100100,24,opt,false);
        g.sample(100180,24,opt,false);
        check(g.take(100220,24,opt)==none,"fast mode still has a hard lower bound");
        check(g.take(100225,24,opt)==opt && g.take(100230,24,opt)==none,"fast answer only once");
        g.start(104000,25,false);
        g.sample(104100,25,tv,false);
        g.sample(104218,25,none,false);
        check(g.take(104235,25,tv)==none,"cancel on late correction");
        check(!PlateGuard.allow(tv,tv,3,3,true,true,true,true,10,119),"early frame");
        VoiceFeedback pending=new VoiceFeedback(0,1);
        check(pending.delay(0,1,false)>0,"wait for assistant to start");
        check(pending.delay(165,1,true)>0,"assistant interrupted settling period");
        check(pending.delay(560,1,true)>0,"assistant is speaking");
        check(pending.delay(800,1,false)>0 && pending.delay(990,1,false)>0,"need silence");
        check(pending.delay(1000,1,false)==VoiceFeedback.PLAY,"play when quiet");
        check(pending.delay(1001,1,false)==VoiceFeedback.CANCEL,"one receipt only");
        pending=new VoiceFeedback(100,2);
        check(pending.delay(150,2,true)>0 && pending.delay(2600,2,false)==VoiceFeedback.CANCEL,"skip stale audio");
        pending=new VoiceFeedback(200,4);
        check(pending.delay(245,4,false)>0 && pending.delay(600,5,false)==VoiceFeedback.CANCEL,"new input wins");
        pending=new VoiceFeedback(1000,6);
        check(pending.delay(1000,6,false)>0 && pending.delay(1300,6,false)==VoiceFeedback.PLAY,"normal receipt");
        check(PlateGuard.allow(tv,tv,3,3,true,true,true,true,12,230),"focused live panel");
        check(!PlateGuard.allow(tv,opt,3,3,true,true,true,true,12,230),"query changed");
        check(!PlateGuard.allow(tv,tv,3,4,true,true,true,true,12,230),"window changed");
        check(!PlateGuard.allow(tv,tv,3,3,false,true,true,true,12,230),"wrong panel");
        check(!PlateGuard.allow(tv,tv,3,3,true,false,true,true,12,230),"inactive");
        check(!PlateGuard.allow(tv,tv,3,3,true,true,false,true,12,230),"focus lost");
        check(!PlateGuard.allow(tv,tv,3,3,true,true,true,false,12,230),"not a system panel");
        check(!PlateGuard.allow(tv,tv,3,3,true,true,true,true,180,230),"slow focus recheck");
        check(!PlateGuard.allow(tv,tv,3,3,true,true,true,true,14,950),"stale match");
        check(!PlateGuard.allow(none,none,3,3,true,true,true,true,14,220),"unknown command");
        check(PlateGuard.allow(opt,opt,6,6,true,true,true,true,60,650),"fresh focus despite slow first scan");
        System.out.println("Voice commands and timing: "+count+" checks passed");
    }
}
