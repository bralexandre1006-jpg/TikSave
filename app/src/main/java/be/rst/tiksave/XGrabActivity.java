package be.rst.tiksave;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

public class XGrabActivity extends Activity {
    private FrameLayout web;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        float d = getResources().getDisplayMetrics().density;
        FrameLayout root = new FrameLayout(this);
        web = new FrameLayout(this);
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));

        View dim = new View(this);
        dim.setBackgroundColor(0xF205050A);
        dim.setClickable(true);
        root.addView(dim, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setBackgroundResource(R.drawable.bg_glass);
        int p = (int) (28 * d);
        card.setPadding(p, p, p, p);
        ProgressBar pb = new ProgressBar(this);
        pb.setIndeterminateTintList(ColorStateList.valueOf(0xFFFFFFFF));
        card.addView(pb, new LinearLayout.LayoutParams((int) (40 * d), (int) (40 * d)));
        TextView t = new TextView(this);
        t.setText("Récupération via ton compte X…");
        t.setTextColor(0xE6FFFFFF);
        t.setTextSize(15);
        t.setPadding(0, (int) (16 * d), 0, 0);
        card.addView(t);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
        root.addView(card, lp);
        setContentView(root);

        WebGrab.host = web;
        String url = getIntent().getStringExtra("url");
        if (url == null) { finish(); return; }
        Downloader.run(this, url, (ok, msg, retry) -> runOnUiThread(() -> {
            if (retry) {
                WebGrab.host = null;
                Downloader.start(getApplicationContext(), url);
            }
            finish();
        }));
    }

    @Override
    protected void onDestroy() {
        if (WebGrab.host == web) WebGrab.host = null;
        super.onDestroy();
    }
}
