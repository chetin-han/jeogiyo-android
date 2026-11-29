package io.github.chetin_han.jeogiyo;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;

/**
 * 웹 화면(관리 → 알림 설정)의 [설정 열기] 버튼에서 휴대폰 설정 화면으로 바로 보내 주는 다리
 *   jeogiyo://open?to=notif       → 이 앱의 알림 설정
 *   jeogiyo://open?to=fullscreen  → 전체 화면 알림 허용 (안드로이드 14 이상)
 *   jeogiyo://open?to=battery     → 배터리 사용량 최적화 중지 요청 창
 *   jeogiyo://open?to=app         → 이 앱 정보 화면
 * 설정을 마치고 돌아오면 저기요를 다시 열어(알림 설정 화면) 바뀐 상태를 보여 줌
 */
public class SettingsBridgeActivity extends Activity {
    private static final int REQ = 7101;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) return;   // 화면 회전 등으로 다시 만들어진 경우: 이미 설정 화면을 띄움
        Uri u = getIntent() == null ? null : getIntent().getData();
        String to = u == null ? "" : String.valueOf(u.getQueryParameter("to"));
        try {
            startActivityForResult(target(to), REQ);
        } catch (Exception e) {
            try { startActivityForResult(appDetails(), REQ); } catch (Exception e2) { backToApp(); }
        }
    }

    private Intent appDetails() {
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
    }

    private Intent notifSettings() {
        if (Build.VERSION.SDK_INT >= 26)
            return new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        return appDetails();
    }

    private Intent target(String to) {
        switch (to) {
            case "notif":
                return notifSettings();
            case "fullscreen":
                if (Build.VERSION.SDK_INT >= 34)
                    return new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName()));
                return notifSettings();
            case "battery":
                if (Build.VERSION.SDK_INT >= 23) {
                    PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                    if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName()))
                        return LauncherActivity.batteryIntent(this);
                }
                return appDetails();
            default:
                return appDetails();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ) backToApp();
    }

    /** 저기요를 알림 설정 화면으로 다시 열기 (시작 화면이 새 상태값을 붙여 줌) */
    private void backToApp() {
        Uri url = Uri.parse(getString(R.string.launchUrl)).buildUpon().appendQueryParameter("v", "notif").build();
        Intent i = new Intent(this, LauncherActivity.class).setAction(Intent.ACTION_VIEW).setData(url)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { startActivity(i); } catch (Exception e) { }
        finish();
    }
}
