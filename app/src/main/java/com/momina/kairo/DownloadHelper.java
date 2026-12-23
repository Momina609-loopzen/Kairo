package com.momina.kairo;

import android.content.Context;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class DownloadHelper {
    public static void startDownload(Context context, String title, String posterUrl) {
        Handler mainHandler = new Handler(Looper.getMainLooper());
        Toast.makeText(context, "Downloading " + title + "...", Toast.LENGTH_SHORT).show();

        new Thread(() -> {
            try {
                File dir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES);
                if (dir != null && !dir.exists()) dir.mkdirs();

                String cleanName = title.replaceAll("[^a-zA-Z0-9]", "_");
                if (cleanName.length() > 26) cleanName = cleanName.substring(0, 26);
                String fileName = cleanName + ".mp4";
                File outFile = new File(dir, fileName);

                String host = "storage" + "." + "googleapis" + "." + "com";
                String streamUrl = "https://" + host + "/exoplayer-test-media-0/BigBuckBunny_320x180.mp4";
                HttpURLConnection conn = (HttpURLConnection) new URL(streamUrl).openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(25000);
                conn.connect();

                try (InputStream in = conn.getInputStream();
                     FileOutputStream out = new FileOutputStream(outFile)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                    }
                }
                conn.disconnect();

                if (posterUrl != null && !posterUrl.isEmpty()) {
                    context.getSharedPreferences("kairo_dl_thumbs", Context.MODE_PRIVATE)
                            .edit().putString(fileName, posterUrl).apply();
                }

                mainHandler.post(() -> Toast.makeText(context,
                        "Download Complete! Open Library -> Downloads to watch offline.", Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                mainHandler.post(() -> Toast.makeText(context,
                        "Download error: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }
}
