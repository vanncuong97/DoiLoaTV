package vn.cuong.doiloa;

/** Keeps command codes and monotonic timestamps only. One change per fresh voice query. */
final class VoiceGate {
    static final int NONE = VoiceCommands.NONE;
    static final long MAX_TIME = 14_000, COOL_DOWN = 1800;
    private long started = -1, lastFired = -10000, since, lastSample;
    private int window = -1, candidate = NONE;
    private boolean consumed, finished, listening, resultSeen, early;
    private boolean capturing, composing, tentative;
    private long released = -1;
    void earlyClose(boolean enabled){early=enabled;}
    long stableFor(long now){return now-since;}
    void reset() {
        started = -1; window = -1;
        listening = finished = consumed = resultSeen = false;
        candidate = NONE;
        capturing=composing=tentative=false;
        released=-1;
    }
    void start(long now,int id,boolean speaking) {
        reset(); started=now; window=id; listening=speaking;
    }
    boolean live(long now,int id) {
        return started>=0 && now>=started && now-started<=MAX_TIME && window==id;
    }
    boolean done(){return consumed;}
    int pending(){return candidate;}
    void endSpeech() { listening=false; finished=true; }
    void sample(long now,int id,int action,boolean result) {
        if (!live(now,id) || consumed) return;
        if (action!=candidate) {
            candidate=action;
            since=now;
            capturing=composing=tentative=false;
            released=-1;
            if(!listening) resultSeen=false;
        }
        lastSample=now;
        // A response container can be left over from the previous search.
        // It must not end active speech or accelerate the ambiguous "đổi loa" prefix.
        if(result && !listening && action!=NONE && action!=Protocol.TOGGLE) resultSeen=true;
    }
    // Only for a matching query. Missing audio metadata is not a release event.
    void input(long now, int recording, boolean editing, boolean ellipsis) {
        if (consumed || candidate==NONE || !early) return;
        if(recording==1)capturing=true;
        if(recording==0)capturing=false;
        composing=editing;
        tentative=ellipsis;
        if(capturing || composing) released=-2;
        else if(released==-2) released=now;
    }
    boolean held(){return capturing || composing;}
    long delay(long now) {
        if (consumed || candidate==NONE || started<0 || now-started>MAX_TIME) return -1;
        // If Google reports active speech, wait until the recognizer stops.
        if (listening && !finished) return 220;
        if (held()) return 110;
        long stable = finished ? 230 : candidate==Protocol.TOGGLE ? 1280 : resultSeen ? 240 : 520;
        // Keep the open-ended prefix slow. Absolute targets have been re-read on the same plate.
        if(early && candidate!=Protocol.TOGGLE)stable=125;
        if (tentative && !finished) stable=Math.max(stable,470);
        if (released>=0)stable=Math.max(stable,released-since+65);
        return Math.max(0,Math.max(since+stable,lastFired+COOL_DOWN)-now);
    }
    int take(long now,int id,int reread) {
        if (!live(now,id) || candidate==NONE || candidate!=reread || delay(now)!=0) return NONE;
        return commit(now);
    }
    // On this TV Google often closes the overlay instead of emitting a speech-end event.
    // Only use a fresh, repeatedly observed exact target. Never assume a prefix is final.
    int takeOnClose(long now,int id) {
        if(!live(now,id) || consumed || listening || held() || (tentative && !finished) || now-lastFired<COOL_DOWN ||
                candidate==NONE || now-lastSample>480 || lastSample-since<60 ||
                now-since<(candidate==Protocol.TOGGLE ? 800 : 100)) return NONE;
        return commit(now);
    }
    // An independent final recognizer result replaces the timer, never the cooldown.
    int takeVerified(long now,int id,int action){
        if(!live(now,id) || consumed || !early || action==NONE || candidate!=action
                || now-lastFired<COOL_DOWN)return NONE;
        return commit(now);
    }
    private int commit(long now) {
        consumed=true;
        lastFired=now;
        int action=candidate;
        candidate=NONE;
        return action;
    }
}
