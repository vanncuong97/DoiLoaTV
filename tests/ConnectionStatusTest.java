package vn.cuong.doiloa;

import static vn.cuong.doiloa.ConnectionStatus.*;

public class ConnectionStatusTest {
    private static int checks;

    private static void expect(String scenario, ConnectionStatus expected, ConnectionStatus actual) {
        if (actual != expected) {
            throw new AssertionError(scenario + ": expected " + expected + ", got " + actual);
        }
        checks++;
    }

    private static void expectResults(ConnectionStatus expected, int... codes) {
        for (int code : codes) {
            expect("ADB result " + code, expected, adb(false, false, code));
        }
    }

    public static void main(String[] args) {
        expect("bound", ACTIVE, accessibility(true, true, 7000));
        expect("binding precedes stale setting", ACTIVE, accessibility(true, false, 0));
        expect("disabled", DISABLED, accessibility(false, false, 0));
        expect("binding", CONNECTING, accessibility(false, true, 5999));
        expect("binding timeout", LOST, accessibility(false, true, 6000));

        expect("pairing", CONFIRM, adb(true, true, Protocol.PAIR));
        expect("connecting", CONNECTING, adb(false, true, Protocol.LINK_READY));
        expectResults(CONNECTED, Protocol.LINK_READY, Protocol.TV, Protocol.OPTICAL,
                Protocol.CHANGED, Protocol.CHANGED + Protocol.OPTICAL);
        expectResults(PAIR, Protocol.PAIR);
        expectResults(KEY_ERROR, Protocol.KEY_ERROR);
        expectResults(TEMPORARY, Protocol.NOT_SAVED);
        expectResults(UNCONFIRMED, Protocol.CONFIRM_LOST);
        expectResults(INCOMPATIBLE, Protocol.UNSUPPORTED_ADB);
        expectResults(CONNECTED, Protocol.AUDIO_PENDING);
        expectResults(OFFLINE, Protocol.OFFLINE);
        expectResults(UNVERIFIED, Protocol.UNKNOWN, Protocol.BUSY, Protocol.TOGGLE, Protocol.STATUS, -1, 99);

        expectResults(CONNECTED, Protocol.API_MISSING, Protocol.ROUTE_UNVERIFIED, Protocol.NEED_TV,
                Protocol.NEED_OPTICAL, Protocol.NO_HAL_ROUTE);
        for (int start : new int[]{Protocol.TV, Protocol.OPTICAL}) {
            int seen = RouteSupport.observe(0, start);
            if (RouteSupport.assess(true, seen, start) != start) throw new AssertionError("tested TV");
            int missing = start == 0 ? Protocol.NEED_OPTICAL : Protocol.NEED_TV;
            if (RouteSupport.assess(false, seen, start) != missing
                    || RouteSupport.observe(seen,start) != seen) throw new AssertionError("one path");
            for(int error : new int[]{20,21,22,23,24,25,26,27,28,29,30,31,32,33,34}) {
                if (RouteSupport.observe(seen,error)!=seen || Protocol.verified(error)
                        || RouteSupport.assess(true,3,error)!=error) throw new AssertionError("unsafe "+error);
                checks++;
            }
            seen = RouteSupport.observe(seen, 1-start);
            if (seen != 3 || RouteSupport.assess(false, seen, 1-start) != 1-start)
                throw new AssertionError("both paths");
            checks+=3;
        }
        if (RouteSupport.previous("new","old",3)!=0 || RouteSupport.previous("same","same",3)!=3
                || RouteSupport.previous("unknown","unknown",3)!=0 || RouteSupport.previous("x","x",7)!=0
                || RouteSupport.tested("ladybird","Other",34) || RouteSupport.tested("ladybird","MiTV-MOEU0",35)
                || !RouteSupport.tested("ladybird","MiTV-MOEU0",34)) throw new AssertionError("firmware");
        checks+=7;
        for (ConnectionStatus status : ConnectionStatus.values()) {
            if (status.label.trim().isEmpty() || status.ready != (status == ACTIVE || status == CONNECTED)
                    || status.pending() != (status == CONNECTING || status == CONFIRM)) {
                throw new AssertionError("Invalid UI state for " + status);
            }
            checks++;
        }
        System.out.println("ConnectionStatus: " + checks + " checks passed");
    }
}
