package com.tijon.epicascent.client;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.animation.EpicAscentAnimations;
import com.tijon.epicascent.animation.EpicAscentLivingMotions;
import com.tijon.epicascent.animation.WallTransferIdleBridgeAnimation;
import com.tijon.epicascent.climb2.action.ClimbActionController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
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
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_UP, EpicAscentAnimations.CLIMB_UP);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_DOWN, EpicAscentAnimations.CLIMB_DOWN);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_LEFT, EpicAscentAnimations.CLIMB_LEFT);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_RIGHT, EpicAscentAnimations.CLIMB_RIGHT);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_UP_LEFT, EpicAscentAnimations.CLIMB_UP_LEFT);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_UP_RIGHT, EpicAscentAnimations.CLIMB_UP_RIGHT);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_DOWN_LEFT, EpicAscentAnimations.CLIMB_DOWN_LEFT);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_DOWN_RIGHT, EpicAscentAnimations.CLIMB_DOWN_RIGHT);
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

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void chooseClimbLivingMotion(UpdatePlayerMotionEvent.BaseLayer event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || event.getPlayerPatch().getOriginal() != player) {
            return;
        }

        if (event.inaction()) {
            return;
        }

        if (!ClientClimbStateTracker.isWallMode()) {
            return;
        }

        event.setMotion(ClientClimbMotionSelector.motionForInput(
            ClientClimbInputBridge.currentInputX(),
            ClientClimbInputBridge.currentInputY(),
            ClientClimbStateTracker.isWallTransferIdleReverse(),
            ClientClimbStateTracker.isLedgeHangIdle()
        ));
    }

}
