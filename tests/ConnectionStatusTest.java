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
        expect("manual approval", CONFIRM, adb(true, false, Protocol.LINK_READY));
        for(int last:new int[]{Protocol.UNKNOWN,Protocol.PAIR,Protocol.LINK_READY,
                Protocol.TV,Protocol.OPTICAL,Protocol.OFFLINE,Protocol.NOT_SAVED,Protocol.KEY_ERROR}){
            expect("passive status after "+last, CHECKING, adb(false, true, last));
            expect("owner approval takes priority "+last, CONFIRM, adb(true, true, last));
        }
        if(!"Đang kiểm tra".equals(CHECKING.label) || !"Đang kết nối".equals(CONNECTING.label)
                || !"Chờ xác nhận".equals(CONFIRM.label))throw new AssertionError("pending labels");
        checks+=3;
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
            if (RouteSupport.assess(seen, Protocol.BOTH_TV+start) != start) throw new AssertionError("both ports explicitly declared");
            int missing = start == 0 ? Protocol.NEED_OPTICAL : Protocol.NEED_TV;
            if (RouteSupport.assess(seen, start) != missing
                    || RouteSupport.observe(seen,start) != seen) throw new AssertionError("one path");
            for(int error : new int[]{20,21,22,23,24,25,26,27,28,29,30,31,32,33,34}) {
                if (RouteSupport.observe(seen,error)!=seen || Protocol.verified(error)
                        || RouteSupport.assess(3,error)!=error) throw new AssertionError("unsafe "+error);
                checks++;
            }
            seen = RouteSupport.observe(seen, 1-start);
            if (seen != 3 || RouteSupport.assess(seen, 1-start) != 1-start)
                throw new AssertionError("both paths");
            checks+=3;
        }
        if (RouteSupport.previous("new","old",3)!=0 || RouteSupport.previous("same","same",3)!=3
                || RouteSupport.previous("unknown","unknown",3)!=0 || RouteSupport.previous("x","x",7)!=0
                || Protocol.verified(Protocol.BOTH_TV) || Protocol.verified(Protocol.BOTH_OPTICAL)
                || RouteSupport.assess(0,Protocol.NO_HAL_ROUTE)!=Protocol.NO_HAL_ROUTE) throw new AssertionError("firmware");
        checks+=7;
        for (ConnectionStatus status : ConnectionStatus.values()) {
            if (status.label.trim().isEmpty() || status.ready != (status == ACTIVE || status == CONNECTED)
                    || status.pending() != (status == CONNECTING || status == CHECKING || status == CONFIRM)) {
                throw new AssertionError("Invalid UI state for " + status);
            }
            checks++;
        }
        System.out.println("ConnectionStatus: " + checks + " checks passed");
    }
}
