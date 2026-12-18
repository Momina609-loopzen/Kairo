package com.momina.kairo;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class SplashActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setBackgroundColor(Color.parseColor("#1D1E22"));
        root.setGravity(Gravity.CENTER);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(64, 64, 64, 64);

        GradientDrawable frame = new GradientDrawable();
        frame.setColor(Color.parseColor("#242529"));
        frame.setStroke(2, Color.parseColor("#6E7078"));

        LinearLayout box = new LinearLayout(this);
        box.setBackground(frame);
        box.setGravity(Gravity.CENTER);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 80, 48, 80);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(140, 140);
        box.addView(logo, logoLp);

        TextView title = new TextView(this);
        title.setText("KAIRO");
        title.setTextColor(Color.parseColor("#E2E2E6"));
        title.setTextSize(18f);
        title.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        title.setLetterSpacing(0.28f);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.setMargins(0, 28, 0, 0);
        box.addView(title, titleLp);

        TextView quote = new TextView(this);
        quote.setText("\"Leave tomorrow's problems to\ntomorrow's me.\"\n— Saitama");
        quote.setTextColor(Color.parseColor("#D0D0D6"));
        quote.setTextSize(13f);
        quote.setTypeface(Typeface.MONOSPACE);
        quote.setGravity(Gravity.CENTER);
        quote.setLineSpacing(10f, 1.0f);
        LinearLayout.LayoutParams quoteLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        quoteLp.setMargins(0, 32, 0, 0);
        box.addView(quote, quoteLp);

        root.addView(box, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            startActivity(new Intent(SplashActivity.this, LoginActivity.class));
            finish();
        }, 3000);
    }
}
