package lk.jiat.luxara.util;

import android.view.View;
import android.widget.TextSwitcher;

import lk.jiat.luxara.R;

// Binds the reusable view_qty_stepper layout: animated -/value/+ control.
public class QtyStepper {

    public interface OnChange {
        void onChange(int value);
    }

    private final View minus, plus;
    private final TextSwitcher value;
    private final int min, max;
    private int current;
    private OnChange listener;

    public QtyStepper(View root, int initial, int min, int max) {
        this.minus = root.findViewById(R.id.stepper_minus);
        this.plus = root.findViewById(R.id.stepper_plus);
        this.value = root.findViewById(R.id.stepper_value);
        this.min = min;
        this.max = max;
        this.current = Math.max(min, Math.min(max, initial));
        value.setCurrentText(String.valueOf(current));
        refresh();
        minus.setOnClickListener(v -> step(-1));
        plus.setOnClickListener(v -> step(1));
    }

    private void step(int d) {
        int next = current + d;
        if (next < min || next > max) {
            AnimUtils.shake(value);
            return;
        }
        AnimUtils.bounce(d > 0 ? plus : minus);
        current = next;
        value.setText(String.valueOf(current));
        refresh();
        if (listener != null) listener.onChange(current);
    }

    // Updates the value without firing the listener (e.g. after a server sync).
    public void set(int v) {
        if (v == current) return;
        current = Math.max(min, Math.min(max, v));
        value.setText(String.valueOf(current));
        refresh();
    }

    private void refresh() {
        minus.setAlpha(current <= min ? 0.35f : 1f);
        plus.setAlpha(current >= max ? 0.35f : 1f);
    }

    public int get() {
        return current;
    }

    public void setOnChange(OnChange l) {
        this.listener = l;
    }
}
