package vn.cuong.doiloa;

// One verified audio request. The authenticated local session closes on exit.
public final class Once {
    public static void main(String[] args) {
        if (args.length != 1 || !args[0].matches("[0-3]")) return;
        int result = Protocol.UNKNOWN;
        try {
            result = new AudioEngine().run(Integer.parseInt(args[0]));
        } catch (Exception failure) {
            System.err.println("Audio verification failed: " + failure.getClass().getSimpleName());
        }
        System.out.println("DOILOA_RESULT=" + result);
    }
}
