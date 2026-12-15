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
        if (pairing || SWITCHING.get()) return;
        WORKER.execute(() -> {
            try {
                LocalIdentity.forget();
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

    static void authorize(Context context, Callback callback) {
        if (pairing || SWITCHING.get() || fingerprint.isEmpty()) {
            if (callback != null) callback.done(Protocol.BUSY);
            return;
        }
        pairing = true;
        Context app = context.getApplicationContext();
        WORKER.execute(() -> {
            int result = local(app, Protocol.STATUS, true);
            MAIN.post(() -> {
                pairing = false;
                callback.done(result);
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
            if(unavailable(result)){
                lastLocal=result;
                via="OFFLINE";
                setReady(false);
            }
            MAIN.post(()->callback.done(result));
        });
    }

    private static boolean unavailable(int result) {
        return result == Protocol.OFFLINE || result == Protocol.PAIR || result == Protocol.KEY_ERROR;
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

    private static int local(Context app, int action, boolean authorize) {
        if (action != Protocol.STATUS && !LocalAudio.controlReady) return lastLocal;
        int result = LocalAudio.run(app,action,authorize);
        if (action == Protocol.STATUS) result = assess(app, result);
        lastLocal = result;
        via = unavailable(result) ? "OFFLINE" : result==Protocol.UNKNOWN ? "UNVERIFIED" : "LOCAL";
        setReady(Protocol.verified(result));
        return result;
    }

    static void warmUp(Context context, int attempt) {
        Context app = context.getApplicationContext();
        MAIN.postDelayed(() -> {
            if (!VoiceService.connected() || pairing || SWITCHING.get()) return;
            WORKER.execute(() -> {
                int result = local(app,Protocol.STATUS,false);
                android.util.Log.i("DoiLoaLocal","Remote service local check = "+result);
                if ((result == Protocol.OFFLINE || result == Protocol.ROUTE_UNVERIFIED) && attempt < 3) warmUp(app,attempt+1);
            });
        }, 1300L << attempt);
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
            if (callback != null) callback.done(lastLocal);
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
                if (change && !Protocol.verified(result)) warmUp(app,0);
                if (change && Protocol.verified(result)) announce(app,result,service,ticket);
                if (callback != null) callback.done(result);
            });
        });
    }
}
