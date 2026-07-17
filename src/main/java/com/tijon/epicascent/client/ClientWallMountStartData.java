package com.tijon.epicascent.client;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.ClimbDebug;
import com.tijon.epicascent.climb2.ClimbOrientation;
import com.tijon.epicascent.climb2.action.WallMountCurveCache;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

public final class ClientWallMountStartData {
    private ClientWallMountStartData() {
    }

    public static void receive(int sequence, Vec3 targetPos, Vec3 wallNormal) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }

        WallMountCurveCache.store(sequence, minecraft.player.tickCount, targetPos, wallNormal);
        minecraft.player.setDeltaMovement(Vec3.ZERO);

        LocalPlayerPatch patch = EpicFightCapabilities.getLocalPlayerPatch(minecraft.player);
        if (patch != null && wallNormal.lengthSqr() >= 1.0E-6D) {
            float targetYaw = ClimbOrientation.modelYawFacingWall(wallNormal);
            patch.setYRotO(targetYaw);
            patch.setModelYRot(targetYaw, false);
        }

        if (ClimbDebug.ENABLED) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:wall_mount_debug] stage=client_start_data sequence={} tick={} start={} target={} delta={} wallNormal={}",
                sequence,
                minecraft.player.tickCount,
                minecraft.player.position(),
                targetPos,
                targetPos.subtract(minecraft.player.position()),
                wallNormal
            );
        }
    }
}
