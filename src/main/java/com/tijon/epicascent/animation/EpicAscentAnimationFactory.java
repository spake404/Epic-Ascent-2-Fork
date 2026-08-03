package com.tijon.epicascent.animation;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.action.ClimbActionController;
import com.tijon.epicascent.climb2.action.ClimbActionType;
import com.tijon.epicascent.climb2.action.ClimbActions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.JointTransform;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.property.AnimationProperty;
import yesman.epicfight.api.animation.property.AnimationProperty.ActionAnimationProperty;
import yesman.epicfight.api.animation.types.ActionAnimation;
import yesman.epicfight.api.animation.types.EntityState;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.utils.TimePairList;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.model.armature.HumanoidArmature;

final class EpicAscentAnimationFactory {
    private static final AssetAccessor<HumanoidArmature> EPIC_ASCENT_BIPED = Armatures.getOrCreate(
        ResourceLocation.fromNamespaceAndPath(TijonsEpicAscentMod.MOD_ID, "entity/biped"),
        HumanoidArmature::new
    );

    private EpicAscentAnimationFactory() {
    }

    static StaticAnimation loopAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        return loopAnim(accessor, 0.05F);
    }

    static StaticAnimation loopAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor, float transitionTime) {
        StaticAnimation animation = new StaticAnimation(transitionTime, true, accessor, EPIC_ASCENT_BIPED);
        animation.newTimePair(0.0F, Float.MAX_VALUE)
            .addState(EntityState.TURNING_LOCKED, true);
        return animation;
    }

    // Plain one-shot playback while stamina_recover is still being previewed.
    // It will get a proper action-animation factory once wired into the climb system.
    static StaticAnimation staminaTestAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        StaticAnimation animation = new StaticAnimation(0.05F, false, accessor, EPIC_ASCENT_BIPED);
        animation.newTimePair(0.0F, Float.MAX_VALUE)
            .addState(EntityState.TURNING_LOCKED, true);
        return animation;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation staminaSlipActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        ActionAnimation animation = new RootRebasedActionAnimation(
            0.05F,
            (AnimationManager.AnimationAccessor) accessor,
            EPIC_ASCENT_BIPED,
            () -> EpicAscentAnimations.STAMINA_SLIP,
            new Vec3f(
                0.0F,
                EpicAscentAnimationConfig.STAMINA_SLIP_ROOT_VISUAL_OFFSET_Y,
                EpicAscentAnimationConfig.STAMINA_SLIP_ROOT_VISUAL_OFFSET_Z
            ),
            EpicAscentAnimationConfig.STAMINA_SLIP_ROOT_ENTRY_BLEND_DURATION
        );
        ClimbActions.StaminaSlip.configureAnimation(animation);
        animation.newTimePair(0.0F, Float.MAX_VALUE)
            .addState(EntityState.TURNING_LOCKED, true);
        return ClimbActionController.attach(animation, ClimbActionType.STAMINA_SLIP);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation staminaFallActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        ActionAnimation animation = new RootRebasedActionAnimation(
            0.05F,
            (AnimationManager.AnimationAccessor) accessor,
            EPIC_ASCENT_BIPED,
            () -> EpicAscentAnimations.STAMINA_FALL,
            new Vec3f(
                0.0F,
                EpicAscentAnimationConfig.STAMINA_SLIP_ROOT_VISUAL_OFFSET_Y,
                EpicAscentAnimationConfig.STAMINA_SLIP_ROOT_VISUAL_OFFSET_Z
            ),
            EpicAscentAnimationConfig.STAMINA_FALL_ROOT_ENTRY_BLEND_DURATION
        );
        ClimbActions.StaminaFall.configureAnimation(animation);
        animation.newTimePair(0.0F, Float.MAX_VALUE)
            .addState(EntityState.TURNING_LOCKED, true);
        return ClimbActionController.attach(animation, ClimbActionType.STAMINA_FALL);
    }

    static StaticAnimation ledgeHangIdleAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        StaticAnimation animation = new RootLockedTransitionAnimation(
            EpicAscentAnimationConfig.LEDGE_HANG_IDLE_TRANSITION,
            accessor,
            EPIC_ASCENT_BIPED,
            () -> EpicAscentAnimations.LEDGE_DROP_IDLE_BRIDGE,
            new Vec3f(
                EpicAscentAnimationConfig.LEDGE_HANG_IDLE_ROOT_BASE_X,
                EpicAscentAnimationConfig.LEDGE_HANG_IDLE_ROOT_BASE_Y,
                EpicAscentAnimationConfig.LEDGE_HANG_IDLE_ROOT_BASE_Z
            )
        );
        animation.newTimePair(0.0F, Float.MAX_VALUE)
            .addState(EntityState.TURNING_LOCKED, true);
        animation.addProperty(
            AnimationProperty.StaticAnimationProperty.POSE_MODIFIER,
            (self, pose, entitypatch, time, partialTicks) ->
                pose.orElseEmpty("Root").translation().set(
                    EpicAscentAnimationConfig.LEDGE_HANG_IDLE_ROOT_BASE_X,
                    EpicAscentAnimationConfig.LEDGE_HANG_IDLE_ROOT_BASE_Y,
                    EpicAscentAnimationConfig.LEDGE_HANG_IDLE_ROOT_BASE_Z
                )
        );
        return animation;
    }

    static StaticAnimation climbLoopAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        StaticAnimation animation = climbLookLimitedLoopAnim(accessor, 0.05F);
        animation.addProperty(
            AnimationProperty.StaticAnimationProperty.PLAY_SPEED_MODIFIER,
            (self, entitypatch, speed, prevElapsed, elapsed) -> speed * EpicAscentAnimationConfig.CLIMB_MOVE_PLAY_SPEED
        );
        return animation;
    }

    static StaticAnimation monkeybarsLoopAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        return configuredMonkeybarsLoopAnim(accessor);
    }

    static StaticAnimation monkeybarsReversedLoopAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        return configuredMonkeybarsLoopAnim(accessor);
    }

    private static StaticAnimation configuredMonkeybarsLoopAnim(
        AnimationManager.AnimationAccessor<StaticAnimation> accessor
    ) {
        StaticAnimation animation = loopAnim(accessor, 0.10F);
        animation.addProperty(AnimationProperty.StaticAnimationProperty.FIXED_HEAD_ROTATION, true);
        animation.addProperty(
            AnimationProperty.StaticAnimationProperty.PLAY_SPEED_MODIFIER,
            (self, entitypatch, speed, prevElapsed, elapsed) -> speed * EpicAscentAnimationConfig.MONKEYBARS_PLAY_SPEED
        );
        animation.addProperty(
            AnimationProperty.StaticAnimationProperty.POSE_MODIFIER,
            (self, pose, entitypatch, time, partialTicks) -> {
                pose.orElseEmpty("Root").translation().set(
                    EpicAscentAnimationConfig.MONKEYBARS_ROOT_BASE_X,
                    EpicAscentAnimationConfig.MONKEYBARS_ROOT_BASE_Y,
                    EpicAscentAnimationConfig.MONKEYBARS_ROOT_BASE_Z
                );
                applyLimitedHeadLook(
                    pose,
                    entitypatch,
                    partialTicks,
                    EpicAscentAnimationConfig.CEILING_HEAD_YAW_LIMIT
                );
            }
        );
        return animation;
    }

    static StaticAnimation ceilingHangIdleAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        StaticAnimation animation = loopAnim(accessor, EpicAscentAnimationConfig.CEILING_HANG_IDLE_TRANSITION);
        animation.addProperty(AnimationProperty.StaticAnimationProperty.FIXED_HEAD_ROTATION, true);
        animation.addProperty(
            AnimationProperty.StaticAnimationProperty.POSE_MODIFIER,
            (self, pose, entitypatch, time, partialTicks) -> {
                pose.orElseEmpty("Root").translation().set(
                    EpicAscentAnimationConfig.CEILING_HANG_IDLE_ROOT_BASE_X,
                    EpicAscentAnimationConfig.CEILING_HANG_IDLE_ROOT_BASE_Y,
                    EpicAscentAnimationConfig.CEILING_HANG_IDLE_ROOT_BASE_Z
                );
                applyLimitedHeadLook(
                    pose,
                    entitypatch,
                    partialTicks,
                    EpicAscentAnimationConfig.CEILING_HEAD_YAW_LIMIT
                );
            }
        );
        return animation;
    }

    static StaticAnimation climbIdleAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        return climbLookLimitedLoopAnim(accessor, EpicAscentAnimationConfig.CLIMB_IDLE_TRANSITION);
    }

    static StaticAnimation wallTransferIdleAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        StaticAnimation animation = new RootLockedTransitionAnimation(
            EpicAscentAnimationConfig.CLIMB_IDLE_TRANSITION,
            accessor,
            EPIC_ASCENT_BIPED
        );
        animation.newTimePair(0.0F, Float.MAX_VALUE)
            .addState(EntityState.TURNING_LOCKED, true);
        addClimbLookProperties(animation);
        return animation;
    }

    private static StaticAnimation climbLookLimitedLoopAnim(
        AnimationManager.AnimationAccessor<StaticAnimation> accessor,
        float transitionTime
    ) {
        StaticAnimation animation = loopAnim(accessor, transitionTime);
        addClimbLookProperties(animation);
        return animation;
    }

    private static void addClimbLookProperties(StaticAnimation animation) {
        animation.addProperty(AnimationProperty.StaticAnimationProperty.FIXED_HEAD_ROTATION, true);
        animation.addProperty(
            AnimationProperty.StaticAnimationProperty.POSE_MODIFIER,
            (self, pose, entitypatch, time, partialTicks) -> applyLimitedHeadLook(
                pose,
                entitypatch,
                partialTicks,
                EpicAscentAnimationConfig.CLIMB_HEAD_YAW_LIMIT
            )
        );
    }

    private static void applyLimitedHeadLook(
        Pose pose,
        yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch<?> entitypatch,
        float partialTicks,
        float yawLimit
    ) {
        if (!pose.hasTransform("Head") || !entitypatch.getArmature().hasJoint("Head")) {
            return;
        }

        LivingEntity entity = entitypatch.getOriginal();
        float previousYaw = Mth.wrapDegrees(entitypatch.getYRotO() - entity.yHeadRotO);
        float currentYaw = Mth.wrapDegrees(entitypatch.getYRot() - entity.yHeadRot);
        float yaw = Mth.clamp(
            Mth.rotLerp(partialTicks, previousYaw, currentYaw),
            -yawLimit,
            yawLimit
        );
        float pitch = -Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());

        OpenMatrix4f inverseHeadTransform = entitypatch.getArmature()
            .getBoundTransformFor(pose, entitypatch.getArmature().searchJointByName("Head"))
            .removeScale()
            .removeTranslation()
            .invert();
        Vec3f pitchAxis = OpenMatrix4f.transform3v(inverseHeadTransform, Vec3f.X_AXIS, null);
        Vec3f yawAxis = OpenMatrix4f.transform3v(inverseHeadTransform, Vec3f.Y_AXIS, null);
        OpenMatrix4f headRotation = OpenMatrix4f.createRotatorDeg(yaw, yawAxis).rotateDeg(pitch, pitchAxis);
        pose.orElseEmpty("Head").frontResult(JointTransform.fromMatrix(headRotation), OpenMatrix4f::mul);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation controlledActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor, ClimbActionType action) {
        ActionAnimation animation = new ActionAnimation(0.05F, (AnimationManager.AnimationAccessor) accessor, EPIC_ASCENT_BIPED);
        addControlledActionProperties(animation);
        return ClimbActionController.attach(animation, action);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation controlledActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor, ClimbActionType action, float playSpeed) {
        ActionAnimation animation = new ActionAnimation(0.05F, (AnimationManager.AnimationAccessor) accessor, EPIC_ASCENT_BIPED);
        addControlledActionProperties(animation);
        animation.addProperty(
            AnimationProperty.StaticAnimationProperty.PLAY_SPEED_MODIFIER,
            (self, entitypatch, speed, prevElapsed, elapsed) -> speed * playSpeed
        );
        return ClimbActionController.attach(animation, action);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation wallMountActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        ActionAnimation animation = new IdleRootAlignedActionAnimation(
            0.05F,
            (AnimationManager.AnimationAccessor) accessor,
            EPIC_ASCENT_BIPED,
            () -> EpicAscentAnimations.CLIMB_IDLE,
            0.0F,
            EpicAscentAnimationConfig.WALL_MOUNT_IDLE_ALIGN_START,
            EpicAscentAnimationConfig.WALL_MOUNT_IDLE_ALIGN_END,
            true
        );
        ClimbActions.WallMount.configureAnimation(animation);
        animation.addProperty(
            AnimationProperty.StaticAnimationProperty.PLAY_SPEED_MODIFIER,
            (self, entitypatch, speed, prevElapsed, elapsed) ->
                speed * EpicAscentAnimationConfig.WALL_MOUNT_PLAY_SPEED
        );
        return ClimbActionController.attach(animation, ClimbActionType.WALL_MOUNT);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation jumpWallMountActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        ActionAnimation animation = new IdleRootAlignedActionAnimation(
            0.05F,
            (AnimationManager.AnimationAccessor) accessor,
            EPIC_ASCENT_BIPED,
            () -> EpicAscentAnimations.CLIMB_IDLE,
            0.0F,
            EpicAscentAnimationConfig.JUMP_WALL_MOUNT_ROOT_ALIGN_START,
            EpicAscentAnimationConfig.JUMP_WALL_MOUNT_ANIMATION_DURATION,
            true,
            true,
            true
        );
        ClimbActions.WallMount.configureJumpAnimation(animation);
        return ClimbActionController.attach(animation, ClimbActionType.JUMP_WALL_MOUNT);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation wallMountIdleBridgeAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        WallMountIdleBridgeAnimation animation = new WallMountIdleBridgeAnimation(
            EpicAscentAnimationConfig.WALL_MOUNT_IDLE_BRIDGE_DURATION,
            (AnimationManager.AnimationAccessor) accessor,
            EPIC_ASCENT_BIPED
        );
        animation.setResourceLocation(TijonsEpicAscentMod.MOD_ID, "biped/climb/idle_bridge_pose");
        animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.MOVE_ON_LINK, false);
        animation.addProperty(
            ActionAnimationProperty.COORD_GET,
            (self, entitypatch, coord, prevElapsed, elapsed) -> new Vec3f()
        );
        animation.newTimePair(0.0F, Float.MAX_VALUE)
            .addState(EntityState.TURNING_LOCKED, true);
        addClimbLookProperties(animation);
        return ClimbActionController.attach(animation, ClimbActionType.WALL_MOUNT_IDLE_BRIDGE);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation leapActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        ActionAnimation animation = new IdleRootAlignedActionAnimation(
            0.05F,
            (AnimationManager.AnimationAccessor) accessor,
            EPIC_ASCENT_BIPED,
            () -> EpicAscentAnimations.CLIMB_IDLE,
            0.0F,
            EpicAscentAnimationConfig.leapUpMoveEnd(),
            EpicAscentAnimationConfig.LEAP_UP_ANIMATION_DURATION,
            true,
            true
        );
        ClimbActions.LeapUp.configureAnimation(animation);
        return ClimbActionController.attach(animation, ClimbActionType.LEAP_UP);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation backLeapActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        ActionAnimation animation = new IdleRootAlignedActionAnimation(
            0.05F,
            (AnimationManager.AnimationAccessor) accessor,
            EPIC_ASCENT_BIPED,
            () -> EpicAscentAnimations.CLIMB_IDLE,
            0.0F,
            EpicAscentAnimationConfig.BACK_LEAP_IDLE_ALIGN_START,
            EpicAscentAnimationConfig.BACK_LEAP_ANIMATION_DURATION,
            true,
            true,
            false,
            new Vec3f(0.0F, 0.0F, EpicAscentAnimationConfig.BACK_LEAP_WALL_VISUAL_OFFSET),
            true
        );
        ClimbActions.BackLeap.configureAnimation(animation);
        return ClimbActionController.attach(animation, ClimbActionType.BACK_LEAP);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation transferToHangActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        ActionAnimation animation = new IdleRootAlignedActionAnimation(
            0.05F,
            (AnimationManager.AnimationAccessor) accessor,
            EPIC_ASCENT_BIPED,
            new Vec3f(
                EpicAscentAnimationConfig.CEILING_HANG_IDLE_ROOT_BASE_X,
                EpicAscentAnimationConfig.CEILING_HANG_IDLE_ROOT_BASE_Y,
                EpicAscentAnimationConfig.CEILING_HANG_IDLE_ROOT_BASE_Z
            ),
            0.0F,
            EpicAscentAnimationConfig.TRANSFER_TO_HANG_IDLE_ALIGN_START,
            EpicAscentAnimationConfig.TRANSFER_TO_HANG_ANIMATION_DURATION,
            new Vec3f(),
            true,
            ClimbActions.TransferToHang::rootVisualHeightOffset,
            EpicAscentAnimationConfig.TRANSFER_TO_HANG_ROOT_FADE_IN_START,
            EpicAscentAnimationConfig.TRANSFER_TO_HANG_ROOT_FADE_IN_END
        );
        ClimbActions.TransferToHang.configureAnimation(animation);
        return ClimbActionController.attach(animation, ClimbActionType.TRANSFER_TO_HANG);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation dropDownActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        ActionAnimation animation = new ActionAnimation(0.05F, (AnimationManager.AnimationAccessor) accessor, EPIC_ASCENT_BIPED);
        ClimbActions.DropDown.configureAnimation(animation);
        return ClimbActionController.attach(animation, ClimbActionType.DROP_DOWN);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation rootMotionActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor, ClimbActionType action) {
        ActionAnimation animation = new ActionAnimation(0.05F, (AnimationManager.AnimationAccessor) accessor, EPIC_ASCENT_BIPED);
        animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.MOVE_VERTICAL, true);
        animation.addProperty(ActionAnimationProperty.MOVE_TIME, TimePairList.create(0.0F, 10.0F));
        animation.addProperty(ActionAnimationProperty.NO_GRAVITY_TIME, TimePairList.create(0.0F, 10.0F));
        return ClimbActionController.attach(animation, action);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation ledgeClimbUpActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        ActionAnimation animation = new ActionAnimation(0.05F, (AnimationManager.AnimationAccessor) accessor, EPIC_ASCENT_BIPED);
        ClimbActions.LedgeClimbUp.configureAnimation(animation);
        return ClimbActionController.attach(animation, ClimbActionType.LEDGE_CLIMB_UP);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation wallTransferActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        ActionAnimation animation = new IdleRootAlignedActionAnimation(
            0.05F,
            (AnimationManager.AnimationAccessor) accessor,
            EPIC_ASCENT_BIPED,
            () -> EpicAscentAnimations.CLIMB_IDLE_REVERSE,
            90.0F,
            EpicAscentAnimationConfig.WALL_TRANSFER_MOVE_START,
            EpicAscentAnimationConfig.WALL_TRANSFER_MOVE_END
        );
        ClimbActions.WallTransferLeft.configureAnimation(animation);
        animation.newTimePair(0.0F, Float.MAX_VALUE)
            .addState(EntityState.TURNING_LOCKED, true);
        return ClimbActionController.attach(animation, ClimbActionType.WALL_TRANSFER_LEFT);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation wallTransferRightActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        ActionAnimation animation = new IdleRootAlignedActionAnimation(
            0.05F,
            (AnimationManager.AnimationAccessor) accessor,
            EPIC_ASCENT_BIPED,
            () -> EpicAscentAnimations.CLIMB_IDLE,
            -90.0F,
            EpicAscentAnimationConfig.WALL_TRANSFER_MOVE_START,
            EpicAscentAnimationConfig.WALL_TRANSFER_MOVE_END
        );
        ClimbActions.WallTransferRight.configureAnimation(animation);
        animation.newTimePair(0.0F, Float.MAX_VALUE)
            .addState(EntityState.TURNING_LOCKED, true);
        return ClimbActionController.attach(animation, ClimbActionType.WALL_TRANSFER_RIGHT);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation wallTransferIdleBridgeAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        WallTransferIdleBridgeAnimation animation = new WallTransferIdleBridgeAnimation(
            EpicAscentAnimationConfig.WALL_TRANSFER_IDLE_BRIDGE_DURATION,
            (AnimationManager.AnimationAccessor) accessor,
            EPIC_ASCENT_BIPED
        );
        animation.setResourceLocation(TijonsEpicAscentMod.MOD_ID, "biped/climb/idle_reverse");
        animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.MOVE_ON_LINK, false);
        animation.addProperty(
            ActionAnimationProperty.COORD_GET,
            (self, entitypatch, coord, prevElapsed, elapsed) -> new Vec3f()
        );
        animation.newTimePair(0.0F, Float.MAX_VALUE)
            .addState(EntityState.TURNING_LOCKED, true);
        addClimbLookProperties(animation);
        return ClimbActionController.attach(animation, ClimbActionType.WALL_TRANSFER_IDLE_BRIDGE);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation wallTransferRightIdleBridgeAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        WallTransferIdleBridgeAnimation animation = new WallTransferIdleBridgeAnimation(
            EpicAscentAnimationConfig.WALL_TRANSFER_IDLE_BRIDGE_DURATION,
            (AnimationManager.AnimationAccessor) accessor,
            EPIC_ASCENT_BIPED
        );
        animation.setResourceLocation(TijonsEpicAscentMod.MOD_ID, "biped/climb/idle_bridge_pose");
        animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.MOVE_ON_LINK, false);
        animation.addProperty(
            ActionAnimationProperty.COORD_GET,
            (self, entitypatch, coord, prevElapsed, elapsed) -> new Vec3f()
        );
        animation.newTimePair(0.0F, Float.MAX_VALUE)
            .addState(EntityState.TURNING_LOCKED, true);
        addClimbLookProperties(animation);
        return ClimbActionController.attach(animation, ClimbActionType.WALL_TRANSFER_RIGHT_IDLE_BRIDGE);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation ledgeDropDownActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        ActionAnimation animation = new IdleRootAlignedActionAnimation(
            0.05F,
            (AnimationManager.AnimationAccessor) accessor,
            EPIC_ASCENT_BIPED,
            new Vec3f(
                EpicAscentAnimationConfig.LEDGE_HANG_IDLE_ROOT_BASE_X,
                EpicAscentAnimationConfig.LEDGE_HANG_IDLE_ROOT_BASE_Y,
                EpicAscentAnimationConfig.LEDGE_HANG_IDLE_ROOT_BASE_Z
            ),
            0.0F,
            EpicAscentAnimationConfig.LEDGE_DROP_IDLE_ALIGN_START,
            EpicAscentAnimationConfig.LEDGE_DROP_IDLE_ALIGN_END
        );
        animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.MOVE_VERTICAL, true);
        animation.addProperty(
            ActionAnimationProperty.MOVE_TIME,
            TimePairList.create(0.0F, EpicAscentAnimationConfig.LEDGE_DROP_CONTACT_TIME)
        );
        animation.addProperty(ActionAnimationProperty.NO_GRAVITY_TIME, TimePairList.create(0.0F, 10.0F));
        animation = ClimbActionController.attach(animation, ClimbActionType.LEDGE_DROP_DOWN);
        return ClimbActions.LedgeDrop.configureAnimation(animation);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation ledgeDropIdleBridgeAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        LedgeDropIdleBridgeAnimation animation = new LedgeDropIdleBridgeAnimation(
            EpicAscentAnimationConfig.LEDGE_DROP_IDLE_BRIDGE_DURATION,
            (AnimationManager.AnimationAccessor) accessor,
            EPIC_ASCENT_BIPED
        );
        animation.setResourceLocation(TijonsEpicAscentMod.MOD_ID, "biped/climb/ledge_hang_idle");
        animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.MOVE_ON_LINK, false);
        animation.addProperty(
            ActionAnimationProperty.COORD_GET,
            (self, entitypatch, coord, prevElapsed, elapsed) -> new Vec3f()
        );
        animation.newTimePair(0.0F, Float.MAX_VALUE)
            .addState(EntityState.TURNING_LOCKED, true);
        addClimbLookProperties(animation);
        return ClimbActionController.attach(animation, ClimbActionType.LEDGE_DROP_IDLE_BRIDGE);
    }

    private static void addControlledActionProperties(ActionAnimation animation) {
        animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
    }
}
