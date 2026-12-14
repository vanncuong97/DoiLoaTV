package vn.cuong.doiloa;

import android.accessibilityservice.AccessibilityService;
import android.util.SparseBooleanArray;
import android.view.KeyEvent;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Intent;
import android.content.Context;
import android.view.accessibility.AccessibilityWindowInfo;
import android.os.Handler;
import android.text.Spanned;
import android.os.Looper;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.List;

/**
 * One service handles remote keys, notices and optional Google TV voice shortcuts. No microphone. A confirmed shortcut uses local ADB only.
 * Only the non-editable user_query field is eligible, never suggestion/response text.
 */
public final class VoiceService extends AccessibilityService {
    static MainActivity screen;
    static OutputNotice notice;
    private Buttons buttons;
    private final SparseBooleanArray consumed = new SparseBooleanArray();

    @Override protected boolean onKeyEvent(KeyEvent event) {
        int key = event.getKeyCode();
        if (key==KeyEvent.KEYCODE_ASSIST || key==KeyEvent.KEYCODE_VOICE_ASSIST
                || key==KeyEvent.KEYCODE_SEARCH) {
            if(event.getAction()==KeyEvent.ACTION_DOWN && event.getRepeatCount()==0) VoiceService.micDown();
            return false;
        }
        if (consumed.get(key)) {
            if (event.getAction() == KeyEvent.ACTION_UP) {
                consumed.delete(key);
                return true;
            }
            if (event.getRepeatCount() > 0) return true;
            // A lost key-up must not block the next independent press.
            consumed.delete(key);
        }
        if (event.getAction() != KeyEvent.ACTION_DOWN || event.getRepeatCount() != 0
                || buttons == null || !Buttons.canMap(key)) return false;
        if (screen != null && screen.recording()) {
            consumed.put(key, true);
            screen.acceptKey(key);
            return true;
        }
        int action = buttons.actionFor(key);
        if (action < 0) return false;
        consumed.put(key, true);
        VoiceService.manualOverride();
        if (screen != null) screen.change(action);
        else AudioControl.request(this, action, null);
        return true;
    }

    static boolean connected(){return active!=null;}
    private boolean listening;
    static boolean enabled(Context c){
        return c.getSharedPreferences("voice",MODE_PRIVATE).getBoolean("listen",true);
    }
    static void enable(Context c,boolean on){
        c.getSharedPreferences("voice",MODE_PRIVATE).edit().putBoolean("listen",on).apply();
        if(active!=null){
            active.cancel();
            active.micPending=false;
            active.window=-1;
            active.configureInput();
        }
        refresh();
    }
    static final String GOOGLE="com.google.android.katniss";
    private static final String ID=GOOGLE+":id/";
    private static final String QUERY=ID+"user_query";
    private static final int NONE=VoiceCommands.NONE;
    static VoiceService active;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final VoiceGate gate=new VoiceGate();
    private final Runnable verify=this::confirm;
    private int window=-1;
    private long lastMic=-60000, lastStart=-60000, lastSeen=-60000;
    private boolean micPending, wasEmpty=true;
    // Anonymous counters, memory only. No event, node, recognized text or audio is retained.
    private int events, fields, commands, requests, noSource, windows, speech, mic, misses;
    private int checks, rejected, closed, revived, errors, emptyCount, textEvents, ok, lastResult=-1;
    private long checkAt;
    private int dismissed, back, skipped, notVisible, remaining;
    private String plateState="none";
    private long closeDelay, eventLag, firstScan, verifyLag, finalScan;
    private int merged;
    private boolean early, newQuery, selective;
    int deferred, dropped;
    private int held, editing, unreported;
    private long lastCheck=-1000;
    private int recentInput=-1;
    static boolean earlyEnabled(Context context){
        return context.getSharedPreferences("voice",MODE_PRIVATE).getBoolean("closeGoogle",true);
    }
    static int mode(Context c){
        if(!earlyEnabled(c))return 2;
        return c.getSharedPreferences("voice",MODE_PRIVATE).getBoolean("matchFinal",true)?0:1;
    }
    static void setMode(Context c,int value){
        if(value<0 || value>2)return;
        c.getSharedPreferences("voice",MODE_PRIVATE).edit().putBoolean("closeGoogle",value!=2)
                .putBoolean("matchFinal",value==0).apply();
        if(active!=null){active.cancel();active.configureEarly();}
    }
    private void configureEarly(){
        int value=mode(this);
        early=value!=2;
        selective=value==0;
        gate.earlyClose(early);
    }
    static String state(){
        VoiceService s=active;
        if(s==null || !s.listening)return "off";
        return "on events="+s.events+" fields="+s.fields+" matched="+s.commands+
                " sent="+s.requests+" windows="+s.windows+" speech="+s.speech+" mic="+s.mic+
                " noSource="+s.noSource+" misses="+s.misses+" rechecks="+s.checks+
                " revised="+s.rejected+" closed="+s.closed+" fresh="+s.revived+" errors="+s.errors+
                " empty="+s.emptyCount+" text="+s.textEvents+" changed="+s.ok+" last="+s.lastResult+
                " early="+s.early+" dismiss="+s.dismissed+" back="+s.back+" skip="+s.skipped+
                " plate="+s.plateState+" ms="+s.closeDelay+" gone="+s.notVisible+" remaining="+s.remaining+
                " hold="+s.held+" editing="+s.editing+" unknown="+s.unreported+
                " waitAudio="+s.deferred+" dropAudio="+s.dropped+
                " lag="+s.eventLag+" scan="+s.firstScan+" check="+s.verifyLag+" confirm="+s.finalScan+" merged="+s.merged+
                " selective="+s.selective+" watch="+s.watches+" verified="+s.confirmed+
                " missed="+s.missed+" invalid="+s.invalid+" stops="+s.stopped+
                " stopFault="+s.stopFault+" stopLag="+s.stopLag;
    }
    static void micDown(){
        VoiceService s=active;
        if(s!=null && s.listening){
            s.cancel();
            AudioControl.hush();
            s.mic++;
            s.lastMic=SystemClock.uptimeMillis();
            s.micPending=true;
        }
    }
    static void manualOverride(){
        VoiceService s=active;
        if(s!=null) {s.cancel();s.micPending=false;s.wasEmpty=false;s.lastSeen=SystemClock.uptimeMillis();}
    }
    private void configureInput(){
        listening=LocalAudio.supported() && enabled(this);
        AccessibilityServiceInfo info=getServiceInfo();
        info.packageNames=new String[]{GOOGLE};
        info.eventTypes=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                | AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                | AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
                | AccessibilityEvent.TYPE_SPEECH_STATE_CHANGE;
        // Only request the window of Google's own user_query node. Never enumerate other apps.
        info.flags |= AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
        if(listening)info.flags |= AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
                | AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
        else{
            info.eventTypes=0;
            info.flags &= ~(AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS |
                    AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS);
        }
        setServiceInfo(info);
    }
    @Override protected void onServiceConnected(){
        if(notice!=null)notice.close();
        notice=new OutputNotice(this);
        buttons=new Buttons(this);
        configureInput();
        configureEarly();
        try{
            android.content.pm.ApplicationInfo google=getPackageManager().getApplicationInfo(GOOGLE,0);
            if((google.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM)!=0)googleUid=google.uid;
        }catch(Exception ignored){googleUid=-1;}
        active=this;
        GoogleReader.defaults(this);
        if(GoogleReader.enabled(this))GoogleReader.warm(this);
        AudioControl.warmUp(this,0);
        refresh();
    }
    private static void refresh(){
        if(screen!=null)screen.refreshService();
    }
    // Only while a matching Katniss voice field is visible. No background log listener.
    private static final java.util.concurrent.ExecutorService QUERY_IO=
        java.util.concurrent.Executors.newSingleThreadExecutor();
    private LocalAudio.VoiceLink pending;
    private boolean attempted;
    private int googleUid=-1, watches, confirmed, missed, invalid, stopped, stopFault;
    private long stopLag;
    private void cancelLink(){
        LocalAudio.VoiceLink old=pending;
        pending=null;
        if(old!=null)old.close();
    }
    private void waitForFinal(long now){
        if(!selective || gate.pending()==NONE || gate.done() || attempted || pending!=null)return;
        if(active!=this || !gate.live(now,window) || AudioControl.pairing)return;
        attempted=true;
        if(googleUid<10000 || googleUid>=100000){
            missed++;plateState="uid";return;
        }
        long since=System.currentTimeMillis()-FinalQuery.LOOKBACK;
        int uid=googleUid,id=window;
        LocalAudio.VoiceLink link=new LocalAudio.VoiceLink();
        pending=link;
        watches++;plateState="waiting";
        QUERY_IO.execute(()->{
            try{
                FinalQuery answer=link.readFinal(uid,since);
                main.post(()->decide(link,answer,id,false));
            }catch(Exception unavailable){
                link.close();
                main.post(()->decide(link,null,id,true));
            }
        });
    }
    private void decide(LocalAudio.VoiceLink link,FinalQuery answer,int id,boolean ioError){
        if(pending!=link){link.close();return;}
        pending=null;
        boolean sent=false;
        try{
            if(answer==null){
                missed++;plateState=ioError?"unavailable":"notFinal";return;
            }
            long start=SystemClock.uptimeMillis();
            if(!selective || active!=this || window!=id || !gate.live(start,id)
                || gate.done() || gate.pending()==NONE || AudioControl.pairing
                || (screen!=null && screen.recording())
                || !answer.valid(System.currentTimeMillis(),link.elapsed())){
                invalid++;plateState="late";return;
            }
            checks++;
            AccessibilityNodeInfo root=getRootInActiveWindow(0);
            if(!google(root,id) || named(root,"keyboard_input")!=null){
                invalid++;plateState="notVoice";return;
            }
            AccessibilityNodeInfo field=named(root,"user_query");
            if(field==null || !field.refresh() || !eligible(field,id)){
                invalid++;plateState="changed";return;
            }
            CharSequence visible=currentText(field);
            int reread=VoiceCommands.parse(visible);
            AccessibilityWindowInfo w=field.getWindow();
            long now=SystemClock.uptimeMillis();
            if(w==null || composing(visible) || VoiceCommands.unfinished(visible)){
                invalid++;plateState="partial";return;
            }
            // A live "đổi loa" prefix may now be a complete absolute command.
            if(gate.pending()==Protocol.TOGGLE && answer.action==reread && reread!=Protocol.TOGGLE)
                gate.sample(now,id,reread,false);
            boolean safe=w.isActive() && w.isFocused() && w.getType()==AccessibilityWindowInfo.TYPE_SYSTEM;
            if(!answer.matches(gate.pending(),reread,id,w.getId(),safe,now-start,
                    System.currentTimeMillis(),link.elapsed())){
                invalid++;plateState="mismatch";return;
            }
            int action=gate.takeVerified(now,id,reread);
            if(action==NONE){invalid++;plateState="duplicate";return;}
            confirmed++;
            requests++;
            closeDelay=gate.stableFor(now);
            long checked=SystemClock.elapsedRealtime();
            stopLag=System.currentTimeMillis()-answer.at;
            plateState="stopping";
            sent=true;
            QUERY_IO.execute(()->{
                boolean ok=false;
                try{ok=link.stopOnce(answer,checked);}catch(Exception ignored){}
                finally{link.close();}
                boolean accepted=ok;
                main.post(()->{
                    if(accepted)stopped++;else stopFault++;
                    if(id==window && gate.done())plateState=accepted?"stopAccepted":"stopSkipped";
                });
            });
            observeClose(id);
            route(action);
        }catch(RuntimeException stale){
            errors++;plateState="lost";
        }finally{
            if(!sent){link.close();gate.reset();}
        }
    }
    private void cancel(){
        cancelLink();
        main.removeCallbacks(verify);checkAt=0;
        gate.reset();
    }
    private void stopListening(){
        cancel();micPending=false;
        listening=false;
        consumed.clear();
        buttons=null;
        if(active==this){
            active=null;
            if(notice!=null){notice.close();notice=null;}
        }
        refresh();
    }
    @Override public boolean onUnbind(Intent intent) {
        stopListening();return super.onUnbind(intent);
    }
    @Override public void onDestroy(){stopListening();super.onDestroy();}
    @Override public void onInterrupt(){cancel();}
    private static boolean google(AccessibilityNodeInfo n,int id) {
        return n!=null && id>=0 && n.getWindowId()==id && GOOGLE.contentEquals(
            n.getPackageName()==null?"":n.getPackageName());
    }
    private static AccessibilityNodeInfo named(AccessibilityNodeInfo root,String key) {
        if(root==null)return null;
        String full=ID+key;
        if(full.equals(root.getViewIdResourceName()) && root.isVisibleToUser())return root;
        List<AccessibilityNodeInfo> found=root.findAccessibilityNodeInfosByViewId(full);
        for(AccessibilityNodeInfo n:found) {
            if(google(n,root.getWindowId()) && full.equals(n.getViewIdResourceName())
                    && n.isVisibleToUser())return n;
        }
        return null;
    }
    private static boolean resultVisible(AccessibilityNodeInfo root) {
        return named(root,"response")!=null || named(root,"compact_results_container")!=null
                || named(root,"fullscreen_results_container")!=null;
    }
    private static boolean eligible(AccessibilityNodeInfo n,int id) {
        return google(n,id) && QUERY.equals(n.getViewIdResourceName()) && n.isVisibleToUser()
                && !n.isEditable() && !n.isPassword() && !n.isAccessibilityDataSensitive();
    }
    private void begin(long now,int id,boolean speech) {
        main.removeCallbacks(verify);checkAt=0;window=id;lastStart=now;micPending=false;
        cancelLink();attempted=false;
        gate.start(now,id,speech);
        newQuery=true;
        lastCheck=-1000;
        if(speech)AudioControl.hush();
    }
    private void schedule(long now) {
        if(selective){waitForFinal(now);return;}
        long remaining=gate.delay(now);
        if(remaining<0){main.removeCallbacks(verify);checkAt=0;return;}
        // Read again before the short-lived Google window goes away. Events cannot starve this check.
        long at=now+Math.max(8,Math.min(gate.held()?110:early?55:90,remaining));
        if(checkAt>0 && checkAt<=at)return;
        main.removeCallbacks(verify);
        checkAt=at;main.postAtTime(verify,at);
    }
    private static CharSequence currentText(AccessibilityNodeInfo n){
        CharSequence t=n.getText();
        return t!=null && t.length()>0 ? t : n.getContentDescription();
    }
    private static boolean composing(CharSequence text){
        if(!(text instanceof Spanned))return false;
        Spanned s=(Spanned)text;
        for(Object mark:s.getSpans(0,s.length(),Object.class)){
            if((s.getSpanFlags(mark)&Spanned.SPAN_COMPOSING)!=0)return true;
        }
        return false;
    }
    private void checkInput(long now,CharSequence text,boolean recheck){
        if(!early || selective || gate.pending()==NONE)return;
        long time=SystemClock.uptimeMillis();
        if(recheck || time-lastCheck>=60){
            recentInput=VoiceAudio.recognition(this);
            lastCheck=time;
            if(recentInput==1)held++;
            else if(recentInput<0)unreported++;
        }
        boolean partial=composing(text);
        if(partial)editing++;
        gate.input(now,recentInput,partial,VoiceCommands.unfinished(text));
    }
    boolean assistantBusy(){
        if(!listening)return false;
        // Only queried after a voice command, never for media playback or a remote shortcut.
        if(VoiceAudio.recognition(this)==1 || VoiceAudio.assistantSpeaking(this))return true;
        try{
            AccessibilityNodeInfo root=getRootInActiveWindow(0);
            return google(root,window) && (named(root,"user_query")!=null || resultVisible(root));
        }catch(RuntimeException ignored){return false;}
    }
    private void gone(long now) {
        if(gate.pending()==NONE)return;
        closed++;
        if(selective){cancel();return;}
        int action=gate.takeOnClose(now,window);
        if(action!=NONE)dispatch(action,null,null);
        else cancel();
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if(active!=this || !listening || event==null || event.getPackageName()==null
                || !GOOGLE.contentEquals(event.getPackageName()) || event.isPassword())return;
        try { inspect(event); } catch (RuntimeException gone) { errors++;cancel(); }
    }
    private void inspect(AccessibilityEvent event) {
        long now=SystemClock.uptimeMillis();
        int eventId=event.getWindowId(),kind=event.getEventType();
        if(now-event.getEventTime()>2000 || AudioControl.pairing ||
                (screen!=null && screen.recording())) {cancel();return;}
        events++;
        if(kind==AccessibilityEvent.TYPE_SPEECH_STATE_CHANGE){
            speech++;
            int flags=event.getSpeechStateChangeTypes();
            if((flags&AccessibilityEvent.SPEECH_STATE_LISTENING_START)!=0) {
                if(eventId>=0)begin(now,eventId,true);
                else micDown();
                wasEmpty=true;
            }
            if((flags&AccessibilityEvent.SPEECH_STATE_LISTENING_END)!=0 &&
                    (eventId<0 || eventId==window)) {gate.endSpeech();schedule(now);}
            return;
        }
        if(eventId<0)return;
        // A pending check always rereads the current field, including any revision.
        // Don't queue duplicate tree scans ahead of it for the same content update.
        if(early && eventId==window && kind==AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                && !micPending && gate.pending()!=NONE && checkAt>0 && checkAt-now<=65){
            merged++;
            if(now>=checkAt){main.removeCallbacks(verify);confirm();}
            return;
        }
        boolean changed=false;
        if(kind==AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED){
            AccessibilityNodeInfo source=event.getSource();
            if(!google(source,eventId))noSource++;
            else if(QUERY.equals(source.getViewIdResourceName())){changed=true;textEvents++;}
        }
        AccessibilityNodeInfo root=getRootInActiveWindow(0);
        if(!google(root,eventId)){misses++;return;}
        windows++;
        boolean fresh=(micPending && now-lastMic<VoiceGate.MAX_TIME);
        if(fresh || window!=eventId) {
            begin(now,eventId,false);
            wasEmpty=true;
        }
        // Most events are from the opening animation, with no query yet.
        AccessibilityNodeInfo n=named(root,"user_query");
        if(n==null){
            wasEmpty=true;
            if(gate.pending()!=NONE){
                if(named(root,"keyboard_input")!=null)cancel();
                else gone(now);
            }
            return;
        }
        if(!eligible(n,eventId) || named(root,"keyboard_input")!=null){
            wasEmpty=true;cancel();return;
        }
        fields++;
        CharSequence text=currentText(n);
        boolean empty=text==null || text.length()==0;
        if(empty)emptyCount++;
        int action=empty?NONE:VoiceCommands.parse(text);
        if((gate.done() || !gate.live(now,eventId)) &&
                ((wasEmpty && now-lastStart>1500) || (changed && now-lastSeen>2000))) {
            revived++;
            begin(now,eventId,false);
        }
        if(newQuery){newQuery=false;AudioControl.hush();}
        wasEmpty=empty;
        lastSeen=now;
        if(gate.done() || !gate.live(now,eventId))return;
        if(action!=NONE && gate.pending()!=action){
            commands++;
            eventLag=now-event.getEventTime();
            firstScan=SystemClock.uptimeMillis()-now;
        }
        if(gate.pending()!=NONE && action!=gate.pending()){
            rejected++;
            if(selective && action==NONE){cancel();return;}
        }
        gate.sample(now,eventId,action,action!=NONE && (!early || action==Protocol.TOGGLE) && resultVisible(root));
        checkInput(now,text,false);
        schedule(now);
    }
    private void confirm(){
        checkAt=0;
        if(selective)return;
        try {
            long now=SystemClock.uptimeMillis();
            if(active!=this || !gate.live(now,window) || gate.pending()==NONE || AudioControl.pairing
                    || (screen!=null && screen.recording())){cancel();return;}
            checks++;
            verifyLag=gate.stableFor(now);
            AccessibilityNodeInfo root=getRootInActiveWindow(0);
            if(!google(root,window)){
                if(root!=null && GOOGLE.contentEquals(root.getPackageName()==null?"":root.getPackageName()))cancel();
                else gone(now);
                return;
            }
            if(named(root,"keyboard_input")!=null){cancel();return;}
            AccessibilityNodeInfo n=named(root,"user_query");
            if(n==null || !n.refresh()){gone(now);return;}
            if(!eligible(n,window)){cancel();return;}
            CharSequence text=currentText(n);
            int reread=VoiceCommands.parse(text);
            if(reread!=gate.pending()){
                rejected++;
                if(reread!=NONE)commands++;
            }
            if(early && reread==gate.pending())now=SystemClock.uptimeMillis();
            gate.sample(now,window,reread,reread!=NONE && (!early || reread==Protocol.TOGGLE) && resultVisible(root));
            checkInput(now,text,true);
            if(gate.delay(now)!=0){schedule(now);return;}
            finalScan=gate.stableFor(SystemClock.uptimeMillis())-verifyLag;
            int action=gate.take(now,window,reread);
            if(action!=NONE)dispatch(action,root,n);
        } catch(RuntimeException gone){errors++;cancel();}
    }
    private void observeClose(int id){
        // Diagnostic only. No delayed key, attempt, or second dismiss.
        main.postDelayed(()->{
            if(active!=this || window!=id || !gate.done())return;
            try{
                AccessibilityNodeInfo current=getRootInActiveWindow(0);
                if(google(current,id) && named(current,"user_query")!=null)remaining++;
                else notVisible++;
            }catch(RuntimeException ignored){}
        },380);
    }
    private void closeGoogle(int action,AccessibilityNodeInfo root,AccessibilityNodeInfo field){
        closeDelay=gate.stableFor(SystemClock.uptimeMillis());
        if(root==null){plateState="closed";return;}
        if(!early){plateState="off";return;}
        plateState="changed";
        if(active!=this || !google(root,window) || !gate.done())return;
        // confirm() just refreshed the exact non-editable user_query of this Google window.
        // Avoid doing another tree search while the Assistant response is starting.
        boolean voiceUi=google(field,window) && QUERY.equals(field.getViewIdResourceName());
        if(!voiceUi){skipped++;plateState="noPlate";return;}
        if(root.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_DISMISS)){
            if(root.performAction(AccessibilityNodeInfo.ACTION_DISMISS)){
                dismissed++;plateState="dismiss";observeClose(window);return;
            }
            skipped++;plateState="declined";return;
        }
        // Never queue Back. Check the same query, active system window and input focus immediately.
        long checkStart=SystemClock.uptimeMillis();
        AccessibilityNodeInfo current=getRootInActiveWindow(0);
        if(!google(current,window) || !field.refresh() || !google(field,window) ||
                !field.isVisibleToUser() || field.isPassword() || field.isEditable() ||
                field.isAccessibilityDataSensitive() || !QUERY.equals(field.getViewIdResourceName())){
            skipped++;return;
        }
        CharSequence finalText=currentText(field);
        if(composing(finalText)){skipped++;plateState="editing";return;}
        int verified=VoiceCommands.parse(finalText);
        AccessibilityWindowInfo w=field.getWindow();
        if(w==null){skipped++;plateState="noWindow";return;}
        long now=SystemClock.uptimeMillis();
        closeDelay=gate.stableFor(now);
        if(!PlateGuard.allow(action,verified,window,w.getId(),voiceUi,w.isActive(),w.isFocused(),
                w.getType()==AccessibilityWindowInfo.TYPE_SYSTEM,now-checkStart,closeDelay)){
            skipped++;plateState="guard"+w.getType()+"-"+(w.isActive()?1:0)+(w.isFocused()?1:0)+"-"+(now-checkStart);return;
        }
        if(performGlobalAction(GLOBAL_ACTION_BACK)){
            back++;plateState="back";observeClose(window);
        }else {skipped++;plateState="backDenied";}
    }
    private void dispatch(int action,AccessibilityNodeInfo root,AccessibilityNodeInfo field){
        requests++;
        main.removeCallbacks(verify);checkAt=0;
        try{closeGoogle(action,root,field);}catch(RuntimeException ignored){skipped++;plateState="lost";}
        route(action);
    }
    private void route(int action){
        AudioControl.requestVoice(this,action,result->{
            lastResult=result;
            if(result==Protocol.CHANGED || result==Protocol.CHANGED+1)ok++;
            if(screen!=null)screen.voiceResult(result);
        });
    }
}