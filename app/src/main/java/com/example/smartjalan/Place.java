package com.example.smartjalan;

// REMOVE 'static' HERE
public class Place {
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