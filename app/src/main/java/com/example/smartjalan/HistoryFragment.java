package com.example.smartjalan;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction; // Imported for navigation
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.List;

public class HistoryFragment extends Fragment {

    private RecyclerView recyclerView;
    private TextView tvEmpty;
    private View btnClear;
    private ChipGroup chipGroupFilter;

    private HistoryAdapter adapter;
    private List<HistoryModel> historyList;
    private List<HistoryModel> fullHistoryList;

    private FirebaseFirestore db;
    private FirebaseAuth mAuth;

    public HistoryFragment() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_history, container, false);

        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();

        recyclerView = view.findViewById(R.id.recyclerView);
        tvEmpty = view.findViewById(R.id.tvEmpty);
        btnClear = view.findViewById(R.id.btnClear);
        chipGroupFilter = view.findViewById(R.id.chipGroupFilter);

        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));

        historyList = new ArrayList<>();
        fullHistoryList = new ArrayList<>();

        // ✅ UPDATED: Pass the "OnItemClickListener" logic here
        adapter = new HistoryAdapter(getContext(), historyList, new HistoryAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(HistoryModel model) {
                handleHistoryItemClick(model);
            }
        });

        recyclerView.setAdapter(adapter);

        // Handle Chip Selection
        chipGroupFilter.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.chipAll) filterHistory("All");
            else if (checkedId == R.id.chipRelax) filterHistory("Relax");
            else if (checkedId == R.id.chipRomance) filterHistory("Romantic");
            else if (checkedId == R.id.chipView) filterHistory("View");
            else if (checkedId == R.id.chipFood) filterHistory("Food");
        });

        btnClear.setOnClickListener(v -> showClearConfirmationDialog());

        loadHistory();

        return view;
    }

    // --- NEW METHOD: Handle Navigation Logic ---
    private void handleHistoryItemClick(HistoryModel model) {
        String moodToLoad = model.getMood();

        if (moodToLoad == null || moodToLoad.isEmpty()) {
            Toast.makeText(getContext(), "Cannot load mood for this item", Toast.LENGTH_SHORT).show();
            return;
        }

        // 1. Update Firestore "currentMood"
        // This ensures NotificationFragment loads this specific mood when it opens
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            db.collection("users").document(user.getUid())
                    .update("currentMood", moodToLoad.toLowerCase()) // Ensure lowercase for DB consistency
                    .addOnSuccessListener(aVoid -> {

                        // 2. Perform Navigation after DB update is successful
                        navigateToNotificationFragment();

                    })
                    .addOnFailureListener(e -> {
                        // Even if DB fails, try to navigate (NotificationFragment has a default mood fallback)
                        navigateToNotificationFragment();
                    });
        }
    }

    private void navigateToNotificationFragment() {
        // Replace current fragment with NotificationFragment
        // Note: Ideally, if you use BottomNavigationView, you might want to switch the selected tab instead.
        // But this is the standard way to switch fragments manually:

        NotificationFragment notificationFragment = new NotificationFragment();

        FragmentTransaction transaction = getParentFragmentManager().beginTransaction();
        transaction.replace(R.id.nav_host_fragment, notificationFragment); // CHECK: Ensure R.id.frame_layout matches your MainActivity's container ID
        transaction.addToBackStack(null); // Allows user to press Back to return to History
        transaction.commit();
    }

    private void loadHistory() {
        if (mAuth.getCurrentUser() == null) return;

        db.collection("users")
                .document(mAuth.getCurrentUser().getUid())
                .collection("history")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    historyList.clear();
                    fullHistoryList.clear();

                    if (!queryDocumentSnapshots.isEmpty()) {
                        for (DocumentSnapshot doc : queryDocumentSnapshots) {
                            HistoryModel model = doc.toObject(HistoryModel.class);
                            fullHistoryList.add(model);
                            historyList.add(model);
                        }
                        adapter.notifyDataSetChanged();
                        updateEmptyState();
                    } else {
                        updateEmptyState();
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(getContext(), "Error loading history", Toast.LENGTH_SHORT).show();
                });
    }

    private void filterHistory(String mood) {
        historyList.clear();
        if (mood.equals("All")) {
            historyList.addAll(fullHistoryList);
        } else {
            for (HistoryModel item : fullHistoryList) {
                if (item.getMood() != null && item.getMood().equalsIgnoreCase(mood)) {
                    historyList.add(item);
                }
            }
        }
        adapter.notifyDataSetChanged();

        if (historyList.isEmpty() && !fullHistoryList.isEmpty()) {
            tvEmpty.setText("No places found for " + mood);
            tvEmpty.setVisibility(View.VISIBLE);
        } else {
            tvEmpty.setText("No places visited yet.\nGo explore!");
            updateEmptyState();
        }
    }

    private void updateEmptyState() {
        if (historyList.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
            btnClear.setVisibility(View.GONE);
        } else {
            tvEmpty.setVisibility(View.GONE);
            btnClear.setVisibility(View.VISIBLE);
        }
    }

    private void showClearConfirmationDialog() {
        new AlertDialog.Builder(getContext())
                .setTitle("Clear History")
                .setMessage("Are you sure you want to delete all visited places?")
                .setPositiveButton("Yes, Clear", (dialog, which) -> clearAllHistory())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void clearAllHistory() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) return;

        db.collection("users").document(user.getUid()).collection("history")
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    if (querySnapshot.isEmpty()) return;

                    WriteBatch batch = db.batch();
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        batch.delete(doc.getReference());
                    }

                    batch.commit()
                            .addOnSuccessListener(aVoid -> {
                                historyList.clear();
                                fullHistoryList.clear();
                                adapter.notifyDataSetChanged();
                                updateEmptyState();
                                Toast.makeText(getContext(), "History Cleared", Toast.LENGTH_SHORT).show();
                            })
                            .addOnFailureListener(e -> {
                                Toast.makeText(getContext(), "Failed to clear history", Toast.LENGTH_SHORT).show();
                            });
                })
                .addOnFailureListener(e -> Toast.makeText(getContext(), "Error accessing database", Toast.LENGTH_SHORT).show());
    }
}