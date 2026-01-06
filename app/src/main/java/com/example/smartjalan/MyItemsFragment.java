package com.example.smartjalan;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class MyItemsFragment extends Fragment {

    private RecyclerView recyclerView;
    private ItemAdapter adapter;
    private List<Item> itemList = new ArrayList<>();

    private FirebaseFirestore db;
    private FirebaseAuth mAuth;
    private CollectionReference itemsRef; // This will now point to history/{id}/items

    private TextView tvTitle;
    private FloatingActionButton fabAdd;
    private TabLayout tabLayout;

    private String currentHistoryId; // To track which trip we are looking at
    private boolean isShowingEssentials = false;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_my_items, container, false);

        recyclerView = view.findViewById(R.id.recyclerView);
        fabAdd = view.findViewById(R.id.fabAdd);
        tvTitle = view.findViewById(R.id.tvTitle);
        tabLayout = view.findViewById(R.id.tabLayout);

        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();

        adapter = new ItemAdapter(itemList, new ItemAdapter.OnItemActionListener() {
            @Override
            public void onCheckChanged(int position, boolean isChecked) {
                updateCheckStatus(position, isChecked);
            }
            @Override
            public void onEditClick(int position) {
                showEditBottomSheet(position);
            }
            @Override
            public void onDeleteClick(int position) {
                showDeleteBottomSheet(position);
            }
        });
        recyclerView.setAdapter(adapter);

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                isShowingEssentials = (tab.getPosition() == 1);
                loadItems();
            }
            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}
            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });

        fabAdd.setOnClickListener(v -> showAddBottomSheet());

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        connectToLatestTrip();
    }

    private void connectToLatestTrip() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            tvTitle.setText("Please Login");
            return;
        }

        // 1. Get the latest History Document
        db.collection("users")
                .document(user.getUid())
                .collection("history")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(1)
                .get()
                .addOnSuccessListener(snapshots -> {
                    if (!snapshots.isEmpty()) {
                        // We found the latest trip!
                        var doc = snapshots.getDocuments().get(0);
                        String historyId = doc.getId();
                        String mood = doc.getString("mood");

                        // Only reload if we switched trips
                        if (!historyId.equals(currentHistoryId)) {
                            currentHistoryId = historyId;

                            // 2. Point itemsRef to THIS specific history document
                            itemsRef = db.collection("users")
                                    .document(user.getUid())
                                    .collection("history")
                                    .document(historyId)
                                    .collection("items");

                            String moodDisplay = (mood != null) ? mood.substring(0, 1).toUpperCase() + mood.substring(1) : "Trip";
                            tvTitle.setText("Packing for " + moodDisplay);
                            fabAdd.setEnabled(true);

                            // 3. Load the items (NotificationFragment already created them)
                            loadItems();
                        }
                    } else {
                        tvTitle.setText("No active trips found");
                        fabAdd.setEnabled(false);
                        itemList.clear();
                        adapter.notifyDataSetChanged();
                    }
                });
    }

    private void loadItems() {
        if (itemsRef == null) return;

        Query query = itemsRef;
        if (isShowingEssentials) {
            query = itemsRef.whereEqualTo("essential", true);
        }

        query.get().addOnSuccessListener(snapshot -> {
            itemList.clear();
            for (QueryDocumentSnapshot doc : snapshot) {
                Item item = doc.toObject(Item.class);
                item.setId(doc.getId());
                itemList.add(item);
            }
            adapter.notifyDataSetChanged();
        });
    }

    private void updateCheckStatus(int position, boolean isChecked) {
        if (itemsRef == null) return;
        Item item = itemList.get(position);
        item.setChecked(isChecked);
        adapter.notifyItemChanged(position);
        itemsRef.document(item.getId()).update("checked", isChecked);
    }

    private void showAddBottomSheet() {
        if (itemsRef == null) return;
        final BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(requireContext());
        View view = LayoutInflater.from(getContext()).inflate(R.layout.dialog_add_edit_item, null);
        bottomSheetDialog.setContentView(view);

        TextView dialogTitle = view.findViewById(R.id.dialogTitle);
        EditText etName = view.findViewById(R.id.etName);
        EditText etDesc = view.findViewById(R.id.etDescription);
        Button btnAdd = view.findViewById(R.id.btnPositive);
        Button btnCancel = view.findViewById(R.id.btnNegative);

        if (dialogTitle != null) dialogTitle.setText(isShowingEssentials ? "Add Essential Item" : "Add Custom Item");

        btnAdd.setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            String desc = etDesc.getText().toString().trim();
            if (name.isEmpty()) return;

            // Note: Mood string here doesn't matter much as we are in a specific history doc now
            Item newItem = new Item(name, "custom", desc, isShowingEssentials);

            itemsRef.add(newItem).addOnSuccessListener(doc -> {
                newItem.setId(doc.getId());
                if (!isShowingEssentials || newItem.isEssential()) {
                    itemList.add(newItem);
                    adapter.notifyItemInserted(itemList.size() - 1);
                }
                bottomSheetDialog.dismiss();
            });
        });

        btnCancel.setOnClickListener(v -> bottomSheetDialog.dismiss());
        bottomSheetDialog.show();
    }

    private void showEditBottomSheet(int position) {
        if (itemsRef == null) return;
        Item item = itemList.get(position);
        final BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(requireContext());
        View view = LayoutInflater.from(getContext()).inflate(R.layout.dialog_add_edit_item, null);
        bottomSheetDialog.setContentView(view);

        TextView dialogTitle = view.findViewById(R.id.dialogTitle);
        EditText etName = view.findViewById(R.id.etName);
        EditText etDesc = view.findViewById(R.id.etDescription);
        Button btnUpdate = view.findViewById(R.id.btnPositive);
        Button btnCancel = view.findViewById(R.id.btnNegative);

        if (dialogTitle != null) dialogTitle.setText("Edit Item");
        etName.setText(item.getName());
        etDesc.setText(item.getDescription());
        btnUpdate.setText("Update");

        btnUpdate.setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            String desc = etDesc.getText().toString().trim();
            if (name.isEmpty()) return;

            itemsRef.document(item.getId()).update("name", name, "description", desc)
                    .addOnSuccessListener(a -> {
                        item.setName(name);
                        item.setDescription(desc);
                        adapter.notifyItemChanged(position);
                        bottomSheetDialog.dismiss();
                    });
        });
        btnCancel.setOnClickListener(v -> bottomSheetDialog.dismiss());
        bottomSheetDialog.show();
    }

    private void showDeleteBottomSheet(int position) {
        if (itemsRef == null) return;
        Item item = itemList.get(position);
        final BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(requireContext());
        View view = LayoutInflater.from(getContext()).inflate(R.layout.dialog_delete_confirmation, null);
        bottomSheetDialog.setContentView(view);

        TextView tvMessage = view.findViewById(R.id.tvMessage);
        Button btnDelete = view.findViewById(R.id.btnPositive);
        Button btnCancel = view.findViewById(R.id.btnNegative);

        tvMessage.setText("Delete " + item.getName() + "?");
        btnDelete.setText("Delete");

        btnDelete.setOnClickListener(v -> {
            itemsRef.document(item.getId()).delete().addOnSuccessListener(a -> {
                itemList.remove(position);
                adapter.notifyItemRemoved(position);
                bottomSheetDialog.dismiss();
            });
        });
        btnCancel.setOnClickListener(v -> bottomSheetDialog.dismiss());
        bottomSheetDialog.show();
    }
}