package org.intoorbit.spectrum.diagnostic;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.text.method.LinkMovementMethod;
import android.text.util.Linkify;
import android.widget.ScrollView;
import android.widget.TextView;
import org.intoorbit.spectrum.R;
import org.intoorbit.spectrum.util.AppLocale;

public class DiagnosticGuideActivity extends Activity {
    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(AppLocale.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle(R.string.diagnostic_guide_title);
        int padding = dp(20);
        ScrollView scroll = new ScrollView(this);
        TextView text = new TextView(this);
        text.setPadding(padding, padding, padding, padding);
        text.setTextSize(15);
        text.setTextColor(Color.rgb(225, 230, 235));
        text.setLineSpacing(dp(4), 1.0f);
        text.setText(R.string.diagnostic_guide_body);
        text.setAutoLinkMask(Linkify.WEB_URLS);
        text.setMovementMethod(LinkMovementMethod.getInstance());
        scroll.addView(text);
        setContentView(scroll);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
