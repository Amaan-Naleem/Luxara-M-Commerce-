package lk.jiat.luxara.util;

import android.view.View;
import android.view.ViewGroup;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

// Edge-to-edge helpers: pad views by the status / navigation bar size.
public final class SystemInsets {

    private SystemInsets() {
    }

    public static void padTop(View v) {
        final int base = v.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(v, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(view.getPaddingLeft(), base + bars.top, view.getPaddingRight(), view.getPaddingBottom());
            return insets;
        });
        request(v);
    }

    public static void padBottom(View v) {
        final int base = v.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(v, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            view.setPadding(view.getPaddingLeft(), view.getPaddingTop(), view.getPaddingRight(), base + bars.bottom);
            return insets;
        });
        request(v);
    }

    public static void padVertical(View v) {
        final int top = v.getPaddingTop();
        final int bottom = v.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(v, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            view.setPadding(view.getPaddingLeft(), top + bars.top, view.getPaddingRight(), bottom + bars.bottom);
            return insets;
        });
        request(v);
    }

    public static void marginTop(View v) {
        if (!(v.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) return;
        final int base = ((ViewGroup.MarginLayoutParams) v.getLayoutParams()).topMargin;
        ViewCompat.setOnApplyWindowInsetsListener(v, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
            lp.topMargin = base + bars.top;
            view.setLayoutParams(lp);
            return insets;
        });
        request(v);
    }

    private static void request(View v) {
        if (v.isAttachedToWindow()) {
            ViewCompat.requestApplyInsets(v);
        } else {
            v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(View view) {
                    view.removeOnAttachStateChangeListener(this);
                    ViewCompat.requestApplyInsets(view);
                }

                @Override
                public void onViewDetachedFromWindow(View view) {
                }
            });
        }
    }
}
