package com.tijon.epicascent.network;

import com.tijon.epicascent.client.ClientWallMountStartData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record WallMountStartS2CPacket(int sequence, Vec3 targetPos, Vec3 wallNormal) {
    public static void encode(WallMountStartS2CPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.sequence);
        writeVec3(buffer, packet.targetPos);
        writeVec3(buffer, packet.wallNormal);
    }

    public static WallMountStartS2CPacket decode(FriendlyByteBuf buffer) {
        return new WallMountStartS2CPacket(
            buffer.readVarInt(),
            readVec3(buffer),
            readVec3(buffer)
        );
    }

    public static void handle(
        WallMountStartS2CPacket packet,
        Supplier<NetworkEvent.Context> contextSupplier
    ) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
            Dist.CLIENT,
            () -> () -> ClientWallMountStartData.receive(
                packet.sequence,
                packet.targetPos,
                packet.wallNormal
            )
        ));
        context.setPacketHandled(true);
    }

    private static void writeVec3(FriendlyByteBuf buffer, Vec3 value) {
        buffer.writeDouble(value.x);
        buffer.writeDouble(value.y);
        buffer.writeDouble(value.z);
    }

    private static Vec3 readVec3(FriendlyByteBuf buffer) {
        return new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
    }
}
