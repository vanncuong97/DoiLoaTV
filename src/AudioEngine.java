package vn.cuong.doiloa;

import android.os.IBinder;
import android.os.Process;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AudioEngine {
    private static final int SPDIF = 0x80000;
    private static final String[] OUTPUTS = {"SPEAKER", "SPDIF"};
    private static final Pattern PATH = Pattern.compile(
            "Pipeline Type: (SPEAKER|SPDIF),[^\\n]*\\n[^\\n]*Vol\\. index: (\\d+),[^\\n]* mute: (\\d+)");
    private final Object service;
    private final Object spdif;
    private final Method setConnection;
    private final Method getConnection;

    AudioEngine() throws Exception {
        if (Process.myUid() != 2000) throw new SecurityException("ADB shell required");
        Class<?> services = Class.forName("android.os.ServiceManager");
        Object binder = services.getMethod("getService", String.class).invoke(null, "audio");
        Class<?> stub = Class.forName("android.media.IAudioService$Stub");
        service = stub.getMethod("asInterface", IBinder.class).invoke(null, binder);
        if (service == null) throw new ReflectiveOperationException("Missing audio service");
        Class<?> attrs = null;
        try { attrs = Class.forName("android.media.AudioDeviceAttributes"); }
        catch (ClassNotFoundException olderPlatform) { /* Pre-attributes audio service */ }
        setConnection = findSetter(Class.forName("android.media.IAudioService"), attrs);
        spdif = setConnection.getParameterTypes().length==5 ? null
                : attrs.getConstructor(int.class, String.class, String.class).newInstance(SPDIF, "", "Spdif");
        getConnection = Class.forName("android.media.AudioSystem").getMethod(
                "getDeviceConnectionState", int.class, String.class);
        if (getConnection.getReturnType() != int.class || setConnection.getReturnType() != void.class)
            throw new NoSuchMethodException("Incompatible audio API");
    }

    // Choose the exact contract once, before making any change. A denied or failed
    // invocation must never cause a second attempt through a different signature.
    static Method findSetter(Class<?> audio, Class<?> attrs) throws NoSuchMethodException {
        String name = "setWiredDeviceConnectionState";
        Method method = null;
        if (attrs != null) {
            try { method = audio.getMethod(name, attrs, int.class, String.class); }
            catch (NoSuchMethodException olderPlatform) { /* Five arguments on older builds */ }
        }
        if (method == null) method = audio.getMethod(name, int.class, int.class,
                String.class, String.class, String.class);
        if (method.getReturnType()!=void.class) throw new NoSuchMethodException(name);
        return method;
    }

    private int connection() throws Exception {
        return (int) getConnection.invoke(null, SPDIF, "");
    }

    static boolean settingsSideEffect(Throwable cause) {
        if (!(cause instanceof SecurityException)
                || !"Package android does not belong to 2000".equals(cause.getMessage()))return false;
        if(cause.getCause()==null)return false;
        String trace=cause.getCause().getMessage();
        return trace!=null && trace.contains("com.android.providers.settings.SettingsProvider.mutateGlobalSetting(");
    }

    // A missing Binder trace never proves that a setting was saved. Only consider
    // a completed physical transition, independently verified twice by the vendor path.
    static boolean missingTrace(Throwable cause){
        return cause instanceof SecurityException && cause.getCause()==null
                && "Package android does not belong to 2000".equals(cause.getMessage());
    }

    private boolean selectAndVerify(int destination) throws Exception {
        try {
            if (spdif==null) setConnection.invoke(service, SPDIF, destination, "", "Spdif", "com.android.shell");
            else setConnection.invoke(service, spdif, destination, "com.android.shell");
        } catch (InvocationTargetException error) {
            Throwable cause=error.getCause();
            boolean missing=missingTrace(cause);
            if((!missing && !settingsSideEffect(cause)) || connection()!=destination)throw error;
            // Do not retry a denied write or alter system settings. Report only the live route.
            if(!waitFor(destination))return false;
            Thread.sleep(400);
            String hal=readAudio("media.audio_flinger");
            if(missing && !hasSelection(hal))throw error;
            return connection()==destination && matches(destination,hal) && connection()==destination;
        }
        return waitFor(destination);
    }

    private static String readAudio(String name) throws Exception {
        java.lang.Process dump = new ProcessBuilder("/system/bin/dumpsys", "-t", "3", name)
                .redirectErrorStream(true).start();
        StringBuilder text = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(dump.getInputStream()))) {
            String row;
            while ((row = reader.readLine()) != null) text.append(row).append('\n');
        }
        if (dump.waitFor() != 0) throw new IllegalStateException("Cannot inspect " + name);
        return text.toString();
    }

    // A supported port is distinct from the currently selected endpoint.
    // Only use device declarations under an output mix port on one hardware module.
    private static final Pattern SUPPORTED_PORT=Pattern.compile(
            "[0-9]+\\. (?:Port ID: [0-9]+; )?\"[^\"]*\"; \\{AUDIO_DEVICE_OUT_(SPEAKER|SPDIF), @:\\}");
    static boolean dualPorts(String policy){
        if(policy.contains("HW Modules dump:") && !policy.contains("Hardware modules ("))
            return classicPorts(policy);
        boolean output=false, supported=false, speaker=false, optical=false, modules=false, module=false;
        for(String row:policy.split("\n")){
            String line=row.trim();
            if(line.startsWith("Hardware modules (") && line.matches("Hardware modules \\([0-9]+\\):")){
                modules=true;module=false;output=false;supported=false;continue;
            }
            if(!modules)continue;
            if(line.startsWith("Inputs (") || line.startsWith("Outputs ("))break;
            if(line.contains(". Handle: ") && line.matches("[0-9]+\\. Handle: [0-9]+; .*")){
                module=true;output=false;supported=false;speaker=false;optical=false;continue;
            }
            if(!module)continue;
            if(line.startsWith("- Output MixPorts") || line.startsWith("- Input MixPorts")){
                output=line.startsWith("- Output MixPorts");supported=false;continue;
            }
            if(!output)continue;
            if(line.startsWith("- Supported devices (") && line.matches("- Supported devices \\([1-9][0-9]*\\):")){supported=true;continue;}
            if(line.startsWith("- ") || line.startsWith("Devices ("))supported=false;
            if(!supported)continue;
            Matcher port=SUPPORTED_PORT.matcher(line);
            if(!port.matches())continue;
            if(port.group(1).equals("SPEAKER"))speaker=true;
            else optical=true;
            if(speaker && optical)return true;
        }
        return false;
    }

    // Pie declares ports as groups of lines. Require a single output profile on
    // the primary module, and reject ports with a routing address.
    private static boolean classicPorts(String policy){
        boolean modules=false, primary=false, output=false, profile=false, list=false, device=false;
        int pending=0, seen=0;
        for(String raw:(policy+"\nEND").split("\n")){
            String row=raw.trim();
            if(row.equals("HW Modules dump:")){modules=true;continue;}
            if(!modules)continue;
            if(list && device && row.startsWith("- address:")){
                if(!row.equals("- address:"))pending=0;
                continue;
            }
            if(list && device && row.startsWith("- type:")){
                pending=row.equals("- type: AUDIO_DEVICE_OUT_SPEAKER")?1:
                        row.equals("- type: AUDIO_DEVICE_OUT_SPDIF")?2:0;
                continue;
            }
            if(list && (row.matches("Device [0-9]+:") || !raw.startsWith("      "))){
                seen|=pending;
                if(seen==3)return true;
                pending=0;
                device=row.matches("Device [0-9]+:");
                if(device)continue;
                list=false;
            }
            if(row.equals("Outputs dump:") || row.equals("Inputs dump:"))break;
            if(row.startsWith("- HW Module ")){primary=output=profile=false;seen=0;continue;}
            if(raw.equals("  - name: primary"))primary=true;
            if(!primary)continue;
            if(row.equals("- outputs:") || row.equals("- inputs:")){
                output=row.equals("- outputs:");profile=false;seen=0;continue;
            }
            if(!output)continue;
            if(row.matches("output [0-9]+:")){profile=true;seen=0;continue;}
            if(profile && row.equals("- Supported devices:")){list=true;device=false;pending=seen=0;}
        }
        return false;
    }

    private static final Pattern SELECTED=Pattern.compile("(?im)current[ \\t]+selected[ \\t]+device[ \\t]*:[ \\t]*([^\\r\\n]*)");
    private static final Pattern MUSIC=Pattern.compile("(?m)^[ \\t]*-[ \\t]*STREAM_MUSIC[ \\t]*:[ \\t]*$");
    private static final Pattern MEDIA=Pattern.compile("(?m)^[ \\t]*-?[ \\t]*STRATEGY_MEDIA\\b[^\\n]*\\n[ \\t]*Selected Device:[ \\t]*([^\\r\\n]*)");
    private static boolean hasSelection(String hal){return SELECTED.matcher(hal).find();}
    private static boolean deviceMatches(String value,int target){
        String mask=target==Protocol.TV?"2":"80000";
        return value.trim().matches("(?i)0x0*"+mask+"[ \\t]*\\(AUDIO_DEVICE_OUT_"+OUTPUTS[target]+"\\)");
    }
    private static boolean musicMatches(String audio,int target,boolean allowName){
        Matcher header=MUSIC.matcher(audio);
        if(!header.find())return false;
        int end=header.end();
        if(header.find())return false;
        boolean found=false;
        for(String raw:audio.substring(end).split("\n")){
            String row=raw.trim();
            if(row.startsWith("-") || (!row.isEmpty() && !Character.isWhitespace(raw.charAt(0))))break;
            if(!row.startsWith("Devices:"))continue;
            String device=row.substring(8).trim();
            String expected=target==Protocol.TV?"speaker(2)":"spdif(80000)";
            if(found || !(device.equalsIgnoreCase(expected) ||
                    (allowName && device.equalsIgnoreCase(OUTPUTS[target]))))return false;
            found=true;
        }
        return found;
    }
    private static boolean policyMatches(String policy,int target){
        Matcher media=MEDIA.matcher(policy);
        return media.find() && media.group(1).trim().matches("\\{AUDIO_DEVICE_OUT_"+OUTPUTS[target]+",[ \\t]*@:[ \\t]*\\}")
                && !media.find();
    }
    private static final Pattern ACTIVE_COUNT=Pattern.compile("(?m)^[ \\t]*Global active count:[ \\t]*([0-9]+)[ \\t]*$");
    private static final Pattern ZERO_TRACKS=Pattern.compile("(?:0 Tracks|[0-9]+ Tracks of which 0 are active)");
    private static int policyActivity(String policy){
        Matcher counts=ACTIVE_COUNT.matcher(policy);
        int result=-1;
        while(counts.find()){
            if(!"0".equals(counts.group(1)))return 1;
            result=0;
        }
        return result;
    }

    // 0 means all playback threads are idle, 1 means a single unambiguous active route.
    // Ignore saved dumps and RECORD threads. Never count a route from an idle mixer as live.
    private static int playback(String hal,int target,boolean vendor){
        boolean output=vendor, seen=false, active=false, pending=false, found=false;
        int awake=0, drained=0;
        boolean tracksSeen=false;
        for(String raw:hal.split("\n")){
            if(raw.startsWith("-"))continue;
            if(raw.startsWith("Output thread ") || raw.startsWith("Input thread ")){
                if(pending && !found)return -1;
                if(raw.startsWith("Input thread ") && !raw.trim().endsWith("(RECORD):"))return -1;
                output=raw.startsWith("Output thread ");
                pending=false;found=false;continue;
            }
            if(!output)continue;
            String row=raw.trim();
            if(row.startsWith("Standby:")){
                if(pending && !found)return -1;
                String value=row.substring(8).trim();
                if(!value.equals("yes") && !value.equals("no"))return -1;
                seen=true;pending=value.equals("no");found=false;
                tracksSeen=false;
                if(pending){active=true;awake++;}
            }else if(pending && row.startsWith("Output devices:")){
                if(found || !deviceMatches(row.substring(15),target))return -1;
                found=true;
            }else if(pending && !tracksSeen && row.contains(" Tracks")){
                tracksSeen=true;
                if(ZERO_TRACKS.matcher(row).matches())drained++;
            }
        }
        if(!seen || (pending && !found))return -1;
        // The final click can keep a mixer awake several seconds after its last track.
        // Classify this separately. Never infer idle solely from a zero policy counter.
        if(active && !vendor && drained==awake)return 2;
        return active?1:0;
    }

    private static final Pattern CLASSIC_DEVICE=Pattern.compile("(?m)^[ \\t]*Output device:");
    private static final Pattern PRIMARY=Pattern.compile("(?m)^[ \\t]*Primary Output: ([1-9][0-9]*)[ \\t]*$");
    private static final Pattern CLASSIC_OUTPUT=Pattern.compile("^- Output ([1-9][0-9]*) dump:$");
    private static final Pattern STREAM=Pattern.compile(
            "([0-9]{2})\\s+-?(?:[0-9]+(?:\\.[0-9]+)?|inf)\\s+([0-9]+)\\s+([0-9]+)");

    // Android 10-12 associate music with a product strategy, even when the
    // manufacturer gives STRATEGY_MEDIA another name. Match the actual group.
    private static boolean strategyMatches(String policy, int target) {
        boolean inside=false, selected=false, correct=false, music=false;
        String musicGroup=null;
        String expected="Selected Device: {type:AUDIO_DEVICE_OUT_"+OUTPUTS[target]+", @:}";
        for(String raw:policy.split("\n")){
            String row=raw.trim();
            if(row.startsWith("-") && row.contains(" (id: ")){
                inside=true;selected=false;correct=false;musicGroup=null;continue;
            }
            if(!inside)continue;
            if(row.startsWith("Selected Device:")){
                if(selected)return false;
                selected=true;
                correct=expected.equals(row);
            }else if(row.matches("Group: [0-9]+ stream: AUDIO_STREAM_MUSIC")){
                // A single music group is printed once per usage (media,
                // game, navigation...). A different group or strategy conflicts.
                if(!correct || (music && !row.equals(musicGroup)))return false;
                musicGroup=row;
                music=true;
            }else if(row.endsWith("dump:"))inside=false;
        }
        return music;
    }

    // Match an unambiguous primary output to the very same AudioFlinger
    // handle. Pie also reports counts for stream 03 (music). A partial
    // dump, a second output or a multi-device mask is not sufficient.
    private static boolean classicRoute(int target,String hal,String policy,boolean vendor){
        boolean strategy=policy.contains("Global active count:");
        if(strategy ? !strategyMatches(policy,target) : policy.contains("STRATEGY_MEDIA"))return false;
        Matcher primary=PRIMARY.matcher(policy);
        if(!primary.find())return false;
        String id=primary.group(1);
        if(primary.find())return false;
        String mask=target==Protocol.TV?"00000002":"00080000";
        boolean outputs=false, match=false, header=false, stream=false, devices=false, playing=false;
        for(String raw:policy.split("\n")){
            String row=raw.trim();
            if(row.equals("Outputs dump:")){outputs=true;continue;}
            if(!outputs)continue;
            if(row.equals("Inputs dump:"))break;
            Matcher out=CLASSIC_OUTPUT.matcher(row);
            if(out.matches()){
                if(match || !out.group(1).equals(id))return false;
                match=true;continue;
            }
            if(!match)continue;
            if(strategy){
                if(row.startsWith("Devices:")){
                    String value=target==Protocol.TV?"0x2":"0x80000";
                    if(devices || !row.equals("Devices: {type:"+value+",@:}"))return false;
                    devices=true;
                }else if(row.startsWith("Global active count:")){
                    String count=row.substring("Global active count:".length()).trim();
                    if(stream || !count.matches("[0-9]+"))return false;
                    stream=true;playing=!count.matches("0+");
                }
                continue;
            }
            if(row.startsWith("Devices ")){
                if(devices || !row.equalsIgnoreCase("Devices "+mask))return false;
                devices=true;
            }else if(row.matches("Stream\\s+volume\\s+refCount\\s+muteCount")){
                if(header || !devices)return false;
                header=true;
            }else if(header && !row.isEmpty()){
                Matcher info=STREAM.matcher(row);
                if(!info.matches())return false;
                if(!info.group(1).equals("03"))continue;
                if(stream || !info.group(3).matches("0+"))return false;
                stream=true;playing=!info.group(2).matches("0+");
            }
        }
        if(!devices || !stream)return false;
        boolean output=false, seen=false, handle=false, state=false, device=false;
        for(String raw:hal.split("\n")){
            if(raw.startsWith("-"))continue;
            if(raw.startsWith("Input thread ")){output=false;continue;}
            if(raw.startsWith("Output thread ")){
                if(seen)return false;
                output=seen=true;continue;
            }
            if(!output)continue;
            String row=raw.trim();
            if(row.startsWith("I/O handle:")){
                if(handle || !row.equals("I/O handle: "+id))return false;
                handle=true;
            }else if(row.startsWith("Standby:")){
                if(state || !row.equals(playing?"Standby: no":"Standby: yes"))return false;
                state=true;
            }else if(row.startsWith("Output device:") || row.startsWith("Output devices:")){
                if(device || !deviceMatches(row.substring(row.indexOf(':')+1),target))return false;
                device=true;
            }
        }
        return handle && state && device && (!playing || !vendor || activePathMatches(hal,target));
    }

    static boolean routeMatches(int target, String hal, String policy, String audio) {
        if(target!=Protocol.TV && target!=Protocol.OPTICAL)return false;
        Matcher selected=SELECTED.matcher(hal);
        boolean vendor=selected.find();
        if(vendor && (!deviceMatches(selected.group(1),target) || selected.find()))return false;
        if(!vendor && (hal.toLowerCase(java.util.Locale.ROOT).contains("current selected device")
                || hal.contains("Pipeline Type:")))return false;
        boolean classic=CLASSIC_DEVICE.matcher(hal).find() ||
                (policy.contains("Outputs dump:") && policy.contains("Selected Device: {type:"));
        if(!musicMatches(audio,target,classic))return false;
        if(classic)return classicRoute(target,hal,policy,vendor);
        int play=playback(hal,target,vendor);
        if(play<0)return false;
        if(play==0 || play==2){
            return policyActivity(policy)==0
                    && !Pattern.compile("Global active count:\\s*[1-9]").matcher(policy).find()
                    && policyMatches(policy,target);
        }
        if(vendor)return activePathMatches(hal,target);
        return policyMatches(policy,target) && policyActivity(policy)==1;
    }

    private static boolean matches(int target) throws Exception {
        return matches(target, readAudio("media.audio_flinger"));
    }

    private static boolean matches(int target, String hal) throws Exception {
        String audio=readAudio("audio");
        boolean vendorOnly=hasSelection(hal) && !hal.contains("Standby: yes")
                && !CLASSIC_DEVICE.matcher(hal).find() && musicMatches(audio,target,false);
        return routeMatches(target,hal,vendorOnly?"":readAudio("media.audio_policy"),audio);
    }

    private static boolean activePathMatches(String hal, int target) {
        Matcher path = PATH.matcher(hal);
        boolean active = false;
        while (path.find()) {
            if (!path.group(3).matches("[01]")) return false;
            boolean muted = path.group(3).equals("1");
            if (OUTPUTS[target].equals(path.group(1))) {
                if (muted || Integer.parseInt(path.group(2)) == 0) return false;
                active = true;
            } else if (!muted) {
                return false;
            }
        }
        return active;
    }

    private boolean waitFor(int destination) throws Exception {
        for (int attempt = 0; attempt < 8; attempt++) {
            Thread.sleep(attempt == 0 ? 550 : 220);
            if (connection() == destination && matches(destination)) return true;
        }
        return false;
    }

    private boolean switchTo(int original, int target) throws Exception {
        if (original!=Protocol.TV && original!=Protocol.OPTICAL)
            throw new IllegalStateException("Unrecognized starting device");
        // Google can leave a transient recording track when its voice panel closes.
        // Only retry the read before any change. Never re-send or override a new route.
        if (!matches(original)) {
            Thread.sleep(320);
            if(connection()!=original || !matches(original))
                throw new IllegalStateException("Could not verify active TV speaker or S/PDIF. No change.");
        }
        if(connection()!=original)throw new IllegalStateException("Starting device changed");
        if (original == target) {
            System.out.println("Already on " + OUTPUTS[target]);
            return false;
        }
        boolean done = false;
        try {
            done = selectAndVerify(target);
        } finally {
            if (!done && connection() == target) {
                System.err.println("Restored initial route: " + selectAndVerify(original));
            }
        }
        if (!done) throw new IllegalStateException("Output change could not be confirmed");
        System.out.println("Verified " + OUTPUTS[target]);
        return true;
    }

    int run(int action) throws Exception {
        int current = connection();
        if (current != 0 && current != 1) return Protocol.ROUTE_UNVERIFIED;
        if (action == Protocol.STATUS) {
            String hal = readAudio("media.audio_flinger");
            if(!hasSelection(hal) && !hal.contains("Output thread "))return Protocol.NO_HAL_ROUTE;
            String policy=readAudio("media.audio_policy");
            if(!routeMatches(current,hal,policy,readAudio("audio")) || connection()!=current)
                return Protocol.ROUTE_UNVERIFIED;
            return dualPorts(policy) ? Protocol.BOTH_TV+current : current;
        }
        int target = action == Protocol.TOGGLE ? 1 - current : action;
        if (target != 0 && target != 1) return Protocol.UNKNOWN;
        return switchTo(current, target) ? Protocol.CHANGED + target : target;
    }
}
