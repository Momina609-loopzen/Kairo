package com.momina.kairo;

import android.app.DownloadManager;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.widget.Toast;

public class DownloadHelper {
    public static void startDownload(Context context, String title, String videoUrl) {
        try {
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(videoUrl));
            String cleanName = title.replaceAll("[^a-zA-Z0-9]", "_") + ".mp4";
            request.setTitle("Downloading " + title);
            request.setDescription("Kairo Offline Episode");
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Kairo/" + cleanName);

            DownloadManager manager = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
            if (manager != null) {
                manager.enqueue(request);
                Toast.makeText(context, "Download started! Check notifications.", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(context, "Download failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
