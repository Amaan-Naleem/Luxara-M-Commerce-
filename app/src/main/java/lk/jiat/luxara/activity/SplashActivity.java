package lk.jiat.luxara.activity;

import android.content.Intent;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import android.animation.ObjectAnimator;
import android.graphics.Color;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import lk.jiat.luxara.R;
import lk.jiat.luxara.util.AnimUtils;

public class SplashActivity extends AppCompatActivity {

    private static final long SPLASH_DURATION = 2600;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        // Immersive: hide system bars while the brand reveal plays.
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        controller.hide(WindowInsetsCompat.Type.systemBars());
        controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);

        playIntro();

        handler.postDelayed(() -> {
            FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
            Intent intent;
            if (currentUser != null) {
                intent = new Intent(SplashActivity.this, MainActivity.class);
            } else {
                intent = new Intent(SplashActivity.this, SignInActivity.class);
                intent.putExtra(SignInActivity.EXTRA_FROM_SPLASH, true);
            }
            startActivity(intent);
            overridePendingTransition(R.anim.lx_activity_enter, R.anim.lx_activity_exit);
            finish();
        }, SPLASH_DURATION);
    }

    private void playIntro() {
        ImageView logo = findViewById(R.id.splash_logo);
        Drawable d = logo.getDrawable();
        if (d instanceof Animatable) ((Animatable) d).start();

        View glow = findViewById(R.id.splash_glow);
        glow.setScaleX(0.6f);
        glow.setScaleY(0.6f);
        glow.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(1400)
                .setInterpolator(new DecelerateInterpolator(2f)).start();

        TextView wordmark = findViewById(R.id.splash_wordmark);
        wordmark.setTranslationY(16 * getResources().getDisplayMetrics().density);
        wordmark.animate().alpha(1f).translationY(0).setStartDelay(750).setDuration(700)
                .setInterpolator(AnimUtils.EASE).start();
        // Letters settle from wide tracking into place.
        ObjectAnimator tracking = ObjectAnimator.ofFloat(wordmark, "letterSpacing", 0.7f, 0.32f);
        tracking.setStartDelay(750);
        tracking.setDuration(1100);
        tracking.setInterpolator(new DecelerateInterpolator(2f));
        tracking.start();

        View tagline = findViewById(R.id.splash_tagline);
        tagline.animate().alpha(1f).setStartDelay(1250).setDuration(600).start();

        View footer = findViewById(R.id.splash_footer);
        footer.animate().alpha(1f).setStartDelay(1400).setDuration(600).start();

        View progress = findViewById(R.id.splashProgressbar);
        progress.animate().scaleX(1f).setStartDelay(300).setDuration(SPLASH_DURATION - 400)
                .setInterpolator(AnimUtils.EASE).start();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
