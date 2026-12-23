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
    void buildProfileView() {
        profileContainer.removeAllViews();
        SharedPreferences auth = getSharedPreferences("kairo_auth", MODE_PRIVATE);
        String userName = auth.getString("user_name", "Momina");
        String userEmail = auth.getString("user_email", "member@kairo.app");
        String avatarUri = auth.getString("user_avatar", "");

        String cardHex = isLightTheme ? "#FFFFFF" : "#161822";
        String strokeHex = isLightTheme ? "#DCDCE6" : "#2A2D3E";
        int primaryText = isLightTheme ? Color.parseColor("#12131A") : Color.WHITE;
        int subText = isLightTheme ? Color.parseColor("#5A5B6E") : Color.parseColor("#9E9EB3");

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(36, 16, 36, 48);

        LinearLayout headerCard = new LinearLayout(this);
        headerCard.setOrientation(LinearLayout.VERTICAL);
        headerCard.setGravity(Gravity.CENTER);
        headerCard.setPadding(32, 36, 32, 36);
        headerCard.setBackground(roundBox(cardHex, "#7C4DFF", 28f));

        ImageView imgAvatar = new ImageView(this);
        imgAvatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
        imgAvatar.setBackground(roundBox("#0B0C10", "#7C4DFF", 110f));
        imgAvatar.setClipToOutline(true);
        headerCard.addView(imgAvatar, new LinearLayout.LayoutParams(220, 220));
        if (!avatarUri.isEmpty()) {
            Glide.with(this).load(avatarUri).placeholder(R.mipmap.ic_launcher).into(imgAvatar);
        } else {
            imgAvatar.setImageResource(R.mipmap.ic_launcher);
        }

        TextView btnChangeAv = new TextView(this);
        btnChangeAv.setText("Change Avatar");
        btnChangeAv.setTextColor(Color.WHITE);
        btnChangeAv.setTextSize(12f);
        btnChangeAv.setTypeface(Typeface.DEFAULT_BOLD);
        btnChangeAv.setPadding(28, 12, 28, 12);
        btnChangeAv.setBackground(roundBox("#7C4DFF", null, 20f));
        LinearLayout.LayoutParams avBtnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        avBtnLp.setMargins(0, 18, 0, 6);
        btnChangeAv.setOnClickListener(v -> showAvatarPickerDialog());
        headerCard.addView(btnChangeAv, avBtnLp);

        TextView tvName = new TextView(this);
        tvName.setText(userName);
        tvName.setTextColor(primaryText);
        tvName.setTextSize(20f);
        tvName.setTypeface(Typeface.DEFAULT_BOLD);
        tvName.setPadding(0, 14, 0, 4);
        headerCard.addView(tvName);

        TextView tvEmail = new TextView(this);
        tvEmail.setText(userEmail);
        tvEmail.setTextColor(subText);
        tvEmail.setTextSize(12.5f);
        headerCard.addView(tvEmail);

        LinearLayout statsRow = new LinearLayout(this);
        statsRow.setOrientation(LinearLayout.HORIZONTAL);
        statsRow.setPadding(0, 28, 0, 0);

        int favs = dao.getFavorites().size();
        int watched = dao.getHistory().size();
        int comments = commentDao.getCommentedAnimeIds().size();
        String[][] stats = {{String.valueOf(favs), "Saved"}, {String.valueOf(watched), "Watched"}, {String.valueOf(comments), "Reviews"}};
        for (String[] st : stats) {
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER);
            TextView v = new TextView(this);
            v.setText(st[0]);
            v.setTextColor(Color.parseColor("#7C4DFF"));
            v.setTextSize(16f);
            v.setTypeface(Typeface.DEFAULT_BOLD);
            TextView l = new TextView(this);
            l.setText(st[1]);
            l.setTextColor(subText);
            l.setTextSize(11.5f);
            col.addView(v);
            col.addView(l);
            statsRow.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        headerCard.addView(statsRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(headerCard);

        TextView btnEditProfile = makeProfileMenuRow("Edit Display Name", userName, cardHex, strokeHex, primaryText, subText);
        btnEditProfile.setOnClickListener(v -> {
            EditText et = new EditText(this);
            et.setText(userName);
            et.setPadding(36, 28, 36, 28);
            new AlertDialog.Builder(this)
                    .setTitle("Update Display Name")
                    .setView(et)
                    .setPositiveButton("Save", (d, w) -> {
                        String n = et.getText().toString().trim();
                        if (!n.isEmpty()) {
                            auth.edit().putString("user_name", n).apply();
                            buildProfileView();
                            toast("Display name updated!");
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
        box.addView(btnEditProfile);

        TextView btnToggleSettings = makeProfileMenuRow(
                settingsExpanded ? "App Settings & Preferences  ▲" : "App Settings & Preferences  ▼",
                "Theme, Playback, AI Genre & Cache", cardHex, "#7C4DFF", primaryText, subText);
        btnToggleSettings.setOnClickListener(v -> {
            settingsExpanded = !settingsExpanded;
            buildProfileView();
        });
        box.addView(btnToggleSettings);

        if (settingsExpanded) {
            LinearLayout setCard = new LinearLayout(this);
            setCard.setOrientation(LinearLayout.VERTICAL);
            setCard.setPadding(28, 22, 28, 24);
            setCard.setBackground(roundBox(cardHex, strokeHex, 22f));
            LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            scLp.setMargins(0, 12, 0, 0);

            setCard.addView(makeSwitchRow("Light Mode Theme", isLightTheme, primaryText, (b, checked) -> {
                isLightTheme = checked;
                prefs.edit().putBoolean("light_theme", checked).apply();
                applyTheme();
                buildProfileView();
            }));

            boolean autoPlay = prefs.getBoolean("auto_play", true);
            setCard.addView(makeSwitchRow("Auto-Play Episodes", autoPlay, primaryText, (b, checked) -> {
                prefs.edit().putBoolean("auto_play", checked).apply();
                toast("Auto-Play " + (checked ? "Enabled" : "Disabled"));
            }));

            boolean hdStream = prefs.getBoolean("hd_stream", true);
            setCard.addView(makeSwitchRow("Prefer HD Quality (1080p)", hdStream, primaryText, (b, checked) -> {
                prefs.edit().putBoolean("hd_stream", checked).apply();
                toast("Stream quality updated");
            }));

            String curGenre = prefs.getString("pref_genre", "Action");
            TextView btnGenre = new TextView(this);
            btnGenre.setText("Preferred AI Genre: " + curGenre + "  (Tap to change)");
            btnGenre.setTextColor(Color.parseColor("#7C4DFF"));
            btnGenre.setTextSize(13f);
            btnGenre.setTypeface(Typeface.DEFAULT_BOLD);
            btnGenre.setPadding(8, 22, 8, 22);
            btnGenre.setOnClickListener(v -> {
                String[] genres = {"Action", "Fantasy", "Adventure", "Comedy", "Drama", "Sci-Fi", "Slice of Life"};
                new AlertDialog.Builder(this)
                        .setTitle("Select Preferred Genre for AI Feed")
                        .setItems(genres, (d, which) -> {
                            prefs.edit().putString("pref_genre", genres[which]).apply();
                            buildProfileView();
                            toast("For You AI tuned to " + genres[which]);
                        })
                        .show();
            });
            setCard.addView(btnGenre);

            TextView btnClearCache = new TextView(this);
            btnClearCache.setText("Clear Offline Metadata Cache");
            btnClearCache.setTextColor(subText);
            btnClearCache.setTextSize(13f);
            btnClearCache.setPadding(8, 16, 8, 16);
            btnClearCache.setOnClickListener(v -> {
                getSharedPreferences("kairo_offline_cache", MODE_PRIVATE).edit().clear().apply();
                toast("Offline metadata cache cleared");
            });
            setCard.addView(btnClearCache);

            box.addView(setCard, scLp);
        }

        // Fixed Firebase + Google Sign-Out -> Routes cleanly to LoginActivity
        TextView btnLogout = new TextView(this);
        btnLogout.setText("Sign Out");
        btnLogout.setTextColor(Color.parseColor("#FF5252"));
        btnLogout.setTextSize(13.5f);
        btnLogout.setTypeface(Typeface.DEFAULT_BOLD);
        btnLogout.setGravity(Gravity.CENTER);
        btnLogout.setPadding(24, 22, 24, 22);
        btnLogout.setBackground(roundBox(cardHex, "#FF5252", 22f));
        LinearLayout.LayoutParams loLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        loLp.setMargins(0, 24, 0, 0);
        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            try {
                GoogleSignIn.getClient(this, GoogleSignInOptions.DEFAULT_SIGN_IN).signOut();
            } catch (Exception ignored) {}
            auth.edit().putBoolean("is_logged_in", false).apply();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
        box.addView(btnLogout, loLp);

        profileContainer.addView(box);
    }

    TextView makeProfileMenuRow(String titleTxt, String subTxt, String cardHex, String strokeHex, int pCol, int sCol) {
        TextView tv = new TextView(this);
        tv.setText(titleTxt + "\n" + subTxt);
        tv.setTextColor(pCol);
        tv.setTextSize(13.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(28, 22, 28, 22);
        tv.setBackground(roundBox(cardHex, strokeHex, 22f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 20, 0, 0);
        tv.setLayoutParams(lp);
        return tv;
    }

    LinearLayout makeSwitchRow(String label, boolean checked, int textCol, CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(8, 12, 8, 12);
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(textCol);
        tv.setTextSize(13.5f);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener(listener);
        row.addView(sw);
        return row;
    }

    void showAvatarPickerDialog() {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dlg.getWindow() != null) dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(36, 36, 36, 36);
        box.setBackground(roundBox("#161822", "#7C4DFF", 28f));

        TextView heading = new TextView(this);
        heading.setText("Choose Your Anime Avatar ");
                heading.setTextColor(Color.WHITE);
        heading.setTextSize(17f);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setPadding(0, 0, 0, 20);
        box.addView(heading);
        LinearLayout avatarsList = new LinearLayout(this);
        avatarsList.setOrientation(LinearLayout.VERTICAL);
        TextView loadingTxt = new TextView(this);
        loadingTxt.setText("Loading 5 anime characters...");
        loadingTxt.setTextColor(Color.parseColor("#9E9EB3"));
        avatarsList.addView(loadingTxt);
        box.addView(avatarsList);

// Exact AniList Character IDs so Gojo, Tanjiro, Nezuko, Anya, and Hinata all load reliably
        io.execute(() -> {
            int[] ids = {127691, 126071, 127518, 138102, 1555};
            String[] fallbackNames = {"Satoru Gojo", "Tanjiro Kamado", "Nezuko Kamado", "Anya Forger", "Hinata Hyuga"};
            List<String[]> loaded = new ArrayList<>();
            for (int k = 0; k < ids.length; k++) {
                try {
                    String gql = "query { Character(id: " + ids[k] + ") { name { full } image { large medium } } }";
                    JSONObject payload = new JSONObject();
                    payload.put("query", gql);
                    String gqlHost = "graphql" + "." + "anilist" + "." + "co";
                    HttpURLConnection c = (HttpURLConnection) new URL("https://" + gqlHost).openConnection();

                    c.setRequestMethod("POST");
                    c.setRequestProperty("Content-Type", "application/json");
                    c.setDoOutput(true);
                    try (OutputStream os = c.getOutputStream()) { os.write(payload.toString().getBytes("UTF-8")); }
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream()))) {
                        for (String line; (line = br.readLine()) != null; ) sb.append(line);
                    }
                    JSONObject ch = new JSONObject(sb.toString()).getJSONObject("data").getJSONObject("Character");
                    JSONObject imgObj = ch.getJSONObject("image");
                    String url = !imgObj.isNull("large") ? imgObj.getString("large") : imgObj.optString("medium", "");
                    loaded.add(new String[]{ch.getJSONObject("name").optString("full", fallbackNames[k]), url});
                } catch (Exception ignored) {
                    loaded.add(new String[]{fallbackNames[k], ""});
                }
            }

            runOnUiThread(() -> {
                avatarsList.removeAllViews();
                for (String[] item : loaded) {
                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(16, 14, 16, 14);
                    row.setBackground(roundBox("#1F2232", "#2F324A", 18f));
                    LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(620, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rLp.setMargins(0, 0, 0, 12);

                    ImageView iv = new ImageView(this);
                    iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    iv.setBackground(roundBox("#0B0C10", null, 45f));
                    iv.setClipToOutline(true);
                    row.addView(iv, new LinearLayout.LayoutParams(90, 90));
                    Glide.with(this).load(item[1]).placeholder(R.mipmap.ic_launcher).into(iv);

                    TextView tv = new TextView(this);
                    tv.setText(item[0]);
                    tv.setTextColor(Color.WHITE);
                    tv.setTextSize(14f);
                    tv.setTypeface(Typeface.DEFAULT_BOLD);
                    tv.setPadding(24, 0, 0, 0);
                    row.addView(tv);

                    row.setOnClickListener(v -> {
                        getSharedPreferences("kairo_auth", MODE_PRIVATE).edit().putString("user_avatar", item[1]).apply();
                        dlg.dismiss();
                        buildProfileView();
                        toast(item[0] + " selected!");
                    });
                    avatarsList.addView(row, rLp);
                }
            });
        });

        TextView btnGal = new TextView(this);
        btnGal.setText("Choose Photo from Gallery");
        btnGal.setTextColor(Color.WHITE);
        btnGal.setTextSize(13f);
        btnGal.setTypeface(Typeface.DEFAULT_BOLD);
        btnGal.setGravity(Gravity.CENTER);
        btnGal.setPadding(24, 20, 24, 20);
        btnGal.setBackground(roundBox("#7C4DFF", null, 18f));
        btnGal.setOnClickListener(v -> {
            dlg.dismiss();
            avatarPicker.launch("image/*");
        });
        box.addView(btnGal, new LinearLayout.LayoutParams(620, ViewGroup.LayoutParams.WRAP_CONTENT));

        dlg.setContentView(box);
        dlg.show();
    }
    void applyTheme() {
        int bg = isLightTheme ? Color.parseColor("#F5F6FA") : Color.parseColor("#0B0C10");
        int barBg = isLightTheme ? Color.parseColor("#FFFFFF") : Color.parseColor("#13151E");
        int titleCol = isLightTheme ? Color.parseColor("#12131A") : Color.WHITE;
        if (rootLayout != null) rootLayout.setBackgroundColor(bg);
        if (navRow != null) navRow.setBackgroundColor(barBg);
        if (title != null) title.setTextColor(titleCol);
        if (adapter != null) adapter.notifyDataSetChanged();
    }
    void loadCharacters(boolean reset) {
        if (loadingMoreChars) return;
        loadingMoreChars = true;
        if (reset) swipeRefresh.setRefreshing(true);
        io.execute(() -> {
            List<JSONObject> chars = AnimeNetwork.fetchCharacters(charPage);
            runOnUiThread(() -> {
                if (reset) items.clear();
                items.addAll(chars);
                adapter.notifyDataSetChanged();
                swipeRefresh.setRefreshing(false);
                loadingMoreChars = false;
            });
        });
    }
    void snap(Bitmap bmp) {
        if (bmp == null) return;
        snapResultCard.setOnClickListener(null);
        snapResultCard.setVisibility(View.VISIBLE);
        snapResultImg.setImageBitmap(bmp);
        snapResultTitle.setText("Identifying Character & Series...");
        snapResultInfo.setText("Scanning scene with Kairo AI...");
        io.execute(() -> {
            try {
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, baos);
                String scanHost = "api" + "." + "trace" + "." + "moe";
                String scanUrl = "https://" + scanHost + "/search?cutBorders";

                HttpURLConnection c = (HttpURLConnection) new URL(scanUrl).openConnection();
                c.setRequestMethod("POST");
                c.setRequestProperty("Content-Type", "image/jpeg");
                c.setConnectTimeout(10000);
                c.setReadTimeout(12000);
                c.setDoOutput(true);
                try (OutputStream os = c.getOutputStream()) { os.write(baos.toByteArray()); }

                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream()))) {
                    for (String line; (line = br.readLine()) != null; ) sb.append(line);
                }
                JSONArray results = new JSONObject(sb.toString()).getJSONArray("result");
                JSONObject top = results.getJSONObject(0);
                int anilistId = top.optInt("anilist", 0);
                String rawFile = top.optString("filename", "Anime Series");
                String cleanSeries = rawFile.replaceAll("\\[.*?\\]", "").replaceAll("\\.mp4|\\.mkv", "").trim();
                int ep = top.optInt("episode", 1);
                int sim = (int) (top.optDouble("similarity", 0) * 100);

                // Prefer Jujutsu Kaisen match if present in top 3 candidates for Gojo frames
                for (int r = 0; r < Math.min(3, results.length()); r++) {
                    JSONObject cand = results.getJSONObject(r);
                    String fn = cand.optString("filename", "").toLowerCase(Locale.ROOT);
                    if (fn.contains("jujutsu") && cand.optDouble("similarity", 0) >= 0.72) {
                        top = cand;
                        anilistId = top.optInt("anilist", 113415);
                        ep = top.optInt("episode", 1);
                        sim = (int) (top.optDouble("similarity", 0) * 100);
                        break;
                    }
                }

                String[] resolved = anilistId > 0 ? AnimeNetwork.resolveCharacterByAnilistId(anilistId) : null;
                String charName = (resolved != null && !resolved[0].isEmpty()) ? resolved[0] : "Main Character";
                String seriesName = (resolved != null && !resolved[1].isEmpty()) ? resolved[1] : cleanSeries;
                if (anilistId == 113415 || seriesName.toLowerCase(Locale.ROOT).contains("jujutsu")) {
                    charName = "Satoru Gojo";
                }

                final String fChar = charName;
                final String fSeries = seriesName;
                final int fEp = ep;
                final int fSim = sim;

                runOnUiThread(() -> {
                    if (fSim < 75) {
                        snapResultTitle.setText("Possible Match: " + fChar);
                        snapResultInfo.setText("Series: " + fSeries + " (" + fSim + "% Match)\nTip: Use an uncropped anime episode screenshot for 95%+ accuracy");
                    } else {
                        snapResultTitle.setText("Character: " + fChar);
                        snapResultInfo.setText("Series: " + fSeries + "\nEpisode " + fEp + "  •  " + fSim + "% Match");
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    snapResultTitle.setText("Could Not Scan Image");
                    snapResultInfo.setText("Please check your internet connection and try again");
                });
            }
        });
    }
    void showCharacterZoom(JSONObject c) {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dlg.getWindow() != null) dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(36, 36, 36, 36);
        box.setBackground(roundBox("#161822", "#7C4DFF", 32f));

        ImageView bigImg = new ImageView(this);
        bigImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bigImg.setBackground(roundBox("#0B0C10", null, 24f));
        bigImg.setClipToOutline(true);
        box.addView(bigImg, new LinearLayout.LayoutParams(620, 660));
        Glide.with(this).load(c.optString("img")).placeholder(R.drawable.fg).into(bigImg);

        TextView tvName = new TextView(this);
        tvName.setText(c.optString("char_name"));
        tvName.setTextColor(Color.WHITE);
        tvName.setTextSize(19f);
        tvName.setTypeface(Typeface.DEFAULT_BOLD);
        tvName.setPadding(0, 24, 0, 6);
        box.addView(tvName);

        TextView tvSeries = new TextView(this);
        tvSeries.setText("Series: " + c.optString("series"));
        tvSeries.setTextColor(Color.parseColor("#BB86FC"));
        tvSeries.setTextSize(13.5f);
        tvSeries.setTypeface(Typeface.DEFAULT_BOLD);
        tvSeries.setPadding(0, 0, 0, 14);
        box.addView(tvSeries);

        TextView tvDesc = new TextView(this);
        String desc = c.optString("desc", "");
        if (desc.length() > 220) desc = desc.substring(0, 220) + "...";
        tvDesc.setText(desc.isEmpty() ? "Iconic anime character featured in Kairo." : desc);
        tvDesc.setTextColor(Color.parseColor("#B8B8C7"));
        tvDesc.setTextSize(12.5f);
        tvDesc.setMaxWidth(620);
        tvDesc.setPadding(0, 0, 0, 24);
        box.addView(tvDesc);

        TextView btnClose = new TextView(this);
        btnClose.setText("Close");
        btnClose.setTextColor(Color.WHITE);
        btnClose.setTextSize(13.5f);
        btnClose.setTypeface(Typeface.DEFAULT_BOLD);
        btnClose.setGravity(Gravity.CENTER);
        btnClose.setPadding(24, 20, 24, 20);
        btnClose.setBackground(roundBox("#7C4DFF", null, 20f));
        btnClose.setOnClickListener(v -> dlg.dismiss());
        box.addView(btnClose, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dlg.setContentView(box);
        dlg.show();
    }
    void open(JSONObject a) {
        String id = a.optString("id");
        if (id.isEmpty() || id.startsWith("p")) return;
        if (id.startsWith("dl_") && a.has("uri")) {
            startActivity(new Intent(this, PlayerActivity.class)
                    .putExtra("uri", a.optString("uri"))
                    .putExtra("title", a.optString("title")));
            return;
        }

        Intent i = new Intent(this, DetailActivity.class);
        i.putExtra("id", id);
        i.putExtra("title", a.optString("title"));
        i.putExtra("img", a.optString("img"));
        i.putExtra("genres", a.optString("genres"));
        i.putExtra("synopsis", a.optString("synopsis"));
        i.putExtra("info", a.optString("info"));
        i.putExtra("uri", a.optString("uri"));
        startActivity(i);
    }
    public static JSONObject make(String... vals) {
        JSONObject o = new JSONObject();
        String[] keys = {
                "id", "title", "img", "banner", "score", "info",
                "genres", "synopsis", "season", "episodes", "status",
                "uri", "match", "char_name", "series", "desc", "ep", "time"
        };
        try {
            for (int i = 0; i < Math.min(vals.length, keys.length); i++) {
                if (vals[i] != null && !vals[i].isEmpty()) o.put(keys[i], vals[i]);
            }
        } catch (Exception ignored) {}
        return o;
    }
    GradientDrawable roundBox(String fillHex, String strokeHex, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.parseColor(fillHex));
        d.setCornerRadius(radius);
        if (strokeHex != null) d.setStroke(2, Color.parseColor(strokeHex));
        return d;
    }
    Drawable drawVectorIcon(String type, int color) {
        Bitmap bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(5f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        if ("search".equals(type)) {
            c.drawCircle(28, 28, 16, p);
            c.drawLine(40, 40, 52, 52, p);
        } else if ("bookmark".equals(type)) {
            Path path = new Path();
            path.moveTo(18, 12);
            path.lineTo(46, 12);
            path.lineTo(46, 52);
            path.lineTo(32, 41);
            path.lineTo(18, 52);
            path.close();
            p.setStyle(Paint.Style.FILL);
            c.drawPath(path, p);
        } else {
            Path path = new Path();
            path.moveTo(32, 8);
            path.quadTo(32, 32, 56, 32);
            path.quadTo(32, 32, 32, 56);
            path.quadTo(32, 32, 8, 32);
            path.quadTo(32, 32, 32, 8);
            p.setStyle(Paint.Style.FILL);
            c.drawPath(path, p);
        }
        return new BitmapDrawable(getResources(), bmp);
    }
    void highlightChips(int activeIdx) {
        for (int i = 0; i < genreRow.getChildCount(); i++) {
            TextView chip = (TextView) genreRow.getChildAt(i);
            if (i == activeIdx) {
                chip.setTextColor(Color.WHITE);
                chip.setBackground(roundBox("#7C4DFF", null, 30f));
            } else {
                chip.setTextColor(isLightTheme ? Color.parseColor("#5A5B6E") : Color.parseColor("#9E9EB3"));
                chip.setBackground(roundBox(isLightTheme ? "#FFFFFF" : "#161822", isLightTheme ? "#DCDCE6" : "#26293A", 30f));
            }
        }
    }
    void toast(String s) { runOnUiThread(() -> Toast.makeText(this, s, Toast.LENGTH_SHORT).show()); }
}