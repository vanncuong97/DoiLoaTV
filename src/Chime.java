package vn.cuong.doiloa;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.SystemClock;
import android.util.Log;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Short result cues on the normal media path. */
final class Chime {
    private static final int RATE = 48000;
    private static final int LEAD_MS = 125;
    private static final int DRAIN_MS = 55;
    private static final AtomicInteger generation = new AtomicInteger();

    // Keep at most the newest pending cue. The worker exits when idle.
    private static final ThreadPoolExecutor worker = new ThreadPoolExecutor(
            0, 1, 3, TimeUnit.SECONDS, new ArrayBlockingQueue<>(1),
            r -> new Thread(r, "DoiLoa-Chime"), new ThreadPoolExecutor.DiscardOldestPolicy());

    private Chime() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("chime", Context.MODE_PRIVATE);
    }

    static boolean enabled(Context context) {
        return prefs(context).getBoolean("enabled", true);
    }

    static void setEnabled(Context context, boolean value) {
        prefs(context).edit().putBoolean("enabled", value).apply();
        if (!value) cancel();
    }

    static void cancel() {
        generation.incrementAndGet();
    }

    static void playStatus(Context context, int result) {
        Context app = context.getApplicationContext();
        int token = generation.incrementAndGet();
        worker.execute(() -> {
            try {
                playOnce(app, result, token);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } catch (RuntimeException failure) {
                // Feedback is optional. A busy or unavailable mixer must not affect switching.
                Log.w("DoiLoaChime", "Cue skipped", failure);
            }
        });
    }

    private static void playOnce(Context app, int result, int token) throws InterruptedException {
        if (generation.get() != token || !enabled(app)) return;
        AudioManager audio = app.getSystemService(AudioManager.class);
        if (audio == null || audio.isStreamMute(AudioManager.STREAM_MUSIC)
                || audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) return;

        short[] pcm = statusPcm(result);
        // Match movie routing, with no preferred device, focus request or volume override.
        AudioTrack track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.length * 2).build();
        try {
            if (track.write(pcm, 0, pcm.length) != pcm.length
                    || generation.get() != token || audio.isStreamMute(AudioManager.STREAM_MUSIC)) return;
            track.play();
            long deadline = SystemClock.elapsedRealtime() + 1500;
            while (generation.get() == token && SystemClock.elapsedRealtime() < deadline
                    && track.getPlaybackHeadPosition() < pcm.length) {
                Thread.sleep(20);
            }
        } finally {
            track.release();
        }
    }

    static short[] statusPcm(int result) {
        switch (result) {
            case Protocol.TV:
            case Protocol.OPTICAL:
                return Notes.ACK;
            case Protocol.CHANGED + Protocol.TV:
                return Notes.DOWN;
            case Protocol.CHANGED + Protocol.OPTICAL:
                return Notes.UP;
            default:
                return Notes.WARNING;
        }
    }

    // Generated once, off the UI thread. The leading silence lets the optical receiver lock.
    private static final class Notes {
        static final short[] DOWN = changed(880.0, 587.33);
        static final short[] UP = changed(587.33, 880.0);
        static final short[] ACK = acknowledgement();
        static final short[] WARNING = warning();

        private static short[] buffer(int soundMs) {
            return new short[(LEAD_MS + soundMs + DRAIN_MS) * RATE / 1000];
        }

        private static short[] changed(double first, double second) {
            short[] pcm = buffer(145 + 330);
            addNote(pcm, 0, 330, first, 4100);
            addNote(pcm, 145, 330, second, 4550);
            return pcm;
        }

        private static short[] acknowledgement() {
            short[] pcm = buffer(210);
            addNote(pcm, 0, 210, 740.0, 2800);
            return pcm;
        }

        private static short[] warning() {
            short[] pcm = buffer(125 + 180);
            addNote(pcm, 0, 105, 392.0, 2650);
            addNote(pcm, 125, 180, 329.63, 2500);
            return pcm;
        }

        private static void addNote(short[] pcm, int offsetMs, int durationMs,
                                    double frequency, int gain) {
            int start = (LEAD_MS + offsetMs) * RATE / 1000;
            int length = durationMs * RATE / 1000;
            for (int i = 0; i < length; i++) {
                double t = (double) i / RATE;
                double attack = Math.min(1.0, t / 0.009);
                double fade = Math.min(1.0, (length - 1 - i) / (RATE * 0.050));
                double envelope = attack * attack * fade * Math.exp(-10.8 * t);
                pcm[start + i] += (short) (gain * envelope * bell(frequency, t));
            }
        }

        private static double bell(double frequency, double t) {
            double phase = 2.0 * Math.PI * frequency * t;
            return Math.sin(phase) + Math.exp(-16 * t)
                    * (0.19 * Math.sin(2.01 * phase) + 0.075 * Math.sin(3.84 * phase));
        }
    }
}
