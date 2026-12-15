package vn.cuong.doiloa;

import java.util.regex.Pattern;

/** One explicit, foreground request. No command strings or service names from UI / intents. */
final class AccessSetup {
    private AccessSetup() {}
    enum Result { ACTIVE, CHECK, LINK, CANCELLED, FAILED, UNCERTAIN }
    interface Owner {
        boolean present();
        boolean connected();
    }
    interface Device {
        String snapshot() throws Exception;
        boolean allow() throws Exception;
        boolean append(String previous) throws Exception;
        boolean undoAppend(String previous) throws Exception;
        boolean undoAllow() throws Exception;
        boolean awaitBinding() throws Exception;
    }

    static final String PKG="vn.cuong.doiloa";
    static final String SERVICE=PKG+"/.VoiceService";
    private static final String FULL=PKG+"/"+PKG+".VoiceService";
    private static final Pattern COMPONENT=Pattern.compile("[a-zA-Z0-9_][a-zA-Z0-9_.]*/[a-zA-Z_.][a-zA-Z0-9_.$]*");
    private static final class State {
        final String list;
        final boolean blocked, includes;
        State(String raw) {
            String[] lines=raw.replace("\r","").split("\n");
            if(lines.length!=3 || !lines[0].equals("0"))throw new IllegalArgumentException();
            list=lines[1];
            if(list.length()>1200)throw new IllegalArgumentException();
            boolean found=false;
            if(!list.equals("null") && !list.isEmpty()) {
                for(String component:list.split(":",-1)){
                    if(!COMPONENT.matcher(component).matches())throw new IllegalArgumentException();
                    if(component.equals(SERVICE)||component.equals(FULL))found=true;
                }
            }
            includes=found;
            String mode=lines[2].split(";",2)[0];
            blocked=mode.equals("ACCESS_RESTRICTED_SETTINGS: deny");
            if(!blocked && !mode.equals("ACCESS_RESTRICTED_SETTINGS: allow") && !mode.equals("Default mode: allow"))
                throw new IllegalArgumentException();
        }
    }
    static String added(String before){
        return before.equals("null") || before.isEmpty()?SERVICE:before+":"+SERVICE;
    }
    // The original list remains on-device. Never log its contents or re-interpret it as a command.
    static Result activate(Device device,Owner owner){
        State original=null;
        boolean touchedMode=false,touchedList=false;
        try{
            if(!owner.present())return Result.CANCELLED;
            if(owner.connected())return Result.ACTIVE;
            original=new State(device.snapshot());
            if(original.includes)return Result.CHECK;
            if(!owner.present())return Result.CANCELLED;
            if(original.blocked){
                touchedMode=true;
                if(!device.allow())throw new IllegalStateException();
                State check=new State(device.snapshot());
                if(check.blocked || !check.list.equals(original.list))throw new IllegalStateException();
            }
            if(!owner.present())throw new IllegalStateException();
            touchedList=true;
            if(!device.append(original.list))throw new IllegalStateException();
            if(device.awaitBinding() && owner.connected())return Result.ACTIVE;
        }catch(Exception failed){
            if(original==null)return Result.CHECK;
        }
        // No retry. Only roll back our exact edit, on the same profile, while no service is bound.
        if(owner.connected())return Result.ACTIVE;
        try{
            State current=new State(device.snapshot());
            if(touchedList && current.list.equals(added(original.list))){
                if(owner.connected())return Result.ACTIVE;
                if(!device.undoAppend(original.list))return Result.UNCERTAIN;
                current=new State(device.snapshot());
            }
            if(!current.list.equals(original.list))return Result.UNCERTAIN;
            if(touchedMode && !current.blocked){
                if(!device.undoAllow())return Result.UNCERTAIN;
                current=new State(device.snapshot());
            }
            if(current.blocked!=original.blocked || !current.list.equals(original.list))return Result.UNCERTAIN;
            return owner.present()?Result.FAILED:Result.CANCELLED;
        }catch(Exception lost){return Result.UNCERTAIN;}
    }
}
