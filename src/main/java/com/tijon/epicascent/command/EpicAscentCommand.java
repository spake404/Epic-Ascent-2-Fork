package com.tijon.epicascent.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.tijon.epicascent.compat.EpicAscentAnimations;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public final class EpicAscentCommand {
    private static final Map<String, AssetAccessor<? extends StaticAnimation>> ANIMS = Map.ofEntries(
        Map.entry("idle", EpicAscentAnimations.CLIMB_IDLE),
        Map.entry("up", EpicAscentAnimations.CLIMB_UP),
        Map.entry("down", EpicAscentAnimations.CLIMB_DOWN),
        Map.entry("left", EpicAscentAnimations.CLIMB_LEFT),
        Map.entry("right", EpicAscentAnimations.CLIMB_RIGHT),
        Map.entry("ne", EpicAscentAnimations.CLIMB_NE),
        Map.entry("nw", EpicAscentAnimations.CLIMB_NW),
        Map.entry("se", EpicAscentAnimations.CLIMB_SE),
        Map.entry("sw", EpicAscentAnimations.CLIMB_SW),
        Map.entry("drop", EpicAscentAnimations.CLIMB_DROP),
        Map.entry("leap", EpicAscentAnimations.CLIMB_LEAP),
        Map.entry("jumpslip", EpicAscentAnimations.CLIMB_JUMP_SLIP),
        Map.entry("rainslip", EpicAscentAnimations.CLIMB_RAIN_SLIP),
        Map.entry("mount", EpicAscentAnimations.WALL_MOUNT),
        Map.entry("dismount", EpicAscentAnimations.WALL_DISMOUNT),
        Map.entry("ledgedrop", EpicAscentAnimations.LEDGE_DROP_DOWN),
        Map.entry("ledgeclimb", EpicAscentAnimations.LEDGE_CLIMB_UP)
    );

    private EpicAscentCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal("epicascent")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("anim")
                    .then(Commands.argument("name", StringArgumentType.word())
                        .suggests(EpicAscentCommand::suggestAnimations)
                        .executes(ctx -> play(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))
        );
    }

    private static CompletableFuture<Suggestions> suggestAnimations(CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        String lower = builder.getRemaining().toLowerCase(Locale.ROOT);
        for (String key : ANIMS.keySet()) {
            if (key.startsWith(lower)) {
                builder.suggest(key);
            }
        }
        return builder.buildFuture();
    }

    private static int play(CommandSourceStack source, String name) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("Run this command as a player."));
            return 0;
        }

        AssetAccessor<? extends StaticAnimation> animation = ANIMS.get(name.toLowerCase(Locale.ROOT));
        if (animation == null) {
            source.sendFailure(Component.literal("Unknown animation: " + name));
            return 0;
        }

        PlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(player, PlayerPatch.class);
        if (patch == null) {
            source.sendFailure(Component.literal("Epic Fight player patch not available."));
            return 0;
        }

        if (patch.isVanillaMode()) {
            patch.toEpicFightMode(true);
        }
        patch.playAnimationSynchronized(animation, 0.0F);
        source.sendSuccess(() -> Component.literal("Played animation: " + name), false);
        return 1;
    }
}
