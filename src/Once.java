package vn.cuong.doiloa;

// One verified audio request. The authenticated local session closes on exit.
public final class Once {
    public static void main(String[] args) {
        if (args.length != 1 || !args[0].matches("[0-3]")) return;
        int result = Protocol.UNKNOWN;
        try {
            result = new AudioEngine().run(Integer.parseInt(args[0]));
        } catch (ReflectiveOperationException | LinkageError | SecurityException unavailable) {
            Throwable cause = unavailable.getCause() == null ? unavailable : unavailable.getCause();
            // Record only the failure class and call site, never system data or voice text.
            StackTraceElement[] frames = cause.getStackTrace();
            android.util.Log.w("DoiLoaRoute", cause.getClass().getSimpleName()
                    + (frames.length == 0 ? "" : " at " + frames[0].getClassName() + "." + frames[0].getMethodName()));
            result = Protocol.API_MISSING;
        } catch (Exception failure) {
            result = Protocol.ROUTE_UNVERIFIED;
            System.err.println("Audio verification failed: " + failure.getClass().getSimpleName());
        }
        System.out.println("DOILOA_RESULT=" + result);
    }
}
