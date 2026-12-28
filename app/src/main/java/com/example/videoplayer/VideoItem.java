package com.example.videoplayer;

import android.net.Uri;
import java.util.Locale;

public class VideoItem {
    private final Uri uri;
    private final String title;
    private final long durationMs;

    public VideoItem(Uri uri, String title, long durationMs) {
        this.uri = uri;
        this.title = title;
        this.durationMs = durationMs;
    }

    public Uri getUri() {
        return uri;
    }

    public String getTitle() {
        return title;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public String getFormattedDuration() {
        if (durationMs <= 0) return "--:--";
        long totalSeconds = durationMs / 1000;
        long totalMinutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        long hours = totalMinutes / 60;
        long minutes = totalMinutes % 60;
        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds);
        } else {
            return String.format(Locale.US, "%02d:%02d", minutes, seconds);
        }
    }
}