package com.momina.kairo;

import android.accounts.AccountManager;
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

public class LoginActivity extends AppCompatActivity {
    private boolean isSignUpMode = false;
    private SharedPreferences prefs;

    private final ActivityResultLauncher<Intent> googlePicker =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String email = result.getData().getStringExtra(AccountManager.KEY_ACCOUNT_NAME);
                    if (email != null && !email.isEmpty()) {
                        String name = email.contains("@") ? email.substring(0, email.indexOf('@')) : "Kairo User";
                        completeLogin(name, email, "Google Account");
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("kairo_auth", MODE_PRIVATE);

        if (prefs.getBoolean("logged_in", false)) {
            goHome();
            return;
        }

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
        subtitle.setText("Sign in to sync your watchlist and recommendations");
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

        EditText etPassword = createInput("Password", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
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
            btnPrimary.setText(isSignUpMode ? "Create Account" : "Sign In");
            subtitle.setText(isSignUpMode
                    ? "Create your Kairo account to track anime series"
                    : "Sign in to sync your watchlist and recommendations");
            tvToggle.setText(isSignUpMode
                    ? "Already have an account? Sign In"
                    : "Don't have an account? Create Account");
        });

        btnPrimary.setOnClickListener(v -> {
            String email = etEmail.getText().toString().trim();
            String pass = etPassword.getText().toString().trim();
            String name = etName.getText().toString().trim();

            if (email.isEmpty() || !email.contains("@")) {
                Toast.makeText(this, "Please enter a valid email address", Toast.LENGTH_SHORT).show();
                return;
            }
            if (pass.length() < 4) {
                Toast.makeText(this, "Password must be at least 4 characters", Toast.LENGTH_SHORT).show();
                return;
            }

            if (isSignUpMode) {
                if (name.isEmpty()) name = email.substring(0, email.indexOf('@'));
                prefs.edit()
                        .putString("reg_name", name)
                        .putString("reg_email", email)
                        .putString("reg_pass", pass)
                        .apply();
                completeLogin(name, email, "Email Account");
            } else {
                String savedEmail = prefs.getString("reg_email", "");
                String savedPass = prefs.getString("reg_pass", "");
                String savedName = prefs.getString("reg_name", email.substring(0, email.indexOf('@')));

                if (!savedEmail.isEmpty() && (!savedEmail.equalsIgnoreCase(email) || !savedPass.equals(pass))) {
                    Toast.makeText(this, "Invalid email or password", Toast.LENGTH_SHORT).show();
                    return;
                }
                completeLogin(savedName, email, "Email Account");
            }
        });

        btnGoogle.setOnClickListener(v -> {
            Intent intent = AccountManager.newChooseAccountIntent(
                    null, null, new String[]{"com.google"}, null, null, null, null);
            googlePicker.launch(intent);
        });

        scroll.addView(root);
        setContentView(scroll);
    }

    private EditText createInput(String hint, int inputType) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setInputType(inputType);
        et.setTextColor(Color.WHITE);
        et.setHintTextColor(Color.parseColor("#7A7A8C"));
        et.setTextSize(14f);
        et.setPadding(40, 34, 40, 34);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#161822"));
        bg.setCornerRadius(28f);
        bg.setStroke(2, Color.parseColor("#2A2D3E"));
        et.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, 26);
        et.setLayoutParams(lp);
        return et;
    }

    private Button createButton(String text, String bgHex, String textHex) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextColor(Color.parseColor(textHex));
        btn.setTextSize(14f);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setPadding(32, 34, 32, 34);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(bgHex));
        bg.setCornerRadius(28f);
        btn.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 8, 0, 20);
        btn.setLayoutParams(lp);
        return btn;
    }

    private void completeLogin(String name, String email, String method) {
        prefs.edit()
                .putBoolean("logged_in", true)
                .putString("user_name", name)
                .putString("user_email", email)
                .putString("auth_method", method)
                .apply();
        goHome();
    }

    private void goHome() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
