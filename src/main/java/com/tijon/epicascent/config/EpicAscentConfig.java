package com.tijon.epicascent.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class EpicAscentConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue DEBUG_WALL_MODEL_GAP;
    public static final ForgeConfigSpec.BooleanValue DEBUG_LOG_WALL_MODEL_GAP;
    public static final ForgeConfigSpec.BooleanValue DEBUG_LOG_LEAP_ROOT_BONE;
    public static final ForgeConfigSpec.DoubleValue LEDGE_DROP_DOWN_OFFSET_Y;
    public static final ForgeConfigSpec.DoubleValue LEDGE_DROP_FORWARD_OFFSET;
    public static final ForgeConfigSpec.DoubleValue TOP_OUT_UP_OFFSET_Y;
    public static final ForgeConfigSpec.DoubleValue TOP_OUT_FORWARD_OFFSET;
    public static final ForgeConfigSpec.DoubleValue LEAP_END_UP_CORRECTION;
    public static final ForgeConfigSpec.DoubleValue DROP_START_OFFSET_Y;
    public static final ForgeConfigSpec.DoubleValue DROP_END_UP_CORRECTION;
    public static final ForgeConfigSpec.BooleanValue DROP_ROOT_Y_OVERRIDE_ENABLED;
    public static final ForgeConfigSpec.DoubleValue DROP_ROOT_Y_OVERRIDE;
    public static final ForgeConfigSpec.DoubleValue JUMP_SLIP_OFFSET_Y;
    public static final ForgeConfigSpec.DoubleValue RAIN_SLIP_OFFSET_Y;
    public static final ForgeConfigSpec.BooleanValue JUMP_SLIP_ROOT_Y_OVERRIDE_ENABLED;
    public static final ForgeConfigSpec.DoubleValue JUMP_SLIP_ROOT_Y_OVERRIDE;
    public static final ForgeConfigSpec.BooleanValue RAIN_SLIP_ROOT_Y_OVERRIDE_ENABLED;
    public static final ForgeConfigSpec.DoubleValue RAIN_SLIP_ROOT_Y_OVERRIDE;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.push("debug");
        DEBUG_WALL_MODEL_GAP = builder
            .comment("Extra distance (blocks) to keep the player model away from wall while latched.")
            .defineInRange("wall_model_gap", 0.048D, 0.0D, 0.2D);
        DEBUG_LOG_WALL_MODEL_GAP = builder
            .comment("Logs current wall_model_gap value whenever a wall latch starts.")
            .define("log_wall_model_gap", false);
        DEBUG_LOG_LEAP_ROOT_BONE = builder
            .comment("Logs Epic Fight root-bone local/world position during leap (start/tick/end) for correction tuning.")
            .define("log_leap_root_bone", false);
        builder.pop();

        builder.push("ledge");
        LEDGE_DROP_DOWN_OFFSET_Y = builder
            .comment("Vertical offset (blocks) for ledge-drop latch target. Negative lowers, positive raises.")
            .defineInRange("drop_down_offset_y", -0.88D, -5.0D, 5.0D);
        LEDGE_DROP_FORWARD_OFFSET = builder
            .comment("Forward offset (blocks) applied when ledge-dropping before latching. Uses move intent direction.")
            .defineInRange("drop_forward_offset", 0.00D, -1.0D, 1.0D);
        TOP_OUT_UP_OFFSET_Y = builder
            .comment("Vertical offset (blocks) for top-out landing target. Negative lowers, positive raises.")
            .defineInRange("climb_up_offset_y", 1.0D, -5.0D, 5.0D);
        TOP_OUT_FORWARD_OFFSET = builder
            .comment("Forward offset (blocks) for top-out landing target toward the ledge top.")
            .defineInRange("climb_up_forward_offset", 0.55D, -1.0D, 2.0D);
        builder.pop();

        builder.push("leap");
        LEAP_END_UP_CORRECTION = builder
            .comment("Extra upward correction (blocks) applied once when leap animation finishes before returning to idle.")
            .defineInRange("leap_end_up_correction", 2.128476D, -5.0D, 5.0D);
        builder.pop();

        builder.push("drop");
        DROP_START_OFFSET_Y = builder
            .comment("Vertical offset (blocks) applied immediately when climb-drop starts. Negative lowers the animation start pose.")
            .defineInRange("drop_start_offset_y", -0.18D, -5.0D, 5.0D);
        DROP_END_UP_CORRECTION = builder
            .comment("Extra vertical correction (blocks) applied once when drop animation finishes before returning to idle. Negative lowers.")
            .defineInRange("drop_end_up_correction", 0.0D, -5.0D, 5.0D);
        DROP_ROOT_Y_OVERRIDE_ENABLED = builder
            .comment("If true, force climb-drop root local Y to the value below during playback (debug tuning).")
            .define("drop_root_y_override_enabled", false);
        DROP_ROOT_Y_OVERRIDE = builder
            .comment("Target root local Y while climb-drop plays (debug tuning).")
            .defineInRange("drop_root_y_override", 0.0D, -10.0D, 10.0D);
        builder.pop();

        builder.push("slip");
        JUMP_SLIP_OFFSET_Y = builder
            .comment("Vertical playback offset (blocks) while jumpslip animation is active. Negative lowers, positive raises.")
            .defineInRange("jump_slip_offset_y", 0.0D, -5.0D, 5.0D);
        RAIN_SLIP_OFFSET_Y = builder
            .comment("Vertical playback offset (blocks) while rainslip animation is active. Negative lowers, positive raises.")
            .defineInRange("rain_slip_offset_y", 0.0D, -5.0D, 5.0D);
        JUMP_SLIP_ROOT_Y_OVERRIDE_ENABLED = builder
            .comment("If true, force jumpslip root local Y to the value below during playback (debug tuning).")
            .define("jump_slip_root_y_override_enabled", false);
        JUMP_SLIP_ROOT_Y_OVERRIDE = builder
            .comment("Target root local Y while jumpslip plays (debug tuning).")
            .defineInRange("jump_slip_root_y_override", 0.0D, -10.0D, 10.0D);
        RAIN_SLIP_ROOT_Y_OVERRIDE_ENABLED = builder
            .comment("If true, force rainslip root local Y to the value below during playback (debug tuning).")
            .define("rain_slip_root_y_override_enabled", false);
        RAIN_SLIP_ROOT_Y_OVERRIDE = builder
            .comment("Target root local Y while rainslip plays (debug tuning).")
            .defineInRange("rain_slip_root_y_override", 0.0D, -10.0D, 10.0D);
        builder.pop();

        SPEC = builder.build();
    }

    private EpicAscentConfig() {
    }
}
