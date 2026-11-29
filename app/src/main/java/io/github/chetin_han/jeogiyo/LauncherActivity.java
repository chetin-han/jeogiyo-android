package io.github.chetin_han.jeogiyo;

import android.Manifest;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.core.app.NotificationManagerCompat;

import com.google.firebase.messaging.FirebaseMessaging;

/**
 * 저기요 시작 화면
 * 1) 안드로이드 13 이상이면 알림 권한을 처음 한 번 요청
 * 2) Firebase 알림 토큰을 받아(최대 3초 대기) 웹 화면 주소에 붙여 줌: ?fcm=토큰&np=알림허용&fs=전체화면허용
 *    → 웹(저기요)이 이 토큰을 서버에 등록해서 요청이 오면 앱으로 직접 알림
 * 3) 화면은 항상 크롬으로 띄움 (manifest의 LAUNCHING_BROWSER)
 */
public class LauncherActivity
        extends com.google.androidbrowserhelper.trusted.LauncherActivity {
    private static final int REQ_NOTI = 7001;
    private boolean launched = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Setting an orientation crashes the app due to the transparent background on Android 8.0
        // Oreo and below. See https://github.com/GoogleChromeLabs/bubblewrap/issues/496
        if (Build.VERSION.SDK_INT > Build.VERSION_CODES.O) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT);
        } else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        }
        JeogiyoMessagingService.ensureChannels(this);
        // 알림을 눌러 들어온 경우: 그 요청은 3분 동안 다시 울리지 않게
        if (getIntent() != null && getIntent().hasExtra("jg_tag")) JeogiyoMessagingService.ack(this, getIntent().getStringExtra("jg_tag"));
        SharedPreferences p = getSharedPreferences(JeogiyoMessagingService.PREFS, MODE_PRIVATE);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !p.getBoolean("askedNoti", false)) {
            p.edit().putBoolean("askedNoti", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTI);
        } else if (p.getString("fcm", null) != null) {
            launchOnce();   // 토큰이 이미 있으면 바로 열기 (새 토큰은 onNewToken이 저장)
            refreshToken();
        } else {
            fetchTokenThenLaunch();
        }
    }

    @Override
    protected boolean shouldLaunchImmediately() {
        return false;   // 토큰을 받은 뒤 직접 launchTwa() 호출
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTI) fetchTokenThenLaunch();
    }

    private void fetchTokenThenLaunch() {
        final Handler h = new Handler(Looper.getMainLooper());
        h.postDelayed(this::launchOnce, 3000);   // 토큰이 늦으면 3초 뒤 그냥 열기 (다음 실행 때 등록)
        try {
            FirebaseMessaging.getInstance().getToken().addOnCompleteListener(t -> {
                if (t.isSuccessful() && t.getResult() != null) {
                    getSharedPreferences(JeogiyoMessagingService.PREFS, MODE_PRIVATE).edit().putString("fcm", t.getResult()).apply();
                }
                h.post(this::launchOnce);
            });
        } catch (Exception e) {
            h.post(this::launchOnce);
        }
    }

    private void refreshToken() {
        try {
            FirebaseMessaging.getInstance().getToken().addOnCompleteListener(t -> {
                if (t.isSuccessful() && t.getResult() != null)
                    getSharedPreferences(JeogiyoMessagingService.PREFS, MODE_PRIVATE).edit().putString("fcm", t.getResult()).apply();
            });
        } catch (Exception e) { }
    }

    private void launchOnce() {
        if (launched || isFinishing()) return;
        launched = true;
        launchTwa();
    }

    @Override
    protected Uri getLaunchingUrl() {
        Uri uri = super.getLaunchingUrl();
        String token = getSharedPreferences(JeogiyoMessagingService.PREFS, MODE_PRIVATE).getString("fcm", null);
        if (token == null) return uri;
        boolean np = NotificationManagerCompat.from(this).areNotificationsEnabled();
        boolean fs = true;
        if (Build.VERSION.SDK_INT >= 34) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            fs = nm.canUseFullScreenIntent();
        }
        return uri.buildUpon()
                .appendQueryParameter("fcm", token)
                .appendQueryParameter("np", np ? "1" : "0")
                .appendQueryParameter("fs", fs ? "1" : "0")
                .build();
    }
}
