package com.tijon.epicascent.client;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.config.EpicAscentClientConfig;
import com.tijon.epicascent.mixin.client.CameraPositionAccessor;
import net.minecraft.client.CameraType;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ViewportEvent;
import yesman.epicfight.api.client.event.EpicFightClientHooks;

public final class ClientClimbCameraController {
    private static final int EVENT_PRIORITY = 1847;
    private static boolean eventRegistered;
    private static boolean wasClimbing;
    private static boolean suppressEpicFightTps;
    private static boolean transitionActive;
    private static int transitionStartTick;
    private static int transitionDurationTicks;
    private static boolean transitionAngles;
    private static CameraType expectedCameraType;
    private static Vec3 lastRenderedCameraPosition;
    private static Vec3 transitionStartPosition;
    private static float lastRenderedYaw;
    private static float lastRenderedPitch;
    private static float transitionStartYaw;
    private static float transitionStartPitch;

    private ClientClimbCameraController() {
    }

    public static void tick(Minecraft minecraft) {
        ensureRegistered();

        if (minecraft.player == null) {
            reset();
            return;
        }

        boolean climbing = ClientClimbStateTracker.isLatched();
        boolean forceVanillaThirdPerson = EpicAscentClientConfig.forceVanillaThirdPersonOnClimbStart();
        boolean climbStarted = climbing && !wasClimbing;
        boolean climbEnded = !climbing && wasClimbing;
        boolean alreadyThirdPerson = minecraft.options.getCameraType() != CameraType.FIRST_PERSON;

        if (climbStarted) {
            if (forceVanillaThirdPerson && alreadyThirdPerson) {
                minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }

            CameraType cameraType = minecraft.options.getCameraType();
            int duration = cameraType == CameraType.FIRST_PERSON
                ? EpicAscentClientConfig.firstPersonClimbCameraTransitionTicks()
                : EpicAscentClientConfig.climbCameraTransitionTicks();
            beginTransition(minecraft, duration, cameraType, cameraType != CameraType.FIRST_PERSON);
        } else if (forceVanillaThirdPerson
            && climbEnded
            && minecraft.options.getCameraType() == CameraType.THIRD_PERSON_BACK) {
            beginTransition(
                minecraft,
                EpicAscentClientConfig.climbCameraTransitionTicks(),
                CameraType.THIRD_PERSON_BACK,
                true
            );
        } else if (transitionActive && minecraft.options.getCameraType() != expectedCameraType) {
            stopTransition();
        }

        suppressEpicFightTps = forceVanillaThirdPerson
            && climbing
            && minecraft.options.getCameraType() != CameraType.FIRST_PERSON;
        wasClimbing = climbing;
    }

    public static void applyRenderTransition(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        Camera camera = event.getCamera();
        float partialTick = (float) event.getPartialTick();
        Vec3 vanillaPosition = camera.getPosition();
        float vanillaYaw = event.getYaw();
        float vanillaPitch = event.getPitch();

        if (!transitionActive || minecraft.player == null) {
            recordRenderedTransform(vanillaPosition, vanillaYaw, vanillaPitch);
            return;
        }

        if (minecraft.options.getCameraType() != expectedCameraType) {
            stopTransition();
            recordRenderedTransform(vanillaPosition, vanillaYaw, vanillaPitch);
            return;
        }

        float elapsed = minecraft.player.tickCount - transitionStartTick + partialTick;
        float progress = Math.min(1.0F, elapsed / transitionDurationTicks);
        float eased = progress * progress * (3.0F - 2.0F * progress);
        Vec3 blendedPosition = transitionStartPosition.lerp(vanillaPosition, eased);
        ((CameraPositionAccessor) camera).epicascent$setPosition(blendedPosition);
        float renderedYaw = vanillaYaw;
        float renderedPitch = vanillaPitch;
        if (transitionAngles) {
            renderedYaw = transitionStartYaw + Mth.wrapDegrees(vanillaYaw - transitionStartYaw) * eased;
            renderedPitch = Mth.lerp(eased, transitionStartPitch, vanillaPitch);
            event.setYaw(renderedYaw);
            event.setPitch(renderedPitch);
        }
        recordRenderedTransform(blendedPosition, renderedYaw, renderedPitch);

        if (progress >= 1.0F) {
            stopTransition();
            recordRenderedTransform(vanillaPosition, vanillaYaw, vanillaPitch);
        }
    }

    private static void beginTransition(
        Minecraft minecraft,
        int duration,
        CameraType cameraType,
        boolean blendAngles
    ) {
        if (duration <= 0 || lastRenderedCameraPosition == null || minecraft.player == null) {
            stopTransition();
            return;
        }

        transitionActive = true;
        transitionStartTick = minecraft.player.tickCount;
        transitionDurationTicks = duration;
        transitionStartPosition = lastRenderedCameraPosition;
        transitionStartYaw = lastRenderedYaw;
        transitionStartPitch = lastRenderedPitch;
        transitionAngles = blendAngles;
        expectedCameraType = cameraType;
    }

    private static void stopTransition() {
        transitionActive = false;
        transitionAngles = false;
        transitionStartPosition = null;
        expectedCameraType = null;
    }

    private static void recordRenderedTransform(Vec3 position, float yaw, float pitch) {
        lastRenderedCameraPosition = position;
        lastRenderedYaw = yaw;
        lastRenderedPitch = pitch;
    }

    private static void ensureRegistered() {
        if (eventRegistered) {
            return;
        }

        EpicFightClientHooks.Camera.ACTIVATE_TPS_CAMERA.registerEvent(
            event -> {
                if (suppressEpicFightTps) {
                    event.cancel();
                }
            },
            TijonsEpicAscentMod.MOD_ID + ":climb_camera",
            EVENT_PRIORITY
        );
        eventRegistered = true;
    }

    private static void reset() {
        wasClimbing = false;
        suppressEpicFightTps = false;
        stopTransition();
        lastRenderedCameraPosition = null;
    }
}
