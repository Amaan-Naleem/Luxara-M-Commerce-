package lk.jiat.luxara.activity;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Patterns;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import lk.jiat.luxara.R;
import lk.jiat.luxara.databinding.ActivitySignInBinding;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.SystemInsets;

public class SignInActivity extends AppCompatActivity {
    public static final String EXTRA_FROM_SPLASH = "from_splash";
    private FirebaseAuth firebaseAuth;
    private ActivitySignInBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT));
        super.onCreate(savedInstanceState);
        binding = ActivitySignInBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        firebaseAuth = FirebaseAuth.getInstance();

        SystemInsets.padBottom(binding.signinSheet);
        SystemInsets.marginTop(binding.signinClose);

        // Opened from inside the app (guest tapped Account / Bag): offer a way back.
        boolean fromApp = !getIntent().getBooleanExtra(EXTRA_FROM_SPLASH, false);
        binding.signinClose.setVisibility(fromApp ? android.view.View.VISIBLE : android.view.View.GONE);
        binding.signinClose.setOnClickListener(v -> {
            finish();
            overridePendingTransition(R.anim.lx_hold, R.anim.lx_fall_exit);
        });

        // Subtle parallax on the cover image.
        binding.signinScroll.setOnScrollChangeListener((android.view.View.OnScrollChangeListener)
                (v, x, y, ox, oy) -> binding.signinCover.setTranslationY(-y * 0.4f));

        AnimUtils.reveal(binding.signinBrand, 80);
        AnimUtils.reveal(binding.signinSheet, 220);

        clearErrorOnType(binding.signinLayoutEmail);
        clearErrorOnType(binding.signinLayoutPassword);

        binding.signinBtnSignup.setOnClickListener(view -> {
            Intent intent = new Intent(SignInActivity.this, SignUpActivity.class);
            startActivity(intent);
            overridePendingTransition(R.anim.lx_push_enter, R.anim.lx_push_exit);
        });

        binding.signinGuest.setOnClickListener(v -> openMain());

        binding.signinForgot.setOnClickListener(v -> sendReset());

        binding.signinBtnSignin.setOnClickListener(view -> {
            String email = String.valueOf(binding.signinInputEmail.getText()).trim();
            String password = String.valueOf(binding.signinInputPassword.getText()).trim();

            if (email.isEmpty()) {
                fail(binding.signinLayoutEmail, "Email is required");
                return;
            }
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                fail(binding.signinLayoutEmail, "Enter a valid email");
                return;
            }

            if (password.isEmpty()) {
                fail(binding.signinLayoutPassword, "Password is required");
                return;
            }
            setLoading(true);
            firebaseAuth.signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener(new OnCompleteListener<AuthResult>() {
                        @Override
                        public void onComplete(@NonNull Task<AuthResult> task) {
                            if (task.isSuccessful()) {
                                updateUI(firebaseAuth.getCurrentUser());
                            } else {
                                setLoading(false);
                                String errorMessage = task.getException() != null ? task.getException().getMessage() : "Authentication Failed";
                                AnimUtils.shake(binding.signinBtnSignin);
                                Toast.makeText(SignInActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                            }
                        }
                    });
        });
    }

    private void sendReset() {
        String email = String.valueOf(binding.signinInputEmail.getText()).trim();
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            fail(binding.signinLayoutEmail, "Enter your email to reset your password");
            return;
        }
        firebaseAuth.sendPasswordResetEmail(email)
                .addOnSuccessListener(u -> new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.lx_reset_sent_title)
                        .setMessage(getString(R.string.lx_reset_sent_body, email))
                        .setPositiveButton(R.string.lx_ok, null)
                        .show())
                .addOnFailureListener(e -> Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show());
    }

    private void fail(TextInputLayout layout, String message) {
        layout.setError(message);
        layout.requestFocus();
        AnimUtils.shake(layout);
    }

    private void clearErrorOnType(TextInputLayout layout) {
        if (layout.getEditText() == null) return;
        layout.getEditText().addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                layout.setError(null);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void setLoading(boolean loading) {
        binding.signinBtnSignin.setEnabled(!loading);
        binding.signinBtnSignin.setText(loading ? R.string.lx_signing_in : R.string.lx_sign_in);
    }

    private void openMain() {
        Intent intent = new Intent(SignInActivity.this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        overridePendingTransition(R.anim.lx_activity_enter, R.anim.lx_activity_exit);
        finish();
    }

    private void updateUI(FirebaseUser user) {
        if (user != null) {
            openMain();
        }
    }

}
