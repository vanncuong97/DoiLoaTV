package vn.cuong.doiloa;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

// Explicit shell endpoint protected by android.permission.DUMP.
public final class ControlReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        String setup = intent.getStringExtra("setup");
        if ("speech".equals(setup)) {
            setResultData(NoticeReader.report(context));
            return;
        }
        int action = intent.getIntExtra("output", Protocol.STATUS);
        if (action < Protocol.TV || action > Protocol.STATUS) return;
        PendingResult reply = goAsync();
        AudioControl.request(context, action, result -> {
            reply.setResultCode(result);
            String state = (result==Protocol.UNKNOWN?"UNVERIFIED":result==Protocol.OFFLINE || result==Protocol.KEY_ERROR || result==Protocol.PAIR
                    || result==Protocol.BUSY ? "OFFLINE" : "CONNECTED") + " via=" + AudioControl.via
                    + " local=" + AudioControl.lastLocal + " pending=" + AudioControl.pairing;
            if (action == Protocol.STATUS) {
                Buttons buttons = new Buttons(context);
                state += " audio=" + (LocalAudio.controlReady ? "READY" : "BLOCKED")
                        + " service=" + VoiceService.connected()
                        + " toggle=" + buttons.keyFor(Protocol.TOGGLE)
                        + " tv=" + buttons.keyFor(Protocol.TV)
                        + " optical=" + buttons.keyFor(Protocol.OPTICAL) + " voice=" + VoiceService.state();
            }
            reply.setResultData(state);
            reply.finish();
        });
    }
}