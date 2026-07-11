package com.tijon.epicascent.animation;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.action.ClimbActionController;
import com.tijon.epicascent.climb2.action.ClimbActionType;
import com.tijon.epicascent.climb2.action.ClimbActions;
import net.minecraft.resources.ResourceLocation;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.property.AnimationProperty;
import yesman.epicfight.api.animation.property.AnimationProperty.ActionAnimationProperty;
import yesman.epicfight.api.animation.types.ActionAnimation;
import yesman.epicfight.api.animation.types.EntityState;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.utils.TimePairList;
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

    static StaticAnimation ledgeHangIdleAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        StaticAnimation animation = loopAnim(accessor, 0.0F);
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
        StaticAnimation animation = loopAnim(accessor);
        animation.addProperty(
            AnimationProperty.StaticAnimationProperty.PLAY_SPEED_MODIFIER,
            (self, entitypatch, speed, prevElapsed, elapsed) -> speed * EpicAscentAnimationConfig.CLIMB_MOVE_PLAY_SPEED
        );
        return animation;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static ActionAnimation stepActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor, ClimbActionType action) {
        ActionAnimation animation = new ActionAnimation(0.05F, (AnimationManager.AnimationAccessor) accessor, EPIC_ASCENT_BIPED);
        addControlledActionProperties(animation);
        animation.addProperty(ActionAnimationProperty.COORD_GET, (self, entitypatch, coord, prevElapsed, elapsed) -> new Vec3f());
        animation.addProperty(
            AnimationProperty.StaticAnimationProperty.PLAY_SPEED_MODIFIER,
            (self, entitypatch, speed, prevElapsed, elapsed) -> speed * EpicAscentAnimationConfig.STEP_PLAY_SPEED
        );
        ClimbActionController.attachStepMoveEvent(animation, action, EpicAscentAnimationConfig.STEP_MOVE_EVENT_TIME);
        return ClimbActionController.attach(animation, action);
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
    static ActionAnimation leapActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        ActionAnimation animation = new ActionAnimation(0.05F, (AnimationManager.AnimationAccessor) accessor, EPIC_ASCENT_BIPED);
        ClimbActions.LeapUp.configureAnimation(animation);
        return ClimbActionController.attach(animation, ClimbActionType.LEAP_UP);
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
    static ActionAnimation ledgeDropDownActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        ActionAnimation animation = rootMotionActionAnim(accessor, ClimbActionType.LEDGE_DROP_DOWN);
        return ClimbActions.LedgeDrop.configureAnimation(animation);
    }

    private static void addControlledActionProperties(ActionAnimation animation) {
        animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
    }
}
