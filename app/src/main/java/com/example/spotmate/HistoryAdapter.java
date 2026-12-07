package com.example.spotmate;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.HistoryViewHolder> {

    private List<VisitHistory> historyList;

    public HistoryAdapter(List<VisitHistory> historyList) {
        this.historyList = historyList;
    }

    @NonNull
    @Override
    public HistoryViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent, int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_history_active, parent, false);

        return new HistoryViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull HistoryViewHolder holder, int position) {

        VisitHistory history = historyList.get(position);

        holder.tvPlaceName.setText(history.getPlaceName());
        holder.tvDate.setText(history.getDate());
        holder.tvReview.setText(history.getReview());
        holder.tvRemainingTime.setText(history.getRemainingTime());
    }

    @Override
    public int getItemCount() {
        return historyList.size();
    }

    public static class HistoryViewHolder extends RecyclerView.ViewHolder {

        TextView tvPlaceName;
        TextView tvDate;
        TextView tvReview;
        TextView tvRemainingTime;

        public HistoryViewHolder(@NonNull View itemView) {
            super(itemView);

            tvPlaceName = itemView.findViewById(R.id.tv_place_name);
            tvDate = itemView.findViewById(R.id.tv_date);
            tvReview = itemView.findViewById(R.id.tv_review);
            tvRemainingTime = itemView.findViewById(R.id.tv_remaining_time);
        }
    }
}