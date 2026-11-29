package io.github.chetin_han.jeogiyo;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** 울리는 요청 알림을 밀어서 지우면: 3분 동안 같은 요청은 다시 울리지 않게 기록 */
public class AckReceiver extends BroadcastReceiver {
    static PendingIntent intent(Context c, String tag) {
        Intent i = new Intent(c, AckReceiver.class).putExtra("tag", tag);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        return PendingIntent.getBroadcast(c, ("ack" + tag).hashCode(), i, flags);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        JeogiyoMessagingService.ack(c, i.getStringExtra("tag"));
    }
}
