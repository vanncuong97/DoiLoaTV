package vn.cuong.doiloa;

/** Single-use settling period for an audible receipt after a voice shortcut. */
final class VoiceFeedback {
    static final int CANCEL=-1, PLAY=0;
    static final long LIMIT=2400, QUIET=200;
    private final long started, ticket;
    private long quietSince=-1;
    private boolean done;
    VoiceFeedback(long now,long generation){started=now;ticket=generation;}
    int delay(long now,long generation,boolean busy){
        if(done || generation!=ticket || now<started || now-started>=LIMIT){
            done=true;
            return CANCEL;
        }
        if(busy){quietSince=-1;return 135;}
        if(quietSince<0)quietSince=now;
        long wait=Math.max(started+300,quietSince+QUIET)-now;
        if(wait>0)return (int)Math.min(130,wait);
        done=true;
        return PLAY;
    }
}
