package io.github.chetin_han.jeogiyo;

import android.app.Activity;
import android.app.KeyguardManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 잠금화면 위에 뜨는 "전화 오는 화면" (요청 알림의 전체 화면 표시용)
 * [확인하기] → 잠금 해제 후 저기요 앱의 해당 요청 화면 열기, [끄기] → 벨소리만 끄기
 */
public class RingActivity extends Activity {
    static PendingIntent intent(Context c, String title, String body, String url, String tag) {
        Intent i = new Intent(c, RingActivity.class)
                .putExtra("title", title).putExtra("body", body).putExtra("url", url).putExtra("tag", tag)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        return PendingIntent.getActivity(c, ("ring" + tag).hashCode(), i, flags);
    }

    private int dp(int v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        final String tag = getIntent().getStringExtra("tag");
        final String url = getIntent().getStringExtra("url");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.parseColor("#1B6B4E"));
        root.setPadding(dp(28), dp(48), dp(28), dp(48));

        TextView brand = new TextView(this);
        brand.setText("저기요");
        brand.setTextColor(Color.parseColor("#F5C63B"));
        brand.setTextSize(20);
        brand.setTypeface(Typeface.DEFAULT_BOLD);
        brand.setGravity(Gravity.CENTER);
        root.addView(brand);

        TextView title = new TextView(this);
        title.setText(getIntent().getStringExtra("title"));
        title.setTextColor(Color.WHITE);
        title.setTextSize(30);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(24), 0, dp(12));
        root.addView(title);

        TextView body = new TextView(this);
        body.setText(getIntent().getStringExtra("body"));
        body.setTextColor(Color.parseColor("#DDE9E3"));
        body.setTextSize(18);
        body.setGravity(Gravity.CENTER);
        root.addView(body);

        Button ok = btn("확인하기", "#F5C63B", "#1C211F");
        ok.setOnClickListener(v -> {
            JeogiyoMessagingService.ack(this, tag);
            final Intent open = new Intent(Intent.ACTION_VIEW, JeogiyoMessagingService.urlOf(url), this, LauncherActivity.class)
                    .putExtra("jg_tag", tag).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            if (Build.VERSION.SDK_INT >= 26 && km != null && km.isKeyguardLocked()) {
                km.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
                    @Override public void onDismissSucceeded() { startActivity(open); finish(); }
                    @Override public void onDismissCancelled() { finish(); }
                });
            } else { startActivity(open); finish(); }
        });
        Button off = btn("벨소리 끄기", "#14563F", "#FFFFFF");
        off.setOnClickListener(v -> { JeogiyoMessagingService.ack(this, tag); finish(); });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60));
        lp.topMargin = dp(40);
        root.addView(ok, lp);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
        lp2.topMargin = dp(12);
        root.addView(off, lp2);
        setContentView(root);
    }

    private Button btn(String t, String bg, String fg) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextSize(18);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(Color.parseColor(fg));
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor(bg));
        g.setCornerRadius(dp(14));
        b.setBackground(g);
        return b;
    }
}
