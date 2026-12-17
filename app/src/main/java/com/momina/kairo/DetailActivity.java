package com.momina.kairo;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;

public class DetailActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detail);

        String id = getIntent().getStringExtra("id");
        String title = getIntent().getStringExtra("title");
        String img = getIntent().getStringExtra("img");
        String genres = getIntent().getStringExtra("genres");
        String synopsis = getIntent().getStringExtra("synopsis");
        String info = getIntent().getStringExtra("info");
        String streamUrl = getIntent().getStringExtra("streamUrl");

        ImageView poster = findViewById(R.id.detailPoster);
        TextView tvTitle = findViewById(R.id.detailTitle);
        TextView tvMeta = findViewById(R.id.detailMeta);
        TextView tvSynopsis = findViewById(R.id.detailSynopsis);
        MaterialButton btnStream = findViewById(R.id.btnStream);
        MaterialButton btnFav = findViewById(R.id.btnFav);
        MaterialButton btnDownload = findViewById(R.id.btnDownload);

        tvTitle.setText(title);
        tvMeta.setText(info);
        tvSynopsis.setText(synopsis == null || synopsis.isEmpty() ? "No synopsis available." : synopsis);
        Glide.with(this).load(img).placeholder(R.drawable.fg).into(poster);

        AnimeDao dao = KairoDatabase.getInstance(this).animeDao();
        AnimeEntity existing = dao.getById(id);
        final boolean[] isFav = {existing != null && existing.isFavorite};

        AnimeEntity record = existing != null ? existing : new AnimeEntity(id, title, img, genres, synopsis, info);
        record.isWatched = true;
        record.timestamp = System.currentTimeMillis();
        dao.upsert(record);

        btnFav.setText(isFav[0] ? "♥ Favorited" : "♡ Favorite");
        btnFav.setOnClickListener(v -> {
            isFav[0] = !isFav[0];
            record.isFavorite = isFav[0];
            record.timestamp = System.currentTimeMillis();
            dao.upsert(record);
            btnFav.setText(isFav[0] ? "♥ Favorited" : "♡ Favorite");
            Toast.makeText(this, isFav[0] ? "Added to Favorites" : "Removed from Favorites", Toast.LENGTH_SHORT).show();
        });

        String videoToPlay = (streamUrl != null && !streamUrl.isEmpty())
                ? streamUrl
                : "https://googleapis.com";

        btnStream.setOnClickListener(v ->
                startActivity(new Intent(this, PlayerActivity.class).putExtra("uri", videoToPlay)));

        btnDownload.setOnClickListener(v ->
                DownloadHelper.startDownload(this, title, videoToPlay));
    }
}
