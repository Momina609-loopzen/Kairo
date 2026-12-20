package com.momina.kairo;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.auth.UserProfileChangeRequest;

public class LoginActivity extends AppCompatActivity {
    private boolean isSignUpMode = false;
    private SharedPreferences prefs;
    private FirebaseAuth mAuth;
    private GoogleSignInClient googleSignInClient;

    private final ActivityResultLauncher<Intent> googleLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                try {
                    GoogleSignInAccount account = task.getResult(ApiException.class);
                    if (account != null && account.getIdToken() != null) {
                        firebaseAuthWithGoogle(account);
                    }
                } catch (ApiException e) {
                    Toast.makeText(this, "Google Sign-In failed: " + e.getStatusCode(), Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("kairo_auth", MODE_PRIVATE);
        mAuth = FirebaseAuth.getInstance();

        // Auto-skip login if already authenticated
        if (mAuth.getCurrentUser() != null || prefs.getBoolean("is_logged_in", false)) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        int clientIdRes = getResources().getIdentifier("default_web_client_id", "string", getPackageName());
        GoogleSignInOptions.Builder gsoBuilder = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail();
        if (clientIdRes != 0) {
            gsoBuilder.requestIdToken(getString(clientIdRes));
        }
        googleSignInClient = GoogleSignIn.getClient(this, gsoBuilder.build());

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0B0C10"));
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(64, 64, 64, 64);

        TextView brand = new TextView(this);
        brand.setText("KAIRO");
        brand.setTextColor(Color.WHITE);
        brand.setTextSize(30f);
        brand.setTypeface(Typeface.DEFAULT_BOLD);
        brand.setLetterSpacing(0.15f);
        root.addView(brand);

        TextView subtitle = new TextView(this);
        subtitle.setText("Sign in with Firebase to access your anime watchlist & AI feed");
        subtitle.setTextColor(Color.parseColor("#9E9EB3"));
        subtitle.setTextSize(13f);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.setMargins(0, 12, 0, 48);
        root.addView(subtitle, subLp);

        EditText etName = createInput("Full Name", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME);
        etName.setVisibility(View.GONE);
        root.addView(etName);

        EditText etEmail = createInput("Email Address", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        root.addView(etEmail);

        EditText etPassword = createInput("Password (min 6 chars)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        root.addView(etPassword);

        Button btnPrimary = createButton("Sign In", "#7C4DFF", "#FFFFFF");
        root.addView(btnPrimary);

        Button btnGoogle = createButton("Continue with Google", "#1A1C29", "#E2E2EC");
        root.addView(btnGoogle);

        TextView tvToggle = new TextView(this);
        tvToggle.setText("Don't have an account? Create Account");
        tvToggle.setTextColor(Color.parseColor("#BB86FC"));
        tvToggle.setTextSize(13f);
        tvToggle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams togLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        togLp.setMargins(0, 36, 0, 0);
        root.addView(tvToggle, togLp);

        tvToggle.setOnClickListener(v -> {
            isSignUpMode = !isSignUpMode;
            etName.setVisibility(isSignUpMode ? View.VISIBLE : View.GONE);
            btnPrimary.setText(isSignUpMode ? "Create Firebase Account" : "Sign In");
            subtitle.setText(isSignUpMode
                    ? "Create your Kairo cloud account to track anime series"
                    : "Sign in with Firebase to access your anime watchlist & AI feed");
            tvToggle.setText(isSignUpMode
                    ? "Already have an account? Sign In"
                    : "Don't have an account? Create Account");
        });

        btnPrimary.setOnClickListener(v -> {
            String email = etEmail.getText().toString().trim();
            String pass = etPassword.getText().toString().trim();
            String nameInput = etName.getText().toString().trim();

            if (email.isEmpty() || !email.contains("@")) {
                Toast.makeText(this, "Please enter a valid email address", Toast.LENGTH_SHORT).show();
                return;
            }
            if (pass.length() < 6) {
                Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show();
                return;
            }

            btnPrimary.setEnabled(false);
            if (isSignUpMode) {
                String finalName = nameInput.isEmpty() ? email.substring(0, email.indexOf('@')) : nameInput;
                mAuth.createUserWithEmailAndPassword(email, pass)
                        .addOnSuccessListener(authResult -> {
                            FirebaseUser user = authResult.getUser();
                            if (user != null) {
                                user.updateProfile(new UserProfileChangeRequest.Builder().setDisplayName(finalName).build());
                            }
                            completeLogin(finalName, email, "Firebase Email");
                        })
                        .addOnFailureListener(e -> {
                            btnPrimary.setEnabled(true);
                            Toast.makeText(this, "Sign Up failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        });
            } else {
                mAuth.signInWithEmailAndPassword(email, pass)
                        .addOnSuccessListener(authResult -> {
                            FirebaseUser user = authResult.getUser();
                            String name = (user != null && user.getDisplayName() != null && !user.getDisplayName().isEmpty())
                                    ? user.getDisplayName()
                                    : email.substring(0, email.indexOf('@'));
                            completeLogin(name, email, "Firebase Email");
                        })
                        .addOnFailureListener(e -> {
                            btnPrimary.setEnabled(true);
                            Toast.makeText(this, "Login failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        });
            }
        });

        btnGoogle.setOnClickListener(v -> googleLauncher.launch(googleSignInClient.getSignInIntent()));

        scroll.addView(root);
        setContentView(scroll);
    }

    private void firebaseAuthWithGoogle(GoogleSignInAccount acct) {
        AuthCredential credential = GoogleAuthProvider.getCredential(acct.getIdToken(), null);
        mAuth.signInWithCredential(credential)
                .addOnSuccessListener(authResult -> {
                    String name = acct.getDisplayName() != null ? acct.getDisplayName() : "Kairo User";
                    String email = acct.getEmail() != null ? acct.getEmail() : "";
                    if (acct.getPhotoUrl() != null && prefs.getString("user_avatar", "").isEmpty()) {
                        prefs.edit().putString("user_avatar", acct.getPhotoUrl().toString()).apply();
                    }
                    completeLogin(name, email, "Firebase Google");
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Firebase Google Auth failed: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void completeLogin(String name, String email, String provider) {
        prefs.edit()
                .putBoolean("is_logged_in", true)
                .putString("user_name", name)
                .putString("user_email", email)
                .putString("auth_provider", provider)
                .apply();
        Toast.makeText(this, "Welcome, " + name + "!", Toast.LENGTH_SHORT).show();
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    private EditText createInput(String hint, int inputType) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(Color.parseColor("#7A7A8C"));
        et.setTextColor(Color.WHITE);
        et.setTextSize(14f);
        et.setInputType(inputType);
        et.setSingleLine(true);
        et.setPadding(40, 32, 40, 32);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#161822"));
        bg.setCornerRadius(24f);
        bg.setStroke(2, Color.parseColor("#2A2D3E"));
        et.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, 24);
        et.setLayoutParams(lp);
        return et;
    }

    private Button createButton(String text, String bgHex, String textHex) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(Color.parseColor(textHex));
        btn.setTextSize(14f);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setAllCaps(false);
        btn.setPadding(32, 28, 32, 28);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(bgHex));
        bg.setCornerRadius(24f);
        btn.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 8, 0, 16);
        btn.setLayoutParams(lp);
        return btn;
    }
}
