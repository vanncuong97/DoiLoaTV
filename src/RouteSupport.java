package vn.cuong.doiloa;

/** Read-only calibration. An authenticated socket alone never authorizes a change. */
final class RouteSupport {
    private RouteSupport() {}

    static boolean tested(String device, String model, int sdk) {
        return "ladybird".equals(device) && "MiTV-MOEU0".equals(model) && sdk == 34;
    }

    static int previous(String firmware, String saved, int seen) {
        return firmware != null && !firmware.isEmpty() && !"unknown".equals(firmware)
                && firmware.equals(saved) && seen >= 0 && seen <= 3 ? seen : 0;
    }

    static int observe(int seen, int status) {
        if (status == Protocol.TV || status == Protocol.OPTICAL) return seen | (1 << status);
        return seen;
    }

    static int assess(boolean tested, int seen, int status) {
        if (status != Protocol.TV && status != Protocol.OPTICAL) return status;
        if (tested || seen == 3) return status;
        return status == Protocol.TV ? Protocol.NEED_OPTICAL : Protocol.NEED_TV;
    }
}
