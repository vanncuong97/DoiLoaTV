package vn.cuong.doiloa;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.AudioRecordingConfiguration;
import android.media.AudioPlaybackConfiguration;
import android.media.MediaRecorder;

/** Momentary public audio state only. No callbacks, microphone, client identities or samples. */
final class VoiceAudio {
    private VoiceAudio(){}
    static int recognition(Context c){
        try{
            AudioManager audio=c.getSystemService(AudioManager.class);
            if(audio!=null){
                for(AudioRecordingConfiguration item:audio.getActiveRecordingConfigurations()){
                    if(item.getClientAudioSource()==MediaRecorder.AudioSource.VOICE_RECOGNITION
                            && (android.os.Build.VERSION.SDK_INT<29 || !item.isClientSilenced()))return 1;
                }
                return 0;
            }
        }catch(RuntimeException ignored){}
        return -1;
    }
    static boolean assistantSpeaking(Context c){
        try{
            AudioManager audio=c.getSystemService(AudioManager.class);
            if(audio!=null){
                for(AudioPlaybackConfiguration item:audio.getActivePlaybackConfigurations()){
                    if(item.getAudioAttributes().getUsage()==AudioAttributes.USAGE_ASSISTANT)return true;
                }
            }
        }catch(RuntimeException ignored){}
        return false;
    }
}
