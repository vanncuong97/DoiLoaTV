package vn.cuong.doiloa;

/** A bound service and a verified, on-demand ADB link are independent. */
enum ConnectionStatus {
    ACTIVE("Hoạt động", true), CONNECTED("Đã kết nối", true),
    CONNECTING("Đang kết nối"), CHECKING("Đang kiểm tra"), CONFIRM("Chờ xác nhận"),
    DISABLED("Chưa bật"), LOST("Mất kết nối"), OFFLINE("Chưa kết nối"),
    TEMPORARY("Chưa lưu khóa"), UNCONFIRMED("Chưa cho phép"), INCOMPATIBLE("Không tương thích"),
    PAIR("Cần cấp quyền"), KEY_ERROR("Lỗi khóa"), UNVERIFIED("Chưa xác minh");

    final String label;
    final boolean ready;
    ConnectionStatus(String label){this(label,false);}
    ConnectionStatus(String label, boolean ready){this.label=label;this.ready=ready;}
    boolean pending(){return this==CONNECTING || this==CHECKING || this==CONFIRM;}

    static ConnectionStatus accessibility(boolean bound, boolean enabled, long bindAgeMs){
        if(bound)return ACTIVE;
        if(!enabled)return DISABLED;
        return bindAgeMs<6000?CONNECTING:LOST;
    }
    // STATUS checks whether a saved key works and verifies the output.
    // Only an explicit connection request can prompt for owner approval.
    static ConnectionStatus adb(boolean pairing, boolean checking, int result){
        if(pairing)return CONFIRM;
        if(checking)return CHECKING;
        switch(result){
            case Protocol.TV: case Protocol.OPTICAL:
            case Protocol.CHANGED: case Protocol.CHANGED+Protocol.OPTICAL:
            case Protocol.API_MISSING: case Protocol.ROUTE_UNVERIFIED: case Protocol.NO_HAL_ROUTE:
            case Protocol.NEED_TV: case Protocol.NEED_OPTICAL:
            case Protocol.AUDIO_PENDING: case Protocol.LINK_READY:return CONNECTED;
            case Protocol.NOT_SAVED:return TEMPORARY;
            case Protocol.CONFIRM_LOST:return UNCONFIRMED;
            case Protocol.UNSUPPORTED_ADB:return INCOMPATIBLE;
            case Protocol.PAIR:return PAIR;
            case Protocol.KEY_ERROR:return KEY_ERROR;
            case Protocol.OFFLINE:return OFFLINE;
            default:return UNVERIFIED;
        }
    }
}