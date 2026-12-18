package org.intoorbit.spectrum.util;

import android.app.AlertDialog;
import android.graphics.drawable.Drawable;
import android.os.Build;
import org.intoorbit.spectrum.R;

public final class DialogStyler {
    private DialogStyler() {
    }

    public static void style(AlertDialog dialog) {
        if (dialog.getWindow() == null) {
            return;
        }
        Drawable background = dialog.getContext().getResources()
                .getDrawable(R.drawable.bg_dialog_rounded);
        dialog.getWindow().setBackgroundDrawable(background);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            dialog.getWindow().setElevation(0);
        }
    }
}
