package vn.cuong.doiloa;

/** JVM regression checks. Uses synthetic time, no speech text, TV or network. */
public final class VoiceTimingSweep {
    private static int checks;
    private static void require(boolean test){
        if (!test) throw new AssertionError("timing invariant "+checks);
        ++checks;
    }
    public static void main(String[] args){
        for(int tick=1;tick<=180;tick++){
            for(int first=0;first<=600;first+=30){
                for(int action=0;action<=1;action++){
                    VoiceGate gate=new VoiceGate();
                    gate.earlyClose(true);
                    gate.start(0,7,false);
                    gate.sample(first,7,action,false);
                    int sent=0;
                    for(int now=first+tick;now<=first+1100;now+=tick){
                        gate.sample(now,7,action,false);
                        gate.input(now,0,false,false);
                        require(gate.take(now,8,action)==VoiceCommands.NONE);
                        require(gate.take(now,7,1-action)==VoiceCommands.NONE);
                        if(gate.take(now,7,action)==action){
                            require(now-first>=125 && now-first<125+tick);
                            ++sent;
                        }
                        if (sent!=0) require(gate.takeOnClose(now,7)==VoiceCommands.NONE);
                    }
                    require(sent==1);
                }
            }
            for(int end=0;end<=2700;end+=40){
                VoiceFeedback feedback=new VoiceFeedback(0,5);
                int played=0;
                for(int now=0;now<=3000;now+=tick){
                    int outcome=feedback.delay(now,5,now<end);
                    if(outcome==VoiceFeedback.PLAY){
                        require(now>=300 && now>=end+200 && now<VoiceFeedback.LIMIT);
                        ++played;
                    }
                }
                require(played<=1);
                if(end+200+2*tick<VoiceFeedback.LIMIT)require(played==1);
            }
        }
        System.out.println("Timing invariants passed: "+checks);
    }
}
