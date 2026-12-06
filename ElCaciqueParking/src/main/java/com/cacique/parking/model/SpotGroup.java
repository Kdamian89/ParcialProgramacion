package com.cacique.parking.model;


public enum SpotGroup {
    CARS("carros", 40),
    MOTORCYCLES("motos", 25);

    private final String displayName;
    private final int capacity;

    SpotGroup(String displayName, int capacity) {
        this.displayName = displayName;
        this.capacity = capacity;
    }

    public String getDisplayName() { return displayName; }
    public int getCapacity() { return capacity; }
}
