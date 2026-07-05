package com.tijon.epicascent;

import com.mojang.logging.LogUtils;
import com.tijon.epicascent.compat.EpicFightCompat;
import com.tijon.epicascent.skill.EpicAscentSkillDataKeys;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(TijonsEpicAscentMod.MOD_ID)
public class TijonsEpicAscentMod {
    public static final String MOD_ID = "epicascent";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TijonsEpicAscentMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        EpicAscentSkillDataKeys.DATA_KEYS.register(modBus);
        EpicFightCompat.init();
        LOGGER.info("Initialized {}", MOD_ID);
    }
}
