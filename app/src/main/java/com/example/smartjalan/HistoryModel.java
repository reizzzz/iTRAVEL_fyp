package com.example.smartjalan;

public class HistoryModel {
    // These names MUST match the fields in your Firestore exactly
    private String placeName;
    private String description;
    private String imageUrl;
    private String mood;
    private long timestamp; // ✅ Changed to 'long' to match System.currentTimeMillis()

    // Required Empty Constructor
    public HistoryModel() {}

    public HistoryModel(String placeName, String description, String imageUrl, String mood, long timestamp) {
        this.placeName = placeName;
        this.description = description;
        this.imageUrl = imageUrl;
        this.mood = mood;
        this.timestamp = timestamp;
    }

    // --- Getters ---

    public String getPlaceName() {
        return placeName;
    }

    public String getDescription() {
        return description;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public String getMood() {
        return mood;
    }

    public long getTimestamp() {
        return timestamp;
    }
}