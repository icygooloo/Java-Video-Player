package com.example.videoplayer;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class PlaylistAdapter extends RecyclerView.Adapter<PlaylistAdapter.ViewHolder> {

    public interface OnItemClickListener {
        void onItemClick(int position);
        void onItemRemove(int position);
    }

    private final List<VideoItem> videoList;
    private int currentPlayingPosition = -1;
    private final OnItemClickListener listener;

    public PlaylistAdapter(List<VideoItem> videoList, OnItemClickListener listener) {
        this.videoList = videoList;
        this.listener = listener;
    }

    public void setCurrentPlayingPosition(int position) {
        int previous = currentPlayingPosition;
        currentPlayingPosition = position;
        if (previous >= 0 && previous < videoList.size()) {
            notifyItemChanged(previous);
        }
        if (currentPlayingPosition >= 0 && currentPlayingPosition < videoList.size()) {
            notifyItemChanged(currentPlayingPosition);
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_playlist_video, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        VideoItem item = videoList.get(position);
        holder.tvTitle.setText(item.getTitle());
        holder.tvDuration.setText(item.getFormattedDuration());

        boolean isSelected = (position == currentPlayingPosition);
        holder.itemView.setSelected(isSelected);
        holder.ivPlayingIndicator.setVisibility(isSelected ? View.VISIBLE : View.GONE);

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onItemClick(holder.getBindingAdapterPosition());
            }
        });

        holder.btnRemove.setOnClickListener(v -> {
            if (listener != null) {
                listener.onItemRemove(holder.getBindingAdapterPosition());
            }
        });
    }

    @Override
    public int getItemCount() {
        return videoList.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle;
        TextView tvDuration;
        ImageView ivPlayingIndicator;
        ImageButton btnRemove;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tv_item_title);
            tvDuration = itemView.findViewById(R.id.tv_item_duration);
            ivPlayingIndicator = itemView.findViewById(R.id.iv_playing_indicator);
            btnRemove = itemView.findViewById(R.id.btn_remove_item);
        }
    }
}