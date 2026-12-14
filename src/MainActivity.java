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
    private TextView voiceText,voiceBadge,soundBadge,example;
    private boolean previewTv;
    private SoundScene scene;
    private Buttons buttons;
    private float unit;
    private int capturing=-1, output=-1, swallowed=-1, requestNumber;
    private boolean running,setupNeeded,waiting;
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
            if(focus && !recording()) showHint(help,SUB);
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
        GoogleReader.defaults(this);
        buttons=new Buttons(this);
        getWindow().setBackgroundDrawableResource(android.R.color.black);
        Rect bounds=getWindowManager().getCurrentWindowMetrics().getBounds();
        unit=Math.min(bounds.width()/960f,bounds.height()/540f);
        FrameLayout root=new FrameLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff0d2130,0xff08121f,0xff060e1a}));
        FrameLayout page=new FrameLayout(this);
        page.setClipChildren(false);
        root.addView(page,new FrameLayout.LayoutParams(px(960),px(540),Gravity.CENTER));
        ImageView logo=put(page,new ImageView(this),44,24,47,47);
        logo.setImageResource(R.drawable.icon);
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        put(page,text("Đổi loa",26,WHITE,true,Gravity.START),103,22,200,48);
        accessState=put(page,center("Trợ năng",14,WHITE,true),632,29,126,36);
        connection=put(page,center("Đang kiểm tra",14,WHITE,true),769,29,147,36);
        action(accessState,v->{
            try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
            catch(android.content.ActivityNotFoundException e){showHint("Mở Cài đặt › Hệ thống › Trợ năng › Đổi loa.",WARM);}
        },this::paintStatus,"Bật Trợ năng cho Đổi loa để dùng phím remote và lệnh giọng nói.");
        action(connection,v->showSetup(),this::paintStatus,"Quản lý kết nối ADB và khóa của TV này.");

        hero=put(page,new FrameLayout(this),44,91,404,369);
        hero.setClipChildren(false);
        scene=put(hero,new SoundScene(this),9,13,386,163);
        eyebrow=put(hero,center("ĐẦU RA ÂM THANH",11,MINT,true),16,184,372,22);
        eyebrow.setLetterSpacing(.15f);
        source=put(hero,center("Đang kiểm tra…",32,WHITE,true),14,207,376,43);
        source.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        routeCaption=put(hero,center("",14,SUB,false),14,250,376,24);
        switchText=put(hero,center("Đang kết nối…",17,INK,true),24,292,356,53);
        action(switchText,v->{
            if(running || waiting)return;
            if(!LocalAudio.supported())showDeviceInfo();
            else if(setupNeeded)showSetup();
            else if(output<0)refreshRoute();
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
        voiceText=put(voice,text("Giọng nói",17,WHITE,true,Gravity.START),17,12,182,36);
        voiceBadge=put(voice,text("",13,SUB,false,Gravity.START),17,45,184,30);
        action(voice,v->voiceDialog(),this::paintVoice,"Nói “Loa TV”, “Loa ngoài” hoặc “Đổi loa” bằng nút micro Google.");
        footerIcon=put(page,center("OK",12,SUB,true),44,487,35,23);
        footerIcon.setBackground(box(0x05ffffff,6,0xff587084,1));
        hint=put(page,text(TIP,13.5f,SUB,false,Gravity.START),91,476,616,45);
        hint.setSingleLine(false);hint.setMaxLines(2);
        example=put(page,center("Xem mẫu",14,WHITE,true),727,480,121,36);
        action(example,v->{
            OutputNotice.preview(this,Protocol.CHANGED+(previewTv?Protocol.TV:Protocol.OPTICAL));
            previewTv=!previewTv;
        },this::paintPreview,"Xem mẫu, giữ nguyên loa.");
        put(page,text("v3.1",13,DIM,false,Gravity.END),857,478,59,41);
        switchText.setNextFocusUpId(accessState.getId());
        switchText.setNextFocusRightId(rows[Protocol.TOGGLE].getId());
        accessState.setNextFocusLeftId(switchText.getId());
        accessState.setNextFocusDownId(rows[Protocol.TOGGLE].getId());
        connection.setNextFocusDownId(rows[Protocol.TOGGLE].getId());
        int last=accessState.getId();
        for(int code:Buttons.ACTIONS){
            rows[code].setNextFocusLeftId(switchText.getId());
            rows[code].setNextFocusUpId(last);
            last=rows[code].getId();
        }
        sound.setNextFocusDownId(example.getId());
        voice.setNextFocusDownId(example.getId());
        example.setNextFocusUpId(voice.getId());
        example.setNextFocusLeftId(switchText.getId());
        switchText.setNextFocusDownId(example.getId());
        sound.setNextFocusUpId(last);
        sound.setNextFocusLeftId(switchText.getId());
        sound.setNextFocusRightId(voice.getId());
        voice.setNextFocusLeftId(sound.getId());
        voice.setNextFocusUpId(last);
        rows[Protocol.OPTICAL].setNextFocusDownId(sound.getId());
        setContentView(root);
        paintStatus();paintHero();paintSound();paintPreview();updateButtons();
        switchText.requestFocus();
    }

    private void paintStatus() {
        paintVoice();
        boolean online=VoiceService.connected();
        accessState.setText(online?"Trợ năng":"Bật trợ năng");
        chip(accessState,online);
        chip(connection,LocalAudio.supported() && !setupNeeded && !waiting);
    }
    private void chip(TextView t,boolean active) {
        boolean focus=t.isFocused();
        t.setBackground(box(focus?WHITE:0x7019293b,18,focus?WHITE:BORDER,1));
        t.setTextColor(focus?INK:WHITE);
        GradientDrawable dot=box(focus?(active?0xff13816b:0xffae5012):active?MINT:WARM,8,0,0);
        dot.setBounds(0,0,px(8),px(8));
        t.setCompoundDrawablePadding(px(7));
        float label=t.getPaint().measureText(t.getText().toString());
        int space=Math.max(px(6),(int)((t.getLayoutParams().width-label-px(15))/2));
        t.setPadding(space,0,space,0);
        t.setCompoundDrawables(dot,null,null,null);
        t.setContentDescription(t.getText()+(active?", đã bật":", chưa bật"));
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
    private void paintPreview(){
        boolean f=example.isFocused();
        example.setTextColor(f?INK:SUB);
        example.setBackground(box(f?WHITE:0x221b3344,18,f?WHITE:0xff34485a,1));
        example.setContentDescription("Xem mẫu thông báo, không đổi loa");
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
    private void paintVoice() {
        boolean ready=VoiceService.connected() && LocalAudio.supported(),enabled=VoiceService.enabled(this);
        option(voice,voiceText,voiceBadge,Glyph.MIC,ready&&enabled,
            !LocalAudio.supported()?"TV chưa hỗ trợ":!enabled?"Đã tắt lệnh nói":ready?"Nút micro Google":"Cần bật Trợ năng");
    }
    private static final String[] VOICE_MODES={
        "Xác nhận bằng ADB nội bộ","Đóng bảng Google sớm","Không đóng Google"
    };
    private void voiceDialog(){
        if(!LocalAudio.supported()){showDeviceInfo();return;}
        int mode=VoiceService.mode(this);
        boolean on=VoiceService.enabled(this);
        String details=on?"Bấm micro rồi nói “Loa ngoài”, “Loa TV” hoặc “Đổi loa”.\n\n"
            +(mode==0
                ?"Khi gặp lệnh đổi loa, app đối chiếu chữ trên màn hình với kết quả cuối trong nhật ký Google trên TV qua ADB. Nếu khớp, app yêu cầu dừng Google rồi đổi loa. Micro có thể cần vài giây để sẵn sàng lại."
                :mode==1?"App đối chiếu câu lệnh rồi đóng bảng Google. Google vẫn có thể xử lý câu nói."
                :"App đổi loa theo câu trên màn hình và để Google tiếp tục xử lý.")
            :"Phím remote và thông báo vẫn dùng được khi tắt lệnh nói. Bật lại để nhận các lệnh đổi loa từ Trợ lý Google.";
        AlertDialog.Builder menu=new AlertDialog.Builder(this)
            .setTitle(on?"Lệnh giọng nói":"Đã tắt lệnh giọng nói")
            .setMessage(details).setNegativeButton("Đóng",null)
            .setPositiveButton(on?"Tắt lệnh nói":"Bật lệnh nói",(d,w)->{
                VoiceService.enable(this,!on);
                paintVoice();
                if(!on && !VoiceService.connected() && LocalAudio.supported())accessState.performClick();
            });
        if(!VoiceService.connected() && on)menu.setNeutralButton("Mở Trợ năng",(d,w)->accessState.performClick());
        else if(on)menu.setNeutralButton("Chế độ",(d,w)->voiceModes());
        menu.show();
    }
    private void voiceModes(){
        new AlertDialog.Builder(this).setTitle("Xử lý lệnh từ nút micro")
            .setSingleChoiceItems(VOICE_MODES,VoiceService.mode(this),(d,i)->{
                VoiceService.setMode(this,i);
                d.dismiss();voiceDialog();
            }).setNegativeButton("Hủy",null).show();
    }
    private void paintSound() {
        boolean show=GoogleReader.visible(this),tone=Chime.enabled(this),read=GoogleReader.enabled(this);
        String note=show?"Hiển thị":"";
        if(tone)note+=(note.isEmpty()?"Âm báo":" · âm báo");
        if(read)note+=(note.isEmpty()?"Đọc":" · đọc");
        option(sound,soundText,soundBadge,tone||read?Glyph.SOUND:Glyph.MUTE,show||tone||read,
            note.isEmpty()?"Đã tắt":note);
    }
    /** TV D-pad dialog. All adjustments are app-local and saved immediately. */
    private final class FeedbackPanel extends android.app.Dialog {
        private final String[] captions={"Hiển thị trên màn hình","Âm báo","Đọc thông báo","Giọng Google","Tốc độ đọc","Âm lượng giọng đọc"};
        private final FrameLayout[] row=new FrameLayout[captions.length];
        private final TextView[] title=new TextView[captions.length], value=new TextView[captions.length];
        private final SwitchView[] switches=new SwitchView[3];
        private TextView helper, preview, done;
        private long hintUntil;
        private final Runnable update=new Runnable(){
            @Override public void run(){
                if(!isShowing())return;
                if(android.os.SystemClock.elapsedRealtime()>=hintUntil)
                    helper.setText(GoogleReader.hint());
                paint(3);
                helper.postDelayed(this,550);
            }
        };
        FeedbackPanel(){
            super(MainActivity.this,android.R.style.Theme_Material_Dialog_NoActionBar);
            requestWindowFeature(Window.FEATURE_NO_TITLE);
            Window window=getWindow();
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            window.setDimAmount(.74f);
            FrameLayout panel=new FrameLayout(MainActivity.this);
            panel.setClipChildren(false);
            panel.setBackground(box(0xff101c2b,24,0xff314457,1));
            TextView h=put(panel,text("Thông báo",23,WHITE,true,Gravity.START),24,11,304,44);
            icon(h,Glyph.SOUND,MINT,23,11);
            TextView sub=put(panel,center("Tiếng Việt",12,MINT,true),412,20,108,26);
            sub.setBackground(box(0xff143e39,13,0,0));
            int top=63;
            for(int k=0;k<row.length;k++){
                final int i=k;
                row[i]=put(panel,new FrameLayout(MainActivity.this),22,top,500,41);
                title[i]=put(row[i],text(captions[i],15,WHITE,true,Gravity.START),16,0,234,41);
                if(i<3){
                    switches[i]=put(row[i],new SwitchView(),442,10,42,21);
                    value[i]=put(row[i],text("",13,SUB,true,Gravity.END),351,0,80,41);
                }else value[i]=put(row[i],text("",14,MINT,true,Gravity.END),237,0,247,41);
                bind(row[i],()->adjust(i,1),()->paint(i));
                row[i].setOnKeyListener((v,key,e)->{
                    if(key!=KeyEvent.KEYCODE_DPAD_LEFT && key!=KeyEvent.KEYCODE_DPAD_RIGHT)return false;
                    if(e.getAction()==KeyEvent.ACTION_DOWN && (e.getRepeatCount()==0 || i>=4))
                        adjust(i,key==KeyEvent.KEYCODE_DPAD_RIGHT?1:-1);
                    return true;
                });
                if(i>0){row[i].setNextFocusUpId(row[i-1].getId());row[i-1].setNextFocusDownId(row[i].getId());}
                paint(i);
                top+=i==2?53:47;
            }
            helper=put(panel,text("",12.6f,SUB,false,Gravity.START),26,353,494,42);
            helper.setSingleLine(false);helper.setMaxLines(2);
            helper.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            preview=put(panel,center("Nghe thử giọng",15,INK,true),22,402,306,43);
            done=put(panel,center("Xong",15,WHITE,true),340,402,182,43);
            bind(preview,()->{
                Chime.cancel();
                GoogleReader.say(MainActivity.this,Protocol.CHANGED+1,true,0);
                help("Nghe thử câu “Đã chuyển ra loa ngoài”. Đầu ra vẫn giữ nguyên.",1700);
            },this::paintButtons);
            bind(done,this::dismiss,this::paintButtons);
            paintButtons();
            row[5].setNextFocusDownId(preview.getId());
            preview.setNextFocusUpId(row[5].getId());done.setNextFocusUpId(row[5].getId());
            preview.setNextFocusRightId(done.getId());done.setNextFocusLeftId(preview.getId());
            setContentView(panel,new ViewGroup.LayoutParams(px(544),px(466)));
            window.setLayout(px(544),px(466));
            setOnShowListener(d->{
                GoogleReader.warm(MainActivity.this);
                row[2].requestFocus();
                update.run();
            });
            setOnDismissListener(d->{helper.removeCallbacks(update);paintSound();});
        }
        private void bind(View view,Runnable click,Runnable repaint){
            view.setId(View.generateViewId());view.setFocusable(true);
            view.setSoundEffectsEnabled(false);
            view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            view.setOnClickListener(v->click.run());
            view.setOnFocusChangeListener((v,b)->{
                repaint.run();
                if(b && helper!=null){
                    if(v==row[5])help("Âm lượng tương đối theo mức âm thanh hiện tại của TV.",3000);
                    else if(v==row[3])help("Dùng ◀ ▶ để đổi giọng. Giọng trực tuyến cần Internet.",3000);
                    else if(v==preview)help("Phát câu mẫu để nghe thử. Đầu ra của TV được giữ nguyên.",3000);
                    else help(GoogleReader.hint(),500);
                }
            });
        }
        private void help(String s,int ms){
            hintUntil=android.os.SystemClock.elapsedRealtime()+ms;
            helper.setText(s);
        }
        private void paintButtons(){
            preview.setBackground(box(preview.isFocused()?WHITE:MINT,13,0,0));
            done.setBackground(box(done.isFocused()?WHITE:0xff203148,13,BORDER,1));
            done.setTextColor(done.isFocused()?INK:WHITE);
        }
        private void paint(int i){
            boolean focused=row[i].isFocused();
            row[i].setBackground(box(focused?WHITE:0xff192a3e,12,focused?WHITE:BORDER,1));
            title[i].setTextColor(focused?INK:WHITE);
            Context c=MainActivity.this;
            String s;
            if(i<3){
                boolean on=i==0?GoogleReader.visible(c):i==1?Chime.enabled(c):GoogleReader.enabled(c);
                switches[i].on=on;switches[i].focused=focused;switches[i].invalidate();
                s=on?"Bật":"Tắt";
                value[i].setTextColor(focused?INK:on?MINT:SUB);
            }else{
                String a=i==3?GoogleReader.label(c):i==4?
                        String.format(java.util.Locale.ROOT,"%.1f",GoogleReader.rate(c)/100f).replace('.',',')+"×":
                        GoogleReader.volume(c)+"%";
                s="‹    "+a+"    ›";
                value[i].setTextColor(focused?INK:MINT);
            }
            value[i].setText(s);
            row[i].setContentDescription(captions[i]+", "+s);
        }
        private void adjust(int i,int delta){
            Context c=MainActivity.this;
            android.content.SharedPreferences p=GoogleReader.prefs(c);
            if(i==0)p.edit().putBoolean("show",!GoogleReader.visible(c)).apply();
            if(i==1)Chime.setEnabled(c,!Chime.enabled(c));
            if(i==2){
                p.edit().putBoolean("read",!GoogleReader.enabled(c)).apply();
                if(GoogleReader.enabled(c))GoogleReader.warm(c);else GoogleReader.cancel();
            }
            if(i==3){
                int n=GoogleReader.count();
                if(n==0){GoogleReader.warm(c);help(GoogleReader.hint(),2400);return;}
                GoogleReader.choose(c,(GoogleReader.index(c)+delta+n+1)%(n+1));
            }
            if(i==4)p.edit().putInt("rate",Math.max(70,Math.min(140,GoogleReader.rate(c)+10*delta))).apply();
            if(i==5)p.edit().putInt("volume",Math.max(10,Math.min(100,GoogleReader.volume(c)+10*delta))).apply();
            if(i>=4)GoogleReader.cancel();
            paint(i);
            paintSound();
            if(i==3)help("Chọn Nghe thử giọng để kiểm tra giọng vừa chọn.",2100);
            if(i==1||i==2)help(Chime.enabled(c)&&GoogleReader.enabled(c)?
                    "TV sẽ phát âm báo trước, sau đó đọc thông báo.":GoogleReader.hint(),2000);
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
        if (!recording()) showHint(VoiceService.connected() ? TIP :
                "Bật Trợ năng cho Đổi loa để dùng phím tắt trong ứng dụng khác.",SUB);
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

    private void showDeviceInfo(){
        new AlertDialog.Builder(this).setTitle("TV chưa hỗ trợ")
            .setMessage("Bản này dùng hệ thống âm thanh của Xiaomi MiTV-MOEU0 trên Android 14.\n\nTV hiện tại • "
                +android.os.Build.MODEL+" · Android "+android.os.Build.VERSION.RELEASE
                +"\nBạn có thể thử giao diện và xem mẫu thông báo trên máy này.")
            .setPositiveButton("Đóng",null).show();
    }
    private void showSetup() {
        if(!LocalAudio.supported()){showDeviceInfo();return;}
        if (running || AudioControl.pairing) return;
        showHint("Đang kiểm tra khóa riêng của Đổi loa…", SUB);
        AudioControl.inspect(fp -> {
            if (isDestroyed() || isFinishing() || VoiceService.screen != this) return;
            refreshService();
            if (fp.isEmpty()) {
                showHint("Chưa tạo được khóa ADB. Hãy mở lại Đổi loa để thử lại.", WARM);
                return;
            }
            AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                    .setTitle("Kết nối ADB nội bộ")
                    .setMessage("ADB cho phép điều khiển hệ thống. App kết nối với chính TV này để đổi loa và xác nhận lệnh từ Google khi bật giọng nói.\n\n"
                        + "Chỉ chọn “Luôn cho phép” khi mã trên TV trùng với mã sau\n\n" + fp
                        + "\n\nSau khi xác nhận, app tự kết nối lại khi TV khởi động.")
                    .setNegativeButton("Đóng", null)
                    .setPositiveButton("Kết nối", (d,w) -> {
                        requestNumber++;
                        running = true;
                        switchText.setText("Chờ xác nhận…");
                        AudioControl.authorize(this, this::pairingFinished);
                    });
            dialog.setNeutralButton("Xóa khóa", (d,w) -> new AlertDialog.Builder(this)
                    .setTitle("Dừng kết nối ADB nội bộ?")
                    .setMessage("Khóa riêng sẽ bị xóa khỏi app. Muốn dùng lại, bạn cần xác nhận khóa mới trên TV.")
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton("Xóa khóa", (d2,w2) -> AudioControl.forget(this::display)).show());
            dialog.show();
        });
    }

    void pairingFinished(int result) {
        running = false;
        if (!isDestroyed() && !isFinishing()) {
            display(result);
            if (result == Protocol.OFFLINE || result == Protocol.PAIR)
                showHint("Chưa được TV cho phép. Chọn Kết nối ADB để thử lại.", WARM);
        }
        if (VoiceService.screen != null && VoiceService.screen != this) VoiceService.screen.refreshRoute();
    }

    private void display(int result) {
        if(isDestroyed()||isFinishing())return;
        waiting=false;
        if(result==Protocol.CHANGED || result==Protocol.CHANGED+1) result-=Protocol.CHANGED;
        output=result==Protocol.TV||result==Protocol.OPTICAL?result:-1;
        setupNeeded=result==Protocol.OFFLINE || result==Protocol.PAIR || result==Protocol.KEY_ERROR;
        connection.setText(!LocalAudio.supported()?"TV chưa hỗ trợ":setupNeeded?"Kết nối ADB":"ADB nội bộ");
        scene.select(output);
        eyebrow.setText(output>=0?"ĐANG PHÁT QUA":setupNeeded?"KẾT NỐI":"ĐẦU RA ÂM THANH");
        if(!LocalAudio.supported()){
            source.setText("TV chưa hỗ trợ");
            routeCaption.setText("Dành cho MiTV-MOEU0 · Android 14");
            switchText.setText("Thông tin tương thích");
        }else if(output>=0) {
            boolean tv=output==Protocol.TV;
            source.setText(tv?"Loa TV":"Loa ngoài");
            routeCaption.setText(tv?"Tích hợp trên TV":"Cổng quang S/PDIF");
            switchText.setText(tv?"Chuyển ra loa ngoài":"Chuyển qua loa TV");
        } else {
            source.setText(setupNeeded?"Cần kết nối":"Chưa xác định");
            routeCaption.setText(setupNeeded?"Xác nhận khóa ADB trên TV":"Kiểm tra đầu ra và âm lượng của TV");
            switchText.setText(setupNeeded?"Kết nối ADB":"Kiểm tra lại");
        }
        paintHero();paintStatus();
        if(!recording() && switchText.isFocused())
            showHint(!LocalAudio.supported()?"Kiểm tra mẫu TV và phiên bản Android.":setupNeeded?"Chọn Kết nối ADB để xác nhận khóa trên TV.":
                output<0?"Chọn Kiểm tra lại để cập nhật đầu ra.":"Đổi đầu ra giữa loa TV và cổng quang.",SUB);
    }
    private void refreshRoute() {
        if (running || AudioControl.pairing) return;
        waiting=true;
        int request=++requestNumber;
        AudioControl.request(this,Protocol.STATUS,result->{
            if (!isDestroyed() && request==requestNumber) display(result);
        });
    }
    void voiceResult(int result) {
        if(isDestroyed() || running || recording())return;
        requestNumber++;
        waiting=false;
        if(result==Protocol.BUSY)return;
        display(result);
    }
    void change(int action) {
        if (running || AudioControl.pairing || !LocalAudio.supported()) return;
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
        VoiceService.screen = this;
        refreshService();
        paintSound();
        refreshRoute();
    }

    @Override protected void onPause() {
        VoiceService.screen = null;
        capturing = -1;
        swallowed = -1;
        updateButtons();
        super.onPause();
    }
}