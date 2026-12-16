package vn.cuong.doiloa;

/** Read-only calibration. An authenticated socket alone never authorizes a change. */
final class RouteSupport {
    private RouteSupport() {}

    static int current(int status){
        if(status==Protocol.BOTH_TV)return Protocol.TV;
        if(status==Protocol.BOTH_OPTICAL)return Protocol.OPTICAL;
        return status;
    }

    static int previous(String firmware, String saved, int seen) {
        return firmware != null && !firmware.isEmpty() && !"unknown".equals(firmware)
                && firmware.equals(saved) && seen >= 0 && seen <= 3 ? seen : 0;
    }

    static int observe(int seen, int status) {
        if (status == Protocol.TV || status == Protocol.OPTICAL) return seen | (1 << status);
        return seen;
    }

    static int assess(int seen, int status) {
        if(status==Protocol.BOTH_TV || status==Protocol.BOTH_OPTICAL)return current(status);
        if (status != Protocol.TV && status != Protocol.OPTICAL) return status;
        if (seen == 3) return status;
        return status == Protocol.TV ? Protocol.NEED_OPTICAL : Protocol.NEED_TV;
    }
}
