package com.momina.kairo;

import android.app.Dialog;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.text.TextUtils;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.bumptech.glide.Glide;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends AppCompatActivity {
    final ExecutorService io = Executors.newSingleThreadExecutor();
    final List<JSONObject> items = new ArrayList<>();
    BaseAdapter adapter;
    SharedPreferences prefs;
    AnimeDao dao;
    CommentDao commentDao;

    TextView title, snapHeading, snapResultTitle, snapResultInfo, libEmptyText;
    ImageView btnSearchToggle, snapResultImg;
    HorizontalScrollView chipScroll;
    LinearLayout genreRow, navRow, searchBox, snapTopContainer, snapResultCard, librarySubTabs, rootLayout;
    ScrollView profileContainer;
    SwipeRefreshLayout swipeRefresh;
    GridView grid;
    EditText search;
    Button action;
    int tab = 0, request = 0, charPage = 1, libMode = 0;
    boolean loadingMoreChars = false, isLightTheme = false, settingsExpanded = false;

    ActivityResultLauncher<String> gallery = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
        if (uri == null) return;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 2;
            snap(BitmapFactory.decodeStream(in, null, o));
        } catch (Exception e) { toast("Could not open selected image"); }
    });
    ActivityResultLauncher<Void> camera = registerForActivityResult(new ActivityResultContracts.TakePicturePreview(), this::snap);

    ActivityResultLauncher<String> avatarPicker = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
        if (uri == null) return;
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {}
        getSharedPreferences("kairo_auth", MODE_PRIVATE).edit().putString("user_avatar", uri.toString()).apply();
        buildProfileView();
        toast("Profile picture updated!");
    });

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        AnimeNetwork.initCache(this);
        prefs = getSharedPreferences("kairo", MODE_PRIVATE);
        isLightTheme = prefs.getBoolean("light_theme", false);
        KairoDatabase db = KairoDatabase.getInstance(this);
        dao = db.animeDao();
        commentDao = db.commentDao();

        rootLayout = new LinearLayout(this);
        rootLayout.setBackgroundColor(isLightTheme ? Color.parseColor("#F5F6FA") : Color.parseColor("#0B0C10"));
        rootLayout.setOrientation(LinearLayout.VERTICAL);

        // 1. Top Bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(36, 26, 36, 16);

        ImageView appLogo = new ImageView(this);
        appLogo.setImageResource(R.mipmap.ic_launcher);
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(76, 76);
        logoLp.setMargins(0, 0, 20, 0);
        topBar.addView(appLogo, logoLp);

        title = new TextView(this);
        title.setText("KAIRO");
        title.setTextColor(isLightTheme ? Color.parseColor("#12131A") : Color.WHITE);
        title.setTextSize(20f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLetterSpacing(0.05f);
        topBar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView btnBot = new ImageView(this);
        btnBot.setImageDrawable(drawVectorIcon("gemini", Color.parseColor("#BB86FC")));
        btnBot.setPadding(20, 20, 20, 20);
        btnBot.setBackground(roundBox("#161822", "#2A2D3E", 50f));
        LinearLayout.LayoutParams botLp = new LinearLayout.LayoutParams(88, 88);
        botLp.setMargins(0, 0, 20, 0);
        btnBot.setOnClickListener(v -> startActivity(new Intent(this, BotActivity.class)));
        topBar.addView(btnBot, botLp);

        btnSearchToggle = new ImageView(this);
        btnSearchToggle.setImageDrawable(drawVectorIcon("search", Color.WHITE));
        btnSearchToggle.setPadding(20, 20, 20, 20);
        btnSearchToggle.setBackground(roundBox("#161822", "#2A2D3E", 50f));
        btnSearchToggle.setOnClickListener(v -> {
            if (searchBox.getVisibility() == View.VISIBLE) {
                searchBox.setVisibility(View.GONE);
                search.setText("");
            } else {
                searchBox.setVisibility(View.VISIBLE);
                search.requestFocus();
                InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(search, InputMethodManager.SHOW_IMPLICIT);
            }
        });
        topBar.addView(btnSearchToggle, new LinearLayout.LayoutParams(88, 88));
        rootLayout.addView(topBar);

        // 2. Search Bar
        searchBox = new LinearLayout(this);
        searchBox.setOrientation(LinearLayout.HORIZONTAL);
        searchBox.setPadding(36, 0, 36, 16);
        searchBox.setVisibility(View.GONE);

        search = new EditText(this);
        search.setHint("Search anime series, movies...");
        search.setHintTextColor(Color.parseColor("#7A7A8C"));
        search.setTextColor(Color.WHITE);
        search.setTextSize(13.5f);
        search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setPadding(34, 22, 34, 22);
        search.setBackground(roundBox("#161822", "#7C4DFF", 22f));
        search.setOnEditorActionListener((v, a, e) -> {
            String q = search.getText().toString().trim();
            if (!q.isEmpty()) load(q, null, "POPULAR", false);
            return true;
        });
        searchBox.addView(search, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        rootLayout.addView(searchBox);

        // 3. Genre Chips
        chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setPadding(36, 0, 36, 18);
        genreRow = new LinearLayout(this);
        genreRow.setOrientation(LinearLayout.HORIZONTAL);

        List<String> chipNames = Arrays.asList("Trending", "Popular", "Action", "Fantasy", "Slice of Life", "Sci-Fi", "Adventure");
        for (int i = 0; i < chipNames.size(); i++) {
            int idx = i;
            String name = chipNames.get(i);
            TextView chip = new TextView(this);
            chip.setText(name);
            chip.setTextSize(12f);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setPadding(30, 13, 30, 13);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.setMargins(0, 0, 16, 0);
            chip.setOnClickListener(v -> {
                highlightChips(idx);
                if (idx == 0) load(null, null, "AIRING", true);
                else if (idx == 1) load(null, null, "POPULAR", false);
                else load(null, name, "POPULAR", false);
            });
            genreRow.addView(chip, cLp);
        }
        chipScroll.addView(genreRow);
        rootLayout.addView(chipScroll);
