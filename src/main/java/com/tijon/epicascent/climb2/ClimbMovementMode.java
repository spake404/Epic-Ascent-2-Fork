package com.tijon.epicascent.climb2;

public enum ClimbMovementMode {
    CONTINUOUS,
    EVENT_CONTINUOUS;

    public ClimbMovementMode next() {
        return switch (this) {
            case EVENT_CONTINUOUS -> CONTINUOUS;
            case CONTINUOUS -> EVENT_CONTINUOUS;
        };
    }

    public String displayName() {
        return switch (this) {
            case EVENT_CONTINUOUS -> "event continuous";
            case CONTINUOUS -> "continuous";
        };
    }
}
