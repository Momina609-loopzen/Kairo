package com.momina.kairo;

import android.app.Dialog;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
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

    TextView title, snapHeading, snapResultTitle, snapResultInfo, libEmptyText;
    ImageView btnSearchToggle, snapResultImg;
    HorizontalScrollView chipScroll;
    LinearLayout genreRow, navRow, searchBox, snapTopContainer, snapResultCard, librarySubTabs;
    SwipeRefreshLayout swipeRefresh;
    GridView grid;
    EditText search;
    Button action;
    int tab = 0, request = 0, charPage = 1, libMode = 0;
    boolean loadingMoreChars = false;


    ActivityResultLauncher<String> gallery = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
        if (uri == null) return;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 2;
            snap(BitmapFactory.decodeStream(in, null, o));
        } catch (Exception e) { toast("Could not open selected image"); }
    });
    ActivityResultLauncher<Void> camera = registerForActivityResult(new ActivityResultContracts.TakePicturePreview(), this::snap);

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        AnimeNetwork.initCache(this);
        prefs = getSharedPreferences("kairo", MODE_PRIVATE);
        dao = KairoDatabase.getInstance(this).animeDao();

        LinearLayout root = new LinearLayout(this);
        root.setBackgroundColor(Color.parseColor("#0B0C10"));
        root.setOrientation(LinearLayout.VERTICAL);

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
        title.setTextColor(Color.WHITE);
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
        root.addView(topBar);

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
        root.addView(searchBox);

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
        root.addView(chipScroll);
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
        scanSub.setText("Upload a photo from gallery or camera to detect the anime character and series");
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

        root.addView(snapTopContainer);

        // 4B. YouTube-Style Library Sub-Tabs (Visible only on Library Tab)
        librarySubTabs = new LinearLayout(this);
        librarySubTabs.setOrientation(LinearLayout.HORIZONTAL);
        librarySubTabs.setPadding(36, 4, 36, 16);
        librarySubTabs.setVisibility(View.GONE);

        String[] libTabNames = {"All", "History", "Saved", "Downloads"};
        for (int i = 0; i < libTabNames.length; i++) {
            int m = i;
            TextView tBtn = new TextView(this);
            tBtn.setText(libTabNames[i]);
            tBtn.setGravity(Gravity.CENTER);
            tBtn.setTextSize(12f);
            tBtn.setTypeface(Typeface.DEFAULT_BOLD);
            tBtn.setPadding(12, 16, 12, 16);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tLp.setMargins(i == 0 ? 0 : 8, 0, i == 3 ? 0 : 8, 0);
            tBtn.setOnClickListener(v -> {
                libMode = m;
                refreshLibrary();
            });
            librarySubTabs.addView(tBtn, tLp);
        }
        root.addView(librarySubTabs);

        libEmptyText = new TextView(this);
        libEmptyText.setTextColor(Color.parseColor("#8E8EA0"));
        libEmptyText.setTextSize(13.5f);
        libEmptyText.setGravity(Gravity.CENTER);
        libEmptyText.setPadding(48, 80, 48, 40);
        libEmptyText.setVisibility(View.GONE);
        root.addView(libEmptyText);


        // 5. Action Button
        action = new Button(this);
        action.setAllCaps(false);
        action.setTextColor(Color.WHITE);
        action.setTextSize(13.5f);
        action.setTypeface(Typeface.DEFAULT_BOLD);
        action.setBackground(roundBox("#7C4DFF", null, 24f));
        action.setVisibility(View.GONE);
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actLp.setMargins(36, 0, 36, 18);
        root.addView(action, actLp);

        // 6. SwipeRefreshLayout + GridView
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
            } else {
                swipeRefresh.setRefreshing(false);
            }
        });

        grid = new GridView(this);
        grid.setNumColumns(1);
        grid.setHorizontalSpacing(18);
        grid.setVerticalSpacing(20);
        grid.setPadding(32, 0, 32, 20);
        grid.setClipToPadding(false);
        grid.setVerticalScrollBarEnabled(false);

        adapter = new BaseAdapter() {
            public int getCount() { return items.size(); }
            public Object getItem(int i) { return items.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View v, ViewGroup parent) {
                JSONObject a = items.get(i);

                if (tab == 2) {
                    LinearLayout card = new LinearLayout(MainActivity.this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setBackground(roundBox("#161822", "#26293A", 20f));
                    card.setClipToOutline(true);

                    ImageView charImg = new ImageView(MainActivity.this);
                    charImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    card.addView(charImg, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 280));

                    LinearLayout info = new LinearLayout(MainActivity.this);
                    info.setOrientation(LinearLayout.VERTICAL);
                    info.setPadding(14, 12, 14, 14);

                    TextView tvName = new TextView(MainActivity.this);
                    tvName.setText(a.optString("char_name"));
                    tvName.setTextColor(Color.WHITE);
                    tvName.setTextSize(12f);
                    tvName.setTypeface(Typeface.DEFAULT_BOLD);
                    tvName.setMaxLines(1);
                    tvName.setEllipsize(TextUtils.TruncateAt.END);
                    info.addView(tvName);

                    TextView tvSeries = new TextView(MainActivity.this);
                    tvSeries.setText(a.optString("series"));
                    tvSeries.setTextColor(Color.parseColor("#BB86FC"));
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
                    card.setBackground(roundBox("#161822", "#26293A", 24f));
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
                    tvTitle.setTextColor(Color.WHITE);
                    tvTitle.setTextSize(13.5f);
                    tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
                    tvTitle.setMaxLines(1);
                    tvTitle.setEllipsize(TextUtils.TruncateAt.END);
                    meta.addView(tvTitle);

                    TextView tvGenres = new TextView(MainActivity.this);
                    tvGenres.setText(a.optString("genres", "Recommended"));
                    tvGenres.setTextColor(Color.parseColor("#BB86FC"));
                    tvGenres.setTextSize(11f);
                    tvGenres.setMaxLines(1);
                    tvGenres.setEllipsize(TextUtils.TruncateAt.END);
                    tvGenres.setPadding(0, 6, 0, 0);
                    meta.addView(tvGenres);

                    card.addView(meta);
                    Glide.with(MainActivity.this).load(a.optString("img")).placeholder(R.drawable.fg).into(poster);
                    return card;
                }
                // 2-Column YouTube-Inspired Library Card (tab == 3)
                if (tab == 3) {
                    LinearLayout card = new LinearLayout(MainActivity.this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setBackground(roundBox("#151724", "#2E3248", 22f));
                    card.setClipToOutline(true);

                    FrameLayout thumbBox = new FrameLayout(MainActivity.this);
                    ImageView thumb = new ImageView(MainActivity.this);
                    thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    thumbBox.addView(thumb, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 240));

                    TextView statusPill = new TextView(MainActivity.this);
                    statusPill.setText(a.optString("score", "Saved"));
                    statusPill.setTextColor(Color.WHITE);
                    statusPill.setTextSize(10f);
                    statusPill.setTypeface(Typeface.DEFAULT_BOLD);
                    statusPill.setPadding(14, 6, 14, 6);
                    statusPill.setBackground(roundBox("#D97C4DFF", null, 12f));
                    FrameLayout.LayoutParams pLp = new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.START);
                    pLp.setMargins(12, 0, 0, 12);
                    thumbBox.addView(statusPill, pLp);
                    card.addView(thumbBox);

                    LinearLayout meta = new LinearLayout(MainActivity.this);
                    meta.setOrientation(LinearLayout.VERTICAL);
                    meta.setPadding(18, 14, 18, 16);

                    TextView tvTitle = new TextView(MainActivity.this);
                    tvTitle.setText(a.optString("title"));
                    tvTitle.setTextColor(Color.WHITE);
                    tvTitle.setTextSize(13f);
                    tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
                    tvTitle.setMaxLines(1);
                    tvTitle.setEllipsize(TextUtils.TruncateAt.END);
                    meta.addView(tvTitle);

                    TextView tvSub = new TextView(MainActivity.this);
                    tvSub.setText(a.optString("info", "Kairo Library"));
                    tvSub.setTextColor(Color.parseColor("#9E9EB3"));
                    tvSub.setTextSize(10.5f);
                    tvSub.setMaxLines(1);
                    tvSub.setEllipsize(TextUtils.TruncateAt.END);
                    tvSub.setPadding(0, 4, 0, 0);
                    meta.addView(tvSub);

                    card.addView(meta);
                    Glide.with(MainActivity.this).load(a.optString("img")).placeholder(R.drawable.fg).into(thumb);
                    return card;
                }

                LinearLayout card = new LinearLayout(MainActivity.this);
                card.setOrientation(LinearLayout.VERTICAL);

                FrameLayout thumbBox = new FrameLayout(MainActivity.this);
                thumbBox.setBackground(roundBox("#161822", "#222536", 24f));
                thumbBox.setClipToOutline(true);

                ImageView thumb = new ImageView(MainActivity.this);
                thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                thumbBox.addView(thumb, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 460));

                TextView badge = new TextView(MainActivity.this);
                badge.setText(a.optString("score", "HD"));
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
                tvTitle.setTextColor(Color.parseColor("#F2F2F7"));
                tvTitle.setTextSize(14.5f);
                tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
                tvTitle.setMaxLines(2);
                tvTitle.setEllipsize(TextUtils.TruncateAt.END);
                textCol.addView(tvTitle);

                TextView tvSub = new TextView(MainActivity.this);
                tvSub.setText(a.optString("info"));
                tvSub.setTextColor(Color.parseColor("#8E8EA0"));
                tvSub.setTextSize(12f);
                tvSub.setMaxLines(1);
                tvSub.setEllipsize(TextUtils.TruncateAt.END);
                tvSub.setPadding(0, 5, 0, 0);
                textCol.addView(tvSub);

                infoRow.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                if (!a.has("uri") && !a.optString("id").startsWith("p")) {
                    String id = a.optString("id");
                    AnimeEntity ex = dao.getById(id);
                    boolean saved = ex != null && ex.isFavorite;
                    ImageView btnSave = new ImageView(MainActivity.this);
                    btnSave.setImageDrawable(drawVectorIcon("bookmark", saved ? Color.parseColor("#BB86FC") : Color.parseColor("#8E8EA0")));
                    btnSave.setPadding(16, 16, 16, 16);
                    btnSave.setOnClickListener(view -> {
                        AnimeEntity cur = dao.getById(id);
                        boolean nowFav = !(cur != null && cur.isFavorite);
                        AnimeEntity rec = cur != null ? cur : new AnimeEntity(id, a.optString("title"),
                                a.optString("img"), a.optString("genres"), a.optString("synopsis"), a.optString("info"));
                        rec.isFavorite = nowFav;
                        rec.timestamp = System.currentTimeMillis();
                        dao.upsert(rec);
                        btnSave.setImageDrawable(drawVectorIcon("bookmark", nowFav ? Color.parseColor("#BB86FC") : Color.parseColor("#8E8EA0")));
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
        root.addView(swipeRefresh, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 7. Clean Bottom Navigation Bar
        navRow = new LinearLayout(this);
        navRow.setBackgroundColor(Color.parseColor("#13151E"));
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
        root.addView(navRow);

        setContentView(root);
        show(0);
    }
    void show(int n) {
        tab = n;
        for (int i = 0; i < navRow.getChildCount(); i++) {
            TextView tv = (TextView) navRow.getChildAt(i);
            tv.setTextColor(i == n ? Color.parseColor("#BB86FC") : Color.parseColor("#7A7A8C"));
        }

        btnSearchToggle.setVisibility(n == 0 ? View.VISIBLE : View.GONE);
        if (n != 0) {
            searchBox.setVisibility(View.GONE);
            search.setText("");
        }

        chipScroll.setVisibility(n == 0 ? View.VISIBLE : View.GONE);
        snapTopContainer.setVisibility(n == 2 ? View.VISIBLE : View.GONE);
        librarySubTabs.setVisibility(n == 3 ? View.VISIBLE : View.GONE);
        libEmptyText.setVisibility(View.GONE);
        action.setVisibility(View.GONE);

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
            grid.setNumColumns(2);
            refreshLibrary();
        } else {
            title.setText("PROFILE");
            grid.setNumColumns(1);
            items.clear();
            int favCount = dao.getFavorites().size();
            int histCount = dao.getHistory().size();
            String userName = getSharedPreferences("kairo_auth", MODE_PRIVATE).getString("user_name", "Otaku Explorer");
            items.add(make("p1", userName, "", "", "Stats",
                    "Favorites: " + favCount + "  •  Watched: " + histCount,
                    "AI Recommendations Active", "Personalized via TF-IDF & Cosine Similarity."));
            adapter.notifyDataSetChanged();
            swipeRefresh.setRefreshing(false);
        }
    }

    void refreshLibrary() {
        for (int i = 0; i < librarySubTabs.getChildCount(); i++) {
            TextView t = (TextView) librarySubTabs.getChildAt(i);
            if (i == libMode) {
                t.setTextColor(Color.WHITE);
                t.setBackground(roundBox("#7C4DFF", null, 20f));
            } else {
                t.setTextColor(Color.parseColor("#9E9EB3"));
                t.setBackground(roundBox("#161822", "#26293A", 20f));
            }
        }

        items.clear();
        List<AnimeEntity> favs = dao.getFavorites();
        List<AnimeEntity> hist = dao.getHistory();

        // Show Clear History button ONLY on History tab when history is non-empty
        if (libMode == 1 && !hist.isEmpty()) {
            action.setVisibility(View.VISIBLE);
            action.setText("Clear Watch History (" + hist.size() + ")");
            action.setOnClickListener(v -> new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Clear Watch History?")
                    .setMessage("This will remove all watched episodes from your history.")
                    .setPositiveButton("Clear", (d, w) -> {
                        dao.clearHistory();
                        refreshLibrary();
                        toast("Watch history cleared");
                    })
                    .setNegativeButton("Cancel", null)
                    .show());
        } else {
            action.setVisibility(View.GONE);
        }

        Set<String> seen = new HashSet<>();
        if (libMode == 0 || libMode == 2) {
            for (AnimeEntity e : favs) {
                if (seen.add(e.id)) {
                    items.add(make(e.id, e.title, e.img, e.img, "Saved", e.info, e.genres, e.synopsis));
                }
            }
        }
        if (libMode == 0 || libMode == 1) {
            for (AnimeEntity e : hist) {
                if (seen.add(e.id)) {
                    items.add(make(e.id, e.title, e.img, e.img, "Watched", e.info, e.genres, e.synopsis));
                }
            }
        }
        if (libMode == 0 || libMode == 3) {
            java.io.File dlDir = new java.io.File(
                    android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), "Kairo");
            java.io.File[] files = dlDir.listFiles();
            if (files != null) {
                for (java.io.File f : files) {
                    if (f.getName().endsWith(".mp4")) {
                        String cleanTitle = f.getName().replace(".mp4", "").replace("_", " ");
                        items.add(make("dl_" + f.getName(), cleanTitle, "", "", "Offline MP4",
                                (f.length() / (1024 * 1024)) + " MB • Local Storage", "Downloaded", "", "", "", "",
                                android.net.Uri.fromFile(f).toString(), "", "", "", "", "", ""));
                    }
                }
            }
        }

        if (items.isEmpty()) {
            libEmptyText.setVisibility(View.VISIBLE);
            if (libMode == 1) libEmptyText.setText("No watch history yet.\nOpen any anime to start tracking!");
            else if (libMode == 2) libEmptyText.setText("No saved anime yet.\nTap the bookmark icon on any series to save it here.");
            else if (libMode == 3) libEmptyText.setText("No offline downloads found.\nTap 'Download Episode Offline' on any anime page.");
            else libEmptyText.setText("Your Kairo Library is empty.\nSave anime, watch episodes, or download videos to see them here.");
        } else {
            libEmptyText.setVisibility(View.GONE);
        }

        adapter.notifyDataSetChanged();
        swipeRefresh.setRefreshing(false);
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
            List<JSONObject> res = AnimeNetwork.fetchAnime(q, genre, sort);
            runOnUiThread(() -> {
                if (id != request) return;
                items.clear();
                items.addAll(res);
                adapter.notifyDataSetChanged();
                swipeRefresh.setRefreshing(false);
            });
        });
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
        snapResultInfo.setText("Scanning image with Kairo AI...");

        io.execute(() -> {
            try {
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, baos);
                String scanUrl = "https://" + "api.trace.moe/search";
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

                String[] resolved = anilistId > 0 ? AnimeNetwork.resolveCharacterByAnilistId(anilistId) : null;
                String charName = (resolved != null && !resolved[0].isEmpty()) ? resolved[0] : "Main Character";
                String seriesName = (resolved != null && !resolved[1].isEmpty()) ? resolved[1] : cleanSeries;

                runOnUiThread(() -> {
                    snapResultTitle.setText("Character: " + charName);
                    snapResultInfo.setText("Series: " + seriesName + "\nEpisode " + ep + "  •  " + sim + "% Match");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    snapResultTitle.setText("Could Not Scan Image");
                    snapResultInfo.setText("Please check your internet connection and try again");
                });
            }
        });
    }


    void promptCharacterVerify() {
        snapResultTitle.setText("Portrait / Artwork Detected");
        snapResultInfo.setText("Tap here to verify character name & series");
        snapResultCard.setOnClickListener(v -> {
            EditText input = new EditText(this);
            input.setHint("e.g. Satoru Gojo, Levi, Naruto...");
            input.setPadding(36, 28, 36, 28);
            new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Verify Anime Character")
                    .setMessage("This looks like a character portrait or fan-art. Enter a hint to fetch exact series info:")
                    .setView(input)
                    .setPositiveButton("Identify", (d, w) -> {
                        String q = input.getText().toString().trim();
                        if (!q.isEmpty()) identifyCharacterByName(q);
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
        snapResultCard.performClick();
    }

    void identifyCharacterByName(String query) {
        snapResultTitle.setText("Fetching Character Info...");
        snapResultInfo.setText("Searching AniList database...");
        io.execute(() -> {
            try {
                String gql = "query { Character(search: \"" + query.replace("\"", "") + "\") { " +
                        "name { full } image { large } media(perPage: 1) { nodes { title { english romaji } } } } }";
                JSONObject payload = new JSONObject();
                payload.put("query", gql);

                HttpURLConnection c = (HttpURLConnection) new URL("https://" + "graphql.anilist.co").openConnection();
                c.setRequestMethod("POST");
                c.setRequestProperty("Content-Type", "application/json");
                c.setDoOutput(true);
                try (OutputStream os = c.getOutputStream()) { os.write(payload.toString().getBytes("UTF-8")); }

                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream()))) {
                    for (String line; (line = br.readLine()) != null; ) sb.append(line);
                }
                JSONObject ch = new JSONObject(sb.toString()).getJSONObject("data").getJSONObject("Character");
                String fullName = ch.getJSONObject("name").optString("full", query);
                String imgUrl = ch.getJSONObject("image").optString("large", "");
                JSONArray nodes = ch.getJSONObject("media").getJSONArray("nodes");
                String series = nodes.length() > 0
                        ? (!nodes.getJSONObject(0).getJSONObject("title").isNull("english")
                           ? nodes.getJSONObject(0).getJSONObject("title").getString("english")
                           : nodes.getJSONObject(0).getJSONObject("title").optString("romaji", "Anime"))
                        : "Anime";

                runOnUiThread(() -> {
                    snapResultTitle.setText("Character: " + fullName);
                    snapResultInfo.setText("Series: " + series + "  •  Verified Match");
                    if (!imgUrl.isEmpty()) Glide.with(this).load(imgUrl).into(snapResultImg);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    snapResultTitle.setText("Character: " + query);
                    snapResultInfo.setText("Series info unavailable offline");
                });
            }
        });
    }


    void showCharacterZoom(JSONObject c) {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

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
                if (vals[i] != null && !vals[i].isEmpty()) {
                    o.put(keys[i], vals[i]);
                }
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
                chip.setTextColor(Color.parseColor("#9E9EB3"));
                chip.setBackground(roundBox("#161822", "#26293A", 30f));
            }
        }
    }

    void toast(String s) { runOnUiThread(() -> Toast.makeText(this, s, Toast.LENGTH_SHORT).show()); }
}
