package com.tijon.epicascent.client;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.compat.EpicAscentAnimations;
import com.tijon.epicascent.compat.EpicAscentLivingMotions;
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
    private static final float INPUT_DEADZONE = 0.15F;

    private ClientClimbMotionEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void registerClimbLivingAnimations(InitAnimatorEvent event) {
        if (!(event.getEntityPatch() instanceof PlayerPatch<?>)) {
            return;
        }

        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_IDLE, EpicAscentAnimations.CLIMB_IDLE);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_UP, EpicAscentAnimations.CLIMB_UP);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_DOWN, EpicAscentAnimations.CLIMB_DOWN);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_LEFT, EpicAscentAnimations.CLIMB_LEFT);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_RIGHT, EpicAscentAnimations.CLIMB_RIGHT);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_UP_LEFT, EpicAscentAnimations.CLIMB_UP_LEFT);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_UP_RIGHT, EpicAscentAnimations.CLIMB_UP_RIGHT);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_DOWN_LEFT, EpicAscentAnimations.CLIMB_DOWN_LEFT);
        event.getAnimator().addLivingAnimation(EpicAscentLivingMotions.CLIMB_DOWN_RIGHT, EpicAscentAnimations.CLIMB_DOWN_RIGHT);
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

        event.setMotion(motionForInput(ClientClimbInputBridge.currentInputX(), ClientClimbInputBridge.currentInputY()));
    }

    private static EpicAscentLivingMotions motionForInput(float inputX, float inputY) {
        float x = Math.abs(inputX) < INPUT_DEADZONE ? 0.0F : inputX;
        float y = Math.abs(inputY) < INPUT_DEADZONE ? 0.0F : inputY;

        if (y > 0.0F && x < 0.0F) return EpicAscentLivingMotions.CLIMB_UP_LEFT;
        if (y > 0.0F && x > 0.0F) return EpicAscentLivingMotions.CLIMB_UP_RIGHT;
        if (y < 0.0F && x < 0.0F) return EpicAscentLivingMotions.CLIMB_DOWN_LEFT;
        if (y < 0.0F && x > 0.0F) return EpicAscentLivingMotions.CLIMB_DOWN_RIGHT;
        if (y > 0.0F) return EpicAscentLivingMotions.CLIMB_UP;
        if (y < 0.0F) return EpicAscentLivingMotions.CLIMB_DOWN;
        if (x < 0.0F) return EpicAscentLivingMotions.CLIMB_LEFT;
        if (x > 0.0F) return EpicAscentLivingMotions.CLIMB_RIGHT;
        return EpicAscentLivingMotions.CLIMB_IDLE;
    }
}
