package vn.cuong.doiloa;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;

final class AudioControl {
    interface Callback { void done(int result); }
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static final AtomicBoolean SWITCHING = new AtomicBoolean();

    static volatile String via = "OFFLINE";
    static volatile int lastLocal = Protocol.PAIR;
    static volatile boolean pairing;
    private static volatile String fingerprint = "";
    private static final Runnable closeUnconfirmed=()->{
        if(pairing && VoiceService.screen!=null)LocalAudio.cancelPrompt();
    };
    static void returnedToScreen(boolean visible){
        MAIN.removeCallbacks(closeUnconfirmed);
        if(visible && pairing)MAIN.postDelayed(closeUnconfirmed,4500);
    }
    interface KeyCallback { void done(String fp); }

    static void inspect(KeyCallback callback) {
        WORKER.execute(() -> {
            try {
                LocalIdentity identity = LocalIdentity.get(true);
                identity.check();
                fingerprint = identity.fingerprint();
            } catch (Exception failure) {
                fingerprint = "";
                android.util.Log.w("DoiLoaLocal","Key check: "+failure.getClass().getSimpleName());
            }
            String fp = fingerprint;
            MAIN.post(() -> callback.done(fp));
        });
    }

    static void forget(Callback callback) {
        if (pairing || SWITCHING.get()) {callback.done(Protocol.BUSY);return;}
        WORKER.execute(() -> {
            try {
                LocalIdentity.forget();
                MAIN.post(AudioControl::stopRecovery);
                fingerprint = "";
                via = "OFFLINE";
                lastLocal = Protocol.PAIR;
                setReady(false);
                MAIN.post(() -> callback.done(Protocol.PAIR));
            } catch (Exception failure) {
                MAIN.post(() -> callback.done(Protocol.KEY_ERROR));
            }
        });
    }

    static void authorize(Context context, String displayed, Callback callback) {
        if (pairing || SWITCHING.get() || fingerprint.isEmpty() || !fingerprint.equals(displayed)) {
            if (callback != null) callback.done(Protocol.BUSY);
            return;
        }
        pairing = true;
        Context app = context.getApplicationContext();
        WORKER.execute(() -> {
            int result;
            try {
                LocalIdentity key=LocalIdentity.get(false);
                result=key!=null && displayed.equals(key.fingerprint())
                        ? local(app,Protocol.STATUS,true) : publish(Protocol.KEY_ERROR);
            } catch(Exception invalidKey){result=publish(Protocol.KEY_ERROR);}
            final int confirmed=result;
            MAIN.post(() -> {
                MAIN.removeCallbacks(closeUnconfirmed);
                pairing = false;
                callback.done(confirmed);
            });
        });
    }

    interface AccessCallback { void done(AccessSetup.Result result); }
    static void activateAccess(AccessSetup.Owner owner,AccessCallback callback){
        if(pairing || !SWITCHING.compareAndSet(false,true)){
            callback.done(AccessSetup.Result.CANCELLED);
            return;
        }
        WORKER.execute(()->{
            AccessSetup.Result result=LocalAudio.activate(owner);
            MAIN.post(()->{
                SWITCHING.set(false);
                callback.done(result);
            });
        });
    }

    static void probe(Callback callback){
        WORKER.execute(()->{
            int result=(pairing || SWITCHING.get())?Protocol.BUSY:LocalAudio.probe();
            if(Protocol.needsSetup(result))publish(result);
            MAIN.post(()->callback.done(result));
        });
    }

    private static void setReady(boolean ready) {
        if (LocalAudio.controlReady == ready) return;
        LocalAudio.controlReady = ready;
        MAIN.post(VoiceService::capabilityChanged);
    }

    // Serialized on WORKER. Only verified passive observations count. Never probe by switching.
    private static int assess(Context app, int status) {
        if (status != Protocol.TV && status != Protocol.OPTICAL) return status;
        if (RouteSupport.tested(Build.DEVICE, Build.MODEL, Build.VERSION.SDK_INT)) return status;
        SharedPreferences prefs = app.getSharedPreferences("route_support", Context.MODE_PRIVATE);
        String build = Build.FINGERPRINT;
        int before = RouteSupport.previous(build, prefs.getString("firmware", ""), prefs.getInt("seen", 0));
        int seen = RouteSupport.observe(before, status);
        if (seen != before)
            prefs.edit().putString("firmware", build).putInt("seen", seen).apply();
        return RouteSupport.assess(false, seen, status);
    }

    private static int check(Context app, int action, boolean authorize) {
        try {
            int result=LocalAudio.run(app,action,authorize);
            return action==Protocol.STATUS ? assess(app,result) : result;
        } catch(RuntimeException unavailable){
            android.util.Log.w("DoiLoaLocal","Check: "+unavailable.getClass().getSimpleName());
            return Protocol.UNKNOWN;
        }
    }
    private static int local(Context app, int action, boolean authorize) {
        if (action!=Protocol.STATUS && !LocalAudio.controlReady)return Protocol.UNKNOWN;
        return publish(check(app,action,authorize));
    }
    private static int publish(int result){
        record(result);
        MAIN.post(()->{
            if(lastLocal!=result)return;
            if(Protocol.retryable(result))recover(VoiceService.active);
            else stopRecovery();
        });
        return result;
    }
    private static void record(int result){
        lastLocal=result;
        via=Protocol.needsSetup(result)?"OFFLINE":result==Protocol.UNKNOWN?"UNVERIFIED":"LOCAL";
        setReady(Protocol.verified(result));
    }

    // One delayed job for the current binding. The worker is shared with manual actions.
    private static final Recovery recovery=new Recovery();
    private static Runnable scheduled;
    static void stopRecovery(){
        if(scheduled!=null)MAIN.removeCallbacks(scheduled);
        scheduled=null;
        recovery.reset();
    }
    static void recover(VoiceService owner){
        if(owner==null || owner!=VoiceService.active)return;
        long ticket=recovery.reserve();
        if(ticket<0)return;
        Context app=owner.getApplicationContext();
        scheduled=()->{
            if(!recovery.valid(ticket) || owner!=VoiceService.active)return;
            WORKER.execute(()->{
                if(!recovery.valid(ticket) || owner!=VoiceService.active)return;
                int status=pairing || SWITCHING.get() ? Protocol.BUSY : check(app,Protocol.STATUS,false);
                synchronized(recovery){
                    if(!recovery.valid(ticket) || owner!=VoiceService.active)return;
                    if(status!=Protocol.BUSY)record(status);
                }
                MAIN.post(()->{
                    if(owner!=VoiceService.active || !recovery.valid(ticket))return;
                    android.util.Log.i("DoiLoaLocal","Remote service local check = "+status);
                    if(recovery.finish(ticket,status))recover(owner);
                    if(status!=Protocol.BUSY && lastLocal==status && VoiceService.screen!=null)
                        VoiceService.screen.recovered(status);
                });
            });
        };
        MAIN.postDelayed(scheduled,recovery.delay());
    }

    private static long generation;
    static void hush(){
        generation++;
        NoticeReader.cancel();
        Chime.cancel();
    }
    private static void play(Context app,int result,boolean settled){
        boolean tone=Chime.enabled(app);
        if(tone)Chime.playStatus(app,result);
        if(NoticeReader.enabled(app))NoticeReader.say(app,result,tone?760:settled?0:300);
    }
    private static void whenQuiet(Context app,int result,VoiceService service,VoiceFeedback receipt,long ticket){
        if(service!=VoiceService.active || ticket!=generation){service.dropped++;return;}
        boolean busy=service.assistantBusy();
        int wait=receipt.delay(android.os.SystemClock.elapsedRealtime(),generation,busy);
        if(wait==VoiceFeedback.CANCEL){service.dropped++;return;}
        if(wait==VoiceFeedback.PLAY){play(app,result,true);return;}
        if(busy)service.deferred++;
        MAIN.postDelayed(()->whenQuiet(app,result,service,receipt,ticket),wait);
    }
    private static void announce(Context app,int result,VoiceService service,long ticket){
        // Never announce a passive status check, pairing request or service startup.
        if(NoticeReader.visible(app)){
            String message=Feedback.text(result);
            OutputNotice notice=VoiceService.notice;
            if(notice==null || !notice.show(result))
                Toast.makeText(app,message,Toast.LENGTH_SHORT).show();
        }
        if(ticket!=generation || (!Chime.enabled(app) && !NoticeReader.enabled(app)))return;
        if(service==null){play(app,result,false);return;}
        VoiceFeedback receipt=new VoiceFeedback(android.os.SystemClock.elapsedRealtime(),ticket);
        whenQuiet(app,result,service,receipt,ticket);
    }

    static void request(Context context, int action, Callback callback) {
        request(context,action,null,callback);
    }
    static void requestVoice(VoiceService service,int action,Callback callback){
        request(service,action,service,callback);
    }
    private static void request(Context context,int action,VoiceService service,Callback callback){
        boolean change = action != Protocol.STATUS;
        if (change && !LocalAudio.controlReady) {
            if (callback != null) callback.done(Protocol.verified(lastLocal)?Protocol.UNKNOWN:lastLocal);
            return;
        }
        if (pairing || (change && !SWITCHING.compareAndSet(false, true))) {
            if (callback != null) callback.done(Protocol.BUSY);
            return;
        }
        Context app = context.getApplicationContext();
        if(change){
            NoticeReader.defaults(app);
            hush();
        }
        final long ticket=generation;
        WORKER.execute(() -> {
            int result = local(app,action,false);
            MAIN.post(() -> {
                if (change) SWITCHING.set(false);
                if (change && Protocol.verified(result)) announce(app,result,service,ticket);
                if (callback != null) callback.done(result);
            });
        });
    }
}
