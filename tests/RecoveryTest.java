package vn.cuong.doiloa;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class RecoveryTest {
    static int checks, receipts;
    static void expect(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    static void noTimer(){expect(Handler.timer==null);}
    public static void main(String[] args){
        VoiceService service=VoiceService.active=new VoiceService();
        AudioControl.recover(service);
        AudioControl.recover(service);
        AudioControl.pairing=true;
        Handler.advance();
        expect(LocalAudio.actions.isEmpty());
        AudioControl.pairing=false;
        // ADB comes up much later than the previous four attempts. Only STATUS is allowed.
        LocalAudio.result=Protocol.OFFLINE;
        for(int n=0;n<10;n++)Handler.advance();
        expect(Handler.now>120000 && !LocalAudio.controlReady);
        expect(LocalAudio.actions.size()==10 && LocalAudio.actions.stream().allMatch(x->x==Protocol.STATUS));
        LocalAudio.result=Protocol.BOTH_TV;
        Handler.advance();
        noTimer();
        expect(LocalAudio.controlReady && AudioControl.lastLocal==Protocol.TV && receipts==0);
        // A lost reply to a toggle must not be replayed or announced as a success.
        LocalAudio.actions.clear();
        LocalAudio.result=Protocol.AUDIO_PENDING;
        AudioControl.request(service,Protocol.TOGGLE,r->expect(r==Protocol.AUDIO_PENDING));
        expect(!LocalAudio.controlReady);
        LocalAudio.result=Protocol.BOTH_OPTICAL;
        Handler.advance();
        noTimer();
        expect(LocalAudio.actions.equals(Arrays.asList(2,3)) && receipts==0 && LocalAudio.controlReady);
        // A failed link probe must be followed by audio verification. An auth response alone is insufficient.
        LocalAudio.result=Protocol.OFFLINE;
        AudioControl.probe(r->expect(r==Protocol.OFFLINE));
        expect(!LocalAudio.controlReady);
        LocalAudio.result=Protocol.ROUTE_UNVERIFIED;
        Handler.advance();
        expect(!LocalAudio.controlReady);
        LocalAudio.result=Protocol.BOTH_OPTICAL;
        Handler.advance();
        noTimer();
        expect(LocalAudio.controlReady);
        // During a successful change, the only visible notification is the final one.
        LocalAudio.result=Protocol.CHANGED;
        AudioControl.request(service,Protocol.TV,r->expect(r==Protocol.CHANGED));
        expect(receipts==1);
        noTimer();
        // The old delayed callback and a worker queued before unbind must both be inert.
        AudioControl.recover(service);
        Runnable stale=Handler.timer;
        AudioControl.stopRecovery();
        VoiceService.active=new VoiceService();
        int size=LocalAudio.actions.size();
        stale.run();
        AudioControl.recover(service);
        expect(LocalAudio.actions.size()==size);
        noTimer();
        AudioControl.recover(VoiceService.active);
        Executors.worker.hold=true;
        Handler.advance();
        AudioControl.stopRecovery();
        Executors.worker.hold=false;
        Executors.worker.queue.remove().run();
        expect(LocalAudio.actions.size()==size);
        noTimer();
        service=VoiceService.active;
        for(int code:new int[]{23,24,26,27,28,30,32,33}){
            AudioControl.recover(service);
            LocalAudio.result=code;
            Handler.advance();
            expect(!LocalAudio.controlReady);
            noTimer();
        }
        for(int code:new int[]{20,29,34}){
            AudioControl.recover(service);
            LocalAudio.result=code;
            for(int n=0;n<4;n++)Handler.advance();
            noTimer();
        }
        Build.FINGERPRINT="new firmware";
        LocalAudio.result=Protocol.TV;
        AudioControl.request(service,Protocol.STATUS,r->expect(r==Protocol.NEED_OPTICAL));
        expect(!LocalAudio.controlReady);
        LocalAudio.result=Protocol.OPTICAL;
        AudioControl.request(service,Protocol.STATUS,r->expect(r==Protocol.OPTICAL));
        expect(LocalAudio.controlReady);
        Build.FINGERPRINT="another firmware";
        AudioControl.request(service,Protocol.STATUS,r->expect(r==Protocol.NEED_TV));
        expect(!LocalAudio.controlReady);
        // Interruption while the worker is reading must invalidate the result before publishing.
        LocalAudio.result=Protocol.BOTH_TV;
        LocalAudio.onRead=AudioControl::stopRecovery;
        AudioControl.recover(service);
        Handler.advance();
        expect(!LocalAudio.controlReady);
        noTimer();
        expect(receipts==1);
        System.out.println("Recovery: "+checks+" checks passed");
    }
}
class LocalAudio {
    static boolean controlReady;
    static int result;
    static final List<Integer> actions=new ArrayList<>();
    static Runnable onRead;
    static int run(Context app,int action,boolean authorize){
        RecoveryTest.expect(!authorize);
        actions.add(action);
        if(onRead!=null)onRead.run();
        return result;
    }
    static int probe(){return result;}
    static void cancelPrompt(){throw new AssertionError();}
    static AccessSetup.Result activate(AccessSetup.Owner owner){throw new AssertionError();}
}
class LocalIdentity {
    static LocalIdentity get(boolean create){throw new AssertionError();}
    void check(){throw new AssertionError();}
    String fingerprint(){throw new AssertionError();}
    static void forget(){throw new AssertionError();}
}
class Handler {
    static long now,delay;
    static Runnable timer;
    Handler(Object looper){}
    void post(Runnable job){job.run();}
    void postDelayed(Runnable job,long ms){
        RecoveryTest.expect(timer==null && ms>0 && ms<=60000);
        timer=job;
        delay=ms;
    }
    void removeCallbacks(Runnable job){if(timer==job)timer=null;}
    static void advance(){
        RecoveryTest.expect(timer!=null);
        Runnable work=timer;
        timer=null;
        now+=delay;
        work.run();
    }
}
class Looper {static Object getMainLooper(){return null;}}
class ExecutorService {
    boolean hold;
    ArrayDeque<Runnable> queue=new ArrayDeque<>();
    void execute(Runnable job){if(hold)queue.add(job);else job.run();}
}
class Executors {
    static ExecutorService worker=new ExecutorService();
    static ExecutorService newSingleThreadExecutor(){return worker;}
}
class Context {
    static final int MODE_PRIVATE=0;
    Context getApplicationContext(){return this;}
    private final SharedPreferences prefs=new SharedPreferences(){
        int seen;
        String build="";
        public int getInt(String key,int def){return seen;}
        public String getString(String key,String def){return build;}
        public SharedPreferences edit(){return this;}
        public SharedPreferences putString(String key,String value){build=value;return this;}
        public SharedPreferences putInt(String key,int value){seen=value;return this;}
        public void apply(){}
    };
    SharedPreferences getSharedPreferences(String name,int mode){return prefs;}
}
interface SharedPreferences {
    String getString(String key,String def);
    int getInt(String key,int def);
    SharedPreferences edit();
    SharedPreferences putString(String key,String value);
    SharedPreferences putInt(String key,int value);
    void apply();
}
class Build {
    static String FINGERPRINT="Test";
    static class VERSION {static final int SDK_INT=34;}
}
class VoiceService extends Context {
    static VoiceService active;
    static OutputNotice notice;
    static MainActivity screen;
    int dropped,deferred;
    static void capabilityChanged(){}
    boolean assistantBusy(){return false;}
}
class MainActivity {void recovered(int result){}}
class OutputNotice {boolean show(int result){throw new AssertionError();}}
class NoticeReader {
    static void defaults(Context app){}
    static void cancel(){}
    static boolean visible(Context app){return true;}
    static boolean enabled(Context app){return false;}
    static void say(Context app,int result,int delay){throw new AssertionError();}
}
class Chime {
    static void cancel(){}
    static boolean enabled(Context app){return false;}
    static void playStatus(Context app,int result){throw new AssertionError();}
}
class Feedback {static String text(int result){return "OK";}}
class Toast {
    static final int LENGTH_SHORT=0;
    static Toast makeText(Context app,String msg,int duration){return new Toast();}
    void show(){RecoveryTest.receipts++;}
}
class Log {
    static void w(String tag,String msg){}
    static void i(String tag,String msg){}
}
