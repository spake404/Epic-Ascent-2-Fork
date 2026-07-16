package com.tijon.epicascent.client;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.ClimbDebug;
import com.tijon.epicascent.climb2.ClimbOrientation;
import com.tijon.epicascent.climb2.action.DirectLedgeClimbCurveCache;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;

public final class ClientDirectLedgeClimbStartData {
    private ClientDirectLedgeClimbStartData() {
    }

    public static void receive(int newSequence, Vec3 newAnchorPos, Vec3 newWallNormal) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }

        Vec3 entryCorrection = newAnchorPos.subtract(minecraft.player.position());
        DirectLedgeClimbCurveCache.store(
            newSequence,
            minecraft.player.tickCount,
            entryCorrection,
            newWallNormal
        );
        minecraft.player.setDeltaMovement(Vec3.ZERO);

        LocalPlayerPatch patch = EpicFightCapabilities.getLocalPlayerPatch(minecraft.player);
        if (patch != null && newWallNormal.lengthSqr() >= 1.0E-6D) {
            float targetYaw = ClimbOrientation.modelYawFacingWall(newWallNormal);
            patch.setYRotO(targetYaw);
            patch.setModelYRot(targetYaw, false);
        }

        if (ClimbDebug.ENABLED) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:low_wall_debug] stage=client_jump_ledge_start_data sequence={} tick={} startPos={} anchorPos={} entryCorrection={} wallNormal={}",
                newSequence,
                minecraft.player.tickCount,
                minecraft.player.position(),
                newAnchorPos,
                entryCorrection,
                newWallNormal
            );
        }
    }
}
