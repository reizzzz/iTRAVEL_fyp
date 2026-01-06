package com.example.smartjalan;

import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class ItemAdapter extends RecyclerView.Adapter<ItemAdapter.ViewHolder> {

    private List<Item> itemList;
    private OnItemActionListener listener;

    public interface OnItemActionListener {
        void onCheckChanged(int position, boolean isChecked);
        void onEditClick(int position);
        void onDeleteClick(int position);
    }

    public ItemAdapter(List<Item> itemList, OnItemActionListener listener) {
        this.itemList = itemList;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_row, parent, false);
        return new ViewHolder(view, listener);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Item item = itemList.get(position);

        holder.tvName.setText(item.getName());
        holder.tvDescription.setText(item.getDescription());

        // 1. Handle Essential Icon Visibility
        // Ensure your Item class has the method isEssential()
        if (item.isEssential()) {
            holder.ivEssential.setVisibility(View.VISIBLE);
        } else {
            holder.ivEssential.setVisibility(View.GONE);
        }

        // 2. TEMPORARILY REMOVE LISTENER
        // This prevents the code below from triggering the listener while we are just setting up the view
        holder.cbDone.setOnCheckedChangeListener(null);

        // Set the state based on the data model
        holder.cbDone.setChecked(item.isChecked());

        // 3. APPLY VISUAL STYLES (Strikethrough & Dimming)
        if (item.isChecked()) {
            // Add Strikethrough
            holder.tvName.setPaintFlags(holder.tvName.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);

            // Fade out text and icon (makes it look "done")
            holder.tvName.setAlpha(0.5f);
            holder.tvDescription.setAlpha(0.5f); // Optional: fade description too
            holder.ivEssential.setAlpha(0.5f);
        } else {
            // Remove Strikethrough
            holder.tvName.setPaintFlags(holder.tvName.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));

            // Restore full opacity
            holder.tvName.setAlpha(1.0f);
            holder.tvDescription.setAlpha(1.0f);
            holder.ivEssential.setAlpha(1.0f);
        }

        // 4. RE-ATTACH LISTENER
        holder.cbDone.setOnCheckedChangeListener((buttonView, isChecked) -> {
            // This sends the click back to the Fragment to update Database
            listener.onCheckChanged(position, isChecked);
        });
    }

    @Override
    public int getItemCount() {
        return itemList.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvDescription;
        CheckBox cbDone;
        ImageButton btnEdit, btnDelete;
        ImageView ivEssential;

        public ViewHolder(@NonNull View itemView, OnItemActionListener listener) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvName);
            tvDescription = itemView.findViewById(R.id.tvDescription);
            cbDone = itemView.findViewById(R.id.cbDone);
            btnEdit = itemView.findViewById(R.id.btnEdit);
            btnDelete = itemView.findViewById(R.id.btnDelete);
            ivEssential = itemView.findViewById(R.id.ivEssential);

            // Button Click Listeners for Edit/Delete
            btnEdit.setOnClickListener(v -> {
                if (listener != null && getAdapterPosition() != RecyclerView.NO_POSITION) {
                    listener.onEditClick(getAdapterPosition());
                }
            });

            btnDelete.setOnClickListener(v -> {
                if (listener != null && getAdapterPosition() != RecyclerView.NO_POSITION) {
                    listener.onDeleteClick(getAdapterPosition());
                }
            });
        }
    }
}