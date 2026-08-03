package com.tijon.epicascent.client;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.animation.EpicAscentAnimations;
import com.tijon.epicascent.animation.EpicAscentLivingMotions;
import com.tijon.epicascent.animation.WallTransferIdleBridgeAnimation;
import com.tijon.epicascent.climb2.ClimbDebug;
import com.tijon.epicascent.climb2.ClimbState;
import com.tijon.epicascent.climb2.action.ClimbActionController;
import com.tijon.epicascent.climb2.action.ClimbActionType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import yesman.epicfight.api.client.forgeevent.UpdatePlayerMotionEvent;
import yesman.epicfight.api.forgeevent.InitAnimatorEvent;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

@Mod.EventBusSubscriber(modid = TijonsEpicAscentMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientClimbMotionEvents {
    private static boolean clientHooksRegistered;

    private ClientClimbMotionEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void registerClimbLivingAnimations(InitAnimatorEvent event) {
        registerClientHooks();
        if (!(event.getEntityPatch() instanceof PlayerPatch<?>)) {
            return;
        }

        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_IDLE, EpicAscentAnimations.CLIMB_IDLE);
        event.getAnimator().addLivingAnimation(
            EpicAscentLivingMotions.CLIMB_IDLE_REVERSE,
            EpicAscentAnimations.CLIMB_IDLE_REVERSE
        );
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.LEDGE_HANG_IDLE, EpicAscentAnimations.LEDGE_HANG_IDLE);
        event.getAnimator().addLivingAnimation(
            EpicAscentLivingMotions.MONKEYBARS,
            EpicAscentAnimations.MONKEYBARS
        );
        event.getAnimator().addLivingAnimation(
            EpicAscentLivingMotions.MONKEYBARS_IDLE,
            EpicAscentAnimations.CEILING_HANG_IDLE
        );
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_UP, EpicAscentAnimations.CLIMB_UP);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_DOWN, EpicAscentAnimations.CLIMB_DOWN);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_LEFT, EpicAscentAnimations.CLIMB_LEFT);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_RIGHT, EpicAscentAnimations.CLIMB_RIGHT);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_UP_LEFT, EpicAscentAnimations.CLIMB_UP_LEFT);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_UP_RIGHT, EpicAscentAnimations.CLIMB_UP_RIGHT);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_DOWN_LEFT, EpicAscentAnimations.CLIMB_DOWN_LEFT);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_DOWN_RIGHT, EpicAscentAnimations.CLIMB_DOWN_RIGHT);

        if (event.getEntityPatch().isLogicalClient()) {
            ClientAnimationWarmup.warmNow();
        }
    }

    private static void registerClientHooks() {
        if (clientHooksRegistered) {
            return;
        }

        ClimbActionController.setClientLedgeDropPullHandler(ClientClimbPrediction::applyLedgeDropPull);
        WallTransferIdleBridgeAnimation.setClientTargetYawResolver(entitypatch -> {
            LocalPlayer player = Minecraft.getInstance().player;
            return player != null && entitypatch.getOriginal() == player
                ? ClientClimbStateTracker.wallTransferTargetYaw()
                : Double.NaN;
        });
        clientHooksRegistered = true;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            ClientAnimationWarmup.tick();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void chooseClimbLivingMotion(UpdatePlayerMotionEvent.BaseLayer event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || event.getPlayerPatch().getOriginal() != player) {
            return;
        }

        if (event.inaction()) {
            logLeapMotion(player, true, "base_layer_skip_inaction", "none");
            return;
        }

        ClimbActionType activeAction = ClientClimbStateTracker.action();
        boolean actionReturnGap = ClientClimbStateTracker.isActionMode()
            && (activeAction == ClimbActionType.LEAP_UP
                || activeAction == ClimbActionType.BACK_LEAP
                || activeAction == ClimbActionType.STAMINA_SLIP
                || activeAction == ClimbActionType.STAMINA_FALL
                || activeAction == ClimbActionType.TRANSFER_TO_HANG
                || activeAction == ClimbActionType.WALL_MOUNT
                || activeAction == ClimbActionType.JUMP_WALL_MOUNT
                || activeAction == ClimbActionType.WALL_MOUNT_IDLE_BRIDGE);
        if (!ClientClimbStateTracker.isWallMode()
            && !ClientClimbStateTracker.isCeilingMode()
            && !actionReturnGap) {
            logLeapMotion(player, false, "base_layer_skip_not_wall", "none");
            return;
        }

        boolean monkeybarsMotion = ClientClimbStateTracker.isCeilingMode()
            || activeAction == ClimbActionType.TRANSFER_TO_HANG;
        boolean monkeybarsMoving = ClientClimbStateTracker.isCeilingMode()
            && ClientClimbStateTracker.state() == ClimbState.CEILING_MOVE;
        EpicAscentLivingMotions selectedMotion = monkeybarsMotion
            ? monkeybarsMoving ? EpicAscentLivingMotions.MONKEYBARS : EpicAscentLivingMotions.MONKEYBARS_IDLE
            : actionReturnGap ? EpicAscentLivingMotions.CLIMB_IDLE : ClientClimbMotionSelector.motionForInput(
                ClientClimbInputBridge.currentInputX(),
                ClientClimbInputBridge.currentInputY(),
                ClientClimbStateTracker.isWallTransferIdleReverse(),
                ClientClimbStateTracker.isLedgeHangIdle()
            );
        event.setMotion(selectedMotion);
        logLeapMotion(
            player,
            false,
            actionReturnGap ? "base_layer_set_action_return_idle" : "base_layer_set_motion",
            selectedMotion.name()
        );
    }

    private static void logLeapMotion(LocalPlayer player, boolean inaction, String stage, String selectedMotion) {
        if (!ClientClimbStateTracker.isLeapDebugWindowActive()) {
            return;
        }

        ClimbDebug.logLeapClientMotion(
            stage,
            player.tickCount,
            player.position(),
            player.getDeltaMovement(),
            ClientClimbStateTracker.mode(),
            ClientClimbStateTracker.state(),
            ClientClimbStateTracker.action(),
            inaction,
            ClientClimbInputBridge.currentInputX(),
            ClientClimbInputBridge.currentInputY(),
            selectedMotion,
            ClientClimbStateTracker.wallNormal(),
            ClientClimbStateTracker.anchorPos()
        );
    }

}
