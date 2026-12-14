package vn.cuong.doiloa;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/** One app-local Google engine. Only fixed Feedback phrases are eligible for playback. */
final class GoogleReader {
    private GoogleReader(){}
    private static final String GOOGLE="com.google.android.tts";
    private static final Locale VI=Locale.forLanguageTag("vi-VN");
    private static final HandlerThread THREAD=new HandlerThread("DoiLoa-Speech");
    static {THREAD.start();}
    private static final Handler QUEUE=new Handler(THREAD.getLooper());
    private static final AtomicInteger serial=new AtomicInteger();
    private static volatile List<Voice> choices=Collections.emptyList();
    private static volatile String state="idle", current="-", reason="-";
    private static volatile int completed, failed, started, lastResult=-1, lastError, lang=-99, missing;
    private static volatile boolean network;
    private static volatile long lastBytes;
    private static TextToSpeech engine;
    private static Context app;
    private static boolean ready;
    private static long instance;
    private static String playing;
    private static Runnable queued;
    private static int runningId;
    private static int activeResult;
    private static final Runnable IDLE_RELEASE=GoogleReader::release;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("feedback25",Context.MODE_PRIVATE);}
    static int rate(Context c){return prefs(c).getInt("rate",100);}
    static int volume(Context c){return prefs(c).getInt("volume",70);}
    static boolean enabled(Context c){return prefs(c).getBoolean("read",true);}
    static boolean visible(Context c){return prefs(c).getBoolean("show",true);}
    static void defaults(Context c){
        if(!prefs(c).contains("migrated")){
            if(!c.getSharedPreferences("chime",Context.MODE_PRIVATE).contains("enabled"))Chime.setEnabled(c,false);
            prefs(c).edit().putBoolean("migrated",true).apply();
        }
    }
    static String selected(Context c){return prefs(c).getString("voice","");}
    static int count(){return choices.size();}
    static int index(Context c){
        String name=selected(c); List<Voice> voices=choices;
        for(int i=0;i<voices.size();i++)if(name.equals(voices.get(i).getName()))return i+1;
        return 0;
    }
    static void choose(Context c,int i){
        List<Voice> list=choices;
        String name=i>0&&i<=list.size()?list.get(i-1).getName():"";
        prefs(c).edit().putString("voice",name).apply();
        cancel();
    }
    static String label(Context c){
        int i=index(c);
        List<Voice> list=choices;
        if(i==0 || i>list.size())return list.isEmpty()?"Tự động":"Tự động · Giọng 1";
        Voice v=list.get(i-1);
        return "Giọng "+i+" · "+(v.isNetworkConnectionRequired()?"Trực tuyến":"Trên TV");
    }
    static String report(Context c){
        StringBuilder out=new StringBuilder("reader=").append(enabled(c)).append(" show=").append(visible(c))
                .append(" chime=").append(Chime.enabled(c)).append(" rate=").append(rate(c)).append(" volume=").append(volume(c))
                .append(" tts=").append(state).append(" lang=").append(lang).append(" missing=").append(missing)
                .append(" selected=").append(current).append(" network=").append(network)
                .append(" starts=").append(started).append(" spoken=").append(completed).append(" failed=").append(failed)
                .append(" spokeResult=").append(lastResult).append(" bytes=").append(lastBytes)
                .append(" detail=").append(reason).append(" error=").append(lastError).append(" voices=");
        for(Voice v:choices)out.append(v.getName()).append(',');
        return out.toString();
    }
    static String hint(){
        switch(state){
            case "missing":return "Google chưa có dữ liệu giọng tiếng Việt trên TV.";
            case "empty":return "Bộ đọc Google chưa hỗ trợ tiếng Việt trên TV này.";
            case "unavailable":return "Không kết nối được bộ đọc Google. Nhấn Nghe thử để thử lại.";
            case "error":return "Chưa đọc được. Kiểm tra dữ liệu giọng hoặc thử giọng khác.";
            case "muted":return "TV đang tắt tiếng. App giữ nguyên âm lượng TV.";
            case "loading":return "Đang tìm các giọng tiếng Việt của Google…";
            case "speaking":return "Đang phát giọng Google…";
            default:return choices.size()>0?"Google có "+choices.size()+" giọng tiếng Việt. Dùng ◀ ▶ để chỉnh, OK để chọn.":"Chọn Nghe thử để kiểm tra giọng tiếng Việt.";
        }
    }
    static void warm(Context context){
        defaults(context);
        Context c=context.getApplicationContext();
        QUEUE.post(()->{app=c;init();});
    }
    static void cancel(){
        serial.incrementAndGet();
        QUEUE.post(GoogleReader::stop);
    }
    private static void stop(){
        queued=null;
        if(playing!=null && engine!=null){
            playing=null;
            try{engine.stop();}catch(RuntimeException ignored){}
            if(ready)state="ready";
        }
    }
    private static void release(){
        stop();
        instance++;
        if(engine!=null){try{engine.shutdown();}catch(RuntimeException ignored){}}
        engine=null;ready=false;
    }
    private static void init(){
        QUEUE.removeCallbacks(IDLE_RELEASE);
        QUEUE.postDelayed(IDLE_RELEASE,180000);
        if(engine!=null)return;
        final long ticket=++instance;
        state="loading";
        try{
            engine=new TextToSpeech(app,status->QUEUE.post(()->initialized(ticket,status)),GOOGLE);
            QUEUE.postDelayed(()->{
                if(ticket==instance && !ready){state="unavailable";reason="init_timeout";release();}
            },9000);
        }catch(RuntimeException bad){state="unavailable";reason="init";release();}
    }
    private static boolean vi(Voice v){
        return v!=null && v.getLocale()!=null && "vi".equals(v.getLocale().getLanguage());
    }
    private static boolean absent(Voice v){
        return v.getFeatures()!=null && v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED);
    }
    private static int rank(Voice v){
        String name=v.getName().toLowerCase(Locale.ROOT);
        int female=(name.contains("female")||name.contains("-vif-")||name.contains("-vif#"))?0:1;
        return (v.isNetworkConnectionRequired()?20:0)+female;
    }
    private static void initialized(long ticket,int status){
        if(ticket!=instance || engine==null)return;
        if(status!=TextToSpeech.SUCCESS){state="unavailable";reason="init_"+status;release();return;}
        try{
            boolean google=false;
            for(TextToSpeech.EngineInfo e:engine.getEngines())if(GOOGLE.equals(e.name)){google=true;break;}
            if(!google){state="unavailable";reason="no_google";release();return;}
            lang=engine.isLanguageAvailable(VI);
            ArrayList<Voice> found=new ArrayList<>();
            missing=0;
            java.util.Set<Voice> catalog=engine.getVoices();
            if(catalog!=null)for(Voice v:catalog)if(vi(v)){
                if(absent(v))missing++;else found.add(v);
            }
            // The generic language entry duplicates the engine's default for Vietnamese.
            if(found.size()>1)found.removeIf(v->v.getName().equalsIgnoreCase("vi-VN-language"));
            found.sort((a,b)->rank(a)!=rank(b)?Integer.compare(rank(a),rank(b)):a.getName().compareTo(b.getName()));
            choices=Collections.unmodifiableList(found);
            if(found.isEmpty()){
                state=lang==TextToSpeech.LANG_MISSING_DATA || missing>0?"missing":"empty";
                reason="no_voice";release();return;
            }
            engine.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            engine.setOnUtteranceProgressListener(new UtteranceProgressListener(){
                @Override public void onStart(String id){QUEUE.post(()->{if(id.equals(playing)){started++;lastBytes=0;}});}
                @Override public void onAudioAvailable(String id,byte[] audio){
                    int n=audio.length;
                    QUEUE.post(()->{if(id.equals(playing))lastBytes+=n;});
                }
                @Override public void onDone(String id){QUEUE.post(()->finish(id,0));}
                @Override public void onError(String id){onError(id,-1);}
                @Override public void onError(String id,int code){QUEUE.post(()->finish(id,code));}
            });
            ready=true;state="ready";reason="-";
            Runnable job=queued;queued=null;
            if(job!=null)job.run();
        }catch(RuntimeException ex){state="unavailable";reason=ex.getClass().getSimpleName();release();}
    }
    private static void finish(String id,int error){
        if(!id.equals(playing))return;
        playing=null;
        lastError=error;
        if(error==0){completed++;lastResult=activeResult;state="ready";reason="-";}
        else {failed++;state="error";reason="utterance";release();}
    }
    static void say(Context context,int result,boolean preview,long delay){
        if(!preview&&!enabled(context))return;
        Context c=context.getApplicationContext();
        int id=serial.incrementAndGet();
        long start=SystemClock.elapsedRealtime();
        QUEUE.post(()->{
            if(id!=serial.get())return;
            app=c;stop();init();
            Runnable job=()->{
                long elapsed=SystemClock.elapsedRealtime()-start;
                QUEUE.postDelayed(()->play(id,result,preview,start),Math.max(0,delay-elapsed));
            };
            if(ready)job.run();
            else if(engine!=null)queued=job;
        });
    }
    private static void play(int id,int result,boolean preview,long start){
        if(!ready || engine==null || serial.get()!=id || (!preview&&!enabled(app))
                || SystemClock.elapsedRealtime()-start>5500)return;
        try{
            AudioManager audio=app.getSystemService(AudioManager.class);
            if(audio==null || audio.isStreamMute(AudioManager.STREAM_MUSIC) ||
                    audio.getStreamVolume(AudioManager.STREAM_MUSIC)==0){state="muted";return;}
            int i=index(app);
            Voice v=choices.get(i>0?i-1:0);
            if(engine.setVoice(v)!=TextToSpeech.SUCCESS || !vi(engine.getVoice())){
                state="error";reason="unsupported";failed++;release();return;
            }
            current=v.getName();network=v.isNetworkConnectionRequired();
            engine.setSpeechRate(rate(app)/100f);
            Bundle args=new Bundle();
            args.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,volume(app)/100f);
            if(serial.get()!=id)return;
            String key="prompt-"+id;
            playing=key;activeResult=result;state="speaking";runningId=id;
            if(engine.speak(Feedback.spoken(result),TextToSpeech.QUEUE_FLUSH,args,key)!=TextToSpeech.SUCCESS){
                finish(key,-1);return;
            }
            QUEUE.postDelayed(()->{
                if(key.equals(playing) && runningId==id){
                    try{engine.stop();}catch(RuntimeException ignored){}
                    finish(key,-99);
                }
            },7500);
        }catch(RuntimeException ex){state="error";reason=ex.getClass().getSimpleName();failed++;release();}
    }
}
