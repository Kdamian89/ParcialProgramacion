package com.cacique.parking.model;

public enum VehicleType {
    CAR("CARRO", "Carro"),
    PICKUP("CAMIONETA", "Camioneta"),
    MOTORCYCLE("MOTO", "Moto");

    private final String fileLabel;
    private final String label;

    VehicleType(String fileLabel, String label) {
        this.fileLabel = fileLabel;
        this.label = label;
    }


    public String label() {
        return label;
    }


    public String fileLabel() {
        return fileLabel;
    }

    public static VehicleType fromFileLabel(String text) {
        for (VehicleType t : values()) {
            if (t.fileLabel.equals(text)) return t;
        }
        throw new IllegalArgumentException("Unknown vehicle type: " + text);
    }
}
