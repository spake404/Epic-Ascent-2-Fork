package com.tijon.epicascent.animation;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.action.ClimbActionType;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.types.StaticAnimation;

@Mod.EventBusSubscriber(modid = TijonsEpicAscentMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class EpicAscentAnimations {
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_IDLE;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> LEDGE_HANG_IDLE;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_UP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_DOWN;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_LEFT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_RIGHT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_UP_LEFT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_UP_RIGHT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_DOWN_LEFT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_DOWN_RIGHT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_UP_STEP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_DOWN_STEP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_LEFT_STEP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_RIGHT_STEP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_UP_LEFT_STEP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_UP_RIGHT_STEP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_DOWN_LEFT_STEP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_DOWN_RIGHT_STEP;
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
            CLIMB_IDLE = builder.nextAccessor("biped/climb/idle", accessor ->
                EpicAscentAnimationFactory.loopAnim(accessor, EpicAscentAnimationConfig.CLIMB_IDLE_TRANSITION));
            LEDGE_HANG_IDLE = builder.nextAccessor("biped/climb/ledge_hang_idle", EpicAscentAnimationFactory::ledgeHangIdleAnim);

            CLIMB_UP = builder.nextAccessor("biped/climb/up", accessor ->
                EpicAscentAnimationFactory.climbLoopAnim(accessor));
            CLIMB_DOWN = builder.nextAccessor("biped/climb/down", accessor ->
                EpicAscentAnimationFactory.climbLoopAnim(accessor));
            CLIMB_LEFT = builder.nextAccessor("biped/climb/left", accessor ->
                EpicAscentAnimationFactory.climbLoopAnim(accessor));
            CLIMB_RIGHT = builder.nextAccessor("biped/climb/right", accessor ->
                EpicAscentAnimationFactory.climbLoopAnim(accessor));
            CLIMB_UP_LEFT = builder.nextAccessor("biped/climb/up_left", accessor ->
                EpicAscentAnimationFactory.climbLoopAnim(accessor));
            CLIMB_UP_RIGHT = builder.nextAccessor("biped/climb/up_right", accessor ->
                EpicAscentAnimationFactory.climbLoopAnim(accessor));
            CLIMB_DOWN_LEFT = builder.nextAccessor("biped/climb/down_left", accessor ->
                EpicAscentAnimationFactory.climbLoopAnim(accessor));
            CLIMB_DOWN_RIGHT = builder.nextAccessor("biped/climb/down_right", accessor ->
                EpicAscentAnimationFactory.climbLoopAnim(accessor));

            CLIMB_UP_STEP = builder.nextAccessor("biped/climb/up_step", accessor ->
                EpicAscentAnimationFactory.stepActionAnim(accessor, ClimbActionType.STEP_UP));
            CLIMB_DOWN_STEP = builder.nextAccessor("biped/climb/down_step", accessor ->
                EpicAscentAnimationFactory.stepActionAnim(accessor, ClimbActionType.STEP_DOWN));
            CLIMB_LEFT_STEP = builder.nextAccessor("biped/climb/left_step", accessor ->
                EpicAscentAnimationFactory.stepActionAnim(accessor, ClimbActionType.STEP_LEFT));
            CLIMB_RIGHT_STEP = builder.nextAccessor("biped/climb/right_step", accessor ->
                EpicAscentAnimationFactory.stepActionAnim(accessor, ClimbActionType.STEP_RIGHT));
            CLIMB_UP_LEFT_STEP = builder.nextAccessor("biped/climb/up_left_step", accessor ->
                EpicAscentAnimationFactory.stepActionAnim(accessor, ClimbActionType.STEP_UP_LEFT));
            CLIMB_UP_RIGHT_STEP = builder.nextAccessor("biped/climb/up_right_step", accessor ->
                EpicAscentAnimationFactory.stepActionAnim(accessor, ClimbActionType.STEP_UP_RIGHT));
            CLIMB_DOWN_LEFT_STEP = builder.nextAccessor("biped/climb/down_left_step", accessor ->
                EpicAscentAnimationFactory.stepActionAnim(accessor, ClimbActionType.STEP_DOWN_LEFT));
            CLIMB_DOWN_RIGHT_STEP = builder.nextAccessor("biped/climb/down_right_step", accessor ->
                EpicAscentAnimationFactory.stepActionAnim(accessor, ClimbActionType.STEP_DOWN_RIGHT));

            CLIMB_DROP_DOWN = builder.nextAccessor("biped/climb/drop_down", accessor ->
                EpicAscentAnimationFactory.controlledActionAnim(accessor, ClimbActionType.DROP_DOWN));
            CLIMB_LEAP_UP = builder.nextAccessor("biped/climb/leap_up", EpicAscentAnimationFactory::leapActionAnim);
            WALL_MOUNT = builder.nextAccessor("biped/climb/wall_mount", accessor ->
                EpicAscentAnimationFactory.controlledActionAnim(
                    accessor,
                    ClimbActionType.WALL_MOUNT,
                    EpicAscentAnimationConfig.WALL_MOUNT_PLAY_SPEED
                ));
            WALL_DISMOUNT = builder.nextAccessor("biped/climb/wall_dismount", accessor ->
                EpicAscentAnimationFactory.controlledActionAnim(accessor, ClimbActionType.WALL_DISMOUNT));
            LEDGE_CLIMB_UP = builder.nextAccessor("biped/climb/ledge_climb_up", accessor ->
                EpicAscentAnimationFactory.rootMotionActionAnim(accessor, ClimbActionType.LEDGE_CLIMB_UP));
            LEDGE_DROP_DOWN = builder.nextAccessor("biped/climb/ledge_drop_down", EpicAscentAnimationFactory::ledgeDropDownActionAnim);
        });
    }

}
