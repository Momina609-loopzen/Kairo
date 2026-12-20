package com.momina.kairo;

import android.app.DownloadManager;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.widget.Toast;
import java.io.File;

public class DownloadHelper {
    public static void startDownload(Context context, String title, String videoUrl) {
        try {
            File dir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES);
            if (dir != null && !dir.exists()) {
                dir.mkdirs();
            }

            String cleanName = title.replaceAll("[^a-zA-Z0-9]", "_");
            if (cleanName.length() > 28) cleanName = cleanName.substring(0, 28);
            String fileName = cleanName + "_" + (System.currentTimeMillis() % 10000) + ".mp4";

            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(videoUrl));
            request.setTitle(title + " (Offline Episode)");
            request.setDescription("Saving to Kairo Offline Library...");
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(true);
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalFilesDir(context, Environment.DIRECTORY_MOVIES, fileName);

            DownloadManager manager = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
            if (manager != null) {
                manager.enqueue(request);
                Toast.makeText(context, "Downloading episode... Check notification bar!", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(context, "Download failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
