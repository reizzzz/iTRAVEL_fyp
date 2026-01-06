package com.example.smartjalan;

import android.content.Context;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.ViewHolder> {

    private Context context;
    private List<HistoryModel> list;

    // 1. Add Listener Variable
    private OnItemClickListener listener;

    // 2. Define Interface
    public interface OnItemClickListener {
        void onItemClick(HistoryModel model);
    }

    // 3. Update Constructor to accept Listener
    public HistoryAdapter(Context context, List<HistoryModel> list, OnItemClickListener listener) {
        this.context = context;
        this.list = list;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_history, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        HistoryModel item = list.get(position);

        // Set Name
        holder.tvName.setText(item.getPlaceName());

        // Set Mood
        if (item.getMood() != null && !item.getMood().isEmpty()) {
            String formattedMood = item.getMood().substring(0, 1).toUpperCase() + item.getMood().substring(1);
            holder.tvMood.setText(formattedMood);
            holder.tvMood.setVisibility(View.VISIBLE);
        } else {
            holder.tvMood.setVisibility(View.GONE);
        }

        // Set Date
        try {
            Calendar calendar = Calendar.getInstance(Locale.getDefault());
            calendar.setTimeInMillis(item.getTimestamp());
            String date = DateFormat.format("dd MMM yyyy, hh:mm a", calendar).toString();
            holder.tvDate.setText("Visited: " + date);
        } catch (Exception e) {
            holder.tvDate.setText("Date unavailable");
        }

        // Load Image
        if (item.getImageUrl() != null && !item.getImageUrl().isEmpty()) {
            Glide.with(context)
                    .load(item.getImageUrl())
                    .centerCrop()
                    .placeholder(R.drawable.round_white_bg)
                    .into(holder.imgPlace);
        }

        // 4. Handle Click Event
        // Triggers the listener defined in HistoryFragment
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onItemClick(item);
            }
        });
    }

    @Override
    public int getItemCount() {
        return list.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvDate, tvMood;
        ImageView imgPlace;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvPlaceName);
            tvDate = itemView.findViewById(R.id.tvDate);
            tvMood = itemView.findViewById(R.id.tvMood);
            imgPlace = itemView.findViewById(R.id.imgPlace);
        }
    }
}