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
    static final int NOT_SAVED = 26; // A new, prompt-free connection still needs authorization.
    static final int CONFIRM_LOST = 27;
    static final int UNSUPPORTED_ADB = 28;
    static final int AUDIO_PENDING = 29; // Authenticated, but no verified command result.
    static final int API_MISSING = 30;
    static final int ROUTE_UNVERIFIED = 31;
    static final int NEED_TV = 32;
    static final int NEED_OPTICAL = 33;
    static final int NO_HAL_ROUTE = 34;
    // Internal STATUS results. Both output ports are advertised AND the current route was verified.
    static final int BOTH_TV = 40, BOTH_OPTICAL = 41;

    static boolean needsSetup(int result) {
        return result==PAIR || result==KEY_ERROR || result==OFFLINE
                || result==NOT_SAVED || result==CONFIRM_LOST || result==UNSUPPORTED_ADB;
    }

    // Only errors likely to recover without a new user decision.
    static boolean retryable(int result) {
        return result==OFFLINE || result==UNKNOWN || result==ROUTE_UNVERIFIED
                || result==AUDIO_PENDING || result==BUSY || result==NO_HAL_ROUTE;
    }

    static boolean verified(int result) {
        return result == TV || result == OPTICAL || result == CHANGED || result == CHANGED + OPTICAL;
    }
}