package vn.cuong.doiloa;

public final class RoutingTest {
    static int checks;
    static void verify(boolean ok) { ++checks; if(!ok) throw new AssertionError("case "+checks); }
    public interface Legacy {
        void setWiredDeviceConnectionState(int type,int state,String addr,String name,String caller);
    }
    public interface Dual extends Legacy {
        void setWiredDeviceConnectionState(Object attrs,int state,String caller);
    }
    public interface WrongResult extends Legacy {
        int setWiredDeviceConnectionState(Object attrs,int state,String caller);
    }
    public static void main(String[] args) throws Exception {
        verify(AudioEngine.findSetter(Legacy.class,null).getParameterCount()==5);
        verify(AudioEngine.findSetter(Legacy.class,Object.class).getParameterCount()==5);
        verify(AudioEngine.findSetter(Dual.class,Object.class).getParameterCount()==3);
        for(Class<?> unsupported:new Class<?>[]{Object.class,WrongResult.class}){
            try{AudioEngine.findSetter(unsupported,Object.class);verify(false);}
            catch(NoSuchMethodException expected){verify(true);}
        }
        String optical = "AUDIO_DEVICE_OUT_SPDIF";
        String speaker = "AUDIO_DEVICE_OUT_SPEAKER";
        String oldDevice = "  Standby: yes\n  Output devices: 0x2 ("+speaker+")\n  0 Tracks\n"
                +" |+- current selected device: 0x00080000("+optical+")\n";
        String idle = "     Global active count: 0\n Audio Patches (1):\n"
                +"    -STRATEGY_MEDIA (id: 20)\n      Selected Device: {"+optical+", @:}\n";
        String audio = "- STREAM_MUSIC:\n   Muted: false\n   Devices: spdif(80000)\n";
        String tv = audio.replace("spdif(80000)","speaker(2)");
        String now = oldDevice.replace("Standby: yes","Standby: no").replace(speaker,optical).replace("0x2 (","0x80000 (")
                +" - Pipeline Type: SPDIF, path: optical\n - Vol. index: 47, Gain: -93 mute: 0\n";
        verify(AudioEngine.routeMatches(1,oldDevice,idle,audio));
        verify(AudioEngine.routeMatches(0,oldDevice.replace(speaker,"STALE").replace(optical,speaker).replace("0x00080000","0x2"),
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
        verify(!AudioEngine.settingsSideEffect(null));
        verify(!AudioEngine.settingsSideEffect(new SecurityException(attribution)));
        verify(!AudioEngine.settingsSideEffect(new SecurityException("MODIFY_AUDIO_ROUTING",new Throwable(provider))));
        verify(!AudioEngine.settingsSideEffect(new SecurityException(attribution,new Throwable("IAudioService"))));
        verify(AudioEngine.settingsSideEffect(new SecurityException(attribution,new Throwable(provider))));
        verify(AudioEngine.missingTrace(new SecurityException(attribution)));
        verify(!AudioEngine.missingTrace(new SecurityException("Permission denied")));
        verify(!AudioEngine.missingTrace(new SecurityException(attribution,new Throwable("Other service"))));
        String speakerMix=mix+"  Output devices: 0x2 ("+speaker+")\n";
        String opticalMix=mix.replace("yes","no")+"  Output devices: 0x80000 ("+optical+")\n";
        String active=idle.replace("count: 0","count: 1");
        verify(AudioEngine.routeMatches(0,speakerMix,idle.replace(optical,speaker),tv));
        verify(AudioEngine.routeMatches(1,opticalMix,active,audio));
        verify(AudioEngine.routeMatches(1,speakerMix+opticalMix+input,active,audio));
        verify(!AudioEngine.routeMatches(1,opticalMix,active.replace(optical,speaker),audio));
        verify(!AudioEngine.routeMatches(1,opticalMix,idle,audio));
        verify(!AudioEngine.routeMatches(1,opticalMix+speakerMix.replace("yes","no"),active,audio));
        verify(!AudioEngine.routeMatches(1,opticalMix.replace("0x80000","0x2"),active,audio));
        verify(!AudioEngine.routeMatches(1,now.replace("0x00080000","0x2"),active,audio));
        verify(!AudioEngine.routeMatches(1,now.replace("0x80000 ("+optical+")","0x80000 ("+optical+")|HDMI"),active,audio));
        verify(!AudioEngine.routeMatches(1,now,active,audio.replace("   Devices:", "- STREAM_RING:\n   Devices:")));
        verify(!AudioEngine.routeMatches(1,now,active,audio+tv));
        verify(!AudioEngine.routeMatches(1,oldDevice,idle+idle,audio));
        verify(!AudioEngine.routeMatches(1,oldDevice,idle.replace("@:}","@:}, {AUDIO_DEVICE_OUT_HDMI, @:}"),audio));
        verify(!AudioEngine.routeMatches(1,opticalMix+"current selected device: ?\n",active,audio));
        verify(!AudioEngine.routeMatches(1,opticalMix+"Pipeline Type: SPEAKER\n",active,audio));
        verify(!AudioEngine.routeMatches(1,speakerMix+input,active,audio));
        verify(!AudioEngine.routeMatches(1,opticalMix.replace("AUDIO_DEVICE_OUT_SPDIF","AUDIO_DEVICE_OUT_HDMI_ARC"),active,audio));
        verify(!AudioEngine.routeMatches(1,opticalMix.replace("AUDIO_DEVICE_OUT_SPDIF","AUDIO_DEVICE_OUT_BLUETOOTH_A2DP"),active,audio));
        String module=" Hardware modules (1):\n  1. Handle: 10; \"primary\"\n   - Output MixPorts (1):\n";
        String ports="       - Supported devices (2):\n        1. Port ID: 2; \"Speaker\"; {"+speaker+", @:}\n";
        String spdif="        2. Port ID: 5; \"Digital\"; {"+optical+", @:}\n";
        verify(AudioEngine.dualPorts(module+ports+spdif));
        verify(!AudioEngine.dualPorts(module+ports));
        verify(!AudioEngine.dualPorts(ports+spdif));
        verify(!AudioEngine.dualPorts(module+ports+"   - Input MixPorts (1):\n"+spdif));
        verify(!AudioEngine.dualPorts(module+ports+" Outputs (2):\n"+spdif));
        verify(!AudioEngine.dualPorts(module+ports+spdif.replace(optical,"AUDIO_DEVICE_OUT_HDMI_ARC")));
        verify(!AudioEngine.dualPorts(module+ports+"  2. Handle: 20; \"usb\"\n"+spdif));
        verify(!AudioEngine.dualPorts(module+ports+spdif.replace("@:}","@:usb}")));
        String drained=opticalMix+"  3 Tracks of which 0 are active\n";
        verify(AudioEngine.routeMatches(1,drained,idle,audio));
        verify(!AudioEngine.routeMatches(1,drained,active,audio));
        verify(!AudioEngine.routeMatches(1,drained,idle.replace(optical,speaker),audio));
        verify(!AudioEngine.routeMatches(1,drained.replace("which 0","which 1"),idle,audio));
        verify(!AudioEngine.routeMatches(1,drained+opticalMix,idle,audio));
        verify(!AudioEngine.routeMatches(1,drained.replace("0x80000","0x8"),idle,audio));
        verify(!AudioEngine.routeMatches(1,drained,idle.replace("count: 0","count: 01"),audio));
        verify(AudioEngine.dualPorts(module+ports+spdif.replace("Port ID: 5; ","")));
        verify(!AudioEngine.dualPorts(module+ports+spdif.replace("Port ID: 5; ","").replace("@:}","@:hdmi}")));
        String oldModule="HW Modules dump:\n- HW Module 1:\n  - name: primary\n  - outputs:\n    output 0:\n    - Supported devices:\n";
        String oldSpkr="      Device 1:\n      - id:  2\n      - type: "+speaker+"     \n";
        String oldPort="      Device 2:\n      - type: "+optical+"    \n";
        verify(AudioEngine.dualPorts(oldModule+oldSpkr+oldPort));
        verify(!AudioEngine.dualPorts(oldModule+oldSpkr+oldPort+"      - address: 1\n"));
        verify(!AudioEngine.dualPorts(oldModule+oldSpkr+"  - inputs:\n"+oldPort));
        verify(!AudioEngine.dualPorts(oldModule+oldSpkr+"    output 1:\n    - Supported devices:\n"+oldPort));
        verify(!AudioEngine.dualPorts(oldModule.replace("primary","usb")+oldSpkr+oldPort));
        verify(!AudioEngine.dualPorts(oldModule+oldSpkr+"- HW Module 2:\n  - name: usb\n"+oldPort));
        verify(!AudioEngine.dualPorts(oldModule+oldSpkr+oldPort.replace(optical,"AUDIO_DEVICE_OUT_HDMI_ARC")));
        String pie="Output thread 0x12, name AudioOut_D, tid 123, type 0 (MIXER):\n"
                +"  I/O handle: 13\n  Standby: yes\n  Output device: 0x2 ("+speaker+")\n";
        String primary=" Primary Output: 13\nOutputs dump:\n- Output 13 dump:\n";
        String policy9=primary+" Devices 00000002\n Stream volume refCount muteCount\n"
                +" 00     0.000     00       00\n 03     0.000     00       00\nInputs dump:\n";
        String tv9=tv.replace("(2)",""), opt9=audio.replace("(80000)","");
        String busy9=policy9.replace("03     0.000     00","03     0.000     01");
        String playing9=pie.replace("yes","no");
        String sp9=playing9.replace("0x2","0x80000").replace(speaker,optical);
        verify(AudioEngine.routeMatches(0,pie,policy9,tv9));
        verify(AudioEngine.routeMatches(0,playing9,busy9,tv9));
        verify(AudioEngine.routeMatches(1,sp9,busy9.replace("00000002","00080000"),opt9));
        verify(!AudioEngine.routeMatches(0,pie,busy9,tv9));
        verify(!AudioEngine.routeMatches(0,playing9,policy9,tv9));
        verify(!AudioEngine.routeMatches(0,pie,policy9,opt9));
        verify(!AudioEngine.routeMatches(0,pie,policy9,tv9.replace("speaker","speaker, spdif")));
        verify(!AudioEngine.routeMatches(0,pie,policy9.replace("00000002","00080002"),tv9));
        verify(!AudioEngine.routeMatches(0,pie.replace("0x2","0x80002"),policy9,tv9));
        verify(!AudioEngine.routeMatches(0,pie.replace("handle: 13","handle: 11"),policy9,tv9));
        verify(!AudioEngine.routeMatches(0,pie,policy9.replace("Output 13","Output 15"),tv9));
        verify(!AudioEngine.routeMatches(0,pie,policy9.replace("03 ","04 "),tv9));
        verify(!AudioEngine.routeMatches(0,pie,policy9.replace("       00","       01"),tv9));
        verify(!AudioEngine.routeMatches(0,pie+playing9,policy9,tv9));
        verify(!AudioEngine.routeMatches(0,pie,policy9.replace("Inputs dump:","- Output 24 dump:"),tv9));
        verify(!AudioEngine.routeMatches(0,pie,policy9+idle,tv9));
        String q=primary+" Devices: {type:0x2,@:}\n Global active count: 1\nInputs dump:\n"
              +"Product Strategies dump:\n  -STRATEGY_MEDIA (id: 20)\n    Selected Device: {type:"+speaker+", @:}\n"
              +"     Group: 1 stream: AUDIO_STREAM_MUSIC\n";
        String r=playing9.replace("Output device:","Output devices:");
        for(String hal:new String[]{playing9,r}){
            verify(AudioEngine.routeMatches(0,hal,q,tv9));
            verify(AudioEngine.routeMatches(0,hal,q+"  Attributes: media\n Group: 1 stream: AUDIO_STREAM_MUSIC\n",tv9));
            verify(!AudioEngine.routeMatches(0,hal,q+"  Group: 2 stream: AUDIO_STREAM_MUSIC\n",tv9));
            verify(!AudioEngine.routeMatches(0,hal,q+" -OTHER (id: 3)\n  Selected Device: {type:"+speaker+", @:}\n  Group: 1 stream: AUDIO_STREAM_MUSIC\n",tv9));
            verify(AudioEngine.routeMatches(0,hal.replace("no","yes"),q.replace("count: 1","count: 0"),tv9));
            verify(AudioEngine.routeMatches(1,hal.replace("0x2","0x80000").replace(speaker,optical),q.replace("0x2","0x80000").replace(speaker,optical),opt9));
            verify(!AudioEngine.routeMatches(0,hal,q.replace("0x2","0x2,@:;type:0x80000"),tv9));
            verify(!AudioEngine.routeMatches(0,hal,q.replace("count: 1","count: 0"),tv9));
            verify(!AudioEngine.routeMatches(0,hal,q.replace("AUDIO_STREAM_MUSIC","AUDIO_STREAM_RING"),tv9));
            verify(!AudioEngine.routeMatches(0,hal,q.replace(speaker,optical),tv9));
            verify(!AudioEngine.routeMatches(0,hal,q.replace("Output 13","Output 14"),tv9));
            verify(!AudioEngine.routeMatches(0,hal,q.replace("Group:","-OTHER (id: 2)\nGroup:"),tv9));
            verify(!AudioEngine.routeMatches(0,hal,q,tv9.replace("speaker","speaker, spdif")));
        }
        System.out.println(checks+" routing checks OK");
    }
}
