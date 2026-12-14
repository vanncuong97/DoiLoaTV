package vn.cuong.doiloa;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.KeyEvent;

final class Buttons {
    static final int[] ACTIONS = {Protocol.TOGGLE, Protocol.TV, Protocol.OPTICAL};
    private final SharedPreferences prefs;

    Buttons(Context context) {
        prefs = context.getSharedPreferences("buttons", Context.MODE_PRIVATE);
    }

    int keyFor(int action) {
        return prefs.getInt("button_" + action, KeyEvent.KEYCODE_UNKNOWN);
    }

    int actionFor(int key) {
        if (key == KeyEvent.KEYCODE_UNKNOWN) return -1;
        for (int action : ACTIONS) {
            if (keyFor(action) == key) return action;
        }
        return -1;
    }

    void assign(int action, int key) {
        SharedPreferences.Editor edit = prefs.edit();
        int previous = actionFor(key);
        if (previous >= 0) edit.remove("button_" + previous);
        edit.putInt("button_" + action, key).apply();
    }

    static boolean canMap(int key) {
        switch (key) {
            case KeyEvent.KEYCODE_UNKNOWN:
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_HOME:
            case KeyEvent.KEYCODE_POWER:
            case KeyEvent.KEYCODE_TV_POWER:
            case KeyEvent.KEYCODE_WAKEUP:
            case KeyEvent.KEYCODE_SLEEP:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_ESCAPE:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_VOLUME_UP:
            case KeyEvent.KEYCODE_VOLUME_DOWN:
            case KeyEvent.KEYCODE_SEARCH:
            case KeyEvent.KEYCODE_ASSIST:
            case KeyEvent.KEYCODE_VOICE_ASSIST:
                return false;
            default:
                return key > 0 && key <= KeyEvent.getMaxKeyCode();
        }
    }

    static String label(int key) {
        switch (key) {
            case KeyEvent.KEYCODE_UNKNOWN: return "Gán nút";
            case KeyEvent.KEYCODE_PROG_RED: return "Đỏ";
            case KeyEvent.KEYCODE_PROG_GREEN: return "Xanh lá";
            case KeyEvent.KEYCODE_PROG_YELLOW: return "Vàng";
            case KeyEvent.KEYCODE_PROG_BLUE: return "Xanh dương";
            case KeyEvent.KEYCODE_VOLUME_MUTE: return "Tắt tiếng";
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: return "Phát / Dừng";
            case KeyEvent.KEYCODE_MEDIA_NEXT: return "Tiếp theo";
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS: return "Trước";
            case KeyEvent.KEYCODE_CHANNEL_UP: return "Kênh +";
            case KeyEvent.KEYCODE_CHANNEL_DOWN: return "Kênh −";
            default: return KeyEvent.keyCodeToString(key).replace("KEYCODE_", "").replace('_', ' ');
        }
    }
}
