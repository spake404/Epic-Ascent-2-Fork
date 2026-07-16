package com.tijon.epicascent.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class EpicAscentClientConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    static {
        BUILDER.comment("Camera settings used while climbing.")
            .translation("config.epicascent.camera")
            .push("camera");
    }

    public static final ForgeConfigSpec.BooleanValue FORCE_VANILLA_THIRD_PERSON_ON_CLIMB_START = BUILDER
        .comment("When climbing begins in third person, switch to Minecraft's vanilla rear third-person camera. First person is preserved.")
        .translation("config.epicascent.camera.force_vanilla_third_person_on_climb_start")
        .define("forceVanillaThirdPersonOnClimbStart", true);

    public static final ForgeConfigSpec.IntValue CLIMB_CAMERA_TRANSITION_TICKS = BUILDER
        .comment("Third-person smooth camera transition duration when entering or leaving climbing, in ticks. Set to 0 to disable.")
        .translation("config.epicascent.camera.climb_camera_transition_ticks")
        .defineInRange("climbCameraTransitionTicks", 7, 0, 20);

    public static final ForgeConfigSpec.IntValue FIRST_PERSON_CLIMB_CAMERA_TRANSITION_TICKS = BUILDER
        .comment("First-person camera position transition duration when entering climbing, in ticks. The perspective and look direction are preserved.")
        .translation("config.epicascent.camera.first_person_climb_camera_transition_ticks")
        .defineInRange("firstPersonClimbCameraTransitionTicks", 5, 0, 20);

    static {
        BUILDER.pop();
        BUILDER.comment("Animation movement settings.")
            .translation("config.epicascent.animation")
            .push("animation");
        BUILDER.comment("Drop Down movement curve settings.")
            .translation("config.epicascent.animation.drop_down")
            .push("dropDown");
    }

    public static final ForgeConfigSpec.DoubleValue DROP_DOWN_DISTANCE = BUILDER
        .comment(
            "Total vertical distance moved by one Drop Down action, measured in Minecraft blocks.",
            "The final target position is: action start Y minus this value.",
            "Example: 3.0 moves the player downward by 3 blocks. This changes distance, not animation duration."
        )
        .translation("config.epicascent.animation.drop_down.distance")
        .defineInRange("distance", 3.0D, 0.25D, 10.0D);

    public static final ForgeConfigSpec.DoubleValue DROP_DOWN_MOVE_START = BUILDER
        .comment(
            "Time after the Drop Down animation begins before downward movement is allowed, measured in seconds.",
            "Increase this value to keep the player hanging in place longer while the release pose plays.",
            "Decrease it to begin falling sooner. The 1.5-second animation currently uses 0.225 by default."
        )
        .translation("config.epicascent.animation.drop_down.move_start")
        .defineInRange("moveStart", 0.225D, 0.0D, 1.45D);

    public static final ForgeConfigSpec.DoubleValue DROP_DOWN_MOVE_END = BUILDER
        .comment(
            "Animation time by which the complete configured Drop Down distance must be finished, in seconds.",
            "The movement duration is Move End minus Move Start. The same distance is compressed into this duration.",
            "Lower values produce a faster fall; higher values produce a slower fall. It must remain after Move Start."
        )
        .translation("config.epicascent.animation.drop_down.move_end")
        .defineInRange("moveEnd", 1.2D, 0.05D, 1.5D);

    public static final ForgeConfigSpec.DoubleValue DROP_DOWN_FALL_END_PROGRESS = BUILDER
        .comment(
            "Point inside the movement window where the main gravity-like accelerated fall ends, from 0.0 to 1.0.",
            "This is movement-window progress, not animation seconds: 0.5 means halfway between Move Start and Move End.",
            "Lower values complete the main fall sooner and make it faster. At this point Fall Distance Fraction is reached."
        )
        .translation("config.epicascent.animation.drop_down.fall_end_progress")
        .defineInRange("fallEndProgress", 0.5D, 0.05D, 0.9D);

    public static final ForgeConfigSpec.DoubleValue DROP_DOWN_FALL_DISTANCE_FRACTION = BUILDER
        .comment(
            "Fraction of Distance completed during the main accelerated fall, from 0.0 to 1.0.",
            "Main-fall distance equals Distance multiplied by this value.",
            "Example: Distance 3.0 and value 0.85 means 2.55 blocks are covered before braking begins."
        )
        .translation("config.epicascent.animation.drop_down.fall_distance_fraction")
        .defineInRange("fallDistanceFraction", 0.85D, 0.1D, 0.98D);

    public static final ForgeConfigSpec.DoubleValue DROP_DOWN_BRAKE_END_PROGRESS = BUILDER
        .comment(
            "Point inside the movement window where the hand-grab braking phase finishes, from 0.0 to 1.0.",
            "Between Fall End Progress and this value, the remaining distance is completed while speed falls to zero.",
            "Moving it closer to Fall End creates a sharper stop. After this point the animation continues without movement."
        )
        .translation("config.epicascent.animation.drop_down.brake_end_progress")
        .defineInRange("brakeEndProgress", 0.7D, 0.1D, 1.0D);

    static {
        BUILDER.pop();
        BUILDER.comment("Leap Up movement curve settings.")
            .translation("config.epicascent.animation.leap_up")
            .push("leapUp");
    }

    public static final ForgeConfigSpec.DoubleValue LEAP_UP_MOVE_START = BUILDER
        .comment("Animation time when Leap Up begins moving, in seconds. Higher values delay the launch.")
        .translation("config.epicascent.animation.leap_up.move_start")
        .defineInRange("moveStart", 0.25D, 0.0D, 1.25D);

    public static final ForgeConfigSpec.DoubleValue LEAP_UP_MOVE_END = BUILDER
        .comment("Animation time when Leap Up finishes its complete movement distance, in seconds. Lower values make the same distance complete faster.")
        .translation("config.epicascent.animation.leap_up.move_end")
        .defineInRange("moveEnd", 1.0D, 0.05D, 1.3D);

    public static final ForgeConfigSpec.DoubleValue LEAP_UP_START_SPEED = BUILDER
        .comment("Relative vertical speed at the beginning of the Leap Up curve. This changes the curve shape, not the configured final distance.")
        .translation("config.epicascent.animation.leap_up.start_speed")
        .defineInRange("startSpeed", 0.75D, 0.01D, 2.0D);

    public static final ForgeConfigSpec.DoubleValue LEAP_UP_END_SPEED = BUILDER
        .comment("Relative vertical speed at the end of the Leap Up curve. Zero means the player reaches the target with no remaining upward speed.")
        .translation("config.epicascent.animation.leap_up.end_speed")
        .defineInRange("endSpeed", 0.0D, 0.0D, 2.0D);

    public static final ForgeConfigSpec.DoubleValue LEAP_UP_EASE_OUT_CUBIC_DISTANCE = BUILDER
        .comment("Total upward distance in blocks when the default Ease Out Cubic curve is selected.")
        .translation("config.epicascent.animation.leap_up.ease_out_cubic_distance")
        .defineInRange("easeOutCubicDistance", 2.2D, 0.25D, 10.0D);

    public static final ForgeConfigSpec.DoubleValue LEAP_UP_QUADRATIC_DECAY_DISTANCE = BUILDER
        .comment("Total upward distance in blocks when the alternate Quadratic Decay curve is selected with the keypad 8 toggle.")
        .translation("config.epicascent.animation.leap_up.quadratic_decay_distance")
        .defineInRange("quadraticDecayDistance", 3.0D, 0.25D, 10.0D);

    public static final ForgeConfigSpec.DoubleValue LEAP_UP_WALL_STICK_SPEED = BUILDER
        .comment("Additional movement toward the wall per tick during Leap Up. Increase only if the player visibly separates from the wall.")
        .translation("config.epicascent.animation.leap_up.wall_stick_speed")
        .defineInRange("wallStickSpeed", 0.0D, 0.0D, 0.25D);

    static {
        BUILDER.pop(2);
    }

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private EpicAscentClientConfig() {
    }

    public static boolean forceVanillaThirdPersonOnClimbStart() {
        return FORCE_VANILLA_THIRD_PERSON_ON_CLIMB_START.get();
    }

    public static int climbCameraTransitionTicks() {
        return CLIMB_CAMERA_TRANSITION_TICKS.get();
    }

    public static int firstPersonClimbCameraTransitionTicks() {
        return FIRST_PERSON_CLIMB_CAMERA_TRANSITION_TICKS.get();
    }

    public static float dropDownDistance() {
        return DROP_DOWN_DISTANCE.get().floatValue();
    }

    public static float dropDownMoveStart() {
        return DROP_DOWN_MOVE_START.get().floatValue();
    }

    public static float dropDownMoveEnd() {
        return Math.max(dropDownMoveStart() + 0.05F, DROP_DOWN_MOVE_END.get().floatValue());
    }

    public static float dropDownFallEndProgress() {
        return DROP_DOWN_FALL_END_PROGRESS.get().floatValue();
    }

    public static float dropDownFallDistanceFraction() {
        return DROP_DOWN_FALL_DISTANCE_FRACTION.get().floatValue();
    }

    public static float dropDownBrakeEndProgress() {
        return Math.max(dropDownFallEndProgress() + 0.05F, DROP_DOWN_BRAKE_END_PROGRESS.get().floatValue());
    }

    public static float leapUpMoveStart() {
        return LEAP_UP_MOVE_START.get().floatValue();
    }

    public static float leapUpMoveEnd() {
        return Math.max(leapUpMoveStart() + 0.05F, LEAP_UP_MOVE_END.get().floatValue());
    }

    public static float leapUpStartSpeed() {
        return LEAP_UP_START_SPEED.get().floatValue();
    }

    public static float leapUpEndSpeed() {
        return LEAP_UP_END_SPEED.get().floatValue();
    }

    public static float leapUpEaseOutCubicDistance() {
        return LEAP_UP_EASE_OUT_CUBIC_DISTANCE.get().floatValue();
    }

    public static float leapUpQuadraticDecayDistance() {
        return LEAP_UP_QUADRATIC_DECAY_DISTANCE.get().floatValue();
    }

    public static float leapUpWallStickSpeed() {
        return LEAP_UP_WALL_STICK_SPEED.get().floatValue();
    }
}
