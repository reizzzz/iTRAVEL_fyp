package com.example.smartjalan;

import android.app.ProgressDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestOptions;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class DiscoverFragment extends Fragment {

    // UI References
    private LinearLayout weatherContainer;
    private TextView tvGreeting, tvSelectedMoodLabel;
    private LinearLayout btnRelax, btnRomance, btnEnjoy, btnFoodies;
    private Button btnExplore;
    private ImageView ivProfile;
    private boolean savedWeather = false;

    // Recommendation Card UI
    private ImageView imgRec;
    private TextView tvRecTitle, tvRecDesc, tvRecLocation, tvRecMood;

    // State
    private String currentSelectedMood = null;

    // Firebase
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private DatabaseReference rtdb;

    // ImgBB Config (SAME KEY AS SETTINGS)
    private static final String IMGBB_API_KEY = "c96c0565cfe6b45f63c4d73f5086c672";

    // Image Picker Launcher
    private final ActivityResultLauncher<String> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    ivProfile.setImageURI(uri); // Immediate preview
                    uploadImageToImgBB(uri);
                }
            }
    );

    // Helper Class for Recommendation
    private static class RecommendationItem {
        String name, description, imageUrl, mood;

        RecommendationItem(String name, String description, String imageUrl, String mood) {
            this.name = name;
            this.description = description;
            this.imageUrl = imageUrl;
            this.mood = mood;
        }
    }

    public DiscoverFragment() {
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_discover, container, false);

        // Init Firebase
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        rtdb = FirebaseDatabase.getInstance("https://smartjalan-c0e1e-default-rtdb.asia-southeast1.firebasedatabase.app").getReference("places");

        // Init UI
        tvGreeting = view.findViewById(R.id.tvGreeting);
        weatherContainer = view.findViewById(R.id.weather_container);
        ivProfile = view.findViewById(R.id.ivProfile);

        // Mood UI
        btnRelax = view.findViewById(R.id.btnRelax);
        btnRomance = view.findViewById(R.id.btnRomance);
        btnEnjoy = view.findViewById(R.id.btnEnjoy);
        btnFoodies = view.findViewById(R.id.btnFoodies);
        tvSelectedMoodLabel = view.findViewById(R.id.tvSelectedMoodLabel);
        btnExplore = view.findViewById(R.id.btnExplore);

        // Rec Card UI
        imgRec = view.findViewById(R.id.imgRec);
        tvRecTitle = view.findViewById(R.id.tvRecTitle);
        tvRecDesc = view.findViewById(R.id.tvRecDesc);
        tvRecLocation = view.findViewById(R.id.tvRecLocation);
        tvRecMood = view.findViewById(R.id.tvRecMood);

        // --- LISTENERS ---

        // Profile Click Listener
        ivProfile.setOnClickListener(v -> pickImageLauncher.launch("image/*"));

        // Mood Click Listeners
        btnRelax.setOnClickListener(v -> selectMood("relax", btnRelax));
        btnRomance.setOnClickListener(v -> selectMood("romantic", btnRomance));
        btnEnjoy.setOnClickListener(v -> selectMood("view", btnEnjoy));
        btnFoodies.setOnClickListener(v -> selectMood("food", btnFoodies));

        // Explore Button
        btnExplore.setOnClickListener(v -> {
            if (currentSelectedMood != null) {
                BottomNavigationView bottomNav = requireActivity().findViewById(R.id.bottom_navigation);
                if (bottomNav != null) bottomNav.setSelectedItemId(R.id.menu_notification);
            } else {
                Toast.makeText(getContext(), "Please select a mood first!", Toast.LENGTH_SHORT).show();
            }
        });

        // Load Data
        loadUserInfo();
        loadSavedMoodState();
        loadRandomRecommendation();
        fetchWeather("Arau, Perlis", 6.4329, 100.2755);
        fetchWeather("Alor Setar, Kedah", 6.1210, 100.3600);

        ViewCompat.setOnApplyWindowInsetsListener(view.findViewById(R.id.scroll_view), (v, insets) -> {
            int bottomInset = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), bottomInset + 120);
            return insets;
        });

        return view;
    }

    // ✅ ROBUST LOAD USER INFO
    private void loadUserInfo() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            db.collection("users").document(user.getUid()).get()
                    .addOnSuccessListener(documentSnapshot -> {
                        if (documentSnapshot.exists()) {
                            // Load Name
                            String name = documentSnapshot.getString("name");
                            tvGreeting.setText("Hello, " + ((name != null && !name.isEmpty()) ? name : "Traveler") + "!");

                            // Load Image with Glide
                            String imgUrl = documentSnapshot.getString("profileImage");
                            if (imgUrl != null && !imgUrl.isEmpty()) {
                                if (getContext() != null) {
                                    Glide.with(this)
                                            .load(imgUrl)
                                            .apply(RequestOptions.circleCropTransform())
                                            .placeholder(R.drawable.round_white_bg) // Placeholder
                                            .into(ivProfile);
                                }
                            }
                        }
                    });
        }
    }

    // ✅ FIXED UPLOAD LOGIC (Matches SettingsFragment)
    // ------------------------------------------------------------------------
    // COPY THIS METHOD INTO DiscoverFragment.java
    // ------------------------------------------------------------------------
// ------------------------------------------------------------------------
    // REPLACE your existing uploadImageToImgBB in DiscoverFragment.java
    // ------------------------------------------------------------------------
    private void uploadImageToImgBB(Uri imageUri) {
        // Create the ProgressDialog locally
        ProgressDialog pd = new ProgressDialog(getContext());
        pd.setMessage("Uploading...");
        pd.setCancelable(false);
        pd.show();

        try {
            InputStream imageStream = requireContext().getContentResolver().openInputStream(imageUri);
            Bitmap originalBitmap = BitmapFactory.decodeStream(imageStream);

            if (originalBitmap == null) {
                pd.dismiss();
                return;
            }

            // Resize
            Bitmap resizedBitmap = Bitmap.createScaledBitmap(originalBitmap, 800, 800, true);

            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            resizedBitmap.compress(Bitmap.CompressFormat.JPEG, 90, byteArrayOutputStream);
            byte[] byteArray = byteArrayOutputStream.toByteArray();
            String encodedImage = Base64.encodeToString(byteArray, Base64.DEFAULT);

            // Upload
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
                            pd.dismiss();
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

                                // ✅ FIXED LINE: Pass 'pd' here so the method matches the signature
                                saveProfileImageToFirestore(imageUrl, pd);

                                // Update UI immediately
                                if (getActivity() != null) {
                                    getActivity().runOnUiThread(() -> {
                                        Glide.with(DiscoverFragment.this)
                                                .load(imageUrl)
                                                .apply(RequestOptions.circleCropTransform())
                                                .into(ivProfile);
                                    });
                                }
                            }
                        } catch (Exception e) {
                            e.printStackTrace();
                            if (getActivity() != null) getActivity().runOnUiThread(pd::dismiss);
                        }
                    } else {
                        if (getActivity() != null) getActivity().runOnUiThread(pd::dismiss);
                    }
                }
            });

        } catch (Exception e) {
            pd.dismiss();
            e.printStackTrace();
        }
    }

    private void saveProfileImageToFirestore(String url, ProgressDialog pd) {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            Map<String, Object> data = new HashMap<>();
            data.put("profileImage", url);

            db.collection("users").document(user.getUid())
                    .set(data, SetOptions.merge())
                    .addOnSuccessListener(aVoid -> {
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(() -> {
                                pd.dismiss(); // Dismisses the dialog passed from uploadImageToImgBB
                                Toast.makeText(getContext(), "Updated!", Toast.LENGTH_SHORT).show();
                            });
                        }
                    })
                    .addOnFailureListener(e -> {
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(pd::dismiss);
                        }
                    });
        } else {
            if (getActivity() != null) getActivity().runOnUiThread(pd::dismiss);
        }
    }

    // --- EXISTING HELPER METHODS ---
    private void selectMood(String mood, LinearLayout selectedView) {
        currentSelectedMood = mood;
        updateVisuals(mood, selectedView);
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            Map<String, Object> data = new HashMap<>();
            data.put("currentMood", mood);
            data.put("lastUpdated", System.currentTimeMillis());
            db.collection("users").document(user.getUid()).set(data, SetOptions.merge());
        }
        if (getContext() != null) {
            SharedPreferences prefs = requireContext().getSharedPreferences("SmartJalanPrefs", Context.MODE_PRIVATE);
            prefs.edit().putString("selectedMood", mood).apply();
        }
    }

    private void loadSavedMoodState() {
        if (getContext() != null) {
            SharedPreferences prefs = requireContext().getSharedPreferences("SmartJalanPrefs", Context.MODE_PRIVATE);
            String localMood = prefs.getString("selectedMood", null);
            if (localMood != null) restoreVisualsFromString(localMood);
        }
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            db.collection("users").document(user.getUid()).get().addOnSuccessListener(doc -> {
                if (doc.exists() && doc.contains("currentMood")) {
                    String cloudMood = doc.getString("currentMood");
                    if (cloudMood != null) {
                        currentSelectedMood = cloudMood;
                        restoreVisualsFromString(cloudMood);
                    }
                }
            });
        }
    }

    private void restoreVisualsFromString(String mood) {
        switch (mood) {
            case "relax":
                updateVisuals("relax", btnRelax);
                break;
            case "romantic":
                updateVisuals("romantic", btnRomance);
                break;
            case "view":
                updateVisuals("view", btnEnjoy);
                break;
            case "food":
                updateVisuals("food", btnFoodies);
                break;
        }
    }

    private void updateVisuals(String mood, LinearLayout selectedView) {
        String displayMood = mood.substring(0, 1).toUpperCase() + mood.substring(1);
        tvSelectedMoodLabel.setText("Selected: " + displayMood);
        btnExplore.setEnabled(true);
        btnRelax.setAlpha(0.4f);
        btnRomance.setAlpha(0.4f);
        btnEnjoy.setAlpha(0.4f);
        btnFoodies.setAlpha(0.4f);
        if (selectedView != null) selectedView.setAlpha(1.0f);
    }

    private void loadRandomRecommendation() {
        rtdb.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists()) return;
                List<RecommendationItem> allPlaces = new ArrayList<>();
                for (DataSnapshot moodSnap : snapshot.getChildren()) {
                    String moodKey = moodSnap.getKey();
                    for (DataSnapshot weatherSnap : moodSnap.getChildren()) {
                        for (DataSnapshot placeSnap : weatherSnap.getChildren()) {
                            String name = placeSnap.child("name").getValue(String.class);
                            String desc = placeSnap.child("description").getValue(String.class);
                            String img = placeSnap.hasChild("image") ? placeSnap.child("image").getValue(String.class) : placeSnap.child("imageUrl").getValue(String.class);
                            if (name != null)
                                allPlaces.add(new RecommendationItem(name, desc, img, moodKey));
                        }
                    }
                }
                if (!allPlaces.isEmpty()) {
                    RecommendationItem randomPlace = allPlaces.get(new Random().nextInt(allPlaces.size()));
                    tvRecTitle.setText(randomPlace.name);
                    tvRecDesc.setText(randomPlace.description);
                    if (randomPlace.mood != null)
                        tvRecMood.setText(randomPlace.mood.substring(0, 1).toUpperCase() + randomPlace.mood.substring(1));
                    if (randomPlace.imageUrl != null && !randomPlace.imageUrl.isEmpty()) {
                        imgRec.setImageTintList(null);
                        Glide.with(DiscoverFragment.this).load(randomPlace.imageUrl).centerCrop().placeholder(R.drawable.round_white_bg).into(imgRec);
                    }
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
            }
        });
    }

    // ------------------------------------------------------------------------
    // REPLACE THE BOTTOM PART OF YOUR FILE WITH THESE UPDATED METHODS
    // ------------------------------------------------------------------------

    private void fetchWeather(String placeName, double lat, double lon) {
        new Thread(() -> {
            try {
                // Live API Call
                URL url = new URL("https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon + "&current_weather=true");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) response.append(line);

                JSONObject json = new JSONObject(response.toString());
                JSONObject current = json.getJSONObject("current_weather");

                double temp = current.getDouble("temperature");
                int code = current.getInt("weathercode"); // This is the WMO code

                // ✅ 1. Determine "sunny" or "rainy" based strictly on the code
                String weatherCondition = mapWeatherType(code);

                // UI Text
                String displayText = placeName + "\n" + getWeatherEmoji(code) + "  " + getWeatherDescription(code) + "\n🌡️ " + temp + "°C";

                // ✅ 2. Save only "sunny" or "rainy" to SharedPreferences
                if (!savedWeather) {
                    savedWeather = true;
                    if (getContext() != null) {
                        SharedPreferences prefs = requireContext().getSharedPreferences("SmartJalanPrefs", Context.MODE_PRIVATE);
                        prefs.edit().putString("currentWeather", weatherCondition).apply();
                    }
                }

                new Handler(Looper.getMainLooper()).post(() -> addWeatherBox(displayText));

            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    private void addWeatherBox(String text) {
        Context ctx = getContext();
        if (ctx == null || weatherContainer == null) return;
        TextView box = new TextView(ctx);
        box.setText(text);
        box.setBackgroundResource(R.drawable.weather_box_bg);
        box.setTextColor(0xFF333333);
        box.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        box.setPadding(32, 24, 32, 24);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 8, 0, 8);
        box.setLayoutParams(params);
        weatherContainer.addView(box);
    }

    // ✅ UPDATED: Strict logic for Sunny vs Rainy
    private String mapWeatherType(int code) {
        // WMO Codes:
        // 0 = Clear sky
        // 1, 2, 3 = Mainly clear, partly cloudy, and overcast
        // 45, 48 = Fog
        // Everything else (51+) is Drizzle, Rain, Snow, Thunderstorm

        if (code <= 3 || code == 45 || code == 48) {
            return "sunny"; // Treat Clear, Cloudy, or Foggy as "Sunny" logic
        } else {
            return "rainy"; // Treat everything else as "Rainy" logic
        }
    }

    // ✅ UPDATED: Better descriptions
    private String getWeatherDescription(int code) {
        if (code == 0) return "Clear Sky";
        if (code >= 1 && code <= 3) return "Cloudy";
        if (code == 45 || code == 48) return "Foggy";
        if (code >= 51 && code <= 67) return "Raining";
        if (code >= 80 && code <= 82) return "Showers";
        if (code >= 95) return "Thunderstorm";
        return "Rainy";
    }

    // ✅ UPDATED: Accurate Emojis
    private String getWeatherEmoji(int code) {
        if (code == 0) return "☀️";
        if (code >= 1 && code <= 3) return "☁️";
        if (code >= 51) return "🌧️"; // Rain/Storm
        return "⛅";
    }
}