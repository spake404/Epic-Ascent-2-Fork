package com.tijon.epicascent.climb2.movement;

public enum LeapCurveMode {
    EASE_OUT_CUBIC,
    QUADRATIC_DECAY;

    public LeapCurveMode next() {
        LeapCurveMode[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    public String displayName() {
        return switch (this) {
            case EASE_OUT_CUBIC -> "easeOutCubic";
            case QUADRATIC_DECAY -> "quadratic decay";
        };
    }
}
