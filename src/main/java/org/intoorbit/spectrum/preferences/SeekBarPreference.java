package org.intoorbit.spectrum.preferences;

import android.content.Context;
import android.content.res.TypedArray;
import android.preference.DialogPreference;
import android.util.AttributeSet;
import android.view.View;
import android.widget.SeekBar;
import android.widget.TextView;
import java.text.DecimalFormat;
import org.intoorbit.spectrum.R;
import org.intoorbit.spectrum.config.SpectrumViewAttributes;

public class SeekBarPreference extends DialogPreference implements SeekBar.OnSeekBarChangeListener {

    private String summaryFormat;
    private float value;
    private SeekBar seekBar;
    private TextView valueLabel;
    private int minimum;
    private int maximum;
    private int scale;
    private DecimalFormat valueFormat;

    public SeekBarPreference(Context context, AttributeSet attributeSet, int defStyleAttr) {
        super(context, attributeSet, defStyleAttr);
        readAttributes(attributeSet, defStyleAttr);
    }

    private float progressToValue(SeekBar seekBar) {
        return (seekBar.getProgress() + this.minimum) / (float) this.scale;
    }

    private void readAttributes(AttributeSet attributeSet, int defStyleAttr) {
        setDialogLayoutResource(R.layout.preference_seekbar);
        CharSequence summary = super.getSummary();
        if (summary != null) {
            this.summaryFormat = summary.toString();
        }
        TypedArray attributes = getContext().obtainStyledAttributes(
                attributeSet, SpectrumViewAttributes.SEEKBAR_ATTRS, defStyleAttr, 0);
        this.minimum = attributes.getInt(2, 0);
        this.maximum = attributes.getInt(1, 100);
        this.scale = attributes.getInt(0, 100);
        attributes.recycle();
        if (this.maximum < this.minimum) {
            this.maximum = this.minimum;
        }
        createValueFormat();
    }

    private void createValueFormat() {
        int fractionDigits = this.scale == 1
                ? 0
                : Math.max(0, ((int) (-Math.floor(Math.log10(1.0f / this.scale)))) + 1);
        DecimalFormat format = new DecimalFormat();
        this.valueFormat = format;
        format.setGroupingUsed(false);
        this.valueFormat.setMaximumFractionDigits(fractionDigits);
    }

    private void setProgressForValue(SeekBar seekBar, float value) {
        seekBar.setProgress(Math.round(value * this.scale) - this.minimum);
    }

    public void setValue(float value) {
        boolean changed = value != this.value;
        this.value = value;
        persistFloat(value);
        if (changed) {
            notifyChanged();
        }
    }

    @Override // android.preference.Preference
    public CharSequence getSummary() {
        String format = this.summaryFormat;
        return format == null ? super.getSummary() : String.format(format, Float.valueOf(this.value));
    }

    @Override // android.preference.DialogPreference
    protected void onBindDialogView(View view) {
        super.onBindDialogView(view);
        SeekBar seekBar = (SeekBar) view.findViewById(R.id.seekbar);
        this.seekBar = seekBar;
        seekBar.setMax(this.maximum - this.minimum);
        setProgressForValue(this.seekBar, this.value);
        this.seekBar.setOnSeekBarChangeListener(this);
        TextView textView = (TextView) view.findViewById(R.id.label);
        this.valueLabel = textView;
        textView.setText(this.valueFormat.format(this.value));
    }

    @Override // android.preference.DialogPreference
    protected void onDialogClosed(boolean positiveResult) {
        super.onDialogClosed(positiveResult);
        if (positiveResult) {
            float newValue = progressToValue(this.seekBar);
            if (callChangeListener(Float.valueOf(newValue))) {
                setValue(newValue);
            }
        }
    }

    @Override // android.preference.Preference
    protected Object onGetDefaultValue(TypedArray typedArray, int index) {
        return Float.valueOf(typedArray.getFloat(index, this.value));
    }

    @Override // android.widget.SeekBar.OnSeekBarChangeListener
    public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
        this.valueLabel.setText(this.valueFormat.format(progressToValue(seekBar)));
    }

    @Override // android.preference.Preference
    protected void onSetInitialValue(boolean restorePersistedValue, Object defaultValue) {
        setValue(restorePersistedValue
                ? getPersistedFloat(this.value)
                : ((Float) defaultValue).floatValue());
    }

    @Override // android.widget.SeekBar.OnSeekBarChangeListener
    public void onStartTrackingTouch(SeekBar seekBar) {
    }

    @Override // android.widget.SeekBar.OnSeekBarChangeListener
    public void onStopTrackingTouch(SeekBar seekBar) {
    }

    @Override // android.preference.Preference
    public void setSummary(CharSequence summary) {
        super.setSummary(summary);
        if (summary == null) {
            this.summaryFormat = null;
        } else {
            if (summary.equals(this.summaryFormat)) {
                return;
            }
            this.summaryFormat = summary.toString();
        }
    }

    public SeekBarPreference(Context context, AttributeSet attributeSet) {
        super(context, attributeSet);
        readAttributes(attributeSet, 0);
    }
}
