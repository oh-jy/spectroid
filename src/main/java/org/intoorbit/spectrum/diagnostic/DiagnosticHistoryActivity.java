package org.intoorbit.spectrum.diagnostic;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;
import java.util.List;
import org.intoorbit.spectrum.R;
import org.intoorbit.spectrum.util.AppLocale;
import org.intoorbit.spectrum.util.DialogStyler;

public class DiagnosticHistoryActivity extends Activity {
    private List<DiagnosticSession> sessions;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(AppLocale.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle(R.string.diagnostic_history_title);
        sessions = DiagnosticStore.list(this);
        if (sessions.isEmpty()) {
            TextView emptyView = new TextView(this);
            emptyView.setText(R.string.diagnostic_history_empty);
            emptyView.setGravity(android.view.Gravity.CENTER);
            emptyView.setTextColor(Color.rgb(160, 170, 180));
            setContentView(emptyView);
            return;
        }
        ListView listView = new ListView(this);
        listView.setAdapter(new DiagnosticHistoryAdapter(
                this, sessions, this::confirmDelete, this::showSession));
        setContentView(listView);
    }

    private void confirmDelete(final DiagnosticSession session) {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.diagnostic_delete_title)
                .setMessage(R.string.diagnostic_delete_message)
                .setPositiveButton(R.string.diagnostic_delete_confirm, (unused, which) -> {
                    DiagnosticStore.delete(this, session);
                    recreate();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        DialogStyler.style(dialog);
        dialog.show();
    }

    private void showSession(final DiagnosticSession session) {
        DiagnosticReportDialog.show(this, session);
    }
}
