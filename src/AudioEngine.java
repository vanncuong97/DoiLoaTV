package vn.cuong.doiloa;

import android.os.Build;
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
        Class<?> attrs = Class.forName("android.media.AudioDeviceAttributes");
        spdif = attrs.getConstructor(int.class, String.class, String.class).newInstance(SPDIF, "", "Spdif");
        setConnection = Class.forName("android.media.IAudioService").getMethod(
                "setWiredDeviceConnectionState", attrs, int.class, String.class);
        getConnection = Class.forName("android.media.AudioSystem").getMethod(
                "getDeviceConnectionState", int.class, String.class);
        if (getConnection.getReturnType() != int.class || setConnection.getReturnType() != void.class)
            throw new NoSuchMethodException("Incompatible audio API");
    }

    private int connection() throws Exception {
        return (int) getConnection.invoke(null, SPDIF, "");
    }

    static boolean settingsSideEffect(Throwable cause, String firmware) {
        if (!(cause instanceof SecurityException)
                || !"Package android does not belong to 2000".equals(cause.getMessage())) return false;
        // Binder sometimes omits the remote stack on this exact firmware.
        if (cause.getCause() == null) return "V816.0.25.12.21.ULBMIXM".equals(firmware);
        String trace = cause.getCause().getMessage();
        return trace != null && trace.contains("com.android.providers.settings.SettingsProvider.mutateGlobalSetting(");
    }

    private boolean selectAndVerify(int destination) throws Exception {
        try {
            setConnection.invoke(service, spdif, destination, "com.android.shell");
        } catch (InvocationTargetException error) {
            // On this Xiaomi build the audio service may finish routing before a separate
            // SettingsProvider write fails. Leave that write denied. Never repeat the command.
            if (!RouteSupport.tested(Build.DEVICE, Build.MODEL, Build.VERSION.SDK_INT)
                    || !settingsSideEffect(error.getCause(), Build.VERSION.INCREMENTAL) || connection() != destination) throw error;
            System.err.println("System setting was not saved. Checking live output twice.");
            if (!waitFor(destination)) return false;
            Thread.sleep(400);
            return connection() == destination && matches(destination);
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

    // Lines prefixed by a dash are historical mixer dumps, not live playback threads.
    private static final Pattern STANDBY = Pattern.compile("(?m)^  Standby: yes[ \\t]*$");

    // Recording threads share AudioFlinger's "Standby" label with playback.
    // Only ignore a known RECORD section; never ignore an active output or ambiguous data.
    private static final Pattern THREAD_STATE = Pattern.compile(
            "(?m)^(Input thread [^\\n]*\\(RECORD\\):|[^ \\n][^\\n]* thread [^\\n]*:|  Standby: (?:yes|no)[ \\t]*)$");
    private static boolean outputIdle(String dump) {
        boolean record=false,seen=false;
        Matcher row=THREAD_STATE.matcher(dump);
        while(row.find()){
            String line=row.group();
            if(line.startsWith("  Standby: ")){
                if(!record){
                    if(line.trim().equals("Standby: no"))return false;
                    seen=true;
                }
                record=false;
            }else record=line.startsWith("Input thread ") && line.endsWith("(RECORD):");
        }
        return seen;
    }

    // Xiaomi can retain a stale mixer patch in standby. The policy points to the
    // next playback device. During playback require the actual active audio path.
    static boolean routeMatches(int target, String hal, String policy, String audio) {
        if (target != Protocol.TV && target != Protocol.OPTICAL) return false;
        String device = "AUDIO_DEVICE_OUT_" + OUTPUTS[target];
        String route = "0x[0-9a-f]+\\s*\\(" + device + "\\)";
        Matcher selected = Pattern.compile("current selected device: ([^\\n]*)").matcher(hal);
        if (!selected.find() || !selected.group(1).trim().matches(route) || selected.find()) return false;
        String musicDevice = target == Protocol.TV ? "speaker(2)" : "spdif(80000)";
        if (!Pattern.compile("(?m)^\\s*- STREAM_MUSIC:\\s*\\n(?:[^\\n]*\\n){0,10}?\\s*Devices: "
                + Pattern.quote(musicDevice) + "\\s*$").matcher(audio).find()) return false;

        boolean idle = policy.contains("Global active count: 0")
                && !Pattern.compile("Global active count:\\s*[1-9]").matcher(policy).find()
                && outputIdle(hal);
        if (idle) {
            String next = "STRATEGY_MEDIA[^\\n]*\\n\\s*Selected Device: \\{" + device + ",";
            return Pattern.compile(next).matcher(policy).find();
        }
        return Pattern.compile("(?m)^  Output devices: " + route).matcher(hal).find()
                && activePathMatches(hal, target);
    }

    private static boolean matches(int target) throws Exception {
        return matches(target, readAudio("media.audio_flinger"));
    }

    private static boolean matches(int target, String hal) throws Exception {
        String policy = STANDBY.matcher(hal).find() ? readAudio("media.audio_policy") : "";
        return routeMatches(target, hal, policy, readAudio("audio"));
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
            if (!hal.contains("current selected device:")) return Protocol.NO_HAL_ROUTE;
            return matches(current, hal) && connection() == current ? current : Protocol.ROUTE_UNVERIFIED;
        }
        int target = action == Protocol.TOGGLE ? 1 - current : action;
        if (target != 0 && target != 1) return Protocol.UNKNOWN;
        return switchTo(current, target) ? Protocol.CHANGED + target : target;
    }
}
