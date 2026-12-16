package vn.cuong.doiloa;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;

public final class MainActivity extends Activity {
    private static final int INK=0xff0a1821, WHITE=0xfff4f8ff, SUB=0xffa6bbcd, DIM=0xff859cb1;
    private static final int MINT=Glyph.MINT, PURPLE=Glyph.PURPLE, WARM=0xffffd08a;
    private static final int TILE=0xff162538, BORDER=0xff25364a;
    private static final String[] NAMES={"Loa TV","Loa ngoài","Đổi qua lại"};
    private static final String TIP="Nhấn OK để chọn. Dùng phím mũi tên để di chuyển.";
    private final TextView[] values=new TextView[3], names=new TextView[3];
    private final FrameLayout[] rows=new FrameLayout[3];
    private TextView source,routeCaption,connection,hint,accessState,switchText,soundText,eyebrow,footerIcon;
    private FrameLayout hero, sound, voice;
    private TextView voiceText,voiceBadge,soundBadge;
    private SwitchView voiceSwitch;
    private SoundScene scene;
    private Buttons buttons;
    private float unit;
    private int capturing=-1, output=-1, swallowed=-1, requestNumber;
    private boolean running,setupNeeded,inspecting;
    private boolean waiting=true; // First onResume requests a passive status check.
    private int px(float d){return Math.round(unit*d);}
    private int accent(){return output==Protocol.OPTICAL?PURPLE:MINT;}
    private GradientDrawable box(int fill,int radius,int stroke,float width){
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(px(radius));
        if(width>0) shape.setStroke(Math.max(1,px(width)),stroke);
        return shape;
    }
    private <T extends View> T put(FrameLayout parent,T child,int x,int y,int w,int h){
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(px(w),px(h));
        lp.leftMargin=px(x);lp.topMargin=px(y);
        parent.addView(child,lp);
        return child;
    }
    private TextView text(String s,float size,int tint,boolean medium,int align){
        TextView t=new TextView(this);
        t.setText(s);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,unit*size);
        t.setTextColor(tint);
        t.setTypeface(Typeface.create(medium?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        t.setGravity(align|Gravity.CENTER_VERTICAL);
        t.setIncludeFontPadding(false);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return t;
    }
    private TextView center(String s,float size,int tint,boolean medium) {
        return text(s,size,tint,medium,Gravity.CENTER);
    }
    private void icon(TextView v,int kind,int tint,int size,int gap){
        v.setCompoundDrawables(new Glyph(kind,tint,px(size)),null,null,null);
        v.setCompoundDrawablePadding(px(gap));
    }
    private void action(View v,View.OnClickListener onClick,Runnable paint,String help) {
        v.setId(View.generateViewId());
        v.setFocusable(true);
        v.setClickable(true);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        v.setSoundEffectsEnabled(false);
        v.setOnClickListener(onClick);
        v.setOnFocusChangeListener((item,focus)->{
            paint.run();
            float scale=focus?1.018f:1;
            item.animate().scaleX(scale).scaleY(scale).setDuration(130).start();
            if(focus && !recording()) showHint(item==switchText && output<0 && !waiting?advice():help,SUB);
        });
    }
    private final class SwitchView extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean on,focused;
        SwitchView(){super(MainActivity.this);}
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight(),r=h/2;
            p.setColor(on?(focused?0xff116b5e:MINT):(focused?0xff61778a:0xff52667a));
            c.drawRoundRect(0,0,w,h,r,r,p);
            p.setColor(on&&!focused?0xff0c302f:WHITE);
            c.drawCircle(on?w-r:r,r,r-px(3),p);
        }
    }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        NoticeReader.defaults(this);
        buttons=new Buttons(this);
        getWindow().setBackgroundDrawableResource(android.R.color.black);
        if(android.os.Build.VERSION.SDK_INT>=30){
            Rect bounds=getWindowManager().getCurrentWindowMetrics().getBounds();
            unit=Math.min(bounds.width()/960f,bounds.height()/540f);
        }else{
            android.util.DisplayMetrics display=getResources().getDisplayMetrics();
            unit=Math.min(display.widthPixels/960f,display.heightPixels/540f);
        }
        FrameLayout root=new FrameLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff0d2130,0xff08121f,0xff060e1a}));
        FrameLayout page=new FrameLayout(this);
        page.setClipChildren(false);
        root.addView(page,new FrameLayout.LayoutParams(px(960),px(540),Gravity.CENTER));
        ImageView logo=put(page,new ImageView(this),44,24,47,47);
        logo.setImageResource(R.drawable.icon);
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        put(page,text(getString(R.string.app),26,WHITE,true,Gravity.START),103,22,286,48);
        accessState=put(page,center("Trợ năng",14,WHITE,true),413,27,244,40);
        connection=put(page,center("ADB nội bộ",14,WHITE,true),669,27,247,40);
        action(accessState,v->accessOptions(),this::paintStatus,"Kích hoạt Trợ năng hoặc mở cài đặt của TV để quản lý quyền.");
        action(connection,v->showSetup(),this::paintStatus,"Quản lý kết nối ADB và khóa của TV này.");

        hero=put(page,new FrameLayout(this),44,91,404,369);
        hero.setClipChildren(false);
        scene=put(hero,new SoundScene(this),9,13,386,163);
        eyebrow=put(hero,center("ĐẦU RA ÂM THANH",11,MINT,true),16,184,372,22);
        eyebrow.setLetterSpacing(.15f);
        source=put(hero,center("Đang kiểm tra…",32,WHITE,true),14,207,376,43);
        source.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        routeCaption=put(hero,center("",14,SUB,false),14,250,376,24);
        switchText=put(hero,center("Vui lòng chờ…",17,INK,true),24,292,356,53);
        action(switchText,v->{
            if(AudioControl.pairing){LocalAudio.cancelPrompt();return;}
            if(running || waiting)return;
            if(setupNeeded)showSetup();
            else if(output<0 || !LocalAudio.controlReady)showDeviceInfo();
            else change(Protocol.TOGGLE);
        },this::paintHero,"Đổi đầu ra giữa loa TV và cổng quang.");

        FrameLayout keys=put(page,new FrameLayout(this),470,91,446,262);
        keys.setClipChildren(false);
        keys.setBackground(box(0xff101f30,22,0xff233649,.8f));
        put(keys,text("Phím remote",20,WHITE,true,Gravity.START),22,8,240,42);
        TextView edit=put(keys,text("Chọn để gán",13,SUB,false,Gravity.END),265,10,158,40);
        edit.setCompoundDrawables(null,null,new Glyph(Glyph.EDIT,SUB,px(15)),null);
        edit.setCompoundDrawablePadding(px(6));
        int y=56;
        for(int action:Buttons.ACTIONS) {
            FrameLayout row=rows[action]=put(keys,new FrameLayout(this),12,y,422,60);
            names[action]=put(row,text(NAMES[action],17,WHITE,true,Gravity.START),14,0,222,60);
            values[action]=put(row,center("",14,WHITE,true),251,13,157,34);
            action(row,v->beginCapture(action),()->paintRow(action),"Gán hoặc bỏ phím cho “"+NAMES[action]+"”.");
            y+=65;
        }
        sound=put(page,new FrameLayout(this),470,369,215,91);
        soundText=put(sound,text("Thông báo",17,WHITE,true,Gravity.START),17,12,181,36);
        soundBadge=put(sound,text("",13,SUB,false,Gravity.START),17,45,182,30);
        action(sound,v->new FeedbackPanel().show(),this::paintSound,
                "Chọn cách hiển thị, âm báo và giọng đọc tiếng Việt.");
        voice=put(page,new FrameLayout(this),700,369,216,91);
        voiceText=put(voice,text("Giọng nói",17,WHITE,true,Gravity.START),17,12,136,36);
        voiceSwitch=put(voice,new SwitchView(),158,20,41,21);
        voiceBadge=put(voice,text("",13,SUB,false,Gravity.START),17,45,184,30);
        action(voice,v->toggleVoice(),this::paintVoice,VoiceService.supportsVoice()
                ?"Bật hoặc tắt lệnh đổi loa từ nút micro Google.":VOICE_LIMIT);
        footerIcon=put(page,center("OK",12,SUB,true),44,487,35,23);
        footerIcon.setBackground(box(0x05ffffff,6,0xff587084,1));
        hint=put(page,text(TIP,13.5f,SUB,false,Gravity.START),91,476,747,45);
        hint.setSingleLine(false);hint.setMaxLines(2);
        put(page,text("4.0 P3",12,DIM,false,Gravity.END),841,478,75,41);
        switchText.setNextFocusUpId(accessState.getId());
        switchText.setNextFocusRightId(rows[Protocol.TOGGLE].getId());
        accessState.setNextFocusLeftId(switchText.getId());
        accessState.setNextFocusRightId(connection.getId());
        connection.setNextFocusLeftId(accessState.getId());
        accessState.setNextFocusDownId(rows[Protocol.TOGGLE].getId());
        connection.setNextFocusDownId(rows[Protocol.TOGGLE].getId());
        int last=accessState.getId();
        for(int code:Buttons.ACTIONS){
            rows[code].setNextFocusLeftId(switchText.getId());
            rows[code].setNextFocusUpId(last);
            last=rows[code].getId();
        }
        sound.setNextFocusUpId(last);
        sound.setNextFocusLeftId(switchText.getId());
        sound.setNextFocusRightId(voice.getId());
        voice.setNextFocusLeftId(sound.getId());
        voice.setNextFocusUpId(last);
        rows[Protocol.OPTICAL].setNextFocusDownId(sound.getId());
        setContentView(root);
        paintStatus();paintHero();paintSound();updateButtons();
        switchText.requestFocus();
    }

    private AccessPanel accessPanel;
    private volatile boolean accessRequested;
    private boolean activating;

    private void openAccessSettings(){
        try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        catch(android.content.ActivityNotFoundException | SecurityException e){
            showHint("Mở Cài đặt › Hệ thống › Trợ năng › Audio Switch.",WARM);
        }
    }
    private void accessOptions(){
        if(!resumed || running || recording() || AudioControl.pairing || accessPanel!=null)return;
        if(VoiceService.connected()){openAccessSettings();return;}
        if(android.os.Build.VERSION.SDK_INT!=34 || android.os.Process.myUid()>=100000){
            new AlertDialog.Builder(this).setTitle("Bật Trợ năng trên TV")
                .setMessage("Chọn Mở cài đặt, tìm Audio Switch trong mục Trợ năng rồi bật dịch vụ. Sau đó nhấn Quay lại để kiểm tra trạng thái.")
                .setNegativeButton("Đóng",null).setPositiveButton("Mở cài đặt",(d,w)->openAccessSettings()).show();
            return;
        }
        if(waiting){showHint("Đang kiểm tra kết nối TV. Vui lòng chờ.",WARM);return;}
        if(!adbStatus().ready){
            new AlertDialog.Builder(this).setTitle("Thiết lập Trợ năng")
                .setMessage("Cần kết nối ADB nội bộ để thiết lập bằng remote.\n\n"+advice())
                .setNegativeButton("Mở cài đặt",(d,w)->openAccessSettings())
                .setPositiveButton("Kết nối ADB",(d,w)->showSetup()).show();
            return;
        }
        if(!LocalAudio.controlReady){
            showDeviceInfo("Cần xác minh loa trước khi thiết lập Trợ năng");
            return;
        }
        if(accessStatus()!=ConnectionStatus.DISABLED){openAccessSettings();return;}
        accessPanel=new AccessPanel();
        accessPanel.show();
    }

    /** Only this foreground dialog can start setup. Back, Home and repeated OK never grant consent. */
    private final class AccessPanel extends android.app.Dialog {
        AccessPanel(){
            super(MainActivity.this,android.R.style.Theme_Material_Dialog_NoActionBar);
            requestWindowFeature(Window.FEATURE_NO_TITLE);
            Window window=getWindow();
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            window.setDimAmount(.72f);
            FrameLayout p=new FrameLayout(MainActivity.this);
            p.setBackground(box(0xff101c2b,24,0xff314457,1));
            line(p,"TRỢ NĂNG    /    AUDIO SWITCH",19,12,MINT,25);
            line(p,"Kích hoạt Trợ năng?",47,24,WHITE,39);
            line(p,"Audio Switch nhận phím remote đã gán và hiển thị thông báo. Khi bật lệnh giọng nói, app đọc câu lệnh trên màn hình Google để đổi loa.",95,16,WHITE,67);
            line(p,"Nếu bạn đồng ý, ADB nội bộ sẽ cho phép cài đặt bị hạn chế nếu cần và bật Trợ năng riêng cho Audio Switch trên TV này.",166,16,SUB,68);
            line(p,"Bạn có thể tắt bất cứ lúc nào trong Cài đặt › Trợ năng › Audio Switch.",237,14,WARM,35);
            TextView cancel=choice(p,"Hủy",26,111,this::dismiss);
            TextView manual=choice(p,"Mở cài đặt",149,159,()->{dismiss();openAccessSettings();});
            TextView confirm=choice(p,"Đồng ý kích hoạt",320,238,()->{
                if(!resumed || !isShowing() || !getWindow().getDecorView().hasWindowFocus())return;
                dismiss();
                activateAccess();
            });
            cancel.setNextFocusRightId(manual.getId());
            manual.setNextFocusLeftId(cancel.getId());
            manual.setNextFocusRightId(confirm.getId());
            confirm.setNextFocusLeftId(manual.getId());
            setContentView(p,new ViewGroup.LayoutParams(px(584),px(352)));
            window.setLayout(px(584),px(352));
            setOnShowListener(d->cancel.requestFocus());
            setOnDismissListener(d->{if(accessPanel==this)accessPanel=null;});
        }
        private void line(FrameLayout p,String s,int y,int size,int color,int height){
            TextView label=put(p,text(s,size,color,y<90,Gravity.START),26,y,532,height);
            label.setSingleLine(false);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        }
        private TextView choice(FrameLayout p,String title,int x,int w,Runnable click){
            TextView v=put(p,center(title,16,WHITE,true),x,282,w,46);
            v.setId(View.generateViewId());
            v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            v.setFilterTouchesWhenObscured(true);
            v.setFocusable(true);
            v.setBackground(box(0xff203148,12,BORDER,1));
            v.setOnFocusChangeListener((item,f)->{
                v.setBackground(box(f?MINT:0xff203148,12,BORDER,1));
                v.setTextColor(f?INK:WHITE);
            });
            v.setOnClickListener(item->click.run());
            return v;
        }
    }
    private void activateAccess(){
        if(!resumed || running || waiting || !adbStatus().ready || !LocalAudio.controlReady
                || VoiceService.connected() || accessStatus()!=ConnectionStatus.DISABLED)return;
        activating=running=accessRequested=true;
        int request=++requestNumber;
        paintStatus();
        showHint("Đang chờ TV kết nối Trợ năng cho Audio Switch…",WARM);
        AudioControl.activateAccess(new AccessSetup.Owner(){
            public boolean present(){return accessRequested;}
            public boolean connected(){return VoiceService.connected();}
        },result->{
            activating=running=accessRequested=false;
            if(isFinishing() || isDestroyed() || !resumed)return;
            if(requestNumber!=request){refreshRoute();return;}
            paintStatus();
            if(VoiceService.connected()){
                showHint("Trợ năng đã hoạt động. Bạn có thể gán phím remote hoặc dùng micro Google.",MINT);
                return;
            }
            if(result==AccessSetup.Result.LINK){
                showHint("Mất kết nối. Chọn ADB nội bộ để kiểm tra lại.",WARM);
                refreshRoute();
                return;
            }
            String reason=result==AccessSetup.Result.UNCERTAIN
                ?"Kết nối bị gián đoạn. Hãy kiểm tra quyền của Audio Switch trong cài đặt TV."
                :"TV chưa kết nối được Trợ năng. Chọn Audio Switch trong cài đặt Trợ năng để kiểm tra.";
            showHint(reason,WARM);
            new AlertDialog.Builder(this).setTitle("Chưa kích hoạt Trợ năng")
                .setMessage(reason).setNegativeButton("Đóng",null)
                .setPositiveButton("Mở cài đặt",(d,w)->openAccessSettings()).show();
        });
    }

    private int linkResult=Protocol.UNKNOWN;
    private long unboundSince=-1;
    private boolean resumed,probing;
    private final Runnable accessTimeout=this::paintStatus;
    private final Runnable poll=this::probeWhileVisible;

    private ConnectionStatus accessStatus(){
        accessState.removeCallbacks(accessTimeout);
        boolean bound=VoiceService.connected(), enabled=false;
        if(!bound){
            try{
                String list=Settings.Secure.getString(getContentResolver(),Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
                android.content.ComponentName own=new android.content.ComponentName(this,VoiceService.class);
                if(list!=null)for(String name:list.split(":")){
                    if(own.equals(android.content.ComponentName.unflattenFromString(name))){enabled=true;break;}
                }
            }catch(SecurityException unavailable){return ConnectionStatus.UNVERIFIED;}
        }
        long now=android.os.SystemClock.uptimeMillis();
        if(bound || !enabled)unboundSince=-1;
        else if(unboundSince<0)unboundSince=now;
        long elapsed=unboundSince<0?0:now-unboundSince;
        ConnectionStatus status=ConnectionStatus.accessibility(bound,enabled,elapsed);
        if(resumed && status.pending())accessState.postDelayed(accessTimeout,Math.max(1,6000-elapsed));
        return status;
    }
    private ConnectionStatus adbStatus(){
        return ConnectionStatus.adb(AudioControl.pairing,waiting,linkResult);
    }
    private void paintStatus(){
        chip(accessState,"Trợ năng",activating?ConnectionStatus.CONNECTING:accessStatus());
        chip(connection,"ADB nội bộ",adbStatus());
        paintVoice();
    }
    private void chip(TextView t,String title,ConnectionStatus state){
        boolean focus=t.isFocused();
        int shade=state.ready?MINT:state.pending()?WARM:0xffffa6a1;
        int deep=state.ready?0xff126a5d:state.pending()?0xff855519:0xff9d352e;
        int bg=state.ready?0xff102f32:state.pending()?0xff362d21:0xff332330;
        String label=title+"  ·  "+state.label;
        android.text.SpannableString span=new android.text.SpannableString(label);
        span.setSpan(new android.text.style.ForegroundColorSpan(focus?deep:shade),
                label.length()-state.label.length(),label.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        t.setText(span);
        t.setTextColor(focus?INK:WHITE);
        t.setBackground(box(focus?WHITE:bg,21,focus?WHITE:(shade&0x00ffffff)|0x44000000,.8f));
        t.setContentDescription(title+", "+state.label);
    }
    // Foreground checks never request pairing. A bound service has independent status recovery.
    void recovered(int result){
        if(resumed && !isFinishing() && !isDestroyed() && !waiting && !running && !inspecting
                && !recording() && !AudioControl.pairing && hasWindowFocus()){
            requestNumber++;
            display(result);
        }
    }
    private void scheduleProbe(){
        connection.removeCallbacks(poll);
        if(resumed)connection.postDelayed(poll,linkResult==Protocol.OFFLINE?5000:12000);
    }
    private void probeWhileVisible(){
        if(!resumed)return;
        if(AudioControl.pairing || waiting || running || probing || inspecting || recording() || !hasWindowFocus()){
            scheduleProbe();return;
        }
        int request=requestNumber;
        probing=true;
        AudioControl.probe(result->{
            probing=false;
            if(!resumed)return;
            if(request==requestNumber && hasWindowFocus() && !inspecting && !AudioControl.pairing && !running && result!=Protocol.BUSY){
                if(result==Protocol.LINK_READY){
                    if(setupNeeded || Protocol.retryable(linkResult) || (output<0 && LocalAudio.controlReady)
                            || (output>=0 && !LocalAudio.controlReady)){refreshRoute();return;}
                    // A socket probe must never erase a specific routing diagnosis.
                }else if(result!=linkResult){
                    if(result==Protocol.PAIR && (linkResult==Protocol.NOT_SAVED || linkResult==Protocol.CONFIRM_LOST)){
                        scheduleProbe();return;
                    }
                    display(result);return;
                }
                paintStatus();
            }
            scheduleProbe();
        });
    }
    private void paintHero() {
        boolean tv=output!=Protocol.OPTICAL;
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{tv?0xff123441:0xff242b49,tv?0xff122735:0xff19243c,0xff111e30});
        bg.setCornerRadius(px(23));
        bg.setStroke(Math.max(1,px(.7f)),tv?0xff295060:0xff3c4263);
        hero.setBackground(bg);
        eyebrow.setTextColor(setupNeeded?WARM:accent());
        boolean focus=switchText.isFocused();
        switchText.setTextColor(focus?INK:WHITE);
        switchText.setBackground(box(focus?accent():0xff25374b,14,focus?0xafffffff:0xff36495f,1));
        switchText.setContentDescription(switchText.getText());
    }
    private void option(FrameLayout tile,TextView label,TextView sub,int symbol,boolean on,String note){
        boolean f=tile.isFocused();
        tile.setBackground(box(f?WHITE:0xff142438,18,f?WHITE:BORDER,1));
        label.setTextColor(f?INK:WHITE);
        label.setCompoundDrawables(new Glyph(symbol,f?INK:on?MINT:DIM,px(21)),null,
                new Glyph(Glyph.NEXT,f?INK:SUB,px(16)),null);
        label.setCompoundDrawablePadding(px(9));
        sub.setText(note);
        sub.setTextColor(f?0xff315264:on?SUB:DIM);
        tile.setContentDescription(label.getText()+", "+note);
    }
    private void paintVoice(){
        boolean on=VoiceService.enabled(this),focused=voice.isFocused();
        String detail=!VoiceService.supportsVoice()?"Cần Android 13+":!on?"Tắt":!VoiceService.connected()?"Bật · Cần Trợ năng":
                !adbStatus().ready?"Bật · Chờ ADB":!LocalAudio.controlReady?"Bật · Chờ đầu ra":"Bật · Micro Google";
        voice.setBackground(box(focused?WHITE:0xff142438,18,focused?WHITE:BORDER,1));
        voiceText.setTextColor(focused?INK:WHITE);
        icon(voiceText,Glyph.MIC,focused?INK:on?MINT:DIM,21,9);
        voiceBadge.setText(detail);
        voiceBadge.setTextColor(focused?0xff315264:on?SUB:DIM);
        voiceSwitch.setVisibility(VoiceService.supportsVoice()?View.VISIBLE:View.GONE);
        voiceSwitch.on=on;
        voiceSwitch.focused=focused;
        voiceSwitch.invalidate();
        voice.setContentDescription("Lệnh giọng nói, "+detail);
    }
    private static final String VOICE_LIMIT="Lệnh qua micro Google cần Android 13 trở lên. Phím remote và Đọc thông báo vẫn dùng được khi TV hỗ trợ đổi loa.";
    private void toggleVoice(){
        if(!VoiceService.supportsVoice()){showHint(VOICE_LIMIT,WARM);return;}
        boolean on=!VoiceService.enabled(this);
        VoiceService.enable(this,on);
        paintVoice();
        if(!on)showHint("Đã tắt lệnh nói. Phím remote và phần đọc thông báo vẫn hoạt động độc lập.",SUB);
        else if(!VoiceService.connected())showHint("Đã bật lệnh nói. Chọn Trợ năng ở phía trên để cho phép "+getString(R.string.app)+".",WARM);
        else if(!adbStatus().ready)showHint("Đã bật lệnh nói. Kiểm tra kết nối ADB nội bộ để dùng micro.",WARM);
        else if(!LocalAudio.controlReady)showHint("Cần xác minh đầu ra trước khi dùng lệnh nói.",WARM);
        else showHint("Đã bật lệnh nói. Bấm micro Google rồi nói “Loa TV”, “Loa ngoài” hoặc “Đổi loa”.",MINT);
    }
    private void paintSound() {
        boolean show=NoticeReader.visible(this),tone=Chime.enabled(this),read=NoticeReader.enabled(this);
        String note=show?"Hiển thị":"";
        if(tone)note+=(note.isEmpty()?"Âm báo":" · âm báo");
        if(read)note+=(note.isEmpty()?"Đọc":" · đọc");
        option(sound,soundText,soundBadge,tone||read?Glyph.SOUND:Glyph.MUTE,show||tone||read,
            note.isEmpty()?"Đã tắt":note);
    }
    /** Three independent preferences, committed as soon as the user presses OK. */
    private final class FeedbackPanel extends android.app.Dialog {
        private final String[] captions={"Hiển thị trên màn hình","Âm báo","Đọc thông báo"};
        private final FrameLayout[] row=new FrameLayout[3];
        private final TextView[] title=new TextView[3],value=new TextView[3];
        private final SwitchView[] switches=new SwitchView[3];
        private final TextView helper,done;
        private void describeReading(){
            helper.setText(isOn(2)?"Đọc tên loa sau khi xác nhận đầu ra, kể cả khi không có Internet.":
                    "Bật Đọc thông báo để nghe tên loa sau khi xác nhận đầu ra.");
        }
        FeedbackPanel(){
            super(MainActivity.this,android.R.style.Theme_Material_Dialog_NoActionBar);
            requestWindowFeature(Window.FEATURE_NO_TITLE);
            Window window=getWindow();
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            window.setDimAmount(.72f);
            FrameLayout panel=new FrameLayout(MainActivity.this);
            panel.setClipChildren(false);
            panel.setBackground(box(0xff101c2b,24,0xff314457,1));
            TextView h=put(panel,text("Thông báo",23,WHITE,true,Gravity.START),25,14,410,44);
            icon(h,Glyph.SOUND,MINT,24,11);
            for(int k=0;k<row.length;k++){
                final int i=k;
                row[i]=put(panel,new FrameLayout(MainActivity.this),22,70+i*56,456,49);
                title[i]=put(row[i],text(captions[i],16,WHITE,true,Gravity.START),16,0,307,49);
                value[i]=put(row[i],text("",14,SUB,true,Gravity.END),335,0,49,49);
                switches[i]=put(row[i],new SwitchView(),397,14,42,21);
                bind(row[i],()->set(i,!isOn(i)),()->paint(i));
                row[i].setOnKeyListener((v,key,e)->{
                    if(key!=KeyEvent.KEYCODE_DPAD_LEFT && key!=KeyEvent.KEYCODE_DPAD_RIGHT)return false;
                    if(e.getAction()==KeyEvent.ACTION_DOWN && e.getRepeatCount()==0)
                        set(i,key==KeyEvent.KEYCODE_DPAD_RIGHT);
                    return true;
                });
                if(i>0){row[i].setNextFocusUpId(row[i-1].getId());row[i-1].setNextFocusDownId(row[i].getId());}
                paint(i);
            }
            helper=put(panel,text("",13,SUB,false,Gravity.START),27,236,446,43);
            helper.setSingleLine(false);helper.setMaxLines(2);
            helper.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            done=put(panel,center("Xong",16,WHITE,true),22,288,456,44);
            bind(done,this::dismiss,this::paintDone);
            paintDone();
            row[2].setNextFocusDownId(done.getId());
            done.setNextFocusUpId(row[2].getId());
            setContentView(panel,new ViewGroup.LayoutParams(px(500),px(354)));
            window.setLayout(px(500),px(354));
            setOnShowListener(d->{row[0].requestFocus();describeReading();});
            setOnDismissListener(d->paintSound());
        }
        private void bind(View view,Runnable click,Runnable repaint){
            view.setId(View.generateViewId());
            view.setFocusable(true);
            view.setSoundEffectsEnabled(false);
            view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            view.setOnClickListener(v->click.run());
            view.setOnFocusChangeListener((v,b)->repaint.run());
        }
        private void paintDone(){
            done.setBackground(box(done.isFocused()?MINT:0xff203148,13,BORDER,1));
            done.setTextColor(done.isFocused()?INK:WHITE);
        }
        private boolean isOn(int i){
            Context c=MainActivity.this;
            return i==0?NoticeReader.visible(c):i==1?Chime.enabled(c):NoticeReader.enabled(c);
        }
        private void paint(int i){
            boolean focused=row[i].isFocused(),on=isOn(i);
            row[i].setBackground(box(focused?WHITE:0xff192a3e,12,focused?WHITE:BORDER,1));
            title[i].setTextColor(focused?INK:WHITE);
            switches[i].on=on;
            switches[i].focused=focused;
            switches[i].invalidate();
            value[i].setTextColor(focused?INK:on?MINT:SUB);
            value[i].setText(on?"Bật":"Tắt");
            row[i].setContentDescription(captions[i]+", "+value[i].getText());
        }
        private void set(int i,boolean on){
            if(isOn(i)==on)return;
            Context c=MainActivity.this;
            if(i==0)NoticeReader.prefs(c).edit().putBoolean("show",on).apply();
            if(i==1)Chime.setEnabled(c,on);
            if(i==2){
                NoticeReader.prefs(c).edit().putBoolean("read",on).apply();
                if(!on)NoticeReader.cancel();
                describeReading();
            }
            paint(i);
            paintSound();
        }
    }
    private static int buttonColor(int k) {
        switch(k) {
            case KeyEvent.KEYCODE_PROG_RED:return 0xffff6e73;
            case KeyEvent.KEYCODE_PROG_BLUE:return 0xff529aff;
            case KeyEvent.KEYCODE_PROG_YELLOW:return 0xffffd152;
            case KeyEvent.KEYCODE_PROG_GREEN:return 0xff50e499;
            default:return 0;
        }
    }
    private void paintRow(int action) {
        FrameLayout row=rows[action];
        boolean listening=action==capturing,focus=row.isFocused()||listening;
        int key=buttons.keyFor(action),hue=buttonColor(key);
        int accent=action==Protocol.OPTICAL?PURPLE:action==Protocol.TV?MINT:0xffa6c6ff;
        row.setBackground(box(listening?WARM:focus?WHITE:TILE,12,0,0));
        TextView name=names[action],value=values[action];
        name.setTextColor(focus?INK:WHITE);
        icon(name,action,focus?INK:accent,22,14);
        String label=listening?"Nhấn nút…":Buttons.label(key);
        value.setText(label);
        value.setTextColor(WHITE);
        value.setBackground(box(0xff0c1829,18,focus?0:0xff293c50,focus?0:.75f));
        value.setCompoundDrawables(null,null,null,null);
        value.setPadding(px(8),0,px(8),0);
        if(hue!=0 && !listening) {
            GradientDrawable dot=box(hue,9,0x55ffffff,.75f);
            dot.setBounds(0,0,px(12),px(12));
            int space=Math.max(px(8),(int)((px(157)-value.getPaint().measureText(label)-px(21))/2));
            value.setPadding(space,0,space,0);
            value.setCompoundDrawables(dot,null,null,null);
            value.setCompoundDrawablePadding(px(9));
        }
        row.setContentDescription(NAMES[action]+", "+label);
    }
    private void updateButtons(){for(int action:Buttons.ACTIONS)paintRow(action);}
    private void showHint(String message,int color) {
        hint.setText(message);hint.setTextColor(color);
        footerIcon.setText(recording()?"…":"OK");
    }
    void refreshService() {
        paintStatus();
        if (!recording() && !activating) showHint(VoiceService.connected() ? TIP :
                "Bật Trợ năng cho "+getString(R.string.app)+" để dùng phím tắt trong ứng dụng khác.",SUB);
    }
    private void beginCapture(int action) {
        if(running || AudioControl.pairing) return;
        capturing = action;
        updateButtons();
        showHint("Nhấn nút muốn gán. Nhấn OK để xóa hoặc Quay lại để hủy.", WARM);
    }

    boolean recording() { return capturing >= 0; }

    void acceptKey(int key) {
        if (!recording()) return;
        int action = capturing;
        capturing = -1;
        updateButtons();
        int previous = buttons.actionFor(key);
        if (previous >= 0 && previous != action) {
            new AlertDialog.Builder(this).setTitle("Chuyển nút " + Buttons.label(key) + "?")
                    .setMessage("Nút này đang dùng cho “" + NAMES[previous] + "”.")
                    .setPositiveButton("Chuyển sang “" + NAMES[action] + "”", (d, w) -> assign(action, key))
                    .setNegativeButton("Hủy", (d, w) -> refreshService())
                    .setOnCancelListener(d -> refreshService()).show();
        } else {
            assign(action, key);
        }
    }

    private void assign(int action, int key) {
        buttons.assign(action, key);
        updateButtons();
        if (key == KeyEvent.KEYCODE_UNKNOWN) showHint("Đã bỏ gán nút cho “" + NAMES[action] + "”.", MINT);
        else if (!VoiceService.connected()) refreshService();
        else showHint("Đã gán " + Buttons.label(key) + " cho “" + NAMES[action] + "”.", MINT);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        int key = event.getKeyCode();
        if (key == swallowed) {
            if (event.getAction() == KeyEvent.ACTION_UP) swallowed = -1;
            return true;
        }
        if (!recording()) return super.dispatchKeyEvent(event);
        if (event.getAction() != KeyEvent.ACTION_DOWN || event.getRepeatCount() > 0) return true;
        swallowed = key;
        if (key == KeyEvent.KEYCODE_BACK || key == KeyEvent.KEYCODE_ESCAPE) {
            capturing = -1;
            updateButtons();
            refreshService();
        } else if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER) {
            acceptKey(KeyEvent.KEYCODE_UNKNOWN);
        } else if (Buttons.canMap(key)) {
            acceptKey(key);
        } else {
            showHint("Phím này dành cho hệ thống. Chọn phím khác hoặc nhấn Quay lại.", WARM);
        }
        return true;
    }

    private String deviceName(){
        return android.os.Build.MODEL+" ("+android.os.Build.DEVICE+") · Android "
                +android.os.Build.VERSION.RELEASE+" · API "+android.os.Build.VERSION.SDK_INT;
    }

    private String advice(){
        switch(linkResult){
            case Protocol.NEED_OPTICAL:
                return "Đã nhận loa TV. Nếu TV có cổng quang, chọn S/PDIF trong cài đặt âm thanh, rồi trở lại đây để xác minh lần đầu.";
            case Protocol.NEED_TV:
                return "Đã xác minh S/PDIF. Chọn Loa TV trong cài đặt âm thanh của TV rồi trở lại Audio Switch để kiểm tra loa TV.";
            case Protocol.NO_HAL_ROUTE:
                return "ADB đã kết nối. Chưa đọc được đường phát từ TV. Hãy phát âm thanh qua Loa TV hoặc S/PDIF rồi kiểm tra lại.";
            case Protocol.API_MISSING:
                return "Hệ thống thiếu hoặc từ chối giao diện điều khiển âm thanh cần thiết. App chưa thể đổi loa trên bản hệ thống này.";
            case Protocol.ROUTE_UNVERIFIED:
                return "Chưa xác nhận được đường âm thanh. Kiểm tra đầu ra là Loa TV hoặc S/PDIF, bỏ tắt tiếng rồi kiểm tra lại.";
            case Protocol.NOT_SAVED:
                return "TV đã cho phép một lần nhưng lần kết nối tiếp theo cần xác nhận lại. Nếu tin cậy và mã trùng, chọn “Luôn cho phép” khi kết nối.";
            case Protocol.CONFIRM_LOST:
                return "TV chưa xác nhận hoặc đã đóng yêu cầu. Chọn Kết nối ADB để thử lại và đối chiếu mã khóa.";
            case Protocol.UNSUPPORTED_ADB:
                return "Cổng 5555 không trả về phiên ADB có xác thực mà app hỗ trợ. Kiểm tra chế độ gỡ lỗi của TV.";
            case Protocol.AUDIO_PENDING:
                return "Đã xác thực ADB nhưng chưa nhận đủ kết quả âm thanh. Kiểm tra lại đầu ra trước khi đổi loa.";
            case Protocol.OFFLINE:
                return "Không kết nối được ADB trên TV. App cần ADB có xác thực ở cổng 5555. Chế độ chỉ ghép đôi bằng mã Wi-Fi chưa dùng được.";
            case Protocol.KEY_ERROR:
                return "Không đọc được khóa của ứng dụng. Hãy mở lại app và thử kết nối lại.";
            case Protocol.PAIR:
                return "Chọn Kết nối ADB và đối chiếu mã khóa. Cần “Luôn cho phép” để dùng cho những lần sau.";
            default:
                if(output>=0)return "Đã xác minh đầu ra hiện tại. Bạn có thể đổi giữa loa TV và cổng quang.";
                return "Chưa nhận được kết quả kiểm tra âm thanh. Chọn Kiểm tra lại.";
        }
    }

    private String routeSummary(){
        if(!adbStatus().ready)return "Chờ ADB";
        if(linkResult==Protocol.NEED_OPTICAL)return "Đã nhận loa TV · Cần thử S/PDIF";
        if(linkResult==Protocol.NEED_TV)return "Đã nhận S/PDIF · Cần thử loa TV";
        if(output==Protocol.TV && LocalAudio.controlReady)return "Loa TV · Sẵn sàng";
        if(output==Protocol.OPTICAL && LocalAudio.controlReady)return "S/PDIF · Sẵn sàng";
        if(linkResult==Protocol.API_MISSING)return "Thiếu giao diện điều khiển";
        return "Chưa xác minh";
    }
    private void showDeviceInfo(){showDeviceInfo("Thông tin TV");}
    private void showDeviceInfo(String title){
        new AlertDialog.Builder(this).setTitle(title)
            .setMessage(deviceName()+"\nADB nội bộ · "+adbStatus().label+"\nÂm thanh · "+routeSummary()
                    +"\nTrợ năng · "+accessStatus().label+"\n\nMã "+linkResult+"  ·  "+advice())
            .setNegativeButton("Đóng",null)
            .setPositiveButton("Kiểm tra lại",(d,w)->refreshRoute()).show();
    }
    private void confirmForget(){
        new AlertDialog.Builder(this)
            .setTitle("Xóa khóa ADB của Audio Switch?")
            .setMessage("Ứng dụng sẽ mất kết nối. Muốn dùng lại, bạn phải xác nhận khóa mới trên TV.")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xóa khóa",(d,w)->{
                if(!resumed || running || AudioControl.pairing)return;
                requestNumber++;
                running=true;
                AudioControl.forget(result->{
                    running=false;
                    if(resumed){
                        if(result==Protocol.BUSY)refreshRoute();else display(result);
                    }
                });
            }).show();
    }
    private void showSetup() {
        if (!resumed || running || inspecting || AudioControl.pairing) return;
        inspecting=true;
        showHint("Đang kiểm tra khóa riêng của "+getString(R.string.app)+"…", SUB);
        AudioControl.inspect(fp -> {
            inspecting=false;
            if (isDestroyed() || isFinishing() || VoiceService.screen != this) return;
            refreshService();
            if (fp.isEmpty()) {
                display(Protocol.KEY_ERROR);
                new AlertDialog.Builder(this).setTitle("Không kiểm tra được khóa ADB")
                    .setMessage("Hãy thử lại. Nếu lỗi lặp lại, bạn có thể xóa khóa của app và xác nhận khóa mới.")
                    .setNegativeButton("Đóng",null)
                    .setNeutralButton("Xóa khóa",(d,w)->confirmForget())
                    .setPositiveButton("Thử lại",(d,w)->showSetup()).show();
                return;
            }
            AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                    .setTitle("Kết nối ADB nội bộ")
                    .setMessage(deviceName()+"\n\nADB có quyền điều khiển hệ thống. App kết nối TV này để đổi loa"
                        +(VoiceService.supportsVoice()?" và xác nhận lệnh Google.":".")
                        +(android.os.Build.VERSION.SDK_INT==34 && android.os.Process.myUid()<100000
                            ?" App chỉ thiết lập Trợ năng khi bạn đồng ý riêng.":"")
                        + "\n\nChỉ chọn “Luôn cho phép” khi mã khóa trên TV trùng với mã sau\n" + fp)
                    .setNegativeButton("Thông tin TV", (d,w)->showDeviceInfo())
                    .setPositiveButton("Kết nối", (d,w) -> {
                        requestNumber++;
                        running = true;
                        waiting=false;
                        switchText.setText("Chờ xác nhận…");
                        AudioControl.authorize(this,fp,this::pairingFinished);
                        paintStatus();
                    });
            dialog.setNeutralButton("Xóa khóa",(d,w)->confirmForget());
            AlertDialog setup=dialog.show();
            // Some older TV layouts initially focus the first (forget key) action.
            setup.getButton(AlertDialog.BUTTON_POSITIVE).requestFocus();
        });
    }

    void pairingFinished(int result) {
        running = false;
        if (!isDestroyed() && !isFinishing()) {
            display(result);
            if (result==Protocol.BUSY){refreshRoute();return;}
            if (!Protocol.verified(result)) showHint(advice(), WARM);
            else if(resumed && !VoiceService.connected()){
                accessState.requestFocus();
                showHint("Đã kết nối ADB. Nhấn OK trên ô Trợ năng để thiết lập phím remote.",MINT);
            }
        }
        if (VoiceService.screen != null && VoiceService.screen != this) VoiceService.screen.refreshRoute();
    }

    private void display(int result) {
        if(isDestroyed()||isFinishing())return;
        waiting=false;
        linkResult=result;
        scheduleProbe();
        if(result==Protocol.CHANGED || result==Protocol.CHANGED+1) result-=Protocol.CHANGED;
        output=result==Protocol.TV||result==Protocol.OPTICAL?result:-1;
        setupNeeded=Protocol.needsSetup(result);
        scene.select(output);
        eyebrow.setText(output>=0?"ĐANG PHÁT QUA":setupNeeded?"KẾT NỐI":"ĐẦU RA ÂM THANH");
        if(output>=0) {
            boolean tv=output==Protocol.TV;
            source.setText(tv?"Loa TV":"Loa ngoài");
            routeCaption.setText(tv?"Tích hợp trên TV":"Cổng quang S/PDIF");
            switchText.setText(tv?"Chuyển ra loa ngoài":"Chuyển qua loa TV");
        } else {
            boolean optical=result==Protocol.NEED_OPTICAL, tv=result==Protocol.NEED_TV;
            source.setText(setupNeeded?"Cần kết nối":optical || tv?"Kiểm tra loa":"Chưa xác minh");
            routeCaption.setText(result==Protocol.OFFLINE?"Không kết nối được ADB · 5555":
                    result==Protocol.KEY_ERROR?"Không đọc được khóa ADB":
                    result==Protocol.NOT_SAVED?"TV chưa lưu quyền kết nối ADB":
                    result==Protocol.CONFIRM_LOST?"TV chưa xác nhận kết nối":
                    result==Protocol.UNSUPPORTED_ADB?"Kiểm tra chế độ ADB của TV":
                    result==Protocol.AUDIO_PENDING?"ADB đã kết nối · Chưa rõ đầu ra":
                    setupNeeded?"Xác nhận khóa ADB trên TV":
                    optical?"Cần xác minh cổng quang S/PDIF":
                    tv?"Cần xác minh loa TV":
                    result==Protocol.API_MISSING?"Thiếu quyền hoặc API âm thanh":
                    result==Protocol.NO_HAL_ROUTE?"Không đọc được tuyến âm thanh":"Kiểm tra đầu ra và âm lượng");
            switchText.setText(setupNeeded?"Kết nối ADB":"Thông tin TV");
        }
        paintHero();paintStatus();
        if(!recording() && switchText.isFocused())
            showHint(output<0?advice():!VoiceService.connected()?"Nhấn ↑ rồi OK để thiết lập Trợ năng cho phím remote.":"Đổi đầu ra giữa loa TV và cổng quang.",output<0?WARM:SUB);
    }
    private void refreshRoute() {
        if (running || AudioControl.pairing){paintStatus();return;}
        waiting=true;
        paintStatus();
        int request=++requestNumber;
        AudioControl.request(this,Protocol.STATUS,result->{
            if (resumed && !isDestroyed() && request==requestNumber) display(result);
        });
    }
    void voiceResult(int result) {
        if(isDestroyed() || running || recording())return;
        requestNumber++;
        waiting=false;
        if(result==Protocol.BUSY){refreshRoute();return;}
        display(result);
    }
    void change(int action) {
        if (running || AudioControl.pairing || !LocalAudio.controlReady) return;
        waiting=false;
        running = true;
        requestNumber++;
        switchText.setText("Đang chuyển…");
        AudioControl.request(this, action, result -> {
            running = false;
            if (!isDestroyed()) {
                if(result==Protocol.BUSY)refreshRoute();else display(result);
            }
        });
    }

    @Override protected void onResume() {
        super.onResume();
        resumed=true;
        VoiceService.screen = this;
        AudioControl.returnedToScreen(true);
        waiting=!running && !AudioControl.pairing;
        refreshService();
        paintSound();
        if(AudioControl.pairing)showHint("Đang chờ TV xác nhận. Nhấn OK ở nút chờ để hủy yêu cầu.",WARM);
        refreshRoute();
    }

    @Override protected void onPause() {
        resumed=false;
        accessRequested=false;
        if(accessPanel!=null)accessPanel.dismiss();
        requestNumber++;
        connection.removeCallbacks(poll);
        accessState.removeCallbacks(accessTimeout);
        if(VoiceService.screen==this){
            VoiceService.screen=null;
            AudioControl.returnedToScreen(false);
        }
        capturing = -1;
        swallowed = -1;
        updateButtons();
        super.onPause();
    }
}
