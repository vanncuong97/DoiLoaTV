package vn.cuong.doiloa;

public final class RoutingTest {
    static void verify(boolean ok) { if(!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        String optical = "AUDIO_DEVICE_OUT_SPDIF";
        String speaker = "AUDIO_DEVICE_OUT_SPEAKER";
        String oldDevice = "  Standby: yes\n  Output devices: 0x2 ("+speaker+")\n  0 Tracks\n"
                +" |+- current selected device: 0x00080000("+optical+")\n";
        String idle = "     Global active count: 0\n Audio Patches (1):\n"
                +"    -STRATEGY_MEDIA (id: 20)\n      Selected Device: {"+optical+", @:}\n";
        String audio = "- STREAM_MUSIC:\n   Muted: false\n   Devices: spdif(80000)\n";
        String tv = audio.replace("spdif(80000)","speaker(2)");
        String now = oldDevice.replace("Standby: yes","Standby: no").replace(speaker,optical)
                +" - Pipeline Type: SPDIF, path: optical\n - Vol. index: 47, Gain: -93 mute: 0\n";
        verify(AudioEngine.routeMatches(1,oldDevice,idle,audio));
        verify(AudioEngine.routeMatches(0,oldDevice.replace(speaker,"STALE").replace(optical,speaker),
                idle.replace(optical,speaker),tv));
        verify(AudioEngine.routeMatches(1,oldDevice.replace("0x2 ("+speaker+")"," (Empty device types)"),
                idle.replace("(1)","(0)"),audio));
        verify(!AudioEngine.routeMatches(1,oldDevice,idle.replace(optical,speaker),audio));
        verify(!AudioEngine.routeMatches(1,oldDevice,idle,tv));
        verify(!AudioEngine.routeMatches(1,oldDevice.replace(optical,speaker),idle,audio));
        verify(!AudioEngine.routeMatches(1,oldDevice,idle+"Global active count: 1\n",audio));
        verify(!AudioEngine.routeMatches(1,oldDevice,"",audio));
        verify(!AudioEngine.routeMatches(1,oldDevice.replace("Standby: yes","Standby: no"),idle,audio));
        verify(AudioEngine.routeMatches(1,now,"",audio));
        verify(!AudioEngine.routeMatches(1,now.replace("mute: 0","mute: 1"),"",audio));
        verify(!AudioEngine.routeMatches(1,now+" - Pipeline Type: SPEAKER, path: tv\n - Vol. index: 21, Gain: -250 mute: 0\n","",audio));
        verify(AudioEngine.routeMatches(1,oldDevice + "-   Standby: no\n-   Standby: yes\n",idle,audio));
        verify(!AudioEngine.routeMatches(1,oldDevice + "  Standby: no\n",idle,audio));
        verify(!AudioEngine.routeMatches(1,now.replace("  Output devices:", "-   Output devices:"),"",audio));
        String input="Input thread 0x121, name AudioIn_76, tid 1888, type 3 (RECORD):\n  Standby: no\n  Output devices:  (Empty device types)\n";
        String mix="Output thread 0x12, name AudioOut_5, tid 1, type 0 (MIXER):\n  Standby: yes\n";
        verify(AudioEngine.routeMatches(1,oldDevice+mix+input,idle,audio));
        verify(!AudioEngine.routeMatches(1,oldDevice+mix.replace("yes","no")+input,idle,audio));
        verify(!AudioEngine.routeMatches(1,oldDevice+input+mix.replace("yes","no"),idle,audio));
        verify(!AudioEngine.routeMatches(1,oldDevice+input.replace("RECORD","UNKNOWN"),idle,audio));
        verify(!AudioEngine.routeMatches(1,oldDevice+input,idle.replace(optical,speaker),audio));
        verify(!AudioEngine.routeMatches(1,oldDevice+input,idle+"Global active count: 1\\n",audio));
        verify(!AudioEngine.routeMatches(1,now.replace("mute: 0","mute: 2"),"",audio));
        verify(!AudioEngine.routeMatches(0,now,"",tv));
        verify(!AudioEngine.routeMatches(1,oldDevice+"current selected device: 0x2("+speaker+")\n",idle,audio));
        verify(!AudioEngine.routeMatches(1,now.replace("("+optical+")","("+optical+") + speaker"),"",audio));
        verify(!AudioEngine.routeMatches(-1,oldDevice,idle,audio));
        verify(!AudioEngine.routeMatches(1,"",idle,audio));
        String attribution="Package android does not belong to 2000";
        String provider="com.android.providers.settings.SettingsProvider.mutateGlobalSetting(";
        verify(!AudioEngine.settingsSideEffect(null,"other"));
        verify(!AudioEngine.settingsSideEffect(new SecurityException(attribution),"other"));
        verify(!AudioEngine.settingsSideEffect(new SecurityException("MODIFY_AUDIO_ROUTING",new Throwable(provider)),"other"));
        verify(!AudioEngine.settingsSideEffect(new SecurityException(attribution,new Throwable("IAudioService")),"other"));
        verify(AudioEngine.settingsSideEffect(new SecurityException(attribution,new Throwable(provider)),"other"));
        verify(AudioEngine.settingsSideEffect(new SecurityException(attribution),"V816.0.25.12.21.ULBMIXM"));
        verify(!AudioEngine.settingsSideEffect(new SecurityException("Permission denied"),"V816.0.25.12.21.ULBMIXM"));
        System.out.println("34 routing checks OK");
    }
}
