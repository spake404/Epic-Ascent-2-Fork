package com.tijon.epicascent.skill;

import com.tijon.epicascent.TijonsEpicAscentMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import yesman.epicfight.api.utils.PacketBufferCodec;
import yesman.epicfight.skill.SkillDataKey;

public final class EpicAscentSkillDataKeys {
    public static final DeferredRegister<SkillDataKey<?>> DATA_KEYS = DeferredRegister.create(
        ResourceLocation.fromNamespaceAndPath("epicfight", "skill_data_keys"),
        TijonsEpicAscentMod.MOD_ID
    );

    public static final RegistryObject<SkillDataKey<Boolean>> WALL_CLIMBING = DATA_KEYS.register(
        "wall_climbing",
        () -> SkillDataKey.createSkillDataKey(PacketBufferCodec.BOOLEAN, false, false, WallClimbSkill.class)
    );

    public static final RegistryObject<SkillDataKey<Integer>> CLIMB_MODE = DATA_KEYS.register(
        "climb_mode",
        () -> SkillDataKey.createSkillDataKey(PacketBufferCodec.INTEGER, 0, false, WallClimbSkill.class)
    );

    public static final RegistryObject<SkillDataKey<Integer>> CLIMB_STATE = DATA_KEYS.register(
        "climb_state",
        () -> SkillDataKey.createSkillDataKey(PacketBufferCodec.INTEGER, 0, false, WallClimbSkill.class)
    );

    public static final RegistryObject<SkillDataKey<Integer>> CLIMB_ACTION = DATA_KEYS.register(
        "climb_action",
        () -> SkillDataKey.createSkillDataKey(PacketBufferCodec.INTEGER, 0, false, WallClimbSkill.class)
    );

    public static final RegistryObject<SkillDataKey<Float>> CLIMB_INPUT_X = DATA_KEYS.register(
        "climb_input_x",
        () -> SkillDataKey.createSkillDataKey(PacketBufferCodec.FLOAT, 0.0F, false, WallClimbSkill.class)
    );

    public static final RegistryObject<SkillDataKey<Float>> CLIMB_INPUT_Y = DATA_KEYS.register(
        "climb_input_y",
        () -> SkillDataKey.createSkillDataKey(PacketBufferCodec.FLOAT, 0.0F, false, WallClimbSkill.class)
    );

    public static final RegistryObject<SkillDataKey<Boolean>> CLIMB_STEP_MOVEMENT = DATA_KEYS.register(
        "climb_step_movement",
        () -> SkillDataKey.createSkillDataKey(PacketBufferCodec.BOOLEAN, false, false, WallClimbSkill.class)
    );

    public static final RegistryObject<SkillDataKey<Boolean>> LEDGE_HANG_IDLE = DATA_KEYS.register(
        "ledge_hang_idle",
        () -> SkillDataKey.createSkillDataKey(PacketBufferCodec.BOOLEAN, false, false, WallClimbSkill.class)
    );

    public static final RegistryObject<SkillDataKey<Boolean>> WALL_TRANSFER_IDLE_REVERSE = DATA_KEYS.register(
        "wall_transfer_idle_reverse",
        () -> SkillDataKey.createSkillDataKey(PacketBufferCodec.BOOLEAN, false, false, WallClimbSkill.class)
    );

    public static final RegistryObject<SkillDataKey<Vec3>> WALL_TRANSFER_TARGET_NORMAL = DATA_KEYS.register(
        "wall_transfer_target_normal",
        () -> SkillDataKey.createSkillDataKey(PacketBufferCodec.VEC3, Vec3.ZERO, false, WallClimbSkill.class)
    );

    public static final RegistryObject<SkillDataKey<Vec3>> CLIMB_WALL_NORMAL = DATA_KEYS.register(
        "climb_wall_normal",
        () -> SkillDataKey.createSkillDataKey(PacketBufferCodec.VEC3, Vec3.ZERO, false, WallClimbSkill.class)
    );

    public static final RegistryObject<SkillDataKey<Vec3>> CLIMB_ANCHOR_POS = DATA_KEYS.register(
        "climb_anchor_pos",
        () -> SkillDataKey.createSkillDataKey(PacketBufferCodec.VEC3, Vec3.ZERO, false, WallClimbSkill.class)
    );

    public static final RegistryObject<SkillDataKey<Boolean>> LEDGE_DROP_PULL_ACTIVE = DATA_KEYS.register(
        "ledge_drop_pull_active",
        () -> SkillDataKey.createSkillDataKey(PacketBufferCodec.BOOLEAN, false, false, WallClimbSkill.class)
    );

    public static final RegistryObject<SkillDataKey<Boolean>> LEDGE_DROP_PENDING = DATA_KEYS.register(
        "ledge_drop_pending",
        () -> SkillDataKey.createSkillDataKey(PacketBufferCodec.BOOLEAN, false, false, WallClimbSkill.class)
    );

    public static final RegistryObject<SkillDataKey<Vec3>> LEDGE_DROP_PULL_START_POS = DATA_KEYS.register(
        "ledge_drop_pull_start_pos",
        () -> SkillDataKey.createSkillDataKey(PacketBufferCodec.VEC3, Vec3.ZERO, false, WallClimbSkill.class)
    );

    public static final RegistryObject<SkillDataKey<Vec3>> LEDGE_CLIMB_ENTRY_CORRECTION = DATA_KEYS.register(
        "ledge_climb_entry_correction",
        () -> SkillDataKey.createSkillDataKey(PacketBufferCodec.VEC3, Vec3.ZERO, false, WallClimbSkill.class)
    );

    public static final RegistryObject<SkillDataKey<Integer>> LAST_STAMINA_ACTION = DATA_KEYS.register(
        "last_stamina_action",
        () -> SkillDataKey.createSkillDataKey(PacketBufferCodec.INTEGER, -1, false, WallClimbSkill.class)
    );

    private EpicAscentSkillDataKeys() {
    }
}
