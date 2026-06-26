package com.tijon.epicascent.compat;

import com.tijon.epicascent.TijonsEpicAscentMod;
import net.minecraftforge.fml.ModList;

public final class EpicFightCompat {
    private static boolean initialized;
    private static boolean epicFightLoaded;

    private EpicFightCompat() {
    }

    public static void init() {
        if (initialized) {
            return;
        }

        initialized = true;
        epicFightLoaded = ModList.get().isLoaded("epicfight");

        if (epicFightLoaded) {
            TijonsEpicAscentMod.LOGGER.info("Epic Fight detected; ascent integration hooks enabled");
        } else {
            TijonsEpicAscentMod.LOGGER.info("Epic Fight not present; running fallback climb controller");
        }
    }

    public static boolean isEpicFightLoaded() {
        return epicFightLoaded;
    }
}
