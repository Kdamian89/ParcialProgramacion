package com.cacique.parking.model;

public enum TicketStatus {
    ACTIVE("ACTIVO"), CLOSED("CERRADO"), VOIDED("ANULADO");

    private final String fileLabel;

    TicketStatus(String fileLabel) {
        this.fileLabel = fileLabel;
    }


    public String fileLabel() {
        return fileLabel;
    }

    public static TicketStatus fromFileLabel(String text) {
        for (TicketStatus s : values()) {
            if (s.fileLabel.equals(text)) return s;
        }
        throw new IllegalArgumentException("Unknown ticket status: " + text);
    }
}
