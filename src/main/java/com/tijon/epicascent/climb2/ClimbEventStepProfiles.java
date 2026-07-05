package com.tijon.epicascent.climb2;

public final class ClimbEventStepProfiles {
    public static final Trigger[] UP = {
        new Trigger(ClimbActionType.STEP_UP, 0.25F),
        new Trigger(ClimbActionType.STEP_UP, 0.75F),
        new Trigger(ClimbActionType.STEP_UP, 1.35F),
        new Trigger(ClimbActionType.STEP_UP, 1.85F),
        new Trigger(ClimbActionType.STEP_UP, 2.35F),
        new Trigger(ClimbActionType.STEP_UP, 2.95F),
    };
    public static final Trigger[] DOWN = {
        new Trigger(ClimbActionType.STEP_DOWN, 0.25F),
        new Trigger(ClimbActionType.STEP_DOWN, 0.75F),
            new Trigger(ClimbActionType.STEP_DOWN, 1.35F),
            new Trigger(ClimbActionType.STEP_DOWN, 1.85F),
            new Trigger(ClimbActionType.STEP_DOWN, 2.35F),
            new Trigger(ClimbActionType.STEP_DOWN, 2.95F),
    };
    public static final Trigger[] LEFT = {
        new Trigger(ClimbActionType.STEP_LEFT, 0.5F),
            new Trigger(ClimbActionType.STEP_LEFT, 1.35F),
            new Trigger(ClimbActionType.STEP_LEFT, 2.25F),
            new Trigger(ClimbActionType.STEP_LEFT, 3F)
    };
    public static final Trigger[] RIGHT = {
            new Trigger(ClimbActionType.STEP_RIGHT, 0.5F),
            new Trigger(ClimbActionType.STEP_RIGHT, 1.35F),
            new Trigger(ClimbActionType.STEP_RIGHT, 2.25F),
            new Trigger(ClimbActionType.STEP_RIGHT, 3F)
    };
    public static final Trigger[] UP_LEFT = {
        new Trigger(ClimbActionType.STEP_UP_LEFT, 1F),
        new Trigger(ClimbActionType.STEP_UP_LEFT, 2.25F),
    };
    public static final Trigger[] UP_RIGHT = {
        new Trigger(ClimbActionType.STEP_UP_RIGHT, 0.25F),
        new Trigger(ClimbActionType.STEP_UP_RIGHT, 2.00F)
    };
    public static final Trigger[] DOWN_LEFT = {
        new Trigger(ClimbActionType.STEP_DOWN_LEFT, 1F),
        new Trigger(ClimbActionType.STEP_DOWN_LEFT, 2.25F)
    };
    public static final Trigger[] DOWN_RIGHT = {
        new Trigger(ClimbActionType.STEP_DOWN_RIGHT, 0.25F),
        new Trigger(ClimbActionType.STEP_DOWN_RIGHT, 2.00F)
    };

    private ClimbEventStepProfiles() {
    }

    public record Trigger(ClimbActionType action, float timeSeconds) {
    }
}
