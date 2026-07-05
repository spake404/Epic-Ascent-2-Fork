package com.tijon.epicascent.compat;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.ClimbActionController;
import com.tijon.epicascent.climb2.ClimbActionType;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.property.AnimationProperty;
import yesman.epicfight.api.animation.property.AnimationProperty.ActionAnimationProperty;
import yesman.epicfight.api.animation.types.ActionAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.utils.TimePairList;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.model.armature.HumanoidArmature;

@Mod.EventBusSubscriber(modid = TijonsEpicAscentMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class EpicAscentAnimations {
    public static final float WALL_MOUNT_PLAY_SPEED = 1.5F;
    public static final float LEAP_UP_MOVE_START = 0.25F;
    public static final float LEAP_UP_MOVE_END = 1F;
    public static final float LEAP_UP_START_SPEED = 0.75F;
    public static final float LEAP_UP_END_SPEED = 0.0F;
    public static final float LEAP_UP_WALL_STICK_SPEED = 0.0F;

    private static final AssetAccessor<HumanoidArmature> EPIC_ASCENT_BIPED = Armatures.getOrCreate(
        ResourceLocation.fromNamespaceAndPath(TijonsEpicAscentMod.MOD_ID, "entity/biped"),
        HumanoidArmature::new
    );

    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_IDLE;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_UP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_DOWN;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_LEFT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_RIGHT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_UP_LEFT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_UP_RIGHT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_DOWN_LEFT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_DOWN_RIGHT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_DROP_DOWN;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_LEAP_UP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> WALL_MOUNT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> WALL_DISMOUNT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> LEDGE_CLIMB_UP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> LEDGE_DROP_DOWN;

    private EpicAscentAnimations() {
    }

    @SubscribeEvent
    public static void registerAnimations(AnimationManager.AnimationRegistryEvent event) {
        event.newBuilder(TijonsEpicAscentMod.MOD_ID, builder -> {
            CLIMB_IDLE = builder.nextAccessor("biped/climb/idle", accessor -> loopAnim(accessor));
            CLIMB_UP = builder.nextAccessor("biped/climb/up", accessor -> loopAnim(accessor));
            CLIMB_DOWN = builder.nextAccessor("biped/climb/down", accessor -> loopAnim(accessor));
            CLIMB_LEFT = builder.nextAccessor("biped/climb/left", accessor -> loopAnim(accessor));
            CLIMB_RIGHT = builder.nextAccessor("biped/climb/right", accessor -> loopAnim(accessor));
            CLIMB_UP_LEFT = builder.nextAccessor("biped/climb/up_left", accessor -> loopAnim(accessor));
            CLIMB_UP_RIGHT = builder.nextAccessor("biped/climb/up_right", accessor -> loopAnim(accessor));
            CLIMB_DOWN_LEFT = builder.nextAccessor("biped/climb/down_left", accessor -> loopAnim(accessor));
            CLIMB_DOWN_RIGHT = builder.nextAccessor("biped/climb/down_right", accessor -> loopAnim(accessor));
            CLIMB_DROP_DOWN = builder.nextAccessor("biped/climb/drop_down", accessor -> controlledActionAnim(accessor, ClimbActionType.DROP_DOWN));
            CLIMB_LEAP_UP = builder.nextAccessor("biped/climb/leap_up", accessor -> leapActionAnim(accessor));
            WALL_MOUNT = builder.nextAccessor("biped/climb/wall_mount", accessor -> controlledActionAnim(accessor, ClimbActionType.WALL_MOUNT, WALL_MOUNT_PLAY_SPEED));
            WALL_DISMOUNT = builder.nextAccessor("biped/climb/wall_dismount", accessor -> controlledActionAnim(accessor, ClimbActionType.WALL_DISMOUNT));
            LEDGE_CLIMB_UP = builder.nextAccessor("biped/climb/ledge_climb_up", accessor -> rootMotionActionAnim(accessor, ClimbActionType.LEDGE_CLIMB_UP));
            LEDGE_DROP_DOWN = builder.nextAccessor("biped/climb/ledge_drop_down", accessor -> rootMotionActionAnim(accessor, ClimbActionType.LEDGE_DROP_DOWN));
        });
    }

    private static StaticAnimation loopAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        return new StaticAnimation(0.05F, true, accessor, EPIC_ASCENT_BIPED);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static ActionAnimation controlledActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor, ClimbActionType action) {
        ActionAnimation animation = new ActionAnimation(0.05F, (AnimationManager.AnimationAccessor) accessor, EPIC_ASCENT_BIPED);
        addControlledActionProperties(animation);
        return ClimbActionController.attach(animation, action);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static ActionAnimation controlledActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor, ClimbActionType action, float playSpeed) {
        ActionAnimation animation = new ActionAnimation(0.05F, (AnimationManager.AnimationAccessor) accessor, EPIC_ASCENT_BIPED);
        addControlledActionProperties(animation);
        animation.addProperty(
            AnimationProperty.StaticAnimationProperty.PLAY_SPEED_MODIFIER,
            (self, entitypatch, speed, prevElapsed, elapsed) -> speed * playSpeed
        );
        return ClimbActionController.attach(animation, action);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static ActionAnimation leapActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        ActionAnimation animation = new ActionAnimation(0.05F, (AnimationManager.AnimationAccessor) accessor, EPIC_ASCENT_BIPED);
        animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.COORD_GET, (self, entitypatch, coord, prevElapsed, elapsed) -> new Vec3f());
        ClimbActionController.attachLeapWallDistanceBeginEvent(animation);
        ClimbActionController.attachLeapMovementEvent(
            animation,
            LEAP_UP_MOVE_START,
            LEAP_UP_MOVE_END,
            LEAP_UP_START_SPEED,
            LEAP_UP_END_SPEED,
            LEAP_UP_WALL_STICK_SPEED
        );
        return ClimbActionController.attach(animation, ClimbActionType.LEAP_UP);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static ActionAnimation rootMotionActionAnim(AnimationManager.AnimationAccessor<StaticAnimation> accessor, ClimbActionType action) {
        ActionAnimation animation = new ActionAnimation(0.05F, (AnimationManager.AnimationAccessor) accessor, EPIC_ASCENT_BIPED);
        animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.MOVE_VERTICAL, true);
        animation.addProperty(ActionAnimationProperty.MOVE_TIME, TimePairList.create(0.0F, 10.0F));
        animation.addProperty(ActionAnimationProperty.NO_GRAVITY_TIME, TimePairList.create(0.0F, 10.0F));
        return ClimbActionController.attach(animation, action);
    }

    private static void addControlledActionProperties(ActionAnimation animation) {
        animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
        animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
    }

}
