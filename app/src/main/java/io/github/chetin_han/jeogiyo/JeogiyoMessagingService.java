package io.github.chetin_han.jeogiyo;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.Map;

/**
 * 저기요 앱 알림 (Firebase Cloud Messaging)
 * - kind=ring : 이동 요청·사고 등 → 잠금화면 위 전체 화면 + 확인할 때까지 벨소리 반복 (최대 3분)
 * - kind=stop : 차주가 답했거나 요청이 끝남 → 울리던 알림 끄기
 * - 그 밖(msg, thanks, test, info, announce) → 일반 알림
 */
public class JeogiyoMessagingService extends FirebaseMessagingService {
    static final String PREFS = "jeogiyo";
    static final String CH_RING = "jg_ring_v1";
    static final String CH_MSG = "jg_msg_v1";
    static final String BASE = "https://chetin-han.github.io/Move-Please-NoCall-App/";

    @Override
    public void onNewToken(String token) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("fcm", token).apply();
    }

    @Override
    public void onMessageReceived(RemoteMessage msg) {
        Map<String, String> d = msg.getData();
        String kind = d.containsKey("kind") ? d.get("kind") : "";
        String tag = d.containsKey("tag") ? d.get("tag") : ("jg-" + System.currentTimeMillis());
        int id = tag.hashCode();
        NotificationManagerCompat nm = NotificationManagerCompat.from(this);
        if ("stop".equals(kind)) { nm.cancel(id); return; }
        ensureChannels(this);
        boolean ring = "ring".equals(kind);
        String title = d.containsKey("title") ? d.get("title") : "저기요";
        String body = d.containsKey("body") ? d.get("body") : "";
        PendingIntent open = openIntent(this, d.get("url"), id);
        NotificationCompat.Builder b = new NotificationCompat.Builder(this, ring ? CH_RING : CH_MSG)
                .setSmallIcon(R.drawable.ic_notification_icon)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setPriority(ring ? NotificationCompat.PRIORITY_MAX : NotificationCompat.PRIORITY_HIGH);
        if (ring) {
            b.setCategory(NotificationCompat.CATEGORY_CALL)
             .setFullScreenIntent(open, true)       // 잠금화면이면 화면을 켜고 앱을 띄움 (허용된 경우)
             .setOnlyAlertOnce(true)                // 같은 요청이 다시 와도 소리를 처음부터 다시 틀지 않음
             .setTimeoutAfter(3 * 60 * 1000)        // 3분 뒤 자동으로 멈춤
             .setVisibility(NotificationCompat.VISIBILITY_PUBLIC);
        } else {
            b.setCategory(NotificationCompat.CATEGORY_MESSAGE);
        }
        android.app.Notification n = b.build();
        if (ring) n.flags |= android.app.Notification.FLAG_INSISTENT;   // 확인할 때까지 벨소리 반복
        try { nm.notify(id, n); } catch (SecurityException e) { /* 알림 권한 없음 */ }
    }

    static PendingIntent openIntent(Context c, String url, int id) {
        Uri u = Uri.parse(BASE);
        if (url != null && url.length() > 0) {
            String rel = url.startsWith("./") ? url.substring(2) : url;
            u = rel.startsWith("http") ? Uri.parse(rel) : Uri.parse(BASE + rel);
        }
        Intent i = new Intent(Intent.ACTION_VIEW, u, c, LauncherActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        return PendingIntent.getActivity(c, id, i, flags);
    }

    static void ensureChannels(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm.getNotificationChannel(CH_RING) == null) {
            NotificationChannel ch = new NotificationChannel(CH_RING, "주차 이동·사고 요청 (전화처럼 울림)", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("요청이 오면 확인할 때까지 벨소리와 진동이 울려요");
            Uri tone = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            ch.setSound(tone, new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            ch.enableVibration(true);
            ch.setVibrationPattern(new long[]{0, 1000, 600, 1000, 600, 1000});
            ch.setLockscreenVisibility(android.app.Notification.VISIBILITY_PUBLIC);
            ch.setBypassDnd(true);
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(CH_MSG) == null) {
            NotificationChannel ch = new NotificationChannel(CH_MSG, "메시지·안내", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("메시지, 감사 인사, 시험 알림");
            nm.createNotificationChannel(ch);
        }
    }
}
