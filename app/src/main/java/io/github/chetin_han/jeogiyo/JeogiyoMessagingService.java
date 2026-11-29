package io.github.chetin_han.jeogiyo;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.Map;

/**
 * 저기요 앱 알림 (Firebase Cloud Messaging, 데이터 메시지)
 * - kind=ring : 이동 요청·사고 등 → 확인할 때까지 벨소리 반복 + 잠금화면이면 전체 화면(RingActivity)
 *               (level=info 는 일반 알림)
 * - kind=stop : 차주가 답했거나 요청이 끝남 → 울리던 알림 끄기, 그보다 늦게 도착한 ring은 무시
 * - 그 밖(msg, thanks, test, info, announce) → 일반 알림
 * 한 번 열어 보거나 밀어서 지운 요청은 3분 동안 다시 울리지 않음 (요청자 화면이 몇 초마다 다시 보내도)
 */
public class JeogiyoMessagingService extends FirebaseMessagingService {
    static final String PREFS = "jeogiyo";
    static final String CH_RING = "jg_ring_v1";
    static final String CH_MSG = "jg_msg_v1";
    static final String BASE = "https://chetin-han.github.io/Move-Please-NoCall-App/";
    static final long ACK_QUIET_MS = 3 * 60 * 1000;
    static final long[] VIB = new long[]{0, 1000, 600, 1000, 600, 1000};

    @Override
    public void onNewToken(String token) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("fcm", token).apply();
    }

    static void ack(Context c, String tag) {
        if (tag == null) return;
        c.getSharedPreferences(PREFS, MODE_PRIVATE).edit().putLong("ack_" + tag, System.currentTimeMillis()).apply();
        NotificationManagerCompat.from(c).cancel(tag.hashCode());
    }

    @Override
    public void onMessageReceived(RemoteMessage msg) {
        Map<String, String> d = msg.getData();
        String kind = val(d, "kind", "");
        String tag = val(d, "tag", "jg-" + System.currentTimeMillis());
        long ts = parseLong(val(d, "ts", "0"));
        int id = tag.hashCode();
        SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
        NotificationManagerCompat nm = NotificationManagerCompat.from(this);
        if ("stop".equals(kind)) {
            p.edit().putLong("stop_" + tag, ts > 0 ? ts : System.currentTimeMillis()).apply();
            nm.cancel(id);
            return;
        }
        boolean ring = "ring".equals(kind) && !"info".equals(d.get("level"));
        if ("ring".equals(kind)) {
            if (ts > 0 && ts <= p.getLong("stop_" + tag, 0)) return;                          // 멈춤 신호보다 늦게 온 울림
            if (System.currentTimeMillis() - p.getLong("ack_" + tag, 0) < ACK_QUIET_MS) return;  // 방금 열어 봤거나 지운 요청
        }
        ensureChannels(this);
        String title = val(d, "title", "저기요");
        String body = val(d, "body", "");
        String url = d.get("url");
        PendingIntent open = openIntent(this, url, tag);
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
             .setFullScreenIntent(RingActivity.intent(this, title, body, url, tag), true)
             .setDeleteIntent(AckReceiver.intent(this, tag))
             .setOnlyAlertOnce(true)
             .setTimeoutAfter(ACK_QUIET_MS)
             .setVisibility(NotificationCompat.VISIBILITY_PUBLIC);
            if (Build.VERSION.SDK_INT < 26) {
                b.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE), AudioManager.STREAM_RING).setVibrate(VIB);
            }
        } else {
            b.setCategory(NotificationCompat.CATEGORY_MESSAGE);
            if (Build.VERSION.SDK_INT < 26) b.setDefaults(NotificationCompat.DEFAULT_ALL);
        }
        android.app.Notification n = b.build();
        if (ring) n.flags |= android.app.Notification.FLAG_INSISTENT;   // 확인할 때까지 벨소리 반복
        try { nm.notify(id, n); } catch (SecurityException e) { /* 알림 권한 없음 */ }
    }

    static String val(Map<String, String> d, String k, String def) { String v = d.get(k); return v == null ? def : v; }
    static long parseLong(String s) { try { return Long.parseLong(s); } catch (Exception e) { return 0; } }

    static Uri urlOf(String url) {
        if (url == null || url.length() == 0) return Uri.parse(BASE);
        String rel = url.startsWith("./") ? url.substring(2) : url;
        return rel.startsWith("http") ? Uri.parse(rel) : Uri.parse(BASE + rel);
    }

    static PendingIntent openIntent(Context c, String url, String tag) {
        Intent i = new Intent(Intent.ACTION_VIEW, urlOf(url), c, LauncherActivity.class);
        i.putExtra("jg_tag", tag);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        return PendingIntent.getActivity(c, tag.hashCode(), i, flags);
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
            ch.setVibrationPattern(VIB);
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
