package vn.cuong.doiloa;

/** A Back action cannot be addressed to a window. Require a fresh focused voice panel. */
final class PlateGuard {
    private PlateGuard(){}
    static boolean allow(int action,int reread,int expectedId,int actualId,
                         boolean voicePlate,boolean active,boolean focused,
                         boolean systemWindow,long recheckMs,long stableMs) {
        return (action==Protocol.TV || action==Protocol.OPTICAL || action==Protocol.TOGGLE)
                && action==reread && expectedId>=0 && expectedId==actualId
                && voicePlate && active && focused && systemWindow
                && recheckMs>=0 && recheckMs<=100
                && stableMs>=120 && stableMs<=(action==Protocol.TOGGLE?1560:850);
    }
}
