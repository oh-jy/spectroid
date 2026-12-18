package org.intoorbit.spectrum.diagnostic;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;
import java.util.List;
import org.intoorbit.spectrum.R;

public final class DiagnosticHistoryAdapter extends BaseAdapter {
    private static final int BACKGROUND = Color.rgb(24, 34, 45);
    private static final int ACCENT = Color.rgb(0, 179, 164);
    private static final int TEXT = Color.rgb(235, 235, 235);
    private static final int MUTED = Color.rgb(160, 170, 180);

    public interface OnDeleteListener {
        void onDeleteRequested(DiagnosticSession session);
    }

    public interface OnOpenListener {
        void onOpenRequested(DiagnosticSession session);
    }

    private final Context context;
    private final List<DiagnosticSession> sessions;
    private final OnDeleteListener deleteListener;
    private final OnOpenListener openListener;

    public DiagnosticHistoryAdapter(
            Context context, List<DiagnosticSession> sessions,
            OnDeleteListener deleteListener, OnOpenListener openListener) {
        this.context = context;
        this.sessions = sessions;
        this.deleteListener = deleteListener;
        this.openListener = openListener;
    }

    @Override
    public int getCount() {
        return sessions.size();
    }

    @Override
    public Object getItem(int position) {
        return sessions.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView;
        if (view == null) {
            view = View.inflate(context, R.layout.item_diagnostic_history, null);
        }
        DiagnosticSession session = sessions.get(position);
        TextView time = (TextView) view.findViewById(R.id.history_time);
        TextView result = (TextView) view.findViewById(R.id.history_result);
        TextView detail = (TextView) view.findViewById(R.id.history_detail);
        ImageView thumbnail = (ImageView) view.findViewById(R.id.history_thumbnail);
        ImageView longReportIcon = (ImageView) view.findViewById(R.id.history_long_report_icon);
        ImageView deleteButton = (ImageView) view.findViewById(R.id.history_delete);
        time.setText(DiagnosticReportFormatter.formatTime(session.createdAtMillis));
        result.setText(DiagnosticReportFormatter.localize(context, session.summary.level.name()));
        detail.setText(String.format(
                context.getResources().getConfiguration().locale,
                "%s · %ds · %d/%d · %s",
                session.location,
                session.durationSeconds,
                session.frameCount,
                session.invalidFrameCount,
                context.getString(R.string.diagnostic_history_attachment_count,
                        attachmentCount(session))));
        result.setTextColor(session.summary.level == DiagnosticAnalysis.ResultLevel.INSUFFICIENT_DATA
                ? MUTED : ACCENT);
        longReportIcon.setVisibility(
                DiagnosticReportImage.shareFile(context, session) == null ? View.GONE : View.VISIBLE);
        deleteButton.setOnClickListener(unused -> deleteListener.onDeleteRequested(session));
        view.setOnClickListener(unused -> openListener.onOpenRequested(session));
        time.setTextColor(TEXT);
        detail.setTextColor(MUTED);
        view.setBackgroundColor(BACKGROUND);

        java.io.File image = DiagnosticStore.resolveAsset(
                context, DiagnosticStore.relativeAssetPath(session.id, "spectrum.png"));
        thumbnail.setImageBitmap(image == null ? null : decodeThumbnail(image));
        thumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);
        return view;
    }

    private static Bitmap decodeThumbnail(java.io.File file) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
        int sampleSize = 1;
        while (bounds.outWidth / (sampleSize * 2) >= 240) {
            sampleSize *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sampleSize;
        try {
            return BitmapFactory.decodeFile(file.getAbsolutePath(), options);
        } catch (OutOfMemoryError error) {
            return null;
        }
    }

    private static int attachmentCount(DiagnosticSession session) {
        int count = 0;
        if (!session.reportImagePath.isEmpty()) count++;
        if (!session.spectrumImagePath.isEmpty()) count++;
        if (!session.waterfallImagePath.isEmpty()) count++;
        if (!session.rawDataPath.isEmpty()) count++;
        if (!session.audioPath.isEmpty()) count++;
        return count;
    }
}
