package vn.cuong.doiloa;

/** Backoff for the currently bound service. No references to activities, keys or user commands. */
final class Recovery {
    private static final long[] DELAY={1300,2600,5200,10400,20000,40000,60000};
    private int step;
    private long generation;
    private boolean outstanding;

    synchronized void reset(){
        generation++;
        outstanding=false;
        step=0;
    }
    synchronized long reserve(){
        if(outstanding)return -1;
        outstanding=true;
        return ++generation;
    }
    synchronized long delay(){return DELAY[step];}
    synchronized boolean valid(long ticket){
        return outstanding && ticket==generation;
    }
    synchronized boolean finish(long ticket,int status){
        if(!valid(ticket))return false;
        outstanding=false;
        if(!Protocol.retryable(status) ||
                (step>=3 && (status==Protocol.NO_HAL_ROUTE || status==Protocol.UNKNOWN ||
                             status==Protocol.AUDIO_PENDING))){
            step=0;
            return false;
        }
        if(status!=Protocol.BUSY && step<DELAY.length-1)step++;
        return true;
    }
}
