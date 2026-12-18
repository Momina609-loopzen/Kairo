package com.momina.kairo;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class ProfileActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SharedPreferences prefs = getSharedPreferences("kairo_auth", MODE_PRIVATE);
        String name = prefs.getString("user_name", "Anime Fan");
        String email = prefs.getString("user_email", "guest@kairo.app");
        String method = prefs.getString("auth_method", "Local Account");

        AnimeDao dao = KairoDatabase.getInstance(this).animeDao();
        int favCount = dao.getFavorites().size();
        int histCount = dao.getHistory().size();

        LinearLayout root = new LinearLayout(this);
        root.setBackgroundColor(Color.parseColor("#0B0C10"));
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 56, 48, 48);

        TextView header = new TextView(this);
        header.setText("Account Profile");
        header.setTextColor(Color.WHITE);
        header.setTextSize(22f);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(header);

        // User Card
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(44, 44, 44, 44);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.parseColor("#161822"));
        cardBg.setCornerRadius(32f);
        cardBg.setStroke(2, Color.parseColor("#2A2D3E"));
        card.setBackground(cardBg);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(0, 36, 0, 32);
        root.addView(card, cardLp);

        TextView tvName = new TextView(this);
        tvName.setText(name);
        tvName.setTextColor(Color.WHITE);
        tvName.setTextSize(20f);
        tvName.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(tvName);

        TextView tvEmail = new TextView(this);
        tvEmail.setText(email);
        tvEmail.setTextColor(Color.parseColor("#9E9EB3"));
        tvEmail.setTextSize(13.5f);
        tvEmail.setPadding(0, 8, 0, 16);
        card.addView(tvEmail);

        TextView tvMethod = new TextView(this);
        tvMethod.setText("Signed in via " + method);
        tvMethod.setTextColor(Color.parseColor("#BB86FC"));
        tvMethod.setTextSize(12f);
        tvMethod.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(tvMethod);

        // Stats Row
        LinearLayout statsRow = new LinearLayout(this);
        statsRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams statsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statsLp.setMargins(0, 0, 0, 40);
        root.addView(statsRow, statsLp);

        statsRow.addView(createStatBox("Favorites", String.valueOf(favCount), 0, 14));
        statsRow.addView(createStatBox("Watched Series", String.valueOf(histCount), 14, 0));

        Button btnClearHistory = createActionBtn("Clear Watch History", "#1A1C29", "#E2E2EC");
        btnClearHistory.setOnClickListener(v -> {
            dao.clearHistory();
            Toast.makeText(this, "Watch history cleared", Toast.LENGTH_SHORT).show();
            recreate();
        });
        root.addView(btnClearHistory);

        Button btnLogout = createActionBtn("Sign Out", "#7C4DFF", "#FFFFFF");
        btnLogout.setOnClickListener(v -> {
            prefs.edit().putBoolean("logged_in", false).apply();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
        root.addView(btnLogout);

        setContentView(root);
    }

    private LinearLayout createStatBox(String label, String value, int leftMargin, int rightMargin) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(24, 36, 24, 36);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#161822"));
        bg.setCornerRadius(28f);
        box.setBackground(bg);

        TextView tvVal = new TextView(this);
        tvVal.setText(value);
        tvVal.setTextColor(Color.WHITE);
        tvVal.setTextSize(22f);
        tvVal.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(tvVal);

        TextView tvLbl = new TextView(this);
        tvLbl.setText(label);
        tvLbl.setTextColor(Color.parseColor("#9E9EB3"));
        tvLbl.setTextSize(12f);
        tvLbl.setPadding(0, 6, 0, 0);
        box.addView(tvLbl);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(leftMargin, 0, rightMargin, 0);
        box.setLayoutParams(lp);
        return box;
    }

    private Button createActionBtn(String text, String bgHex, String textHex) {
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
        lp.setMargins(0, 0, 0, 22);
        btn.setLayoutParams(lp);
        return btn;
    }
}
