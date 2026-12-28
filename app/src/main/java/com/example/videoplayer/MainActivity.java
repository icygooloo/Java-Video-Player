package com.example.videoplayer;

import android.Manifest;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.util.Log;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";

    private androidx.media3.ui.PlayerView playerView;
    private TextView tvVideoTitle;
    private TextView tvCurrentTime;
    private TextView tvRemainingTime;
    private TextView tvTotalDuration;
    private SeekBar sbVideoProgress;
    private ImageButton btnPlayPause;
    private ImageButton btnPrevious;
    private ImageButton btnNext;
    private ImageButton btnPlaylist;
    private ImageButton btnAddVideos;
    private ImageButton btnTopAddVideos;
    private ImageButton btnTopPlaylist;
    private MaterialButton btnEmptyAddVideos;
    private LinearLayout layoutEmptyState;
    private ProgressBar pbBuffering;

    private ListenableFuture<MediaController> controllerFuture;
    private MediaController mediaController;

    private final List<VideoItem> playlistItems = new ArrayList<>();
    private final List<Uri> pendingUris = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean isUserTrackingSeekBar = false;

    private final ActivityResultLauncher<String[]> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), (Map<String, Boolean> result) -> {
                // Permissions result handled
            });

    private final ActivityResultLauncher<String[]> videoPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
                if (uris != null && !uris.isEmpty()) {
                    addVideosToPlaylist(uris);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);

        View mainView = findViewById(R.id.main);
        if (mainView != null) {
            ViewCompat.setOnApplyWindowInsetsListener(mainView, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
                return insets;
            });
        }

        initViews();
        setupClickListeners();
        setupSeekBarListener();
        checkPermissions();
    }

    @Override
    protected void onStart() {
        super.onStart();
        initMediaController();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (playerView != null) {
            playerView.setPlayer(null);
        }
        if (controllerFuture != null) {
            MediaController.releaseFuture(controllerFuture);
            controllerFuture = null;
        }
        if (mediaController != null) {
            mediaController.removeListener(playerListener);
            mediaController = null;
        }
        handler.removeCallbacks(updateProgressRunnable);
    }

    private void initViews() {
        playerView = findViewById(R.id.player_view);
        tvVideoTitle = findViewById(R.id.tv_video_title);
        tvCurrentTime = findViewById(R.id.tv_current_time);
        tvRemainingTime = findViewById(R.id.tv_remaining_time);
        tvTotalDuration = findViewById(R.id.tv_total_duration);
        sbVideoProgress = findViewById(R.id.sb_video_progress);
        btnPlayPause = findViewById(R.id.btn_play_pause);
        btnPrevious = findViewById(R.id.btn_previous);
        btnNext = findViewById(R.id.btn_next);
        btnPlaylist = findViewById(R.id.btn_playlist);
        btnAddVideos = findViewById(R.id.btn_add_videos);
        btnTopAddVideos = findViewById(R.id.btn_top_add_videos);
        btnTopPlaylist = findViewById(R.id.btn_top_playlist);
        btnEmptyAddVideos = findViewById(R.id.btn_empty_add_videos);
        layoutEmptyState = findViewById(R.id.layout_empty_state);
        pbBuffering = findViewById(R.id.pb_buffering);
    }

    private void setupClickListeners() {
        View.OnClickListener addVideosListener = v -> openVideoPicker();
        if (btnAddVideos != null) btnAddVideos.setOnClickListener(addVideosListener);
        if (btnTopAddVideos != null) btnTopAddVideos.setOnClickListener(addVideosListener);
        if (btnEmptyAddVideos != null) btnEmptyAddVideos.setOnClickListener(addVideosListener);

        View.OnClickListener playlistClickListener = v -> showPlaylistDialog();
        if (btnPlaylist != null) btnPlaylist.setOnClickListener(playlistClickListener);
        if (btnTopPlaylist != null) btnTopPlaylist.setOnClickListener(playlistClickListener);

        btnPlayPause.setOnClickListener(v -> {
            if (mediaController != null) {
                if (mediaController.isPlaying()) {
                    mediaController.pause();
                } else {
                    if (mediaController.getPlaybackState() == Player.STATE_ENDED) {
                        mediaController.seekToDefaultPosition();
                    }
                    mediaController.play();
                }
            }
        });

        btnPrevious.setOnClickListener(v -> {
            if (mediaController != null && mediaController.hasPreviousMediaItem()) {
                mediaController.seekToPreviousMediaItem();
            }
        });

        btnNext.setOnClickListener(v -> {
            if (mediaController != null && mediaController.hasNextMediaItem()) {
                mediaController.seekToNextMediaItem();
            }
        });
    }

    private void openVideoPicker() {
        try {
            videoPickerLauncher.launch(new String[]{"video/*"});
        } catch (Exception e) {
            Log.e(TAG, "Error launching video picker", e);
            Toast.makeText(this, "Could not open file picker", Toast.LENGTH_SHORT).show();
        }
    }

    private void setupSeekBarListener() {
        sbVideoProgress.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && mediaController != null) {
                    long duration = mediaController.getDuration();
                    if (duration > 0) {
                        long newPosition = (duration * progress) / 1000;
                        tvCurrentTime.setText(formatTime(newPosition));
                        long remaining = Math.max(0, duration - newPosition);
                        String remStr = "-" + formatTime(remaining);
                        tvRemainingTime.setText(remStr);
                    }
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                isUserTrackingSeekBar = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                if (mediaController != null) {
                    long duration = mediaController.getDuration();
                    if (duration > 0) {
                        long newPosition = (duration * seekBar.getProgress()) / 1000;
                        mediaController.seekTo(newPosition);
                    }
                }
                isUserTrackingSeekBar = false;
            }
        });
    }

    private void initMediaController() {
        SessionToken sessionToken = new SessionToken(this, new ComponentName(this, PlaybackService.class));
        controllerFuture = new MediaController.Builder(this, sessionToken).buildAsync();
        controllerFuture.addListener(() -> {
            try {
                mediaController = controllerFuture.get();
                if (mediaController != null) {
                    onMediaControllerConnected();
                }
            } catch (ExecutionException | InterruptedException e) {
                Log.e(TAG, "Error connecting to MediaController", e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void onMediaControllerConnected() {
        if (playerView != null) {
            playerView.setPlayer(mediaController);
        }
        mediaController.addListener(playerListener);

        syncPlaylistFromController();
        processPendingUris();
        updateActiveVideoInfo();
        updateUiState();
        handler.post(updateProgressRunnable);
    }

    private void syncPlaylistFromController() {
        playlistItems.clear();
        int count = mediaController.getMediaItemCount();
        for (int i = 0; i < count; i++) {
            MediaItem mediaItem = mediaController.getMediaItemAt(i);
            Uri uri = mediaItem.localConfiguration != null ? mediaItem.localConfiguration.uri : Uri.EMPTY;
            String title = mediaItem.mediaMetadata.title != null ? mediaItem.mediaMetadata.title.toString() : "Video " + (i + 1);
            playlistItems.add(new VideoItem(uri, title, 0));
        }
    }

    private final Player.Listener playerListener = new Player.Listener() {
        @Override
        public void onIsPlayingChanged(boolean isPlaying) {
            btnPlayPause.setImageResource(isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);
        }

        @Override
        public void onPlaybackStateChanged(int playbackState) {
            if (playbackState == Player.STATE_BUFFERING) {
                pbBuffering.setVisibility(View.VISIBLE);
            } else {
                pbBuffering.setVisibility(View.GONE);
            }
            updateUiState();
        }

        @Override
        public void onMediaItemTransition(@Nullable MediaItem mediaItem, int reason) {
            updateActiveVideoInfo();
        }

        @Override
        public void onPlayerError(@NonNull PlaybackException error) {
            Log.e(TAG, "Playback error: " + error.getMessage(), error);
            Toast.makeText(MainActivity.this, R.string.unsupported_format, Toast.LENGTH_SHORT).show();
            if (mediaController != null && mediaController.hasNextMediaItem()) {
                mediaController.seekToNextMediaItem();
            }
        }
    };

    private final Runnable updateProgressRunnable = new Runnable() {
        @Override
        public void run() {
            if (mediaController != null && !isUserTrackingSeekBar) {
                long currentPosition = mediaController.getCurrentPosition();
                long duration = mediaController.getDuration();
                if (duration > 0) {
                    int progress = (int) ((currentPosition * 1000) / duration);
                    sbVideoProgress.setProgress(progress);
                    tvCurrentTime.setText(formatTime(currentPosition));
                    tvTotalDuration.setText(formatTime(duration));
                    long remaining = Math.max(0, duration - currentPosition);
                    String remStr = "-" + formatTime(remaining);
                    tvRemainingTime.setText(remStr);
                } else {
                    sbVideoProgress.setProgress(0);
                    tvCurrentTime.setText(getString(R.string.default_time));
                    tvTotalDuration.setText(getString(R.string.default_time));
                    tvRemainingTime.setText(getString(R.string.default_remaining));
                }
            }
            handler.postDelayed(this, 500);
        }
    };

    private void updateActiveVideoInfo() {
        if (mediaController == null || mediaController.getMediaItemCount() == 0) {
            tvVideoTitle.setText(R.string.no_video_selected);
            return;
        }
        MediaItem currentItem = mediaController.getCurrentMediaItem();
        if (currentItem != null && currentItem.mediaMetadata.title != null) {
            tvVideoTitle.setText(currentItem.mediaMetadata.title);
        } else {
            tvVideoTitle.setText(R.string.no_video_selected);
        }
        updateUiState();
    }

    private void updateUiState() {
        boolean hasVideos = mediaController != null && mediaController.getMediaItemCount() > 0;
        if (layoutEmptyState != null) {
            layoutEmptyState.setVisibility(hasVideos ? View.GONE : View.VISIBLE);
        }
        btnPlayPause.setEnabled(hasVideos);
        btnPrevious.setEnabled(hasVideos && mediaController != null && mediaController.hasPreviousMediaItem());
        btnNext.setEnabled(hasVideos && mediaController != null && mediaController.hasNextMediaItem());

        if (mediaController != null) {
            btnPlayPause.setImageResource(mediaController.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
        }
    }

    private void addVideosToPlaylist(List<Uri> uris) {
        if (uris == null || uris.isEmpty()) return;
        pendingUris.addAll(uris);
        processPendingUris();
    }

    private void processPendingUris() {
        if (mediaController == null || pendingUris.isEmpty()) return;

        List<Uri> urisToProcess = new ArrayList<>(pendingUris);
        pendingUris.clear();

        List<MediaItem> newMediaItems = new ArrayList<>();
        boolean wasEmpty = mediaController.getMediaItemCount() == 0;

        for (Uri uri : urisToProcess) {
            try {
                try {
                    getContentResolver().takePersistableUriPermission(
                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (Exception ignored) {}

                String title = getFileNameFromUri(uri);
                long durationMs = getVideoDurationMs(uri);

                VideoItem videoItem = new VideoItem(uri, title, durationMs);
                playlistItems.add(videoItem);

                MediaMetadata metadata = new MediaMetadata.Builder()
                        .setTitle(title)
                        .setDisplayTitle(title)
                        .build();

                MediaItem mediaItem = new MediaItem.Builder()
                        .setUri(uri)
                        .setMediaId(uri.toString())
                        .setMediaMetadata(metadata)
                        .build();

                newMediaItems.add(mediaItem);
            } catch (Exception e) {
                Log.e(TAG, "Error processing URI: " + uri, e);
            }
        }

        if (!newMediaItems.isEmpty()) {
            mediaController.addMediaItems(newMediaItems);

            if (wasEmpty) {
                mediaController.prepare();
                mediaController.play();
            }

            updateActiveVideoInfo();
            Toast.makeText(this, "Added " + newMediaItems.size() + " video(s)", Toast.LENGTH_SHORT).show();
        }
    }

    private String getFileNameFromUri(Uri uri) {
        String result = null;
        if (ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())) {
            try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (nameIndex != -1) {
                        result = cursor.getString(nameIndex);
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Error getting filename from URI", e);
            }
        }
        if (result == null) {
            result = uri.getPath();
            if (result != null) {
                int cut = result.lastIndexOf('/');
                if (cut != -1) {
                    result = result.substring(cut + 1);
                }
            }
        }
        return result != null ? result : "Video File";
    }

    private long getVideoDurationMs(Uri uri) {
        long durationMs = 0;
        try (MediaMetadataRetriever retriever = new MediaMetadataRetriever()) {
            retriever.setDataSource(this, uri);
            String time = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (time != null) {
                durationMs = Long.parseLong(time);
            }
        } catch (Exception e) {
            // Fallback if retriever fails
        }
        return durationMs;
    }

    private String formatTime(long ms) {
        if (ms <= 0) return "00:00";
        long totalSeconds = ms / 1000;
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

    private void showPlaylistDialog() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_playlist, null);
        dialog.setContentView(dialogView);

        RecyclerView rvPlaylist = dialogView.findViewById(R.id.rv_playlist);
        TextView tvEmpty = dialogView.findViewById(R.id.tv_empty_playlist);
        MaterialButton btnAdd = dialogView.findViewById(R.id.btn_dialog_add_videos);
        MaterialButton btnClear = dialogView.findViewById(R.id.btn_dialog_clear_playlist);
        ImageButton btnClose = dialogView.findViewById(R.id.btn_close_playlist);

        boolean isEmpty = playlistItems.isEmpty();
        if (tvEmpty != null) tvEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        if (rvPlaylist != null) rvPlaylist.setVisibility(isEmpty ? View.GONE : View.VISIBLE);

        PlaylistAdapter adapter = new PlaylistAdapter(playlistItems, new PlaylistAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(int position) {
                if (mediaController != null && position >= 0 && position < playlistItems.size()) {
                    mediaController.seekToDefaultPosition(position);
                    mediaController.play();
                    dialog.dismiss();
                }
            }

            @Override
            public void onItemRemove(int position) {
                if (position >= 0 && position < playlistItems.size()) {
                    playlistItems.remove(position);
                    if (mediaController != null) {
                        mediaController.removeMediaItem(position);
                    }
                    if (rvPlaylist != null && rvPlaylist.getAdapter() != null) {
                        rvPlaylist.getAdapter().notifyItemRemoved(position);
                    }
                    boolean emptyNow = playlistItems.isEmpty();
                    if (tvEmpty != null) tvEmpty.setVisibility(emptyNow ? View.VISIBLE : View.GONE);
                    if (rvPlaylist != null) rvPlaylist.setVisibility(emptyNow ? View.GONE : View.VISIBLE);
                    updateUiState();
                }
            }
        });

        if (mediaController != null) {
            adapter.setCurrentPlayingPosition(mediaController.getCurrentMediaItemIndex());
        }

        if (rvPlaylist != null) {
            rvPlaylist.setLayoutManager(new LinearLayoutManager(this));
            rvPlaylist.setAdapter(adapter);
        }

        if (btnAdd != null) {
            btnAdd.setOnClickListener(v -> {
                dialog.dismiss();
                openVideoPicker();
            });
        }

        if (btnClear != null) {
            btnClear.setOnClickListener(v -> {
                playlistItems.clear();
                if (mediaController != null) {
                    mediaController.clearMediaItems();
                }
                if (rvPlaylist != null && rvPlaylist.getAdapter() != null) {
                    rvPlaylist.getAdapter().notifyDataSetChanged();
                }
                if (tvEmpty != null) tvEmpty.setVisibility(View.VISIBLE);
                if (rvPlaylist != null) rvPlaylist.setVisibility(View.GONE);
                updateUiState();
            });
        }

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.show();
    }

    private void checkPermissions() {
        List<String> permissions = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.POST_NOTIFICATIONS);
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO)
                    != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.READ_MEDIA_VIDEO);
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.READ_EXTERNAL_STORAGE);
            }
        }

        if (!permissions.isEmpty()) {
            requestPermissionLauncher.launch(permissions.toArray(new String[0]));
        }
    }
}