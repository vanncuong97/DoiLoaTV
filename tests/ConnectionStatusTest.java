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
            expect("ADB result " + code, expected, adb(true, false, false, code));
        }
    }

    public static void main(String[] args) {
        expect("bound", ACTIVE, accessibility(true, true, 7000));
        expect("binding precedes stale setting", ACTIVE, accessibility(true, false, 0));
        expect("disabled", DISABLED, accessibility(false, false, 0));
        expect("binding", CONNECTING, accessibility(false, true, 5999));
        expect("binding timeout", LOST, accessibility(false, true, 6000));

        expect("unsupported TV", UNSUPPORTED, adb(false, true, true, Protocol.LINK_READY));
        expect("pairing", CONFIRM, adb(true, true, true, Protocol.PAIR));
        expect("connecting", CONNECTING, adb(true, false, true, Protocol.LINK_READY));
        expectResults(CONNECTED, Protocol.LINK_READY, Protocol.TV, Protocol.OPTICAL,
                Protocol.CHANGED, Protocol.CHANGED + Protocol.OPTICAL);
        expectResults(PAIR, Protocol.PAIR);
        expectResults(KEY_ERROR, Protocol.KEY_ERROR);
        expectResults(OFFLINE, Protocol.OFFLINE);
        expectResults(UNVERIFIED, Protocol.UNKNOWN, Protocol.BUSY, Protocol.TOGGLE, Protocol.STATUS, -1, 99);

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
