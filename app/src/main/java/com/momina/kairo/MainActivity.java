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
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.firebase.auth.FirebaseAuth;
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

    TextView title, snapHeading, snapResultTitle, snapResultInfo, libEmptyText, heroTitle, heroMeta;
    ImageView btnSearchToggle, snapResultImg, heroImg;
    HorizontalScrollView chipScroll;
    LinearLayout genreRow, navRow, searchBox, snapTopContainer, snapResultCard, librarySubTabs, rootLayout;
    FrameLayout homeHeroCard;
    ScrollView profileContainer;
    SwipeRefreshLayout swipeRefresh;
    GridView grid;
    EditText search;
    int tab = 0, request = 0, charPage = 1, libMode = 0;
    boolean loadingMoreChars = false, isLightTheme = false, settingsExpanded = false;
    JSONObject featuredAnime;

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
        topBar.setPadding(36, 24, 36, 14);

        ImageView appLogo = new ImageView(this);
        appLogo.setImageResource(R.mipmap.ic_launcher);
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(74, 74);
        logoLp.setMargins(0, 0, 18, 0);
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
        LinearLayout.LayoutParams botLp = new LinearLayout.LayoutParams(86, 86);
        botLp.setMargins(0, 0, 18, 0);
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
        topBar.addView(btnSearchToggle, new LinearLayout.LayoutParams(86, 86));
        rootLayout.addView(topBar);

        // 2. Search Bar
        searchBox = new LinearLayout(this);
        searchBox.setOrientation(LinearLayout.HORIZONTAL);
        searchBox.setPadding(36, 0, 36, 14);
        searchBox.setVisibility(View.GONE);

        search = new EditText(this);
        search.setHint("Search anime series, movies...");
        search.setHintTextColor(Color.parseColor("#7A7A8C"));
        search.setTextColor(Color.WHITE);
        search.setTextSize(13.5f);
        search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setPadding(34, 20, 34, 20);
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
        chipScroll.setPadding(36, 0, 36, 16);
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
            chip.setPadding(28, 12, 28, 12);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.setMargins(0, 0, 14, 0);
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

        // 3B. Offline 60fps Animated Gojo Limitless Spotlight Card
        homeHeroCard = new FrameLayout(this);
        homeHeroCard.setBackground(roundBox("#121024", "#7C4DFF", 28f));
        homeHeroCard.setClipToOutline(true);
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 310);
        heroLp.setMargins(32, 0, 32, 18);

        GojoPulseView gojoAnim = new GojoPulseView(this);
        homeHeroCard.addView(gojoAnim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout heroContent = new LinearLayout(this);
        heroContent.setOrientation(LinearLayout.HORIZONTAL);
        heroContent.setGravity(Gravity.CENTER_VERTICAL);
        heroContent.setPadding(24, 20, 24, 20);

        LinearLayout leftInfo = new LinearLayout(this);
        leftInfo.setOrientation(LinearLayout.VERTICAL);

        TextView spotBadge = new TextView(this);
        spotBadge.setText("⚡ GOJO LIMITLESS • LIVE");
        spotBadge.setTextColor(Color.WHITE);
        spotBadge.setTextSize(10f);
        spotBadge.setTypeface(Typeface.DEFAULT_BOLD);
        spotBadge.setPadding(16, 7, 16, 7);
        spotBadge.setBackground(roundBox("#D97C4DFF", null, 12f));
        leftInfo.addView(spotBadge, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        heroTitle = new TextView(this);
        heroTitle.setText("Jujutsu Kaisen");
        heroTitle.setTextColor(Color.WHITE);
        heroTitle.setTextSize(19f);
        heroTitle.setTypeface(Typeface.DEFAULT_BOLD);
        heroTitle.setMaxLines(1);
        heroTitle.setEllipsize(TextUtils.TruncateAt.END);
        heroTitle.setPadding(0, 12, 0, 4);
        leftInfo.addView(heroTitle);

        heroMeta = new TextView(this);
        heroMeta.setText("★ 8.8  •  Action • Supernatural");
        heroMeta.setTextColor(Color.parseColor("#D1C4E9"));
        heroMeta.setTextSize(11.5f);
        heroMeta.setMaxLines(1);
        heroMeta.setEllipsize(TextUtils.TruncateAt.END);
        leftInfo.addView(heroMeta);

        TextView btnHeroWatch = new TextView(this);
        btnHeroWatch.setText("▶ Stream Series");
        btnHeroWatch.setTextColor(Color.WHITE);
        btnHeroWatch.setTextSize(12f);
        btnHeroWatch.setTypeface(Typeface.DEFAULT_BOLD);
        btnHeroWatch.setPadding(26, 13, 26, 13);
        btnHeroWatch.setBackground(roundBox("#7C4DFF", "#BB86FC", 18f));
        LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wLp.setMargins(0, 16, 0, 0);
        leftInfo.addView(btnHeroWatch, wLp);

        heroContent.addView(leftInfo, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        heroImg = new ImageView(this);
        heroImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        heroImg.setBackground(roundBox("#1A1C29", "#BB86FC", 82f));
        heroImg.setClipToOutline(true);
        LinearLayout.LayoutParams hImgLp = new LinearLayout.LayoutParams(164, 164);
        hImgLp.setMargins(12, 0, 14, 0);
        heroContent.addView(heroImg, hImgLp);

        homeHeroCard.addView(heroContent, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        featuredAnime = make("113415", "Jujutsu Kaisen",
                "https://anilist.co",
                "https://anilist.co",
                "8.8", "Popular • 24 Eps", "Action • Fantasy • Supernatural",
                "Yuji Itadori swallows a cursed talisman and joins Tokyo Jujutsu High under Satoru Gojo.",
                "FALL 2020", "24", "FINISHED", "yt:pkKu9hLT-t8", "96", "", "", "", "", "");

        homeHeroCard.setOnClickListener(v -> {
            if (featuredAnime != null) open(featuredAnime);
        });
        rootLayout.addView(homeHeroCard, heroLp);
        // 4. Snap-to-Anime Scanner Header
        snapTopContainer = new LinearLayout(this);
        snapTopContainer.setOrientation(LinearLayout.VERTICAL);
        snapTopContainer.setPadding(36, 0, 36, 16);
        snapTopContainer.setVisibility(View.GONE);

        LinearLayout scannerCard = new LinearLayout(this);
        scannerCard.setOrientation(LinearLayout.VERTICAL);
        scannerCard.setGravity(Gravity.CENTER);
        scannerCard.setPadding(36, 32, 36, 32);
        scannerCard.setBackground(roundBox("#141620", "#7C4DFF", 26f));

        TextView scanTitle = new TextView(this);
        scanTitle.setText("Identify Character & Series");
        scanTitle.setTextColor(Color.WHITE);
        scanTitle.setTextSize(16f);
        scanTitle.setTypeface(Typeface.DEFAULT_BOLD);
        scannerCard.addView(scanTitle);

        TextView scanSub = new TextView(this);
        scanSub.setText("Upload an anime scene from gallery or camera to detect character & series");
        scanSub.setTextColor(Color.parseColor("#9E9EB3"));
        scanSub.setTextSize(12f);
        scanSub.setGravity(Gravity.CENTER);
        scanSub.setPadding(0, 8, 0, 24);
        scannerCard.addView(scanSub);

        LinearLayout scanBtnRow = new LinearLayout(this);
        scanBtnRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnGallery = new TextView(this);
        btnGallery.setText("Upload from Gallery");
        btnGallery.setTextColor(Color.WHITE);
        btnGallery.setTextSize(12.5f);
        btnGallery.setTypeface(Typeface.DEFAULT_BOLD);
        btnGallery.setGravity(Gravity.CENTER);
        btnGallery.setPadding(24, 22, 24, 22);
        btnGallery.setBackground(roundBox("#7C4DFF", null, 20f));
        btnGallery.setOnClickListener(v -> gallery.launch("image/*"));
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        gLp.setMargins(0, 0, 10, 0);
        scanBtnRow.addView(btnGallery, gLp);

        TextView btnCamera = new TextView(this);
        btnCamera.setText("Take Photo");
        btnCamera.setTextColor(Color.parseColor("#E2E2EC"));
        btnCamera.setTextSize(12.5f);
        btnCamera.setTypeface(Typeface.DEFAULT_BOLD);
        btnCamera.setGravity(Gravity.CENTER);
        btnCamera.setPadding(24, 22, 24, 22);
        btnCamera.setBackground(roundBox("#1F2232", "#343850", 20f));
        btnCamera.setOnClickListener(v -> camera.launch(null));
        LinearLayout.LayoutParams camLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        camLp.setMargins(10, 0, 0, 0);
        scanBtnRow.addView(btnCamera, camLp);

        scannerCard.addView(scanBtnRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        snapTopContainer.addView(scannerCard);

        snapResultCard = new LinearLayout(this);
        snapResultCard.setOrientation(LinearLayout.HORIZONTAL);
        snapResultCard.setGravity(Gravity.CENTER_VERTICAL);
        snapResultCard.setPadding(24, 24, 24, 24);
        snapResultCard.setBackground(roundBox("#1A1C29", "#BB86FC", 22f));
        snapResultCard.setVisibility(View.GONE);
        LinearLayout.LayoutParams resLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        resLp.setMargins(0, 18, 0, 0);

        snapResultImg = new ImageView(this);
        snapResultImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        snapResultImg.setBackground(roundBox("#0B0C10", null, 16f));
        snapResultImg.setClipToOutline(true);
        snapResultCard.addView(snapResultImg, new LinearLayout.LayoutParams(150, 150));

        LinearLayout resTextCol = new LinearLayout(this);
        resTextCol.setOrientation(LinearLayout.VERTICAL);
        resTextCol.setPadding(24, 0, 0, 0);

        snapResultTitle = new TextView(this);
        snapResultTitle.setTextColor(Color.WHITE);
        snapResultTitle.setTextSize(14.5f);
        snapResultTitle.setTypeface(Typeface.DEFAULT_BOLD);
        resTextCol.addView(snapResultTitle);

        snapResultInfo = new TextView(this);
        snapResultInfo.setTextColor(Color.parseColor("#BB86FC"));
        snapResultInfo.setTextSize(12.5f);
        snapResultInfo.setPadding(0, 6, 0, 0);
        resTextCol.addView(snapResultInfo);

        snapResultCard.addView(resTextCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        snapTopContainer.addView(snapResultCard, resLp);

        snapHeading = new TextView(this);
        snapHeading.setText("If you are an anime lover, you must know these characters");
        snapHeading.setTextColor(Color.parseColor("#E2E2EC"));
        snapHeading.setTextSize(14f);
        snapHeading.setTypeface(Typeface.DEFAULT_BOLD);
        snapHeading.setPadding(4, 26, 4, 6);
        snapTopContainer.addView(snapHeading);

        rootLayout.addView(snapTopContainer);

        // 4B. Single-Line Library Tabs (History, Saved, Downloads, Commented)
        librarySubTabs = new LinearLayout(this);
        librarySubTabs.setOrientation(LinearLayout.HORIZONTAL);
        librarySubTabs.setPadding(32, 6, 32, 18);
        librarySubTabs.setVisibility(View.GONE);

        String[] libTabNames = {"History", "Saved", "Downloads", "Commented"};
        for (int i = 0; i < libTabNames.length; i++) {
            int m = i;
            TextView tBtn = new TextView(this);
            tBtn.setText(libTabNames[i]);
            tBtn.setSingleLine(true);
            tBtn.setMaxLines(1);
            tBtn.setGravity(Gravity.CENTER);
            tBtn.setTextSize(11f);
            tBtn.setTypeface(Typeface.DEFAULT_BOLD);
            tBtn.setPadding(6, 15, 6, 15);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tLp.setMargins(i == 0 ? 0 : 5, 0, i == 3 ? 0 : 5, 0);
            tBtn.setOnClickListener(v -> {
                libMode = m;
                refreshLibrary();
            });
            librarySubTabs.addView(tBtn, tLp);
        }
        rootLayout.addView(librarySubTabs);

        libEmptyText = new TextView(this);
        libEmptyText.setTextColor(Color.parseColor("#8E8EA0"));
        libEmptyText.setTextSize(13.5f);
        libEmptyText.setGravity(Gravity.CENTER);
        libEmptyText.setPadding(48, 80, 48, 40);
        libEmptyText.setVisibility(View.GONE);
        rootLayout.addView(libEmptyText);

        // 5. Profile Container + SwipeRefreshLayout + GridView
        profileContainer = new ScrollView(this);
        profileContainer.setVisibility(View.GONE);
        rootLayout.addView(profileContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        swipeRefresh = new SwipeRefreshLayout(this);
        swipeRefresh.setColorSchemeColors(Color.parseColor("#7C4DFF"), Color.parseColor("#BB86FC"));
        swipeRefresh.setProgressBackgroundColorSchemeColor(Color.parseColor("#161822"));
        swipeRefresh.setOnRefreshListener(() -> {
            if (tab == 0) {
                highlightChips(0);
                load(null, null, "AIRING", true);
            } else if (tab == 1) {
                show(1);
            } else if (tab == 2) {
                charPage = 1;
                loadCharacters(true);
            } else if (tab == 3) {
                refreshLibrary();
            } else {
                swipeRefresh.setRefreshing(false);
            }
        });

        grid = new GridView(this);
        grid.setNumColumns(1);
        grid.setHorizontalSpacing(18);
        grid.setVerticalSpacing(18);
        grid.setPadding(32, 0, 32, 20);
        grid.setClipToPadding(false);
        grid.setVerticalScrollBarEnabled(false);

        adapter = new BaseAdapter() {
            public int getCount() { return items.size(); }
            public Object getItem(int i) { return items.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View v, ViewGroup parent) {
                JSONObject a = items.get(i);
                String cardHex = isLightTheme ? "#FFFFFF" : "#161822";
                String borderHex = isLightTheme ? "#DCDCE6" : "#26293A";
                int titleColor = isLightTheme ? Color.parseColor("#12131A") : Color.WHITE;
                int subColor = isLightTheme ? Color.parseColor("#5A5B6E") : Color.parseColor("#8E8EA0");

                if (tab == 2) {
                    LinearLayout card = new LinearLayout(MainActivity.this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setBackground(roundBox(cardHex, borderHex, 20f));
                    card.setClipToOutline(true);

                    ImageView charImg = new ImageView(MainActivity.this);
                    charImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    card.addView(charImg, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 280));

                    LinearLayout info = new LinearLayout(MainActivity.this);
                    info.setOrientation(LinearLayout.VERTICAL);
                    info.setPadding(14, 12, 14, 14);

                    TextView tvName = new TextView(MainActivity.this);
                    tvName.setText(a.optString("char_name"));
                    tvName.setTextColor(titleColor);
                    tvName.setTextSize(12f);
                    tvName.setTypeface(Typeface.DEFAULT_BOLD);
                    tvName.setMaxLines(1);
                    tvName.setEllipsize(TextUtils.TruncateAt.END);
                    info.addView(tvName);

                    TextView tvSeries = new TextView(MainActivity.this);
                    tvSeries.setText(a.optString("series"));
                    tvSeries.setTextColor(Color.parseColor("#7C4DFF"));
                    tvSeries.setTextSize(10f);
                    tvSeries.setMaxLines(1);
                    tvSeries.setEllipsize(TextUtils.TruncateAt.END);
                    tvSeries.setPadding(0, 4, 0, 0);
                    info.addView(tvSeries);

                    card.addView(info);
                    Glide.with(MainActivity.this).load(a.optString("img")).placeholder(R.drawable.fg).into(charImg);
                    return card;
                }

                if (tab == 1) {
                    LinearLayout card = new LinearLayout(MainActivity.this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setBackground(roundBox(cardHex, borderHex, 24f));
                    card.setClipToOutline(true);

                    FrameLayout posterBox = new FrameLayout(MainActivity.this);
                    ImageView poster = new ImageView(MainActivity.this);
                    poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    posterBox.addView(poster, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 460));

                    TextView badge = new TextView(MainActivity.this);
                    int matchScore = a.optInt("match", 0);
                    badge.setText(matchScore > 0 ? matchScore + "% Match" : "AI Pick");
                    badge.setTextColor(Color.WHITE);
                    badge.setTextSize(11f);
                    badge.setTypeface(Typeface.DEFAULT_BOLD);
                    badge.setPadding(18, 8, 18, 8);
                    badge.setBackground(roundBox("#D90B0C10", "#7C4DFF", 14f));
                    FrameLayout.LayoutParams bLp = new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
                    bLp.setMargins(0, 16, 16, 0);
                    posterBox.addView(badge, bLp);
                    card.addView(posterBox);

                    LinearLayout meta = new LinearLayout(MainActivity.this);
                    meta.setOrientation(LinearLayout.VERTICAL);
                    meta.setPadding(22, 18, 22, 22);

                    TextView tvTitle = new TextView(MainActivity.this);
                    tvTitle.setText(a.optString("title"));
                    tvTitle.setTextColor(titleColor);
                    tvTitle.setTextSize(13.5f);
                    tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
                    tvTitle.setMaxLines(1);
                    tvTitle.setEllipsize(TextUtils.TruncateAt.END);
                    meta.addView(tvTitle);

                    TextView tvGenres = new TextView(MainActivity.this);
                    tvGenres.setText(a.optString("genres", "Recommended"));
                    tvGenres.setTextColor(Color.parseColor("#7C4DFF"));
                    tvGenres.setTextSize(11f);
                    tvGenres.setMaxLines(1);
                    tvGenres.setEllipsize(TextUtils.TruncateAt.END);
                    tvGenres.setPadding(0, 6, 0, 0);
                    meta.addView(tvGenres);

                    card.addView(meta);
                    Glide.with(MainActivity.this).load(a.optString("img")).placeholder(R.drawable.fg).into(poster);
                    return card;
                }

                if (tab == 3) {
                    LinearLayout row = new LinearLayout(MainActivity.this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(16, 16, 16, 16);
                    row.setBackground(roundBox(cardHex, borderHex, 20f));

                    FrameLayout thumbBox = new FrameLayout(MainActivity.this);
                    thumbBox.setBackground(roundBox("#0B0C10", null, 16f));
                    thumbBox.setClipToOutline(true);

                    ImageView thumb = new ImageView(MainActivity.this);
                    thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    thumbBox.addView(thumb, new FrameLayout.LayoutParams(250, 145));

                    TextView pill = new TextView(MainActivity.this);
                    pill.setText(a.optString("score", "Saved"));
                    pill.setTextColor(Color.WHITE);
                    pill.setTextSize(9.5f);
                    pill.setTypeface(Typeface.DEFAULT_BOLD);
                    pill.setPadding(10, 4, 10, 4);
                    pill.setBackground(roundBox("#CC0B0C10", null, 8f));
                    FrameLayout.LayoutParams pLp = new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END);
                    pLp.setMargins(0, 0, 8, 8);
                    thumbBox.addView(pill, pLp);
                    row.addView(thumbBox);

                    LinearLayout infoCol = new LinearLayout(MainActivity.this);
                    infoCol.setOrientation(LinearLayout.VERTICAL);
                    infoCol.setPadding(22, 0, 12, 0);

                    TextView tvTitle = new TextView(MainActivity.this);
                    tvTitle.setText(a.optString("title"));
                    tvTitle.setTextColor(titleColor);
                    tvTitle.setTextSize(13.5f);
                    tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
                    tvTitle.setMaxLines(2);
                    tvTitle.setEllipsize(TextUtils.TruncateAt.END);
                    infoCol.addView(tvTitle);

                    TextView tvSub = new TextView(MainActivity.this);
                    tvSub.setText(a.optString("info", "Kairo Library"));
                    tvSub.setTextColor(subColor);
                    tvSub.setTextSize(11f);
                    tvSub.setMaxLines(1);
                    tvSub.setEllipsize(TextUtils.TruncateAt.END);
                    tvSub.setPadding(0, 6, 0, 0);
                    infoCol.addView(tvSub);

                    row.addView(infoCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    if (libMode != 3) {
                        TextView btnDel = new TextView(MainActivity.this);
                        btnDel.setText("⋮");
                        btnDel.setTextColor(subColor);
                        btnDel.setTextSize(18f);
                        btnDel.setTypeface(Typeface.DEFAULT_BOLD);
                        btnDel.setPadding(18, 10, 18, 10);
                        btnDel.setOnClickListener(view -> removeLibraryItem(a));
                        row.addView(btnDel);
                    }

                    Glide.with(MainActivity.this).load(a.optString("img")).placeholder(R.drawable.fg).into(thumb);
                    return row;
                }

                LinearLayout card = new LinearLayout(MainActivity.this);
                card.setOrientation(LinearLayout.VERTICAL);

                FrameLayout thumbBox = new FrameLayout(MainActivity.this);
                thumbBox.setBackground(roundBox(cardHex, borderHex, 24f));
                thumbBox.setClipToOutline(true);

                ImageView thumb = new ImageView(MainActivity.this);
                thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                thumbBox.addView(thumb, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 440));

                TextView badge = new TextView(MainActivity.this);
                badge.setText("★ " + a.optString("score", "8.8"));
                badge.setTextColor(Color.WHITE);
                badge.setTextSize(11f);
                badge.setTypeface(Typeface.DEFAULT_BOLD);
                badge.setPadding(20, 8, 20, 8);
                badge.setBackground(roundBox("#CC0B0C10", "#7C4DFF", 14f));
                FrameLayout.LayoutParams bLp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END);
                bLp.setMargins(0, 0, 20, 20);
                thumbBox.addView(badge, bLp);
                card.addView(thumbBox);

                LinearLayout infoRow = new LinearLayout(MainActivity.this);
                infoRow.setOrientation(LinearLayout.HORIZONTAL);
                infoRow.setGravity(Gravity.CENTER_VERTICAL);
                infoRow.setPadding(4, 18, 4, 6);

                ImageView avatar = new ImageView(MainActivity.this);
                avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
                avatar.setBackground(roundBox("#161822", null, 48f));
                avatar.setClipToOutline(true);
                infoRow.addView(avatar, new LinearLayout.LayoutParams(92, 92));

                LinearLayout textCol = new LinearLayout(MainActivity.this);
                textCol.setOrientation(LinearLayout.VERTICAL);
                textCol.setPadding(24, 0, 16, 0);

                TextView tvTitle = new TextView(MainActivity.this);
                tvTitle.setText(a.optString("title"));
                tvTitle.setTextColor(titleColor);
                tvTitle.setTextSize(14.5f);
                tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
                tvTitle.setMaxLines(2);
                tvTitle.setEllipsize(TextUtils.TruncateAt.END);
                textCol.addView(tvTitle);

                TextView tvSub = new TextView(MainActivity.this);
                tvSub.setText(a.optString("info"));
                tvSub.setTextColor(subColor);
                tvSub.setTextSize(12f);
                tvSub.setMaxLines(1);
                tvSub.setEllipsize(TextUtils.TruncateAt.END);
                tvSub.setPadding(0, 5, 0, 0);
                textCol.addView(tvSub);

                infoRow.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                String id = a.optString("id");
                if (!id.isEmpty() && !id.startsWith("p")) {
                    AnimeEntity ex = dao.getById(id);
                    boolean saved = ex != null && ex.isFavorite;
                    ImageView btnSave = new ImageView(MainActivity.this);
                    btnSave.setImageDrawable(drawVectorIcon("bookmark", saved ? Color.parseColor("#7C4DFF") : Color.parseColor("#8E8EA0")));
                    btnSave.setPadding(16, 16, 16, 16);
                    btnSave.setOnClickListener(view -> {
                        AnimeEntity cur = dao.getById(id);
                        boolean nowFav = !(cur != null && cur.isFavorite);
                        AnimeEntity rec = cur != null ? cur : new AnimeEntity(id, a.optString("title"),
                                a.optString("img"), a.optString("genres"), a.optString("synopsis"), a.optString("info"));
                        rec.isFavorite = nowFav;
                        rec.timestamp = System.currentTimeMillis();
                        dao.upsert(rec);
                        btnSave.setImageDrawable(drawVectorIcon("bookmark", nowFav ? Color.parseColor("#7C4DFF") : Color.parseColor("#8E8EA0")));
                        toast(nowFav ? "Saved to Library" : "Removed from Library");
                    });
                    infoRow.addView(btnSave, new LinearLayout.LayoutParams(76, 76));
                }

                card.addView(infoRow);
                Glide.with(MainActivity.this).load(a.optString("banner", a.optString("img"))).placeholder(R.drawable.fg).into(thumb);
                Glide.with(MainActivity.this).load(a.optString("img")).placeholder(R.drawable.fg).into(avatar);
                return card;
            }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, i, id) -> {
            if (tab == 2) showCharacterZoom(items.get(i));
            else open(items.get(i));
        });

        grid.setOnScrollListener(new AbsListView.OnScrollListener() {
            public void onScrollStateChanged(AbsListView view, int scrollState) {}
            public void onScroll(AbsListView view, int firstVisible, int visibleCount, int totalCount) {
                if (tab == 2 && !loadingMoreChars && totalCount > 0 && (firstVisible + visibleCount >= totalCount - 2)) {
                    charPage++;
                    loadCharacters(false);
                }
            }
        });

        swipeRefresh.addView(grid);
        rootLayout.addView(swipeRefresh, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 7. Bottom Navigation Bar
        navRow = new LinearLayout(this);
        navRow.setBackgroundColor(isLightTheme ? Color.parseColor("#FFFFFF") : Color.parseColor("#13151E"));
        navRow.setOrientation(LinearLayout.HORIZONTAL);
        navRow.setPadding(0, 22, 0, 22);

        List<String> navLabels = Arrays.asList("Home", "For You", "Snap", "Library", "Profile");
        for (int i = 0; i < navLabels.size(); i++) {
            int n = i;
            TextView navItem = new TextView(this);
            navItem.setText(navLabels.get(i));
            navItem.setGravity(Gravity.CENTER);
            navItem.setTextSize(12.5f);
            navItem.setTypeface(Typeface.DEFAULT_BOLD);
            navItem.setOnClickListener(v -> show(n));
            navRow.addView(navItem, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        rootLayout.addView(navRow);

        setContentView(rootLayout);
        show(0);
    }

    void show(int n) {
        tab = n;
        for (int i = 0; i < navRow.getChildCount(); i++) {
            TextView tv = (TextView) navRow.getChildAt(i);
            tv.setTextColor(i == n ? Color.parseColor("#7C4DFF") : Color.parseColor("#7A7A8C"));
        }

        btnSearchToggle.setVisibility(n == 0 ? View.VISIBLE : View.GONE);
        if (n != 0) {
            searchBox.setVisibility(View.GONE);
            search.setText("");
        }

        chipScroll.setVisibility(n == 0 ? View.VISIBLE : View.GONE);
        homeHeroCard.setVisibility(n == 0 ? View.VISIBLE : View.GONE);
        snapTopContainer.setVisibility(n == 2 ? View.VISIBLE : View.GONE);
        librarySubTabs.setVisibility(n == 3 ? View.VISIBLE : View.GONE);
        libEmptyText.setVisibility(View.GONE);
        profileContainer.setVisibility(n == 4 ? View.VISIBLE : View.GONE);
        swipeRefresh.setVisibility(n == 4 ? View.GONE : View.VISIBLE);

        if (n == 0) {
            title.setText("KAIRO");
            grid.setNumColumns(1);
            highlightChips(0);
            load(null, null, "AIRING", true);
        } else if (n == 1) {
            title.setText("FOR YOU");
            grid.setNumColumns(2);
            loadForYou();
        } else if (n == 2) {
            title.setText("SNAP ANIME");
            grid.setNumColumns(3);
            charPage = 1;
            loadCharacters(true);
        } else if (n == 3) {
            title.setText("MY LIBRARY");
            grid.setNumColumns(1);
            refreshLibrary();
        } else {
            title.setText("PROFILE");
            buildProfileView();
        }
    }

    void refreshLibrary() {
        for (int i = 0; i < librarySubTabs.getChildCount(); i++) {
            TextView t = (TextView) librarySubTabs.getChildAt(i);
            if (i == libMode) {
                t.setTextColor(Color.WHITE);
                t.setBackground(roundBox("#7C4DFF", null, 20f));
            } else {
                t.setTextColor(isLightTheme ? Color.parseColor("#5A5B6E") : Color.parseColor("#9E9EB3"));
                t.setBackground(roundBox(isLightTheme ? "#FFFFFF" : "#161822", isLightTheme ? "#DCDCE6" : "#26293A", 20f));
            }
        }

        items.clear();
        if (libMode == 0) {
            for (AnimeEntity e : dao.getHistory()) {
                items.add(make(e.id, e.title, e.img, e.img, "Watched", e.info, e.genres, e.synopsis));
            }
        } else if (libMode == 1) {
            for (AnimeEntity e : dao.getFavorites()) {
                items.add(make(e.id, e.title, e.img, e.img, "Saved", e.info, e.genres, e.synopsis));
            }
        } else if (libMode == 2) {
            File dlDir = getExternalFilesDir(Environment.DIRECTORY_MOVIES);
            SharedPreferences dlThumbs = getSharedPreferences("kairo_dl_thumbs", MODE_PRIVATE);
            File[] files = dlDir != null ? dlDir.listFiles() : null;
            if (files != null) {
                for (File f : files) {
                    if (f.getName().endsWith(".mp4") && f.length() > 0) {
                        String cleanTitle = f.getName().replace(".mp4", "").replace("_", " ");
                        String thumbUrl = dlThumbs.getString(f.getName(), "");
                        items.add(make("dl_" + f.getName(), cleanTitle, thumbUrl, thumbUrl, "Offline",
                                Math.max(1, f.length() / (1024 * 1024)) + " MB • Downloaded", "Downloaded", "", "", "", "",
                                Uri.fromFile(f).toString(), "", "", "", "", "", ""));
                    }
                }
            }
        } else {
            for (String aid : commentDao.getCommentedAnimeIds()) {
                AnimeEntity e = dao.getById(aid);
                if (e != null) {
                    int cnt = commentDao.getComments(aid).size();
                    items.add(make(e.id, e.title, e.img, e.img, cnt + " Review" + (cnt > 1 ? "s" : ""),
                            e.info, e.genres, e.synopsis));
                }
            }
        }

        if (items.isEmpty()) {
            libEmptyText.setVisibility(View.VISIBLE);
            if (libMode == 0) libEmptyText.setText("No watch history yet.\nOpen any anime to start tracking!");
            else if (libMode == 1) libEmptyText.setText("No saved anime yet.\nTap the bookmark icon on any series to save it.");
            else if (libMode == 2) libEmptyText.setText("No downloaded episodes yet.\nTap 'Download Episode Offline' on any anime page.");
            else libEmptyText.setText("No commented anime yet.\nPost a review on any anime page to see it here.");
        } else {
            libEmptyText.setVisibility(View.GONE);
        }

        adapter.notifyDataSetChanged();
        swipeRefresh.setRefreshing(false);
    }

    void removeLibraryItem(JSONObject a) {
        String id = a.optString("id");
        if (libMode == 2 && id.startsWith("dl_")) {
            File f = new File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), id.substring(3));
            if (f.exists()) f.delete();
            refreshLibrary();
            toast("Offline download deleted");
            return;
        }
        AnimeEntity e = dao.getById(id);
        if (e != null) {
            if (libMode == 0) e.isWatched = false;
            else if (libMode == 1) e.isFavorite = false;
            dao.upsert(e);
            refreshLibrary();
            toast("Removed from list");
        }
    }

    void loadForYou() {
        int id = ++request;
        swipeRefresh.setRefreshing(true);
        io.execute(() -> {
            List<AnimeEntity> rawLiked = dao.getFavorites();
            if (rawLiked.isEmpty()) rawLiked = dao.getHistory();

            List<JSONObject> likedJson = new ArrayList<>();
            for (AnimeEntity e : rawLiked) {
                likedJson.add(make(e.id, e.title, e.img, e.img, "Liked", e.info, e.genres, e.synopsis));
            }
            String prefGenre = prefs.getString("pref_genre", "");
            if (!prefGenre.isEmpty()) {
                likedJson.add(make("pref_g", prefGenre, "", "", "Pref", "", prefGenre, prefGenre));
            }

            List<JSONObject> candidates = AnimeNetwork.fetchAnime(null, null, "SCORE");
            List<JSONObject> ranked = likedJson.isEmpty() ? candidates : Recommender.rank(likedJson, candidates);

            runOnUiThread(() -> {
                if (id != request || tab != 1) return;
                items.clear();
                items.addAll(ranked);
                adapter.notifyDataSetChanged();
                swipeRefresh.setRefreshing(false);
            });
        });
    }

    void load(String q, String genre, String sort, boolean airing) {
        int id = ++request;
        swipeRefresh.setRefreshing(true);
        io.execute(() -> {
            List<JSONObject> combined = new ArrayList<>();
            Set<String> seenIds = new HashSet<>();

            if ((q == null || q.isEmpty()) && (genre == null || genre.isEmpty())) {
                String[] flagship = {"Jujutsu Kaisen", "Demon Slayer", "Attack on Titan", "Naruto"};
                for (String name : flagship) {
                    List<JSONObject> topMatch = AnimeNetwork.fetchAnime(name, null, "POPULAR");
                    if (!topMatch.isEmpty() && seenIds.add(topMatch.get(0).optString("id"))) {
                        combined.add(topMatch.get(0));
                    }
                }
            }

            List<JSONObject> res = AnimeNetwork.fetchAnime(q, genre, sort);
            for (JSONObject item : res) {
                if (seenIds.add(item.optString("id"))) {
                    combined.add(item);
                }
            }

            runOnUiThread(() -> {
                if (id != request) return;
                items.clear();
                if (!combined.isEmpty()) {
                    featuredAnime = combined.get(0);
                    heroTitle.setText(featuredAnime.optString("title"));
                    heroMeta.setText("★ " + featuredAnime.optString("score", "8.9") + "  •  " + featuredAnime.optString("genres"));
                    Glide.with(this).load(featuredAnime.optString("img")).placeholder(R.mipmap.ic_launcher).into(heroImg);
                    if (combined.size() > 1) items.addAll(combined.subList(1, combined.size()));
                    else items.addAll(combined);
                }
                adapter.notifyDataSetChanged();
                swipeRefresh.setRefreshing(false);
            });
        });
    }
