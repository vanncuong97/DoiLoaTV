package vn.cuong.doiloa;
import java.nio.*;
import java.nio.file.*;

public class ChimeTest {
    private static final int LEAD = 6000;
    private static final int DRAIN = 2640;

    private static short[] sample(String name, int result, int frames, int maxPeak) {
        short[] samples = Chime.statusPcm(result);
        if (samples.length != frames) throw new AssertionError(name + " duration");
        int peak = 0;
        for (int i = 0; i < frames; i++) {
            if ((i < LEAD || i >= frames - DRAIN) && samples[i] != 0) {
                throw new AssertionError(name + " missing lead or clipped tail");
            }
            peak = Math.max(peak, Math.abs((int) samples[i]));
        }
        if (peak > maxPeak || peak < 2000) throw new AssertionError(name + " level");
        System.out.println(name + " samples=" + frames + " peak=" + peak);
        return samples;
    }

    private static void checkPitch(short[] pcm, int start, int expectedHz) {
        int crossings = 0;
        for (int i = start; i < start + 4800; i++) {
            if (pcm[i] <= 0 && pcm[i + 1] > 0) crossings++;
        }
        if (Math.abs(10 * crossings - expectedHz) > 15) throw new AssertionError("Pitch");
    }

    public static void main(String[] args) throws Exception {
        short[] up = sample("UP", Protocol.CHANGED + Protocol.OPTICAL, 31440, 6000);
        short[] down = sample("DOWN", Protocol.CHANGED + Protocol.TV, 31440, 6000);
        checkPitch(up, 6050, 587);
        checkPitch(up, 13010, 880);
        checkPitch(down, 6050, 880);
        checkPitch(down, 13010, 587);

        short[] ack = sample("ACK", Protocol.TV, 18720, 3400);
        if (Chime.statusPcm(Protocol.OPTICAL) != ack) throw new AssertionError("Optical ACK");
        checkPitch(ack, 6050, 740);
        checkPitch(ack, 10850, 740);

        short[] warning = sample("WARNING", Protocol.UNKNOWN, 23280, 3400);
        for (int error : new int[]{Protocol.BUSY, Protocol.KEY_ERROR, Protocol.OFFLINE, Protocol.PAIR, -1}) {
            if (Chime.statusPcm(error) != warning) throw new AssertionError("Warning " + error);
        }
        checkPitch(warning, 6050, 392);
        checkPitch(warning, 12050, 330);

        int gap=24000;
        int count=(up.length+gap+down.length)*2;
        ByteBuffer b=ByteBuffer.allocate(44+count).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x46464952).putInt(36+count).putInt(0x45564157).putInt(0x20746d66)
         .putInt(16).putShort((short)1).putShort((short)1).putInt(48000).putInt(96000)
         .putShort((short)2).putShort((short)16).putInt(0x61746164).putInt(count);
        for(short x:up)b.putShort(x);
        for(int i=0;i<gap;i++)b.putShort((short)0);
        for(short x:down)b.putShort(x);
        Files.write(Paths.get(args[0]),b.array());
    }
}
