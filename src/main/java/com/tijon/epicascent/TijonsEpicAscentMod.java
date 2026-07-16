package com.tijon.epicascent;

import com.mojang.logging.LogUtils;
import com.tijon.epicascent.config.EpicAscentClientConfig;
import com.tijon.epicascent.network.EpicAscentNetwork;
import com.tijon.epicascent.skill.EpicAscentSkillDataKeys;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(TijonsEpicAscentMod.MOD_ID)
public class TijonsEpicAscentMod {
    public static final String MOD_ID = "epicascent";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TijonsEpicAscentMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        EpicAscentSkillDataKeys.DATA_KEYS.register(modBus);
        EpicAscentNetwork.register();
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, EpicAscentClientConfig.SPEC);
        LOGGER.info("Initialized {}", MOD_ID);
    }
}
