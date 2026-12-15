package vn.cuong.doiloa;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

/** Four fixed local recordings. Only the speech thread owns the media player. */
final class NoticeReader {
    private NoticeReader() {}

    private static final AtomicInteger serial = new AtomicInteger();
    private static final class Worker {
        static final HandlerThread thread = new HandlerThread("AudioSwitch-Notice");
        static { thread.start(); }
        static final Handler queue = new Handler(thread.getLooper());
    }

    private static MediaPlayer player;
    private static volatile String state = "idle";
    private static volatile int started, completed, failed, lastResult = -1, durationMs;

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("feedback25", Context.MODE_PRIVATE);
    }
    static boolean enabled(Context c) { return prefs(c).getBoolean("read", true); }
    static boolean visible(Context c) { return prefs(c).getBoolean("show", true); }

    static void defaults(Context c) {
        if (!prefs(c).contains("migrated")) {
            if (!c.getSharedPreferences("chime", Context.MODE_PRIVATE).contains("enabled")) {
                Chime.setEnabled(c, false);
            }
            prefs(c).edit().putBoolean("migrated", true).apply();
        }
    }

    static String report(Context c) {
        return "reader=" + enabled(c) + " show=" + visible(c) + " chime=" + Chime.enabled(c)
                + " source=apk state=" + state + " starts=" + started + " spoken=" + completed
                + " failed=" + failed + " spokeResult=" + lastResult + " durationMs=" + durationMs;
    }

    static void cancel() {
        int id = serial.incrementAndGet();
        Worker.queue.post(() -> { if (serial.get() == id) release("idle"); });
    }

    private static void release(String status) {
        MediaPlayer old = player;
        player = null;
        if (old != null) old.release();
        state = status;
    }

    static void say(Context context, int result, long delay) {
        int clip = Feedback.clip(result);
        if (clip == 0 || !enabled(context)) return;
        int id = serial.incrementAndGet();
        Context app = context.getApplicationContext();
        long requested = SystemClock.elapsedRealtime();
        Worker.queue.post(() -> {
            if (serial.get() != id) return;
            release("waiting");
            Worker.queue.postDelayed(() -> play(app, id, clip, result, requested), delay);
        });
    }

    private static void play(Context app, int id, int clip, int result, long requested) {
        if (serial.get() != id) return;
        if (!enabled(app) || SystemClock.elapsedRealtime() - requested > 4000) {
            release("idle");
            return;
        }
        try {
            AudioManager audio = app.getSystemService(AudioManager.class);
            if (audio == null || audio.isStreamMute(AudioManager.STREAM_MUSIC)
                    || audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
                release("muted");
                return;
            }
            MediaPlayer p = player = new MediaPlayer();
            // Use the current movie output. Do not take audio focus or change the TV volume.
            p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            try (AssetFileDescriptor fd = app.getResources().openRawResourceFd(clip)) {
                if (fd == null) throw new IOException("Prompt is compressed");
                p.setDataSource(fd);
            }
            p.setOnCompletionListener(m -> {
                if (player != m || serial.get() != id) return;
                completed++;
                release("done");
            });
            p.setOnErrorListener((m, what, extra) -> {
                if (player == m) { failed++; release("error"); }
                return true;
            });
            p.prepare();
            float gain = Math.max(0, Math.min(100, prefs(app).getInt("volume", 70))) / 100f;
            p.setVolume(gain, gain);
            int rate = Math.max(75, Math.min(140, prefs(app).getInt("rate", 100)));
            durationMs = p.getDuration();
            if (serial.get() != id || !enabled(app) || audio.isStreamMute(AudioManager.STREAM_MUSIC)) {
                release("idle");
                return;
            }
            if (rate != 100) p.setPlaybackParams(p.getPlaybackParams().setSpeed(rate / 100f));
            p.start();
            lastResult = result;
            started++;
            state = "playing";
            Worker.queue.postDelayed(() -> {
                if (player == p && serial.get() == id) { failed++; release("timeout"); }
            }, 5000);
        } catch (IOException | RuntimeException failure) {
            failed++;
            release("error");
        }
    }
}
