package vn.cuong.doiloa;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parse exactly one final Android TV recognizer event. Keep only a command, PID and time. */
final class FinalQuery {
    static final int NONE=VoiceCommands.NONE;
    static final long LOOKBACK=650, MAX_AGE=800, MAX_PENDING=3800, MAX_RECHECK=350;
    private static final Pattern ENTRY=Pattern.compile(
        "^ *([0-9]{10})\\.([0-9]{3}) +([1-9][0-9]{0,7}) +[1-9][0-9]{0,7} +I +"+
        "katniss_interactor_StreamingTextView: setFinalRecognizedText\\(([^\\r\\n()]{1,56})\\)$");
    final int action,pid;
    final long at;
    private FinalQuery(int code,int process,long when){action=code;pid=process;at=when;}
    static boolean command(int code){
        return code==Protocol.TV || code==Protocol.OPTICAL || code==Protocol.TOGGLE;
    }
    // Only integers from Android PackageManager and the local clock enter this request.
    static String request(int uid,long since){
        if(uid<10000 || uid>=100000 || since<1000000000000L || since>=10000000000000L)
            throw new IllegalArgumentException();
        return "exec timeout 4 logcat -b main --uid="+uid+" -v epoch -T '"+
            String.format(Locale.ROOT,"%d.%03d",since/1000,since%1000)+
            "' -e '^setFinalRecognizedText' -m 1 -s katniss_interactor_StreamingTextView:I";
    }
    static FinalQuery read(String response,long since,long now){
        if(response==null || response.length()>2048 || since>now)return null;
        FinalQuery found=null;
        for(String line:response.split("[\\r\\n]+")){
            if(line.isEmpty() || line.equals("--------- beginning of main"))continue;
            if(found!=null)return null;
            Matcher m=ENTRY.matcher(line);
            if(!m.matches())return null;
            long stamp=Long.parseLong(m.group(1))*1000+Integer.parseInt(m.group(2));
            if(stamp<since || now<stamp || now-stamp>MAX_AGE)return null;
            String words=m.group(4);
            int action=VoiceCommands.parse(words);
            if(!command(action) || VoiceCommands.unfinished(words))return null;
            found=new FinalQuery(action,Integer.parseInt(m.group(3)),stamp);
        }
        return found;
    }
    boolean valid(long wall,long elapsed){
        return command(action) && wall>=at && wall-at<=MAX_AGE && elapsed>=0 && elapsed<=MAX_PENDING;
    }
    boolean matches(int pending,int reread,int window,int current,boolean focusedSystem,
            long check,long wall,long elapsed){
        return valid(wall,elapsed) && action==pending && action==reread && window>=0 &&
                current==window && focusedSystem && check>=0 && check<=MAX_RECHECK;
    }
    // Only the exact interactive Google process that produced this event may be stopped.
    String stopRequest(){
        if(pid<1 || !command(action))throw new IllegalStateException();
        return "if [ \"$(pidof com.google.android.katniss:interactor)\" = '"+pid+
            "' ]; then cmd activity stop-app --user current com.google.android.katniss && echo DOILOA_STOP_OK; fi";
    }
}
