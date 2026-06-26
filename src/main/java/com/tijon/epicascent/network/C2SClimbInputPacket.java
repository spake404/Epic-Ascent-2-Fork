package com.tijon.epicascent.network;

import com.tijon.epicascent.climb.ClimbController;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class C2SClimbInputPacket {
    private final float x;
    private final float y;

    public C2SClimbInputPacket(float x, float y) {
        this.x = x;
        this.y = y;
    }

    public static void encode(C2SClimbInputPacket msg, FriendlyByteBuf buf) {
        buf.writeFloat(msg.x);
        buf.writeFloat(msg.y);
    }

    public static C2SClimbInputPacket decode(FriendlyByteBuf buf) {
        return new C2SClimbInputPacket(buf.readFloat(), buf.readFloat());
    }

    public static void handle(C2SClimbInputPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) {
                return;
            }
            ClimbController.updateClientInput(player, msg.x, msg.y);
        });
        ctx.setPacketHandled(true);
    }
}
