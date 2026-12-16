package vn.cuong.doiloa;

import android.content.Context;
import android.os.SystemClock;
import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A single fixed endpoint and a closed set of actions. No command or address is accepted from callers.
final class LocalAudio {
    private static final int CNXN=0x4e584e43, AUTH=0x48545541, OPEN=0x4e45504f;
    private static final int CLSE=0x45534c43, WRTE=0x45545257, OKAY=0x59414b4f;
    private static final byte[] EMPTY = new byte[0];
    private static final Pattern RESULT = Pattern.compile("(?m)^DOILOA_RESULT=(0|1|10|11|20|30|31|34|40|41)\\r?$");
    private static final String[] ACTIONS = {"0","1","2","3"};
    private final Socket socket;
    private final DataInputStream input;
    private final OutputStream output;
    private boolean authenticated, waitingForOwner;
    private static final Object PROMPT_LOCK=new Object();
    private static Socket pendingPrompt;
    // This only closes the socket blocked on a user decision. It never closes an audio command.
    static void cancelPrompt(){
        synchronized(PROMPT_LOCK){
            if(pendingPrompt!=null){
                try{pendingPrompt.close();}catch(IOException ignored){}
                pendingPrompt=null;
            }
        }
    }
    private static final class UnsupportedPeer extends IOException {}

    static volatile boolean controlReady;

    static int run(Context app, int action, boolean authorize) {
        if (action<0 || action>ACTIONS.length-1 || (authorize && action!=Protocol.STATUS)
                || (action!=Protocol.STATUS && !controlReady)) return Protocol.UNKNOWN;
        int result=session(app,action,authorize,false);
        // A one-time grant can make the first STATUS succeed and the next command fail.
        // Verify reuse without sending the public key again, and never replay a change.
        if(!authorize || Protocol.needsSetup(result))return result;
        return confirmReuse(result, LocalAudio::probe);
    }
    interface Probe { int check(); }
    static int confirmReuse(int result, Probe probe){
        int fresh=probe.check();
        if(fresh==Protocol.PAIR){
            // Some devices persist the approved key asynchronously.
            try { Thread.sleep(350); } catch(InterruptedException ex){
                Thread.currentThread().interrupt();return Protocol.UNKNOWN;
            }
            fresh=probe.check();
        }
        if(fresh==Protocol.LINK_READY)return result;
        return fresh==Protocol.PAIR ? Protocol.NOT_SAVED : fresh;
    }

    // A foreground health check authenticates only. It cannot start a shell or show a key prompt.
    static int probe(){
        int result=session(null,Protocol.STATUS,false,true);
        // One transient timeout must not disable a working remote.
        return result==Protocol.OFFLINE ? session(null,Protocol.STATUS,false,true) : result;
    }
    private static int session(Context app, int action, boolean authorize, boolean probeOnly){
        LocalIdentity key;
        try {
            // Only inspect() may create the key whose fingerprint was displayed.
            key=LocalIdentity.get(false);
            if (key==null) return Protocol.PAIR;
        } catch(Exception err) {
            Log.w("DoiLoaLocal","key: "+err.getClass().getSimpleName());
            return Protocol.KEY_ERROR;
        }
        LocalAudio connection=null;
        try (Socket socket=new Socket()) {
            socket.connect(new InetSocketAddress(InetAddress.getByAddress(new byte[]{127,0,0,1}),5555),1300);
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(3000);
            connection=new LocalAudio(socket);
            if (!connection.authenticate(key,authorize)) return Protocol.PAIR;
            connection.authenticated=true;
            if(probeOnly)return Protocol.LINK_READY;
            return connection.audio(app.getApplicationInfo().sourceDir, action);
        } catch(UnsupportedPeer err) {
            return Protocol.UNSUPPORTED_ADB;
        } catch(java.security.GeneralSecurityException err) {
            Log.w("DoiLoaLocal","sign: "+err.getClass().getSimpleName());
            return Protocol.KEY_ERROR;
        } catch(Exception err) {
            Log.w("DoiLoaLocal","session: "+err.getClass().getSimpleName());
            // Never repeat a switch if the result was lost after sending the request.
            if(connection!=null && connection.waitingForOwner)return Protocol.CONFIRM_LOST;
            return connection!=null && connection.authenticated ? Protocol.AUDIO_PENDING : Protocol.OFFLINE;
        }
    }
    private LocalAudio(Socket s) throws IOException {
        socket=s;
        input=new DataInputStream(s.getInputStream());
        output=s.getOutputStream();
    }
    private static int sum(byte[] bytes) {
        int n=0;
        for (byte b:bytes) n+=b&255;
        return n;
    }
    private void send(int cmd, int a, int b, byte[] bytes) throws IOException {
        ByteBuffer header=ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN);
        header.putInt(cmd).putInt(a).putInt(b).putInt(bytes.length).putInt(sum(bytes)).putInt(~cmd);
        output.write(header.array());
        output.write(bytes);
        output.flush();
    }
    private static final class Packet {
        int cmd, a, b;
        byte[] bytes;
    }
    private Packet read() throws IOException {
        Packet p=new Packet();
        p.cmd=Integer.reverseBytes(input.readInt());
        p.a=Integer.reverseBytes(input.readInt());
        p.b=Integer.reverseBytes(input.readInt());
        int n=Integer.reverseBytes(input.readInt());
        int checksum=Integer.reverseBytes(input.readInt());
        if (Integer.reverseBytes(input.readInt())!=~p.cmd || n<0 || n>4096) throw new IOException("Header");
        p.bytes=new byte[n];
        input.readFully(p.bytes);
        if (checksum!=0 && checksum!=sum(p.bytes)) throw new IOException("Checksum");
        return p;
    }
    private boolean authenticate(LocalIdentity key, boolean authorize) throws Exception {
        send(CNXN,0x01000000,4096,"host::\0".getBytes(StandardCharsets.US_ASCII));
        Packet p=read();
        if (p.cmd!=AUTH || p.a!=1 || p.b!=0 || p.bytes.length!=20) throw new UnsupportedPeer();
        send(AUTH,2,0,key.sign(p.bytes));
        p=read();
        if (p.cmd==AUTH && p.a==1 && p.b==0 && p.bytes.length==20) {
            // Only the explicit setup action may show Android's authorization dialog.
            if (!authorize) return false;
            socket.setSoTimeout(90000);
            waitingForOwner=true;
            synchronized(PROMPT_LOCK){pendingPrompt=socket;}
            try{
                send(AUTH,3,0,key.publicMessage());
                p=read();
            }finally{
                synchronized(PROMPT_LOCK){if(pendingPrompt==socket)pendingPrompt=null;}
            }
        }
        if(waitingForOwner && p.cmd!=CNXN)throw new IOException("Authorization not confirmed");
        if(p.cmd!=CNXN || p.a<0x01000000 || p.b<=0
                || !new String(p.bytes,StandardCharsets.UTF_8).startsWith("device::"))throw new UnsupportedPeer();
        waitingForOwner=false;
        return true;
    }

    /** One bounded read and at most one conditional stop over the same local connection.
     *  Nothing here requests new ADB permission, accepts shell text, or retries a stop. */
    static final class VoiceLink implements java.io.Closeable {
        private volatile Socket link;
        private volatile boolean cancelled;
        private LocalAudio channel;
        private FinalQuery result;
        private final long opened=SystemClock.elapsedRealtime();

        FinalQuery readFinal(int uid,long since) throws Exception {
            if(cancelled || channel!=null || !controlReady)return null;
            LocalIdentity key=LocalIdentity.get(false);
            if(key==null || cancelled)return null;
            Socket s=new Socket();
            link=s;
            if(cancelled){s.close();return null;}
            s.connect(new InetSocketAddress(InetAddress.getByAddress(new byte[]{127,0,0,1}),5555),800);
            s.setTcpNoDelay(true);
            s.setSoTimeout(1400);
            channel=new LocalAudio(s);
            if(!channel.authenticate(key,false) || cancelled)return null;
            String reply=channel.exchange(2,FinalQuery.request(uid,since),opened+FinalQuery.MAX_PENDING);
            result=FinalQuery.read(reply,since,System.currentTimeMillis());
            return result;
        }
        long elapsed(){return SystemClock.elapsedRealtime()-opened;}
        boolean stopOnce(FinalQuery verified,long checked) throws Exception {
            if(!controlReady || cancelled || result==null || result!=verified || channel==null)return false;
            result=null;
            long age=SystemClock.elapsedRealtime()-checked;
            if(age<0 || age>120 || !verified.valid(System.currentTimeMillis(),elapsed()))return false;
            String reply=channel.exchange(3,verified.stopRequest(),SystemClock.elapsedRealtime()+1800);
            return reply.trim().equals("DOILOA_STOP_OK");
        }
        @Override public void close(){
            cancelled=true;
            Socket s=link;
            if(s!=null)try{s.close();}catch(IOException ignored){}
        }
    }

    // Separate from audio commands and from ControlReceiver. No key creation, no pairing.
    static AccessSetup.Result activate(AccessSetup.Owner owner) {
        if (!owner.present()) return AccessSetup.Result.CANCELLED;
        if (android.os.Build.VERSION.SDK_INT!=34 || android.os.Process.myUid()>=100000)
            return AccessSetup.Result.CHECK;
        try(Socket s=new Socket()){
            LocalIdentity key=LocalIdentity.get(false);
            if(key==null)return AccessSetup.Result.LINK;
            s.connect(new InetSocketAddress(InetAddress.getByAddress(new byte[]{127,0,0,1}),5555),1300);
            s.setSoTimeout(2600);
            s.setTcpNoDelay(true);
            LocalAudio channel=new LocalAudio(s);
            if(!channel.authenticate(key,false))return AccessSetup.Result.LINK;
            return AccessSetup.activate(channel.new AccessDevice(owner),owner);
        }catch(Exception unavailable){return AccessSetup.Result.LINK;}
    }

    private final class AccessDevice implements AccessSetup.Device {
        private final AccessSetup.Owner owner;
        private int sequence=5;
        private static final String LIST="secure enabled_accessibility_services";
        private static final String S="settings --user 0 ";
        private static final String GET=S+"get "+LIST;
        private static final String OP=AccessSetup.PKG+" ACCESS_RESTRICTED_SETTINGS";
        private static final String MODE="cmd appops set --user 0 "+OP;
        private static final String CURRENT="[ \"$(cmd activity get-current-user)\" = 0 ] && ";
        private AccessDevice(AccessSetup.Owner owner){this.owner=owner;}
        private String call(String fixed)throws Exception{
            return exchange(sequence++,fixed,SystemClock.elapsedRealtime()+4500).replace("\r","");
        }
        public String snapshot()throws Exception{
            return call("cmd activity get-current-user && "+GET+
                    " && cmd appops get --user 0 "+OP+" | sed '/^No operations[.]$/d'");
        }
        private boolean change(String fixed)throws Exception{
            return "OK".equals(call(CURRENT+fixed+" && echo OK").trim());
        }
        public boolean allow()throws Exception{
            return owner.present() && change(MODE+" allow");
        }
        private boolean replace(String expected,String value)throws Exception{
            // Both values consist exclusively of validated component names, 'null' or empty.
            String write=value.equals("null") ? S+"delete "+LIST+" >/dev/null" : S+"put "+LIST+" '"+value+"'";
            return change("old=$("+GET+") && [ \"$old\" = '"+expected+"' ] && "+write);
        }
        public boolean append(String before)throws Exception{
            return owner.present() && replace(before,AccessSetup.added(before));
        }
        public boolean undoAppend(String before)throws Exception{
            return replace(AccessSetup.added(before),before);
        }
        public boolean undoAllow()throws Exception{
            return change(MODE+" deny");
        }
        public boolean awaitBinding()throws Exception{
            long end=SystemClock.elapsedRealtime()+6500, start=-1;
            do{
                long now=SystemClock.elapsedRealtime();
                if(owner.connected()){
                    if(start<0)start=now;
                    if(now-start>=700)return true;
                }else if(start>=0)break;
                Thread.sleep(80);
            }while(SystemClock.elapsedRealtime()<end);
            return false;
        }
    }

    private String exchange(int id,String fixed,long deadline) throws Exception {
        if(SystemClock.elapsedRealtime()>=deadline)throw new IOException("Expired");
        send(OPEN,id,0,("shell:"+fixed+"\0").getBytes(StandardCharsets.US_ASCII));
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        int remote=0;
        for(int i=0;i<32;i++){
            long left=deadline-SystemClock.elapsedRealtime();
            if(left<=0)break;
            socket.setSoTimeout((int)Math.min(left,4000));
            Packet p=read();
            if(p.b!=id)break;
            if(remote==0 && p.cmd==OKAY && p.a!=0){remote=p.a;continue;}
            if(remote==0 || p.a!=remote)break;
            if(p.cmd==WRTE && data.size()+p.bytes.length<=2048){
                data.write(p.bytes);send(OKAY,id,remote,EMPTY);
            }else if(p.cmd==CLSE){
                send(CLSE,id,remote,EMPTY);
                return data.toString("UTF-8");
            }else break;
        }
        throw new IOException("Incomplete response");
    }
    private int audio(String apk, int action) throws Exception {
        if(!apk.matches("/data/app/(?:[A-Za-z0-9_~+=.-]+/)?vn\\.cuong\\.doiloa-[A-Za-z0-9_=.-]+/base\\.apk"))
            throw new IOException("Unexpected install location");
        String message="shell:CLASSPATH='"+apk+"' /system/bin/app_process /system/bin vn.cuong.doiloa.Once "+ACTIONS[action]+"\0";
        send(OPEN,1,0,message.getBytes(StandardCharsets.US_ASCII));
        int remote=0;
        ByteArrayOutputStream result=new ByteArrayOutputStream();
        long stop=SystemClock.elapsedRealtime()+9000;
        for(int i=0; i<48; i++) {
            long left=stop-SystemClock.elapsedRealtime();
            if(left<=0)break;
            socket.setSoTimeout((int)Math.min(left,8500));
            Packet p=read();
            if (p.b!=1) break;
            if (p.cmd==OKAY && remote==0 && p.a!=0) {remote=p.a;continue;}
            if (remote==0 || p.a!=remote) break;
            if (p.cmd==WRTE && result.size()+p.bytes.length<=16384) {
                result.write(p.bytes);
                send(OKAY,1,remote,EMPTY);
            } else if (p.cmd==CLSE) {
                try { send(CLSE,1,remote,EMPTY); } catch (IOException closed) {}
                Matcher match=RESULT.matcher(result.toString("UTF-8"));
                if (!match.find()) break;
                int code=Integer.parseInt(match.group(1));
                if (match.find()) break;
                if ((code==Protocol.TV || code==Protocol.OPTICAL) && action<Protocol.TOGGLE && action!=code) break;
                if ((code==Protocol.BOTH_TV || code==Protocol.BOTH_OPTICAL) && action!=Protocol.STATUS)break;
                if (code==10 || code==11) {
                    if (action!=Protocol.TOGGLE && action!=code-Protocol.CHANGED) break;
                }
                return code;
            } else break;
        }
        Log.w("DoiLoaLocal","No confirmed audio result");
        return Protocol.UNKNOWN;
    }
}
