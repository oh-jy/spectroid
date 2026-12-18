package org.intoorbit.spectrum.util;

import android.app.AlertDialog;
import android.content.Context;
import android.webkit.WebView;
import org.intoorbit.spectrum.R;

public final class OpenSourceLicenseDialog {
    private OpenSourceLicenseDialog() {
    }

    public static AlertDialog create(Context context) {
        WebView webView = new WebView(context);
        webView.loadUrl("file:///android_asset/open_source_licenses.html");
        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(R.string.pref_openSourceLicenses_title)
                .setView(webView)
                .create();
        DialogStyler.style(dialog);
        return dialog;
    }
}
