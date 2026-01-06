package com.example.smartjalan;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup; // ✅ Import ChipGroup
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class FavoritesFragment extends Fragment {

    private RecyclerView recyclerView;
    private FavoritesAdapter adapter;
    private ProgressBar progressBar;
    private TextView tvEmptyState;
    private ChipGroup chipGroupFilter; // ✅ ChipGroup

    // We need two lists for filtering
    private List<Map<String, Object>> favoritesList;      // List shown on screen
    private List<Map<String, Object>> fullFavoritesList;  // Backup list with ALL data

    private FirebaseFirestore db;
    private FirebaseAuth mAuth;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_favorites, container, false);

        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();

        recyclerView = view.findViewById(R.id.recyclerViewFavorites);
        progressBar = view.findViewById(R.id.progressBar);
        tvEmptyState = view.findViewById(R.id.tvEmptyState);
        chipGroupFilter = view.findViewById(R.id.chipGroupFilter); // ✅ Init ChipGroup

        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));

        favoritesList = new ArrayList<>();
        fullFavoritesList = new ArrayList<>(); // ✅ Init Backup List

        adapter = new FavoritesAdapter(getContext(), favoritesList, (placeId, position) -> {
            deleteFavorite(placeId, position);
        });

        recyclerView.setAdapter(adapter);

        // ✅ Handle Chip Selection
        chipGroupFilter.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.chipAll) filterFavorites("All");
            else if (checkedId == R.id.chipRelax) filterFavorites("Relax");
            else if (checkedId == R.id.chipRomance) filterFavorites("Romantic");
            else if (checkedId == R.id.chipView) filterFavorites("View");
            else if (checkedId == R.id.chipFood) filterFavorites("Food");
        });

        loadFavorites();

        return view;
    }

    private void loadFavorites() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) return;

        progressBar.setVisibility(View.VISIBLE);

        db.collection("users").document(user.getUid()).collection("favorites")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    progressBar.setVisibility(View.GONE);
                    favoritesList.clear();
                    fullFavoritesList.clear();

                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        Map<String, Object> data = doc.getData();
                        // Store the document ID inside the map so we can delete it easily later
                        data.put("docId", doc.getId());

                        favoritesList.add(data);
                        fullFavoritesList.add(data); // ✅ Add to backup list
                    }

                    updateEmptyState();
                    adapter.notifyDataSetChanged();
                })
                .addOnFailureListener(e -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(getContext(), "Error loading favorites", Toast.LENGTH_SHORT).show();
                });
    }

    // ✅ New Filtering Method
    private void filterFavorites(String mood) {
        favoritesList.clear();

        if (mood.equals("All")) {
            favoritesList.addAll(fullFavoritesList);
        } else {
            for (Map<String, Object> item : fullFavoritesList) {
                // Ensure your favorites in Firestore actually have a "mood" field
                String itemMood = (String) item.get("mood");

                if (itemMood != null && itemMood.equalsIgnoreCase(mood)) {
                    favoritesList.add(item);
                }
            }
        }

        adapter.notifyDataSetChanged();

        // Custom empty message for filters
        if (favoritesList.isEmpty() && !fullFavoritesList.isEmpty()) {
            tvEmptyState.setText("No " + mood + " favorites found.");
            tvEmptyState.setVisibility(View.VISIBLE);
        } else {
            tvEmptyState.setText("No favorites yet.");
            updateEmptyState();
        }
    }

    private void updateEmptyState() {
        if (favoritesList.isEmpty()) {
            tvEmptyState.setVisibility(View.VISIBLE);
        } else {
            tvEmptyState.setVisibility(View.GONE);
        }
    }

    private void deleteFavorite(String placeId, int position) {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) return;

        db.collection("users").document(user.getUid())
                .collection("favorites").document(placeId)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    // 1. Remove from the DISPLAY list
                    if (position >= 0 && position < favoritesList.size()) {
                        favoritesList.remove(position);
                        adapter.notifyItemRemoved(position);
                        adapter.notifyItemRangeChanged(position, favoritesList.size());
                    }

                    // 2. Remove from the BACKUP list (so it doesn't reappear when filtering)
                    // We have to find it manually since 'position' refers to the filtered list
                    for (int i = 0; i < fullFavoritesList.size(); i++) {
                        String id = (String) fullFavoritesList.get(i).get("docId"); // Assuming name is key or docId
                        // Alternatively check name if docId isn't saved: .get("name")
                        if (id != null && id.equals(placeId)) {
                            fullFavoritesList.remove(i);
                            break;
                        }
                        // Fallback: If you saved "name" as the document ID
                        String name = (String) fullFavoritesList.get(i).get("name");
                        if (name != null && name.equals(placeId)) {
                            fullFavoritesList.remove(i);
                            break;
                        }
                    }

                    updateEmptyState();
                    Toast.makeText(getContext(), "Removed from favorites", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> Toast.makeText(getContext(), "Failed to remove", Toast.LENGTH_SHORT).show());
    }
}