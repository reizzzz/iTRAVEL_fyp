package com.example.smartjalan;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
// ... (omitted imports for brevity)
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.cardview.widget.CardView;
import androidx.core.app.ActivityCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.bumptech.glide.Glide;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.CameraPosition;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.firestore.FirebaseFirestore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class NotificationFragment extends Fragment implements OnMapReadyCallback {

    private static final String TAG = "NotificationFragment";
    // NOTE: Replace this with your actual API key
    private static final String GOOGLE_MAPS_DIRECTIONS_API_KEY = "AIzaSyA_NGi5m43BrBClpfZEUJnZVBTPQBMSYow";

    private String lastLoadedMood = "";

    private GoogleMap mMap;
    private FusedLocationProviderClient fusedLocationClient;
    private LatLng userLocation;
    private LinearLayout placesContainer;
    private TextView tvMoodTitle;
    private ImageButton btnGoNavigation;
    private ImageButton btnExitNavigation;

    private BottomSheetBehavior<View> bottomSheetBehavior;
    private View selectedPlaceView = null;

    private DatabaseReference databaseRef;

    private FirebaseFirestore firestoreDb;
    private FirebaseAuth mAuth;

    private List<String> userFavorites = new ArrayList<>();
    private List<String> visitedPlaces = new ArrayList<>();

    private Polyline currentRoutePolyline;
    private ImageButton btnZoomIn, btnZoomOut, btnRecenter;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Navigation State and Location Callbacks for live tracking
    private boolean isNavigating = false;
    private LocationRequest locationRequest;
    private LocationCallback locationCallback;
    private LatLng destinationLatLng;

    private String detectedWeather = "sunny";
    private String detectedCity = "Arau";

    public static class Place {
        public final String name;
        public final String description;
        public final String imageUrl;
        public final double latitude;
        public final double longitude;
        public double distance;

        public Place(String name, String description, String imageUrl, double latitude, double longitude) {
            this.name = name;
            this.description = description;
            this.imageUrl = imageUrl;
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    public NotificationFragment() {}

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_notification, container, false);

        firestoreDb = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();

        placesContainer = view.findViewById(R.id.places_container);

        View bottomSheet = view.findViewById(R.id.bottom_sheet);
        bottomSheetBehavior = BottomSheetBehavior.from(bottomSheet);

        btnZoomIn = view.findViewById(R.id.btn_zoom_in);
        btnZoomOut = view.findViewById(R.id.btn_zoom_out);
        btnRecenter = view.findViewById(R.id.btn_recenter);
        btnGoNavigation = view.findViewById(R.id.btn_go_navigation);
        btnExitNavigation = view.findViewById(R.id.btn_exit_navigation);
        tvMoodTitle = view.findViewById(R.id.section_info_title);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireContext());

        createLocationRequest();
        createLocationCallback();

        databaseRef = FirebaseDatabase.getInstance(
                "https://smartjalan-c0e1e-default-rtdb.asia-southeast1.firebasedatabase.app"
        ).getReference("places");

        SupportMapFragment mapFragment =
                (SupportMapFragment) getChildFragmentManager().findFragmentById(R.id.map);
        if (mapFragment != null) mapFragment.getMapAsync(this);

        setupMapControls();
        setupNavigationGoButton();

        // Initial UI state: Only map controls should be visible
        updateUIControlVisibility(false, false);

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        // Trigger a full fetch every time the fragment becomes visible to get the latest mood from Firebase.
        fetchPlacesFromFirebase();
    }

    private void setupMapControls() {
        if (btnZoomIn != null) btnZoomIn.setOnClickListener(v -> {
            if (mMap != null) mMap.animateCamera(CameraUpdateFactory.zoomIn());
        });
        if (btnZoomOut != null) btnZoomOut.setOnClickListener(v -> {
            if (mMap != null) mMap.animateCamera(CameraUpdateFactory.zoomOut());
        });

        // Recenter Button: Stops navigation if active, then snaps back to standard view.
        if (btnRecenter != null) btnRecenter.setOnClickListener(v -> {
            if (mMap != null && userLocation != null) {
                if (isNavigating) {
                    stopLiveNavigation();
                }
                // Standard view: no tilt, moderate zoom
                mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(userLocation, 15f));
            } else {
                enableUserLocation();
            }
        });
    }

    private void setupNavigationGoButton() {
        // Go Button: Starts live navigation
        btnGoNavigation.setOnClickListener(v -> {
            if (userLocation != null && destinationLatLng != null) {
                // IMPORTANT: Stop any previous navigation before starting new one
                stopLiveNavigation();
                startLiveNavigation();
            } else {
                Toast.makeText(getContext(), "Cannot start navigation. Route or location is missing.", Toast.LENGTH_SHORT).show();
            }
        });

        // Exit Button: Stops live navigation
        btnExitNavigation.setOnClickListener(v -> {
            stopLiveNavigation();
            Toast.makeText(getContext(), "Navigation stopped.", Toast.LENGTH_SHORT).show();
            // After stopping, re-center map to the user's current location with standard view
            if (mMap != null && userLocation != null) {
                mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(userLocation, 15f));
            }
        });
    }

    /**
     * Helper to manage visibility of map control buttons based on navigation state.
     * Recenter/Zoom buttons are now ALWAYS visible unless they conflict with EXIT/GO buttons.
     */
    private void updateUIControlVisibility(boolean isRouteVisible, boolean isNavigatingNow) {
        // GO button: Visible only after a route is drawn AND we are not navigating
        btnGoNavigation.setVisibility(isRouteVisible && !isNavigatingNow ? View.VISIBLE : View.GONE);

        // EXIT button: Visible only when navigating (takes the place of Recenter)
        btnExitNavigation.setVisibility(isNavigatingNow ? View.VISIBLE : View.GONE);

        // Recenter button: Hidden when navigating (replaced by EXIT button), visible otherwise
        btnRecenter.setVisibility(isNavigatingNow ? View.GONE : View.VISIBLE);

        // Zoom controls (btnZoomIn, btnZoomOut) are no longer managed here to keep them always visible.
        // They will remain visible based on their default XML settings.
    }

    private void createLocationRequest() {
        // High priority for fast, accurate updates during navigation
        locationRequest = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000)
                .setMinUpdateIntervalMillis(1000)
                .build();
    }

    private void createLocationCallback() {
        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult locationResult) {
                super.onLocationResult(locationResult);

                if (mMap == null || !isNavigating) return;

                Location location = locationResult.getLastLocation();
                if (location != null) {
                    userLocation = new LatLng(location.getLatitude(), location.getLongitude());

                    // Navigation View Parameters (Recenter/Tilt functionality)
                    float zoomLevel = 18.0f;
                    float tiltAngle = 55.0f;
                    float bearingAngle = location.getBearing();

                    CameraPosition cameraPosition = new CameraPosition.Builder()
                            .target(userLocation)
                            .zoom(zoomLevel)
                            .tilt(tiltAngle)
                            .bearing(bearingAngle)
                            .build();

                    // Smooth animation to the new position
                    mMap.animateCamera(CameraUpdateFactory.newCameraPosition(cameraPosition));

                    // Check if destination is reached
                    if (destinationLatLng != null) {
                        float[] results = new float[1];
                        Location.distanceBetween(userLocation.latitude, userLocation.longitude, destinationLatLng.latitude, destinationLatLng.longitude, results);
                        if (results[0] < 50) {
                            Toast.makeText(getContext(), "You have arrived at your destination!", Toast.LENGTH_LONG).show();
                            stopLiveNavigation();
                        }
                    }
                }
            }
        };
    }

    @SuppressLint("MissingPermission")
    private void startLiveNavigation() {
        if (ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            enableUserLocation();
            return;
        }

        isNavigating = true;

        fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper());

        // Initial camera setting for navigation mode
        CameraPosition initialNavPosition = new CameraPosition.Builder()
                .target(userLocation)
                .zoom(18.0f)
                .tilt(55.0f) // <-- Tilt camera when navigation starts
                .build();

        mMap.animateCamera(CameraUpdateFactory.newCameraPosition(initialNavPosition), 1500, null);

        // Update UI state: HIDE GO, SHOW EXIT. Recenter is hidden. Zoom controls remain visible.
        updateUIControlVisibility(true, true);
    }

    private void stopLiveNavigation() {
        if (isNavigating) {
            isNavigating = false;
            fusedLocationClient.removeLocationUpdates(locationCallback);

            // Reset map camera to a standard, non-tilted view
            if (userLocation != null) {
                CameraPosition standardPosition = new CameraPosition.Builder()
                        .target(userLocation)
                        .zoom(15.0f)
                        .tilt(0.0f)
                        .bearing(0.0f)
                        .build();
                mMap.animateCamera(CameraUpdateFactory.newCameraPosition(standardPosition));
            }
        }

        // Update UI state: HIDE EXIT, SHOW RECENTER.
        updateUIControlVisibility(false, false);
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;
        enableUserLocation();
    }

    @Override
    public void onPause() {
        super.onPause();
        stopLiveNavigation();
    }

    @SuppressLint("MissingPermission")
    private void enableUserLocation() {
        if (ActivityCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
                ActivityCompat.checkSelfPermission(requireContext(),
                        Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            }, 1001);
            return;
        }

        mMap.setMyLocationEnabled(true);
        mMap.getUiSettings().setMyLocationButtonEnabled(false);

        fusedLocationClient.getLastLocation().addOnSuccessListener(location -> {
            if (location != null) {
                userLocation = new LatLng(location.getLatitude(), location.getLongitude());
                mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(userLocation, 12f));
                detectLocationAndWeather(location);
            } else {
                userLocation = new LatLng(6.4329, 100.2755);
                mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(userLocation, 10f));
                fetchPlacesFromFirebase();
            }
        });
    }

    private void detectLocationAndWeather(Location location) {
        Geocoder geocoder = new Geocoder(requireContext(), Locale.getDefault());
        try {
            List<Address> addresses = geocoder.getFromLocation(location.getLatitude(), location.getLongitude(), 1);
            if (addresses != null && !addresses.isEmpty()) {
                Address address = addresses.get(0);
                String state = address.getAdminArea();

                if (state != null) {
                    if (state.contains("Perlis")) {
                        detectedCity = "Arau";
                    } else if (state.contains("Kedah")) {
                        detectedCity = "Alor Setar";
                    } else {
                        detectedCity = "Arau";
                    }
                    Toast.makeText(requireContext(), "Detected: " + detectedCity, Toast.LENGTH_SHORT).show();
                    fetchRealTimeWeather(detectedCity);
                }
            } else {
                fetchPlacesFromFirebase();
            }
        } catch (IOException e) {
            e.printStackTrace();
            fetchPlacesFromFirebase();
        }
    }

    // ✅ UPDATED: Do NOT overwrite the weather here.
    // We trust that DiscoverFragment already saved the correct Live Weather to SharedPreferences.
    private void fetchRealTimeWeather(String city) {
        // Just proceed to load places.
        // We do NOT set 'detectedWeather' manually here, nor do we edit SharedPreferences.
        fetchPlacesFromFirebase();
    }

    private void fetchPlacesFromFirebase() {
        Context ctx = getContext();
        if (ctx == null) return;

        FirebaseUser user = mAuth.getCurrentUser();
        final String defaultMood = "relax";

        // ALWAYS clear the local visited list when reloading data.
        // This ensures all cards start as White (new data) every time you re-enter the screen.
        visitedPlaces.clear();

        if (user != null) {
            // Step 1: Fetch Favorites
            firestoreDb.collection("users").document(user.getUid()).collection("favorites")
                    .get()
                    .addOnSuccessListener(favSnapshots -> {
                        userFavorites.clear();
                        for (com.google.firebase.firestore.DocumentSnapshot doc : favSnapshots.getDocuments()) {
                            userFavorites.add(doc.getId());
                        }

                        // MODIFIED: Skip downloading history.
                        // Go straight to loading the mood/places so cards remain White
                        // until the user clicks "Navigate" in THIS session.
                        fetchCurrentMoodAndLoadPlaces(ctx, user.getUid());
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Failed to load favorites.", e);
                        // Even if favorites fail, proceed to load places
                        fetchCurrentMoodAndLoadPlaces(ctx, user.getUid());
                    });
        } else {
            // No user logged in
            userFavorites.clear();
            loadRealtimePlaces(ctx, defaultMood);
        }
    }

    /**
     * Helper method to fetch the current mood from Firestore and then load the places.
     */
    private void fetchCurrentMoodAndLoadPlaces(Context ctx, String userId) {
        final String defaultMood = "relax";

        firestoreDb.collection("users").document(userId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    String selectedMood = documentSnapshot.getString("currentMood");
                    if (selectedMood == null || selectedMood.isEmpty()) {
                        selectedMood = defaultMood;
                    }
                    // Step 3: Load places with the retrieved mood
                    loadRealtimePlaces(ctx, selectedMood);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to load current mood from Firestore. Using default.", e);
                    // Fallback to default if mood fetch fails
                    loadRealtimePlaces(ctx, defaultMood);
                });
    }

    private void loadRealtimePlaces(Context ctx, String selectedMood) {
        // 1. STRICTLY retrieve weather from SharedPreferences (set by DiscoverFragment's Live API)
        // We ignore local 'detectedWeather' here to ensure we use the live API result.
        SharedPreferences prefs = ctx.getSharedPreferences("SmartJalanPrefs", Context.MODE_PRIVATE);
        String weatherToUse = prefs.getString("currentWeather", "sunny");

        // 2. Update the Title UI to show Mood + Weather so the user knows why they see these results
        if (tvMoodTitle != null) {
            String moodDisplay = selectedMood.substring(0, 1).toUpperCase() + selectedMood.substring(1).toLowerCase();
            String weatherDisplay = weatherToUse.substring(0, 1).toUpperCase() + weatherToUse.substring(1).toLowerCase();

            tvMoodTitle.setText("Suggested Places (" + moodDisplay + " & " + weatherDisplay + ")");
        }

        stopLiveNavigation();
        destinationLatLng = null;

        // 3. Query Firebase using Selected Mood + Live Weather
        databaseRef.child(selectedMood).child(weatherToUse)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        placesContainer.removeAllViews();
                        mMap.clear();
                        if (currentRoutePolyline != null) currentRoutePolyline.remove();

                        List<Place> placesList = new ArrayList<>();

                        // Handle Empty State
                        if (!snapshot.exists()) {
                            String msg = "No " + selectedMood + " spots found for " + weatherToUse + " weather.";
                            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
                            return;
                        }

                        // 4. Parse Data
                        for (DataSnapshot placeSnap : snapshot.getChildren()) {
                            String name = placeSnap.child("name").getValue(String.class);
                            String description = placeSnap.child("description").getValue(String.class);
                            String culturalInfo = placeSnap.child("culturalInfo").getValue(String.class);
                            String imageUrl = placeSnap.child("imageUrl").getValue(String.class);

                            Double lat = placeSnap.child("latitude").getValue(Double.class);
                            Double lon = placeSnap.child("longitude").getValue(Double.class);

                            if (name != null && lat != null && lon != null) {
                                // Append Cultural Info if it exists
                                String fullDescription = (culturalInfo != null && !culturalInfo.isEmpty())
                                        ? description + "\n\n💡 " + culturalInfo
                                        : description;

                                Place place = new Place(name, fullDescription, imageUrl, lat, lon);

                                // Calculate Distance
                                if (userLocation != null) {
                                    float[] results = new float[1];
                                    Location.distanceBetween(userLocation.latitude, userLocation.longitude, lat, lon, results);
                                    place.distance = results[0];
                                } else {
                                    place.distance = Double.MAX_VALUE;
                                }
                                placesList.add(place);
                            }
                        }

                        // 5. Sort by Distance
                        Collections.sort(placesList, Comparator.comparingDouble(p -> p.distance));

                        // 6. Display Cards and Markers
                        for (Place place : placesList) {
                            String distStr = (place.distance > 1000)
                                    ? String.format(Locale.US, "%.1f km", place.distance / 1000)
                                    : String.format(Locale.US, "%d m", (int) place.distance);

                            // IMPORTANT: Pass 'selectedMood' here so it can be saved to Favorites/History
                            addPlaceCard(place.name, place.description, place.imageUrl, place.latitude, place.longitude, distStr, selectedMood);

                            mMap.addMarker(new MarkerOptions()
                                    .position(new LatLng(place.latitude, place.longitude))
                                    .title(place.name));
                        }

                        // 7. Adjust Camera Bounds
                        if (!placesList.isEmpty()) {
                            LatLngBounds.Builder builder = new LatLngBounds.Builder();
                            for (Place p : placesList) builder.include(new LatLng(p.latitude, p.longitude));
                            if (userLocation != null) builder.include(userLocation);
                            try {
                                mMap.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 150));
                            } catch (Exception e) {
                                mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(placesList.get(0).latitude, placesList.get(0).longitude), 10f));
                            }
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        Toast.makeText(ctx, "Database Error: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    // Updated method signature to accept 'currentMood'
// Updated method signature to accept 'currentMood'
    private void addPlaceCard(String name, String desc, String imageUrl, double lat, double lon, String distanceText, String currentMood) {
        // inflate the view
        View card = LayoutInflater.from(requireContext()).inflate(R.layout.item_place_card, placesContainer, false);

        // --- NEW: Check Persistence ---
        // Check if this place is in the visited list. If yes, turn Gray. If no, turn White.
        if (visitedPlaces.contains(name)) {
            if (card instanceof CardView) {
                ((CardView) card).setCardBackgroundColor(Color.parseColor("#E0E0E0"));
            } else {
                card.setBackgroundColor(Color.parseColor("#E0E0E0"));
            }
        } else {
            if (card instanceof CardView) {
                ((CardView) card).setCardBackgroundColor(Color.WHITE);
            } else {
                card.setBackgroundColor(Color.WHITE);
            }
        }
        // -----------------------------

        TextView title = card.findViewById(R.id.place_name);
        TextView distanceView = card.findViewById(R.id.place_distance);
        ImageView image = card.findViewById(R.id.place_image);
        LinearLayout btnNavigate = card.findViewById(R.id.btn_navigate);
        LinearLayout btnMore = card.findViewById(R.id.btn_more);
        ImageButton btnFavorite = card.findViewById(R.id.btn_favorite);

        title.setText(name);
        distanceView.setText(distanceText);

        if (imageUrl != null && !imageUrl.isEmpty()) {
            Glide.with(this).load(imageUrl).centerCrop().placeholder(R.drawable.placeholder_image).into(image);
        }

        boolean isFavorite = userFavorites.contains(name);
        updateFavoriteIcon(btnFavorite, isFavorite);

        btnFavorite.setOnClickListener(v -> {
            toggleFavorite(name, desc, imageUrl, btnFavorite, currentMood);
        });

        // Handle Navigation Click
        btnNavigate.setOnClickListener(v -> {
            // 1. Save to Firebase (History)
            addToHistory(name, desc, imageUrl, currentMood);

            // 2. Visually update THIS card to Gray immediately
            if (card instanceof CardView) {
                ((CardView) card).setCardBackgroundColor(Color.parseColor("#E0E0E0"));
            } else {
                card.setBackgroundColor(Color.parseColor("#E0E0E0"));
            }

            // 3. Add to local list so it doesn't revert if we scroll/refresh locally
            if (!visitedPlaces.contains(name)) {
                visitedPlaces.add(name);
            }

            showNavigationDialog(name, lat, lon);
        });

        if (btnMore != null) {
            btnMore.setOnClickListener(v -> showDescriptionPopup(name, desc));
        }

        // Card Click (Selection logic)
        card.setOnClickListener(v -> {
            // NOTE: We do NOT reset colors to White here anymore,
            // because we want visited places to STAY Gray.

            selectedPlaceView = card;

            if (isNavigating) stopLiveNavigation();

            if (mMap != null) mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(lat, lon), 15f));
            if (bottomSheetBehavior != null) {
                bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
            }
            updateUIControlVisibility(false, false);
            if (currentRoutePolyline != null) {
                currentRoutePolyline.remove();
            }
        });

        placesContainer.addView(card);
    }

    private void updateFavoriteIcon(ImageButton btn, boolean isFavorite) {
        if (isFavorite) {
            btn.setImageResource(R.drawable.heart);
            btn.setTag("fav");
        } else {
            btn.setImageResource(R.drawable.unheart);
            btn.setTag("not_fav");
        }
    }

    private void toggleFavorite(String name, String description, String imageUrl, ImageButton btn, String mood) {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            Toast.makeText(getContext(), "Please login to favorite", Toast.LENGTH_SHORT).show();
            return;
        }

        boolean currentlyFavorite = "fav".equals(btn.getTag());

        if (currentlyFavorite) {
            firestoreDb.collection("users").document(user.getUid())
                    .collection("favorites").document(name)
                    .delete()
                    .addOnSuccessListener(aVoid -> {
                        updateFavoriteIcon(btn, false);
                        userFavorites.remove(name);
                        Toast.makeText(getContext(), "Removed from favorites", Toast.LENGTH_SHORT).show();
                    });
        } else {
            Map<String, Object> favMap = new HashMap<>();
            favMap.put("name", name);
            favMap.put("description", description);
            favMap.put("imageUrl", imageUrl);
            favMap.put("timestamp", System.currentTimeMillis());
            favMap.put("mood", mood);

            firestoreDb.collection("users").document(user.getUid())
                    .collection("favorites").document(name)
                    .set(favMap)
                    .addOnSuccessListener(aVoid -> {
                        updateFavoriteIcon(btn, true);
                        userFavorites.add(name);
                        Toast.makeText(getContext(), "Added to favorites", Toast.LENGTH_SHORT).show();
                    });
        }
    }

    // Updated method signature to accept 'mood'
    // Updated method signature to accept 'mood'
    private void addToHistory(String name, String description, String imageUrl, String mood) {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) return;

        Map<String, Object> historyMap = new HashMap<>();
        historyMap.put("placeName", name);
        historyMap.put("description", description);
        historyMap.put("imageUrl", imageUrl);
        historyMap.put("timestamp", System.currentTimeMillis());
        historyMap.put("visited", true);
        historyMap.put("mood", mood);

        // 1. Add the history document (Create new ID)
        firestoreDb.collection("users")
                .document(user.getUid())
                .collection("history")
                .add(historyMap)
                .addOnSuccessListener(documentReference -> {
                    // 2. Success! Now create the FRESH packing list inside this specific history ID
                    String newHistoryId = documentReference.getId();
                    createFreshPackingList(user.getUid(), newHistoryId, mood);

                    Toast.makeText(getContext(), "New trip started! Packing list reset.", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> Log.e(TAG, "Error adding history", e));
    }

    // New helper method to generate the default items for the specific history ID
    private void createFreshPackingList(String userId, String historyDocId, String mood) {
        com.google.firebase.firestore.CollectionReference newItemsRef = firestoreDb
                .collection("users")
                .document(userId)
                .collection("history")
                .document(historyDocId)
                .collection("items");

        List<Map<String, Object>> defaults = new ArrayList<>();

        switch (mood.toLowerCase()) {
            case "food":
                defaults.add(createItemMap("Hand Sanitizer", "Keep hands clean", true));
                defaults.add(createItemMap("Digestive Meds", "Just in case", true));
                defaults.add(createItemMap("Water Bottle", "Stay hydrated", true));
                defaults.add(createItemMap("Reusable Cutlery", "Eco-friendly", false));
                break;
            case "relax":
                defaults.add(createItemMap("Neck Pillow", "For comfort", true));
                defaults.add(createItemMap("Headphones", "Block the world", true));
                defaults.add(createItemMap("Book", "Light reading", false));
                break;
            case "romantic":
                defaults.add(createItemMap("Nice Outfit", "For dinner date", true));
                defaults.add(createItemMap("Perfume/Cologne", "Smell good", false));
                defaults.add(createItemMap("Gift", "Surprise them", false));
                break;
            case "view":
                defaults.add(createItemMap("Power Bank", "Keep phone charged", true));
                defaults.add(createItemMap("Sunglasses", "Eye protection", true));
                defaults.add(createItemMap("Camera", "Take photos", false));
                break;
            default:
                defaults.add(createItemMap("Wallet & ID", "Essential", true));
                defaults.add(createItemMap("Charger", "Power", true));
                break;
        }

        com.google.firebase.firestore.WriteBatch batch = firestoreDb.batch();
        for (Map<String, Object> itemMap : defaults) {
            itemMap.put("mood", mood);
            batch.set(newItemsRef.document(), itemMap);
        }
        batch.commit();
    }

    private Map<String, Object> createItemMap(String name, String description, boolean isEssential) {
        Map<String, Object> map = new HashMap<>();
        map.put("name", name);
        map.put("description", description);
        map.put("essential", isEssential);
        map.put("checked", false);
        return map;
    }

    private void showDescriptionPopup(String title, String message) {
        // 1. Initialize BottomSheetDialog
        com.google.android.material.bottomsheet.BottomSheetDialog bottomSheetDialog =
                new com.google.android.material.bottomsheet.BottomSheetDialog(requireContext());

        // 2. Inflate the layout (assuming this layout is named layout_place_details_bottom_sheet.xml)
        View view = getLayoutInflater().inflate(R.layout.layout_place_details_bottom_sheet, null);
        bottomSheetDialog.setContentView(view);

        // 3. Bind Views
        TextView tvTitle = view.findViewById(R.id.tv_details_title);
        TextView tvDesc = view.findViewById(R.id.tv_details_desc);

        // --- ADD THIS LINE TO BIND THE NEW BUTTON ---
        Button btnClose = view.findViewById(R.id.btn_bs_close);
        // ---------------------------------------------

        // 4. Set Data
        tvTitle.setText(title);
        tvDesc.setText(message);

        // 5. Make the Close button functional
        // When clicked, it dismisses (closes) the BottomSheetDialog
        btnClose.setOnClickListener(v -> {
            bottomSheetDialog.dismiss();
        });

        // 6. Show the sheet
        bottomSheetDialog.show();
    }

    private void showNavigationDialog(String placeName, double lat, double lon) {
        // 1. Initialize BottomSheetDialog
        BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(requireContext());

        // 2. Inflate the layout we created
        View view = getLayoutInflater().inflate(R.layout.layout_navigation_bottom_sheet, null);
        bottomSheetDialog.setContentView(view);

        // 3. Set the Title
        TextView tvTitle = view.findViewById(R.id.tv_sheet_title);
        tvTitle.setText("Navigate to " + placeName);

        // 4. Set Click Listeners for the 3 options

        // Option A: Driving Car
        view.findViewById(R.id.btn_drive_car).setOnClickListener(v -> {
            destinationLatLng = new LatLng(lat, lon);
            launchInAppNavigation(lat, lon, "driving");
            bottomSheetDialog.dismiss();
        });

        // Option B: Riding Motorcycle
        // Note: 'two_wheeler' is the API mode for motorcycles in supported regions (like Malaysia).
        // If not supported, it falls back to driving.
        view.findViewById(R.id.btn_ride_motorcycle).setOnClickListener(v -> {
            destinationLatLng = new LatLng(lat, lon);
            launchInAppNavigation(lat, lon, "two_wheeler");
            bottomSheetDialog.dismiss();
        });

        // Option C: Transit (Public Transport)
        view.findViewById(R.id.btn_transit).setOnClickListener(v -> {
            destinationLatLng = new LatLng(lat, lon);
            launchInAppNavigation(lat, lon, "transit");
            bottomSheetDialog.dismiss();
        });

        // 5. Show the sheet
        bottomSheetDialog.show();
    }

    private void launchInAppNavigation(double destLat, double destLon, String mode) {
        if (userLocation == null) {
            Toast.makeText(requireContext(), "Waiting for your location...", Toast.LENGTH_SHORT).show();
            return;
        }

        stopLiveNavigation();
        if (currentRoutePolyline != null) currentRoutePolyline.remove();

        // Hide GO button while calculating route
        updateUIControlVisibility(false, false);

        Toast.makeText(requireContext(), "Calculating route...", Toast.LENGTH_SHORT).show();
        fetchDirectionsRoute(userLocation.latitude, userLocation.longitude, destLat, destLon, mode);
    }

    private void fetchDirectionsRoute(double originLat, double originLon, double destLat, double destLon, String mode) {
        String str_origin = "origin=" + originLat + "," + originLon;
        String str_dest = "destination=" + destLat + "," + destLon;
        String str_mode = "mode=" + mode;
        String key = "key=" + GOOGLE_MAPS_DIRECTIONS_API_KEY;
        String parameters = str_origin + "&" + str_dest + "&" + str_mode + "&" + key;
        String url = "https://maps.googleapis.com/maps/api/directions/json?" + parameters;

        executor.execute(() -> {
            try {
                String data = downloadUrl(url);
                JSONObject jsonObject = new JSONObject(data);

                String status = jsonObject.optString("status");
                if (!status.equals("OK")) {
                    mainHandler.post(() -> {
                        Toast.makeText(requireContext(), "API Error: " + status, Toast.LENGTH_LONG).show();
                        updateUIControlVisibility(false, false); // Return to default view if error
                    });
                    return;
                }

                JSONArray routes = jsonObject.getJSONArray("routes");
                if (routes.length() > 0) {
                    JSONObject route = routes.getJSONObject(0);
                    JSONObject overviewPolyline = route.getJSONObject("overview_polyline");
                    String encodedString = overviewPolyline.getString("points");

                    mainHandler.post(() -> drawRoute(encodedString));
                } else {
                    mainHandler.post(() -> {
                        Toast.makeText(requireContext(), "No route found.", Toast.LENGTH_SHORT).show();
                        updateUIControlVisibility(false, false); // Return to default view if no route
                    });
                }
            } catch (Exception e) {
                Log.e(TAG, "Directions Error", e);
                mainHandler.post(() -> {
                    Toast.makeText(requireContext(), "Error fetching route.", Toast.LENGTH_SHORT).show();
                    updateUIControlVisibility(false, false); // Return to default view if error
                });
            }
        });
    }

    private String downloadUrl(String strUrl) throws IOException {
        String data = "";
        InputStream iStream = null;
        HttpURLConnection urlConnection = null;
        try {
            URL url = new URL(strUrl);
            urlConnection = (HttpURLConnection) url.openConnection();
            urlConnection.connect();
            iStream = urlConnection.getInputStream();
            BufferedReader br = new BufferedReader(new InputStreamReader(iStream));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            data = sb.toString();
            br.close();
        } catch (Exception e) {
            Log.d("Exception", e.toString());
        } finally {
            if (iStream != null) iStream.close();
            if (urlConnection != null) urlConnection.disconnect();
        }
        return data;
    }

    private List<LatLng> decodePoly(String encoded) {
        List<LatLng> poly = new ArrayList<>();
        int index = 0, len = encoded.length();
        int lat = 0, lng = 0;
        while (index < len) {
            int b, shift = 0, result = 0;
            do {
                b = encoded.charAt(index++) - 63;
                result |= (b & 0x1f) << shift;
                shift += 5;
            } while (b >= 0x20);
            int dlat = ((result & 1) != 0 ? ~(result >> 1) : (result >> 1));
            lat += dlat;
            shift = 0;
            result = 0;
            do {
                b = encoded.charAt(index++) - 63;
                result |= (b & 0x1f) << shift;
                shift += 5;
            } while (b >= 0x20);
            int dlng = ((result & 1) != 0 ? ~(result >> 1) : (result >> 1));
            lng += dlng;
            poly.add(new LatLng((((double) lat / 1E5)), (((double) lng / 1E5))));
        }
        return poly;
    }

    private void drawRoute(String encodedPolyline) {
        List<LatLng> points = decodePoly(encodedPolyline);
        if (points.isEmpty()) return;

        if (currentRoutePolyline != null) currentRoutePolyline.remove();

        currentRoutePolyline = mMap.addPolyline(new PolylineOptions()
                .addAll(points)
                .width(15)
                .color(0xFF007AEE)
                .geodesic(true)
        );

        if (bottomSheetBehavior != null) {
            bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
        }

        LatLngBounds.Builder builder = new LatLngBounds.Builder();
        for (LatLng point : points) builder.include(point);
        if (userLocation != null) builder.include(userLocation);

        try {
            mMap.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 150));
        } catch (Exception e) {
            mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(points.get(0), 12f));
        }

        // Route is drawn, show the "Go" button to initiate navigation mode
        updateUIControlVisibility(true, false);
    }
}