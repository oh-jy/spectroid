package org.intoorbit.spectrum.preferences;

import android.app.AlertDialog;
import android.content.Context;
import android.preference.ListPreference;
import android.util.AttributeSet;
import android.view.View;
import org.intoorbit.spectrum.R;
import org.intoorbit.spectrum.util.DialogStyler;

public class InfoListPreference extends ListPreference {
    public InfoListPreference(Context context, AttributeSet attributes) {
        super(context, attributes);
        setWidgetLayoutResource(R.layout.preference_widget_info);
    }

    public InfoListPreference(Context context, AttributeSet attributes, int defStyleAttr) {
        super(context, attributes, defStyleAttr);
        setWidgetLayoutResource(R.layout.preference_widget_info);
    }

    @Override
    protected void onBindView(View view) {
        super.onBindView(view);
        view.setOnClickListener(clicked -> onClick());
        View infoButton = view.findViewById(R.id.preference_info_button);
        if (infoButton != null) {
            infoButton.setOnClickListener(clicked -> showInfo());
        }
    }

    private void showInfo() {
        AlertDialog dialog = new AlertDialog.Builder(getContext())
                .setTitle(getTitle())
                .setMessage(getDialogMessage())
                .setPositiveButton(android.R.string.ok, null)
                .create();
        DialogStyler.style(dialog);
        dialog.show();
    }
}
