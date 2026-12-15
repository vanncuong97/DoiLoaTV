package vn.cuong.doiloa;

final class Protocol {
    static final int TV = 0;
    static final int OPTICAL = 1;
    static final int TOGGLE = 2;
    static final int STATUS = 3;
    static final int CHANGED = 10;
    static final int UNKNOWN = 20;
    static final int OFFLINE = 21;
    static final int PAIR = 23;
    static final int KEY_ERROR = 24;
    static final int BUSY = 22;
    static final int LINK_READY = 25; // Internal authentication probe only.
    // All of these are post-authentication diagnostics, never successful changes.
    static final int API_MISSING = 30;
    static final int ROUTE_UNVERIFIED = 31;
    static final int NEED_TV = 32;
    static final int NEED_OPTICAL = 33;
    static final int NO_HAL_ROUTE = 34;

    static boolean verified(int result) {
        return result == TV || result == OPTICAL || result == CHANGED || result == CHANGED + OPTICAL;
    }
}