package com.tijon.epicascent.network;

import com.tijon.epicascent.climb.ClimbController;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class C2SClimbActionPacket {
    public enum Action {
        LEAP,
        DROP
    }

    private final Action action;
    private final float inputY;
    private final boolean shiftDown;

    public C2SClimbActionPacket(Action action) {
        this(action, 0.0F, false);
    }

    public C2SClimbActionPacket(Action action, float inputY, boolean shiftDown) {
        this.action = action;
        this.inputY = inputY;
        this.shiftDown = shiftDown;
    }

    public static void encode(C2SClimbActionPacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.action);
        buf.writeFloat(msg.inputY);
        buf.writeBoolean(msg.shiftDown);
    }

    public static C2SClimbActionPacket decode(FriendlyByteBuf buf) {
        Action action = buf.readEnum(Action.class);
        float inputY = buf.readFloat();
        boolean shiftDown = buf.readBoolean();
        return new C2SClimbActionPacket(action, inputY, shiftDown);
    }

    public static void handle(C2SClimbActionPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) {
                return;
            }

            if (msg.action == Action.LEAP) {
                ClimbController.requestLeap(player);
            } else if (msg.action == Action.DROP) {
                ClimbController.requestDrop(player, msg.inputY, msg.shiftDown);
            }
        });
        ctx.setPacketHandled(true);
    }
}
