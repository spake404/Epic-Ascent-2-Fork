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
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_IDLE_REVERSE;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> LEDGE_HANG_IDLE;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> MONKEYBARS;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> MONKEYBARS_REVERSED;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CEILING_HANG_IDLE;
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
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_BACK_LEAP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> WALL_MOUNT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> JUMP_WALL_MOUNT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> WALL_MOUNT_IDLE_BRIDGE;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> WALL_DISMOUNT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> WALL_TRANSFER_LEFT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> WALL_TRANSFER_IDLE_BRIDGE;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> WALL_TRANSFER_RIGHT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> WALL_TRANSFER_RIGHT_IDLE_BRIDGE;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> LEDGE_CLIMB_UP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> LEDGE_DROP_DOWN;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> LEDGE_DROP_IDLE_BRIDGE;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> TRANSFER_TO_HANG;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> STAMINA_SLIP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> STAMINA_FALL;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> STAMINA_RECOVER;

    private EpicAscentAnimations() {
    }

    @SubscribeEvent
    public static void registerAnimations(AnimationManager.AnimationRegistryEvent event) {
        event.newBuilder(TijonsEpicAscentMod.MOD_ID, builder -> {
            CLIMB_IDLE = builder.nextAccessor("biped/climb/idle", EpicAscentAnimationFactory::climbIdleAnim);
            CLIMB_IDLE_REVERSE = builder.nextAccessor(
                "biped/climb/idle_reverse",
                EpicAscentAnimationFactory::wallTransferIdleAnim
            );
            LEDGE_HANG_IDLE = builder.nextAccessor("biped/climb/ledge_hang_idle", EpicAscentAnimationFactory::ledgeHangIdleAnim);
            MONKEYBARS = builder.nextAccessor(
                "biped/climb/monkeybars",
                EpicAscentAnimationFactory::monkeybarsLoopAnim
            );
            MONKEYBARS_REVERSED = builder.nextAccessor(
                "biped/climb/monkeybars_reversed",
                EpicAscentAnimationFactory::monkeybarsReversedLoopAnim
            );
            CEILING_HANG_IDLE = builder.nextAccessor(
                "biped/climb/hang_idle_right_hand",
                EpicAscentAnimationFactory::ceilingHangIdleAnim
            );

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

            CLIMB_DROP_DOWN = builder.nextAccessor("biped/climb/drop_down", EpicAscentAnimationFactory::dropDownActionAnim);
            CLIMB_LEAP_UP = builder.nextAccessor("biped/climb/leap_up", EpicAscentAnimationFactory::leapActionAnim);
            CLIMB_BACK_LEAP = builder.nextAccessor(
                "biped/climb/climb_back_leap",
                EpicAscentAnimationFactory::backLeapActionAnim
            );
            TRANSFER_TO_HANG = builder.nextAccessor(
                "biped/climb/transfer_to_hang",
                EpicAscentAnimationFactory::transferToHangActionAnim
            );
            WALL_MOUNT = builder.nextAccessor(
                "biped/climb/wall_mount",
                EpicAscentAnimationFactory::wallMountActionAnim
            );
            JUMP_WALL_MOUNT = builder.nextAccessor(
                "biped/climb/jump_slip",
                EpicAscentAnimationFactory::jumpWallMountActionAnim
            );
            WALL_MOUNT_IDLE_BRIDGE = builder.nextAccessor(
                "biped/climb/wall_mount_idle_bridge",
                EpicAscentAnimationFactory::wallMountIdleBridgeAnim
            );
            WALL_DISMOUNT = builder.nextAccessor("biped/climb/wall_dismount", accessor ->
                EpicAscentAnimationFactory.controlledActionAnim(accessor, ClimbActionType.WALL_DISMOUNT));
            WALL_TRANSFER_LEFT = builder.nextAccessor(
                "biped/climb/wall_transfer_left",
                EpicAscentAnimationFactory::wallTransferActionAnim
            );
            WALL_TRANSFER_IDLE_BRIDGE = builder.nextAccessor(
                "biped/climb/wall_transfer_idle_bridge",
                EpicAscentAnimationFactory::wallTransferIdleBridgeAnim
            );
            WALL_TRANSFER_RIGHT = builder.nextAccessor(
                "biped/climb/wall_transfer_right",
                EpicAscentAnimationFactory::wallTransferRightActionAnim
            );
            WALL_TRANSFER_RIGHT_IDLE_BRIDGE = builder.nextAccessor(
                "biped/climb/wall_transfer_right_idle_bridge",
                EpicAscentAnimationFactory::wallTransferRightIdleBridgeAnim
            );
            LEDGE_CLIMB_UP = builder.nextAccessor(
                "biped/climb/ledge_climb_up",
                EpicAscentAnimationFactory::ledgeClimbUpActionAnim
            );
            LEDGE_DROP_DOWN = builder.nextAccessor("biped/climb/ledge_drop_down", EpicAscentAnimationFactory::ledgeDropDownActionAnim);
            LEDGE_DROP_IDLE_BRIDGE = builder.nextAccessor(
                "biped/climb/ledge_drop_idle_bridge",
                EpicAscentAnimationFactory::ledgeDropIdleBridgeAnim
            );

            STAMINA_SLIP = builder.nextAccessor(
                "biped/climb/stamina_slip",
                EpicAscentAnimationFactory::staminaSlipActionAnim
            );
            STAMINA_FALL = builder.nextAccessor(
                "biped/climb/stamina_fall",
                EpicAscentAnimationFactory::staminaFallActionAnim
            );
            STAMINA_RECOVER = builder.nextAccessor(
                "biped/climb/stamina_recover",
                EpicAscentAnimationFactory::staminaTestAnim
            );
        });
    }

}
