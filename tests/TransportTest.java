package vn.cuong.doiloa;
import java.io.*;
import java.lang.reflect.*;
import java.net.Socket;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

class LocalIdentity {
    int offers;
    static LocalIdentity get(boolean unused) {return new LocalIdentity();}
    byte[] sign(byte[] t) throws java.security.GeneralSecurityException {return new byte[256];}
    byte[] publicMessage() { offers++; return new byte[10];}
}

public class TransportTest {
    static final String APK = "/data/app/~~aB_c-X==/vn.cuong.doiloa-Q8_pEa963byQ==/base.apk";
    static void warning(String a, String b) {}
    static class Memory extends Socket {
        final ByteArrayOutputStream replies=new ByteArrayOutputStream(), sent=new ByteArrayOutputStream();
        @Override public void setSoTimeout(int n) {}
        @Override public InputStream getInputStream() { return new ByteArrayInputStream(replies.toByteArray()); }
        @Override public OutputStream getOutputStream(){return sent;}
        void msg(String name,int a,int b,String text) throws Exception {
            byte[] data=text.getBytes(StandardCharsets.US_ASCII);
            int command=ByteBuffer.wrap(name.getBytes("US-ASCII")).order(ByteOrder.LITTLE_ENDIAN).getInt();
            int sum=0;
            for(byte v:data) sum+=v&255;
            replies.write(ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).putInt(command)
                .putInt(a).putInt(b).putInt(data.length).putInt(sum).putInt(~command).array());
            replies.write(data);
        }
        Object connection() throws Exception {
            Constructor<?> c=LocalAudio.class.getDeclaredConstructor(Socket.class);
            c.setAccessible(true);
            return c.newInstance(this);
        }
    }
    static int checks;
    static void require(boolean ok) {if(!ok)throw new AssertionError();checks++;}
    public static void main(String[] args)throws Exception {
        Method auth=LocalAudio.class.getDeclaredMethod("authenticate",LocalIdentity.class,boolean.class);
        auth.setAccessible(true);
        Method audio=LocalAudio.class.getDeclaredMethod("audio",String.class,int.class);
        audio.setAccessible(true);
        for(int i=0;i<3;i++) {
            Memory m=new Memory();
            LocalIdentity id=new LocalIdentity();
            m.msg("AUTH",1,0,"00000000000000000000");
            if(i!=0) m.msg("AUTH",1,0,"11111111111111111111");
            m.msg("CNXN",0x01000000,4096,"device::test\0");
            require((boolean)auth.invoke(m.connection(),id,i==2)==(i!=1));
            require(id.offers==(i==2?1:0));
        }
        int[][] checks={{0,10,10},{1,11,11},{2,10,10},{2,11,11},{3,1,1},{1,1,1},{0,11,20},{3,10,20},{0,99,20},{0,1,20},{1,0,20},{3,30,30},{3,31,31},{3,34,34},{3,32,20},{3,25,20}};
        for(int[] t:checks) {
            Memory m=new Memory();
            m.msg("OKAY",42,1,"");
            m.msg("WRTE",42,1,"Verified output\r\nDOI");
            m.msg("WRTE",42,1,"LOA_RESULT="+t[1]+"\r\n");
            m.msg("CLSE",42,1,"");
            require((int)audio.invoke(m.connection(),APK,t[0])==t[2]);
            String wire=m.sent.toString("US-ASCII");
            require(wire.contains("vn.cuong.doiloa.Once "+t[0]+"\0"));
        }
        LocalAudio.controlReady=false;
        for (int i=0; i<=2; i++) require(LocalAudio.run(null,i,false)==Protocol.UNKNOWN);
        Memory ambiguous=new Memory();
        ambiguous.msg("OKAY",42,1,"");
        ambiguous.msg("WRTE",42,1,"DOILOA_RESULT=0\nDOILOA_RESULT=1\n");
        ambiguous.msg("CLSE",42,1,"");
        require((int)audio.invoke(ambiguous.connection(),APK,3)==Protocol.UNKNOWN);
        Memory bad=new Memory();
        try {
            audio.invoke(bad.connection(),APK+"'",3);
            throw new AssertionError();
        } catch(InvocationTargetException e) { require(e.getCause() instanceof IOException); }
        require(bad.sent.size()==0);
        // Replies for two independent OPENs on the same authenticated local socket.
        Method exchange=LocalAudio.class.getDeclaredMethod("exchange",int.class,String.class,long.class);
        exchange.setAccessible(true);
        Memory voice=new Memory();
        voice.msg("OKAY",51,2,"");
        voice.msg("WRTE",51,2,"--------- beginning of main\r\n1797246850.179  1537  1537 I katniss_interactor_StreamingTextView: setFinal");
        voice.msg("WRTE",51,2,"RecognizedText(Loa TV)\r\n");
        voice.msg("CLSE",51,2,"");
        voice.msg("OKAY",52,3,"");
        voice.msg("WRTE",52,3,"DOILOA_STOP_OK\r\n");
        voice.msg("CLSE",52,3,"");
        Object stream=voice.connection();
        String msg=(String)exchange.invoke(stream,2,FinalQuery.request(10073,1797246850070L),System.currentTimeMillis()+2000);
        FinalQuery q=FinalQuery.read(msg,1797246850070L,1797246850230L);
        require(q!=null && q.action==Protocol.TV);
        String ack=(String)exchange.invoke(stream,3,q.stopRequest(),System.currentTimeMillis()+2000);
        require(ack.trim().equals("DOILOA_STOP_OK"));
        String sent=voice.sent.toString("US-ASCII");
        require(!sent.contains("Loa TV") && !sent.contains("force-stop"));
        require(sent.contains("stop-app --user current com.google.android.katniss"));
        Memory wrong=new Memory();
        wrong.msg("OKAY",51,2,"");
        wrong.msg("WRTE",51,3,"DOILOA_STOP_OK\r\n");
        try{exchange.invoke(wrong.connection(),2,FinalQuery.request(10073,1797246851070L),System.currentTimeMillis()+1000);
            throw new AssertionError();
        }catch(InvocationTargetException fail){require(fail.getCause() instanceof IOException);}
        System.out.println(TransportTest.checks+" transport checks OK");
    }
}
