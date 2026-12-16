package lk.jiat.luxara.util;

import android.animation.ValueAnimator;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;

import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

public class AnimUtils {

    public static final Interpolator EASE = new PathInterpolator(0.4f, 0f, 0.2f, 1f);

    // Staggered slide-up + fade-in for list/grid items.
    public static void enter(View v, int position, boolean animate) {
        v.animate().cancel();
        if (!animate) {
            v.setAlpha(1f);
            v.setTranslationY(0f);
            return;
        }
        float dist = 28f * v.getResources().getDisplayMetrics().density;
        v.setAlpha(0f);
        v.setTranslationY(dist);
        v.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(Math.min(position % 8, 6) * 55L)
                .setDuration(480)
                .setInterpolator(new DecelerateInterpolator(1.8f))
                .start();
    }

    // Squash and pop, used on add-to-cart / heart buttons.
    public static void bounce(View v) {
        v.animate().cancel();
        v.animate().scaleX(0.78f).scaleY(0.78f).setDuration(90)
                .withEndAction(() -> v.animate()
                        .scaleX(1f).scaleY(1f)
                        .setDuration(320)
                        .setInterpolator(new OvershootInterpolator(3f))
                        .start())
                .start();
    }

    // Bigger celebratory pop for "liked" hearts.
    public static void heartPop(View v) {
        v.animate().cancel();
        v.setScaleX(0.6f);
        v.setScaleY(0.6f);
        v.animate().scaleX(1.18f).scaleY(1.18f).setDuration(160).setInterpolator(EASE)
                .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(220)
                        .setInterpolator(new OvershootInterpolator(2.5f)).start())
                .start();
    }

    // Subtle press-down feedback for cards / buttons.
    public static void pressEffect(View v) {
        v.setOnTouchListener((view, e) -> {
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(110).setInterpolator(EASE).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    view.animate().scaleX(1f).scaleY(1f).setDuration(220)
                            .setInterpolator(new OvershootInterpolator(2f)).start();
                    break;
            }
            return false;
        });
    }

    // Fade + rise for content blocks as a screen opens.
    public static void reveal(View v, long delay) {
        if (v == null) return;
        float dist = 18f * v.getResources().getDisplayMetrics().density;
        v.setAlpha(0f);
        v.setTranslationY(dist);
        v.animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(520)
                .setInterpolator(EASE).start();
    }

    public static void revealChildren(ViewGroup group, long startDelay, long step) {
        if (group == null) return;
        for (int i = 0; i < group.getChildCount(); i++) {
            reveal(group.getChildAt(i), startDelay + i * step);
        }
    }

    public static void fadeIn(View v) {
        if (v == null) return;
        if (v.getVisibility() == View.VISIBLE && v.getAlpha() == 1f) return;
        v.setAlpha(0f);
        v.setVisibility(View.VISIBLE);
        v.animate().alpha(1f).setStartDelay(0).setDuration(260).setInterpolator(EASE).start();
    }

    public static void fadeOut(View v) {
        if (v == null || v.getVisibility() != View.VISIBLE) return;
        v.animate().alpha(0f).setStartDelay(0).setDuration(180).setInterpolator(EASE)
                .withEndAction(() -> {
                    v.setVisibility(View.GONE);
                    v.setAlpha(1f);
                }).start();
    }

    // Breathing alpha loop for skeleton placeholders.
    public static void pulse(View v) {
        if (v == null) return;
        ValueAnimator a = ValueAnimator.ofFloat(1f, 0.45f);
        a.setDuration(780);
        a.setRepeatMode(ValueAnimator.REVERSE);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setInterpolator(EASE);
        a.addUpdateListener(an -> v.setAlpha((float) an.getAnimatedValue()));
        v.setTag(lk.jiat.luxara.R.id.lx_tag_pulse, a);
        v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View view) {
            }

            @Override
            public void onViewDetachedFromWindow(View view) {
                a.cancel();
            }
        });
        a.start();
    }

    public static void stopPulse(View v) {
        if (v == null) return;
        Object a = v.getTag(lk.jiat.luxara.R.id.lx_tag_pulse);
        if (a instanceof ValueAnimator) ((ValueAnimator) a).cancel();
        v.setAlpha(1f);
    }

    // Animated number roll for totals.
    public static void countTo(TextView tv, double from, double to) {
        if (tv == null) return;
        Object old = tv.getTag(lk.jiat.luxara.R.id.lx_tag_count);
        if (old instanceof ValueAnimator) ((ValueAnimator) old).cancel();
        if (from == to) {
            tv.setText(Format.lkr(to));
            return;
        }
        ValueAnimator a = ValueAnimator.ofFloat((float) from, (float) to);
        a.setDuration(550);
        a.setInterpolator(EASE);
        a.addUpdateListener(an -> tv.setText(Format.lkr((float) an.getAnimatedValue())));
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                tv.setText(Format.lkr(to));
            }
        });
        tv.setTag(lk.jiat.luxara.R.id.lx_tag_count, a);
        a.start();
    }

    // Horizontal shake for invalid input.
    public static void shake(View v) {
        if (v == null) return;
        float d = 8f * v.getResources().getDisplayMetrics().density;
        v.animate().cancel();
        v.setTranslationX(0);
        android.animation.ObjectAnimator o = android.animation.ObjectAnimator.ofFloat(v, View.TRANSLATION_X,
                0, -d, d, -d * 0.6f, d * 0.6f, -d * 0.3f, 0);
        o.setDuration(420);
        o.start();
    }

    // Smoothly expand/collapse a view's height.
    public static void expand(View v) {
        if (v.getVisibility() == View.VISIBLE) return;
        v.measure(View.MeasureSpec.makeMeasureSpec(((View) v.getParent()).getWidth(), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int target = v.getMeasuredHeight();
        v.getLayoutParams().height = 0;
        v.setVisibility(View.VISIBLE);
        v.setAlpha(0f);
        ValueAnimator a = ValueAnimator.ofInt(0, target);
        a.setDuration(320);
        a.setInterpolator(EASE);
        a.addUpdateListener(an -> {
            v.getLayoutParams().height = (int) an.getAnimatedValue();
            v.setAlpha(an.getAnimatedFraction());
            v.requestLayout();
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                v.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
                v.setAlpha(1f);
                v.requestLayout();
            }
        });
        a.start();
    }

    public static void collapse(View v) {
        if (v.getVisibility() != View.VISIBLE) return;
        int start = v.getHeight();
        ValueAnimator a = ValueAnimator.ofInt(start, 0);
        a.setDuration(260);
        a.setInterpolator(EASE);
        a.addUpdateListener(an -> {
            v.getLayoutParams().height = (int) an.getAnimatedValue();
            v.setAlpha(1f - an.getAnimatedFraction());
            v.requestLayout();
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                v.setVisibility(View.GONE);
                v.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
                v.setAlpha(1f);
            }
        });
        a.start();
    }
}
