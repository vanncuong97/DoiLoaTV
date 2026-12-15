package vn.cuong.doiloa;

/** Outputs are reported only after AudioEngine verifies the route. */
final class Feedback {
    private Feedback(){}
    static final int ERROR=-1;
    static int device(int result){
        if(result==Protocol.TV || result==Protocol.OPTICAL)return result;
        if(result==Protocol.CHANGED || result==Protocol.CHANGED+1)return result-Protocol.CHANGED;
        return ERROR;
    }
    static String text(int result){
        switch(result) {
            case Protocol.TV:return "Đang sử dụng loa TV";
            case Protocol.OPTICAL:return "Đang sử dụng loa ngoài";
            case Protocol.CHANGED:return "Đã chuyển qua loa TV";
            case Protocol.CHANGED+1:return "Đã chuyển ra loa ngoài";
            case Protocol.PAIR:case Protocol.KEY_ERROR:return "Cần kết nối lại ADB trên TV";
            case Protocol.OFFLINE:return "Mất kết nối điều khiển loa";
            case Protocol.BUSY:return "Đang xử lý lệnh trước";
            default:return "Chưa xác nhận được đầu ra";
        }
    }
    static int clip(int result) {
        switch(result) {
            case Protocol.TV: return R.raw.using_tv;
            case Protocol.OPTICAL: return R.raw.using_optical;
            case Protocol.CHANGED + Protocol.TV: return R.raw.changed_tv;
            case Protocol.CHANGED + Protocol.OPTICAL: return R.raw.changed_optical;
            default: return 0;
        }
    }
}
