package com.example.smartjalan;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.List;
import java.util.Map;

public class FavoritesAdapter extends RecyclerView.Adapter<FavoritesAdapter.ViewHolder> {

    private Context context;
    private List<Map<String, Object>> list;
    private OnDeleteClickListener deleteListener;

    public interface OnDeleteClickListener {
        void onDeleteClick(String placeId, int position);
    }

    public FavoritesAdapter(Context context, List<Map<String, Object>> list, OnDeleteClickListener deleteListener) {
        this.context = context;
        this.list = list;
        this.deleteListener = deleteListener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_favorite_row, parent, false); // Ensure XML name matches
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Map<String, Object> item = list.get(position);

        String name = (String) item.get("name");
        String desc = (String) item.get("description");
        String imageUrl = (String) item.get("imageUrl");

        // ✅ Retrieve Mood
        String mood = (String) item.get("mood");

        holder.tvName.setText(name);
        holder.tvDesc.setText(desc);

        // ✅ Bind Mood Data
        if (mood != null && !mood.isEmpty()) {
            // Capitalize first letter (e.g., "relax" -> "Relax")
            String formattedMood = mood.substring(0, 1).toUpperCase() + mood.substring(1);
            holder.tvMood.setText(formattedMood);
            holder.tvMood.setVisibility(View.VISIBLE);
        } else {
            // Hide if no mood is saved
            holder.tvMood.setVisibility(View.GONE);
        }

        if (imageUrl != null && !imageUrl.isEmpty()) {
            Glide.with(context).load(imageUrl).centerCrop().placeholder(R.drawable.placeholder_image).into(holder.ivPlace);
        }

        // Handle Delete
        holder.btnDelete.setOnClickListener(v -> {
            // Prefer using "docId" if you saved it, otherwise fallback to "name"
            String docId = (String) item.get("docId");
            if (docId == null) docId = name;

            deleteListener.onDeleteClick(docId, holder.getAdapterPosition());
        });
    }

    @Override
    public int getItemCount() {
        return list.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvDesc, tvMood; // ✅ Declare tvMood
        ImageView ivPlace;
        ImageButton btnDelete;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvName);
            tvDesc = itemView.findViewById(R.id.tvDesc);
            tvMood = itemView.findViewById(R.id.tvMood); // ✅ Find tvMood
            ivPlace = itemView.findViewById(R.id.ivPlace);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }
    }
}