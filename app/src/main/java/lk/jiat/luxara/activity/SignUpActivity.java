package lk.jiat.luxara.activity;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Patterns;
import android.view.View;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import lk.jiat.luxara.R;
import lk.jiat.luxara.databinding.ActivitySignUpBinding;
import lk.jiat.luxara.model.User;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.SystemInsets;

public class SignUpActivity extends AppCompatActivity {
    private ActivitySignUpBinding binding;
    private FirebaseAuth firebaseAuth;
    private FirebaseFirestore firebaseFirestore;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT));
        super.onCreate(savedInstanceState);

        binding = ActivitySignUpBinding.inflate(getLayoutInflater());

        setContentView(binding.getRoot());

        SystemInsets.padBottom(binding.signupSheet);
        SystemInsets.marginTop(binding.signupClose);
        binding.signupClose.setVisibility(View.VISIBLE);
        binding.signupClose.setOnClickListener(v -> finish());
        binding.signupScroll.setOnScrollChangeListener((View.OnScrollChangeListener)
                (v, x, y, ox, oy) -> binding.signupCover.setTranslationY(-y * 0.4f));
        AnimUtils.reveal(binding.signupBrand, 60);
        AnimUtils.reveal(binding.signupSheet, 180);

        clearErrorOnType(binding.signupLayoutName);
        clearErrorOnType(binding.signupLayoutEmail);
        clearErrorOnType(binding.signupLayoutPassword);
        binding.signupInputPassword.addTextChangedListener(new SimpleWatcher(this::updateStrength));
        updateStrength();

        firebaseAuth = FirebaseAuth.getInstance();
        firebaseFirestore = FirebaseFirestore.getInstance();
        // Sign-up is always opened from sign-in, so simply return to it.
        binding.signupBtnSignin.setOnClickListener(v -> finish());

        binding.signupBnSignup.setOnClickListener(view -> {
            String name = String.valueOf(binding.signupInputName.getText()).trim();
            String email = String.valueOf(binding.signupInputEmail.getText()).trim();
            String password = String.valueOf(binding.signupInputPassword.getText()).trim();


            if (name.isEmpty()) {
                fail(binding.signupLayoutName, "Name is required");
                return;
            }
            if (email.isEmpty()) {
                fail(binding.signupLayoutEmail, "Email is required");
                return;
            }
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                fail(binding.signupLayoutEmail, "Enter a valid email");
                return;
            }
            if (password.isEmpty()) {
                fail(binding.signupLayoutPassword, "Password is required");
                return;
            }
            if (password.length() < 6) {
                fail(binding.signupLayoutPassword, "Password must be at least 6 characters");
                return;
            }
            setLoading(true);
            firebaseAuth.createUserWithEmailAndPassword(email, password)
                    .addOnCompleteListener(new OnCompleteListener<AuthResult>() {
                        @Override
                        public void onComplete(@NonNull Task<AuthResult> task) {
                            if (task.isSuccessful()) {
                                String uid = task.getResult().getUser().getUid();

                                User user = User.builder().uid(uid).name(name).email(email).build();

                                firebaseFirestore.collection("users").document(uid).set(user).addOnSuccessListener(new OnSuccessListener<Void>() {
                                    @Override
                                    public void onSuccess(Void unused) {
                                        Toast.makeText(getApplicationContext(), "Welcome to Luxara, " + name.split(" ")[0], Toast.LENGTH_SHORT).show();
                                        Intent intent = new Intent(SignUpActivity.this, MainActivity.class);
                                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                        startActivity(intent);
                                        overridePendingTransition(R.anim.lx_activity_enter, R.anim.lx_activity_exit);
                                    }
                                }).addOnFailureListener(new OnFailureListener() {
                                    @Override
                                    public void onFailure(@NonNull Exception e) {
                                        setLoading(false);
                                        Toast.makeText(SignUpActivity.this, "Firestore Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                    }
                                });

                            } else {
                                setLoading(false);
                                AnimUtils.shake(binding.signupBnSignup);
                                String msg = task.getException() != null ? task.getException().getMessage() : "Unknown error";
                                Toast.makeText(SignUpActivity.this, "Sign Up Failed: " + msg, Toast.LENGTH_LONG).show();
                            }
                        }
                    });
        });
    }

    // 3-segment strength meter: length, mixed case/digits, symbols.
    private void updateStrength() {
        String p = String.valueOf(binding.signupInputPassword.getText());
        int score = 0;
        if (p.length() >= 6) score++;
        if (p.length() >= 8 && p.matches(".*\\d.*") && p.matches(".*[A-Za-z].*")) score++;
        if (p.length() >= 10 && p.matches(".*[^A-Za-z0-9].*")) score++;
        int color = ContextCompat.getColor(this, score <= 1 ? R.color.lx_danger : score == 2 ? R.color.lx_warning : R.color.lx_success);
        View[] bars = {binding.signupStrength1, binding.signupStrength2, binding.signupStrength3};
        for (int i = 0; i < bars.length; i++) {
            bars[i].setBackgroundResource(R.drawable.bg_lx_progress_track);
            if (i < score && !p.isEmpty()) bars[i].getBackground().mutate().setTint(color);
        }
        binding.signupStrengthLabel.setText(p.isEmpty() ? "" : score <= 1 ? "Weak" : score == 2 ? "Good" : "Strong");
        binding.signupStrengthLabel.setTextColor(color);
    }

    private void fail(TextInputLayout layout, String message) {
        layout.setError(message);
        layout.requestFocus();
        AnimUtils.shake(layout);
    }

    private void clearErrorOnType(TextInputLayout layout) {
        if (layout.getEditText() != null) {
            layout.getEditText().addTextChangedListener(new SimpleWatcher(() -> layout.setError(null)));
        }
    }

    private void setLoading(boolean loading) {
        binding.signupBnSignup.setEnabled(!loading);
        binding.signupBnSignup.setText(loading ? R.string.lx_creating_account : R.string.lx_create_account);
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(R.anim.lx_pop_enter, R.anim.lx_pop_exit);
    }

    private static class SimpleWatcher implements TextWatcher {
        private final Runnable r;

        SimpleWatcher(Runnable r) {
            this.r = r;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
            r.run();
        }

        @Override
        public void afterTextChanged(Editable s) {
        }
    }
}
