package com.example.smartjalan;

public class Item {

    private String id;
    private String name;
    private String description;
    private String mood;
    private boolean checked;    // For the Checkbox on the left
    private boolean essential;  // For the Essentials Tab filtering

    // Empty constructor required for Firestore
    public Item() {}

    public Item(String name, String mood, String description, boolean essential) {
        this.name = name;
        this.mood = mood;
        this.description = description;
        this.essential = essential;
        this.checked = false; // Default unchecked
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getMood() { return mood; }
    public void setMood(String mood) { this.mood = mood; }

    public boolean isChecked() { return checked; }
    public void setChecked(boolean checked) { this.checked = checked; }

    public boolean isEssential() { return essential; }
    public void setEssential(boolean essential) { this.essential = essential; }
}