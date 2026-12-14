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
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/** Only verified Google Vietnamese voice 7 may speak the app's fixed feedback phrases. */
final class GoogleReader {
    private GoogleReader() {}

    private static final String GOOGLE = "com.google.android.tts";
    private static final String VOICE_ID = "vi-vn-x-gft-network";
    private static final Locale VI = Locale.forLanguageTag("vi-VN");
    private static final HandlerThread THREAD = new HandlerThread("DoiLoa-Speech");
    static { THREAD.start(); }
    private static final Handler QUEUE = new Handler(THREAD.getLooper());
    private static final AtomicInteger serial = new AtomicInteger();
    private static final Runnable IDLE_RELEASE = GoogleReader::release;

    private static volatile String state = "idle", resolved = "-", reason = "-";
    private static volatile int completed, failed, started, lastResult = -1, lastError, lang = -99, missing;
    private static volatile boolean network;
    private static volatile long lastBytes;

    // The speech thread owns the engine and all pending work.
    private static TextToSpeech engine;
    private static Context app;
    private static boolean ready;
    private static long instance;
    private static String playing;
    private static Runnable queued;
    private static int activeResult;

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("feedback25", Context.MODE_PRIVATE);
    }
    static int rate(Context c) { return prefs(c).getInt("rate", 100); }
    static int volume(Context c) { return prefs(c).getInt("volume", 70); }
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
                + " rate=" + rate(c) + " volume=" + volume(c)
                + " tts=" + state + " lang=" + lang + " missing=" + missing
                + " selected=" + VOICE_ID + " resolved=" + resolved + " network=" + network
                + " starts=" + started + " spoken=" + completed + " failed=" + failed
                + " spokeResult=" + lastResult + " bytes=" + lastBytes
                + " detail=" + reason + " error=" + lastError;
    }

    static String hint() {
        switch (state) {
            case "missing": return "Thiếu Giọng 7. Hãy cập nhật bộ đọc Google trên TV.";
            case "unavailable": return "Kiểm tra xem bộ đọc Google đã được bật trên TV chưa.";
            case "error": return "Chưa đọc được Giọng 7. Hãy kiểm tra kết nối Internet.";
            case "muted": return "TV đang tắt tiếng.";
            case "loading": return "Đang kiểm tra Giọng 7 của Google…";
            case "speaking": return "Đang đọc bằng Giọng 7 của Google…";
            default: return "Giọng 7 của Google cần kết nối Internet.";
        }
    }

    static void warm(Context context) {
        defaults(context);
        Context c = context.getApplicationContext();
        QUEUE.post(() -> {
            app = c;
            init();
        });
    }

    static void cancel() {
        serial.incrementAndGet();
        QUEUE.post(GoogleReader::stop);
    }

    private static void stop() {
        queued = null;
        if (playing == null) return;
        playing = null;
        try { engine.stop(); } catch (RuntimeException ignored) {}
        if ("speaking".equals(state)) state = "ready";
    }

    private static void release() {
        stop();
        instance++;
        if (engine != null) {
            try { engine.shutdown(); } catch (RuntimeException ignored) {}
        }
        engine = null;
        ready = false;
    }

    private static void init() {
        QUEUE.removeCallbacks(IDLE_RELEASE);
        QUEUE.postDelayed(IDLE_RELEASE, 180000);
        if (engine != null) return;
        final long ticket = ++instance;
        resolved = "-";
        network = false;
        missing = 0;
        lang = -99;
        state = "loading";
        try {
            engine = new TextToSpeech(app, status -> QUEUE.post(() -> initialized(ticket, status)), GOOGLE);
            QUEUE.postDelayed(() -> {
                if (ticket == instance && !ready) unavailable("init_timeout");
            }, 9000);
        } catch (RuntimeException ex) {
            unavailable("init");
        }
    }

    private static void unavailable(String detail) {
        reason = detail;
        state = "unavailable";
        if (queued != null) failed++;
        release();
    }

    private static void missingVoice(String detail) {
        missing = 1;
        state = "missing";
        reason = detail;
        if (ready || queued != null) failed++;
        release();
    }

    private static boolean isPinned(Voice voice) {
        return voice != null && VOICE_ID.equals(voice.getName())
                && voice.isNetworkConnectionRequired()
                && voice.getLocale() != null && "vi".equals(voice.getLocale().getLanguage())
                && (voice.getFeatures() == null
                    || !voice.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED));
    }

    private static boolean verifyVoice() {
        Voice voice = engine.getVoice();
        resolved = voice == null ? "-" : voice.getName();
        network = voice != null && voice.isNetworkConnectionRequired();
        return isPinned(voice);
    }

    private static void initialized(long ticket, int status) {
        if (ticket != instance || engine == null) return;
        if (status != TextToSpeech.SUCCESS) {
            unavailable("init_" + status);
            return;
        }
        try {
            boolean google = false;
            for (TextToSpeech.EngineInfo info : engine.getEngines()) {
                if (GOOGLE.equals(info.name)) {
                    google = true;
                    break;
                }
            }
            if (!google) {
                unavailable("no_google");
                return;
            }
            lang = engine.isLanguageAvailable(VI);
            Set<Voice> catalog = engine.getVoices();
            Voice pinned = null;
            if (catalog != null) {
                for (Voice voice : catalog) {
                    if (isPinned(voice)) {
                        pinned = voice;
                        break;
                    }
                }
            }
            if (pinned == null) {
                missingVoice("voice_not_available");
                return;
            }
            if (engine.setVoice(pinned) != TextToSpeech.SUCCESS || !verifyVoice()) {
                missingVoice("voice_not_loaded");
                return;
            }
            engine.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            engine.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) {
                    QUEUE.post(() -> {
                        if (id.equals(playing)) {
                            started++;
                            lastBytes = 0;
                        }
                    });
                }
                @Override public void onAudioAvailable(String id, byte[] audio) {
                    int length = audio.length;
                    QUEUE.post(() -> {
                        if (id.equals(playing)) lastBytes += length;
                    });
                }
                @Override public void onDone(String id) { QUEUE.post(() -> finish(id, 0)); }
                @Override public void onError(String id) { onError(id, TextToSpeech.ERROR); }
                @Override public void onError(String id, int code) { QUEUE.post(() -> finish(id, code)); }
            });
            ready = true;
            state = "ready";
            reason = "-";
            Runnable job = queued;
            queued = null;
            if (job != null) job.run();
        } catch (RuntimeException ex) {
            unavailable(ex.getClass().getSimpleName());
        }
    }

    private static void finish(String id, int error) {
        if (!id.equals(playing)) return;
        playing = null;
        lastError = error;
        if (error == 0) {
            completed++;
            lastResult = activeResult;
            state = "ready";
            reason = "-";
        } else if (error == TextToSpeech.ERROR_NOT_INSTALLED_YET) {
            missingVoice("voice_not_installed");
        } else {
            failed++;
            state = "error";
            reason = "utterance";
            release();
        }
    }

    static void say(Context context, int result, long delay) {
        if (!enabled(context)) return;
        Context c = context.getApplicationContext();
        int id = serial.incrementAndGet();
        long start = SystemClock.elapsedRealtime();
        QUEUE.post(() -> {
            if (id != serial.get()) return;
            app = c;
            stop();
            init();
            Runnable job = () -> {
                long elapsed = SystemClock.elapsedRealtime() - start;
                QUEUE.postDelayed(() -> play(id, result, start), Math.max(0, delay - elapsed));
            };
            if (ready) job.run();
            else if (engine != null) queued = job;
        });
    }

    private static void play(int id, int result, long start) {
        if (!ready || engine == null || serial.get() != id || !enabled(app)
                || SystemClock.elapsedRealtime() - start > 5500) return;
        try {
            AudioManager audio = app.getSystemService(AudioManager.class);
            if (audio == null || audio.isStreamMute(AudioManager.STREAM_MUSIC)
                    || audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
                state = "muted";
                return;
            }
            // An engine reconnect can reset the voice after warm-up.
            if (!verifyVoice()) {
                missingVoice("voice_changed");
                return;
            }
            engine.setSpeechRate(rate(app) / 100f);
            Bundle args = new Bundle();
            args.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume(app) / 100f);
            if (serial.get() != id) return;
            String key = "prompt-" + id;
            playing = key;
            activeResult = result;
            state = "speaking";
            if (engine.speak(Feedback.spoken(result), TextToSpeech.QUEUE_FLUSH, args, key)
                    != TextToSpeech.SUCCESS) {
                finish(key, TextToSpeech.ERROR);
                return;
            }
            QUEUE.postDelayed(() -> {
                if (key.equals(playing)) {
                    try { engine.stop(); } catch (RuntimeException ignored) {}
                    finish(key, -99);
                }
            }, 7500);
        } catch (RuntimeException ex) {
            state = "error";
            reason = ex.getClass().getSimpleName();
            failed++;
            release();
        }
    }
}
