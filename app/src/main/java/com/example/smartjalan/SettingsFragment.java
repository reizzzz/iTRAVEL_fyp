package com.example.smartjalan;

import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout; // <-- Keep this
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestOptions;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class SettingsFragment extends Fragment {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private TextView tvProfileName, tvProfileEmail;
    private ImageView ivProfile, btnEditName;
    // ⭐ UPDATED: Added btnDeveloper ⭐
    private LinearLayout btnHistory, btnFavorites, btnSettings, btnDeveloper;
    private MaterialButton btnLogout;
    private ProgressDialog progressDialog;

    // ✅ YOUR API KEY
    private static final String IMGBB_API_KEY = "c96c0565cfe6b45f63c4d73f5086c672";

    public SettingsFragment() {}

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_settings, container, false);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Initialize UI Elements
        tvProfileName = view.findViewById(R.id.tvProfileName);
        tvProfileEmail = view.findViewById(R.id.tvProfileEmail);
        ivProfile = view.findViewById(R.id.ivProfile);
        btnEditName = view.findViewById(R.id.btnEditName);
        btnHistory = view.findViewById(R.id.btnHistory);
        btnFavorites = view.findViewById(R.id.btnFavorites);
        btnLogout = view.findViewById(R.id.btnLogout);
        btnSettings = view.findViewById(R.id.btnSettings);

        // ⭐ NEW INITIALIZATION: Assuming ID 'btnDeveloper' in fragment_settings.xml ⭐
        btnDeveloper = view.findViewById(R.id.btnDeveloper);

        // Setup Progress Dialog
        progressDialog = new ProgressDialog(getContext());
        progressDialog.setMessage("Updating profile...");
        progressDialog.setCancelable(false);

        loadUserProfile();

        // 1. Click Profile Image -> Pick from Gallery
        ivProfile.setOnClickListener(v -> imagePickerLauncher.launch("image/*"));

        // 2. Click Edit Icon -> Change Name
        btnEditName.setOnClickListener(v -> showEditNameDialog());

        // Navigation & Buttons
        btnHistory.setOnClickListener(v -> {
            FragmentTransaction transaction = requireActivity().getSupportFragmentManager().beginTransaction();
            transaction.replace(R.id.nav_host_fragment, new HistoryFragment());
            transaction.addToBackStack("History");
            transaction.commit();
        });

        btnFavorites.setOnClickListener(v -> {
            androidx.fragment.app.FragmentTransaction transaction = requireActivity().getSupportFragmentManager().beginTransaction();
            transaction.replace(R.id.nav_host_fragment, new FavoritesFragment());
            transaction.addToBackStack("Favorites");
            transaction.commit();
        });


        // ⭐ NEW LISTENER: About Developer ⭐
        btnDeveloper.setOnClickListener(v -> openDocument("About the Developer", "file:///android_asset/about_developer.html"));

        btnLogout.setOnClickListener(v -> performLogout());

        btnSettings.setOnClickListener(v -> navigateToProfile());

        return view;
    }

    // --- 📄 NEW METHOD: Open Document (Copied from previous context) ---
    /**
     * Launches the DocumentActivity to display the specified document from assets.
     * @param title The title for the new activity (e.g., "Privacy Policy").
     * @param url The local file path in assets (file:///android_asset/...).
     */
    private void openDocument(String title, String url) {
        if (getActivity() == null) return;

        // DocumentActivity must be created and added to AndroidManifest.xml
        Intent intent = new Intent(getActivity(), DocumentActivity.class);
        intent.putExtra("DOCUMENT_TITLE", title);
        intent.putExtra("DOCUMENT_URL", url);
        startActivity(intent);
    }
    // --- END NEW METHOD ---


    // Inside the calling Fragment (e.g., HomeFragment or DiscoverFragment)
    private void navigateToProfile() {
        Fragment profileFragment = new ProfileFragment();

        requireActivity().getSupportFragmentManager().beginTransaction()
                .replace(R.id.nav_host_fragment, profileFragment)
                .addToBackStack("Profile")
                .setTransition(FragmentTransaction.TRANSIT_FRAGMENT_OPEN)
                .commit();
    }

    // --- LOADER ---
    private void loadUserProfile() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            tvProfileEmail.setText(user.getEmail());
            db.collection("users").document(user.getUid()).get()
                    .addOnSuccessListener(documentSnapshot -> {
                        if (documentSnapshot.exists()) {
                            // Load Name
                            String name = documentSnapshot.getString("name");
                            tvProfileName.setText((name != null && !name.isEmpty()) ? name : "Traveler");

                            // Load Image with Glide
                            String imgUrl = documentSnapshot.getString("profileImage");
                            if (imgUrl != null && !imgUrl.isEmpty()) {
                                Glide.with(this)
                                        .load(imgUrl)
                                        .apply(RequestOptions.circleCropTransform())
                                        .placeholder(R.drawable.round_white_bg) // Ensure you have a placeholder
                                        .into(ivProfile);
                            }
                        }
                    });
        }
    }

    // --- IMAGE PICKER ---
    private final ActivityResultLauncher<String> imagePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    ivProfile.setImageURI(uri); // Show preview locally immediately
                    uploadImageToImgBB(uri);
                }
            }
    );

    // --- IMGBB UPLOAD (FIXED) ---
    private void uploadImageToImgBB(Uri imageUri) {
        progressDialog.show();

        try {
            InputStream imageStream = requireContext().getContentResolver().openInputStream(imageUri);
            Bitmap originalBitmap = BitmapFactory.decodeStream(imageStream);

            if (originalBitmap == null) {
                progressDialog.dismiss();
                return;
            }

            Bitmap resizedBitmap = Bitmap.createScaledBitmap(originalBitmap, 800, 800, true);

            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            resizedBitmap.compress(Bitmap.CompressFormat.JPEG, 90, byteArrayOutputStream);
            byte[] byteArray = byteArrayOutputStream.toByteArray();
            String encodedImage = Base64.encodeToString(byteArray, Base64.DEFAULT);

            OkHttpClient client = new OkHttpClient();
            RequestBody formBody = new FormBody.Builder().add("image", encodedImage).build();
            Request request = new Request.Builder()
                    .url("https://api.imgbb.com/1/upload?key=" + IMGBB_API_KEY)
                    .post(formBody)
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    if (getActivity() != null) {
                        getActivity().runOnUiThread(() -> {
                            progressDialog.dismiss();
                            Toast.makeText(getContext(), "Upload Failed", Toast.LENGTH_SHORT).show();
                        });
                    }
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    if (response.isSuccessful() && response.body() != null) {
                        try {
                            String jsonResponse = response.body().string();
                            JSONObject jsonObject = new JSONObject(jsonResponse);

                            if (jsonObject.getBoolean("success")) {
                                String imageUrl = jsonObject.getJSONObject("data").getString("display_url");

                                // Update Firestore
                                updateFirestoreField("profileImage", imageUrl);
                            }
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    } else {
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(() -> progressDialog.dismiss());
                        }
                    }
                }
            });

        } catch (Exception e) {
            progressDialog.dismiss();
            e.printStackTrace();
        }
    }

    // --- NAME EDIT DIALOG ---
    private void showEditNameDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("Update Name");

        final EditText input = new EditText(getContext());
        input.setText(tvProfileName.getText().toString());
        input.setPadding(50, 20, 50, 20);
        builder.setView(input);

        builder.setPositiveButton("Save", (dialog, which) -> {
            String newName = input.getText().toString().trim();
            if (!newName.isEmpty()) {
                tvProfileName.setText(newName);
                updateFirestoreField("name", newName);
            }
        });
        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());
        builder.show();
    }

    // --- FIRESTORE UPDATE HELPER (FIXED) ---
    private void updateFirestoreField(String field, String value) {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            Map<String, Object> data = new HashMap<>();
            data.put(field, value);

            db.collection("users").document(user.getUid())
                    .set(data, SetOptions.merge())
                    .addOnSuccessListener(aVoid -> {
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(() -> {
                                if (progressDialog.isShowing()) progressDialog.dismiss();
                                Toast.makeText(getContext(), "Profile Updated!", Toast.LENGTH_SHORT).show();
                            });
                        }
                    })
                    .addOnFailureListener(e -> {
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(() -> {
                                if (progressDialog.isShowing()) progressDialog.dismiss();
                                Toast.makeText(getContext(), "Update Failed", Toast.LENGTH_SHORT).show();
                            });
                        }
                    });
        }
    }

    private void performLogout() {
        mAuth.signOut();
        Intent intent = new Intent(getActivity(), LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        if (getActivity() != null) getActivity().finish();
    }
}