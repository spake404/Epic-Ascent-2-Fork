package com.tijon.epicascent;

import com.mojang.logging.LogUtils;
import com.tijon.epicascent.climb.ClimbController;
import com.tijon.epicascent.command.EpicAscentCommand;
import com.tijon.epicascent.compat.EpicFightCompat;
import com.tijon.epicascent.config.EpicAscentConfig;
import com.tijon.epicascent.network.ModNet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.ModLoadingContext;
import org.slf4j.Logger;

@Mod(TijonsEpicAscentMod.MOD_ID)
public class TijonsEpicAscentMod {
    public static final String MOD_ID = "epicascent";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TijonsEpicAscentMod() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, EpicAscentConfig.SPEC);
        EpicFightCompat.init();
        ModNet.init();
        MinecraftForge.EVENT_BUS.register(this);
        LOGGER.info("Initialized {}", MOD_ID);
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        if (event.player instanceof ServerPlayer serverPlayer && serverPlayer.tickCount % 40 == 0) {
            LOGGER.info("[epicascent:probe] tick side={} player={} class={}",
                event.side, serverPlayer.getGameProfile().getName(), serverPlayer.getClass().getSimpleName());
        }

        ClimbController.tick(event.player);
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        EpicAscentCommand.register(event.getDispatcher());
    }
}
