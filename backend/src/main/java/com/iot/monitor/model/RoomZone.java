package com.iot.monitor.model;

public enum RoomZone {
    ZONE_A("A区"),
    ZONE_B("B区");

    private final String displayName;

    RoomZone(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
