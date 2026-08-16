package com.tijon.epicascent.compat.wom;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.RegistryObject;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillDataKey;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

import java.util.stream.Stream;

public final class WomSpiderClimbCompat {
    private static final String WOM_MOD_ID = "wom";
    private static final ResourceLocation SPIDER_TECHNIQUES_ID = ResourceLocation.fromNamespaceAndPath(
        WOM_MOD_ID,
        "spider_techniques"
    );

    private WomSpiderClimbCompat() {
    }

    public static boolean hasSpiderTechniques(PlayerPatch<?> playerPatch) {
        return findSpiderTechniques(playerPatch) != null;
    }

    public static boolean shouldYieldWallMount(ServerPlayer player, boolean priorityInput) {
        if (!priorityInput || player == null) {
            return false;
        }

        PlayerPatch<?> playerPatch = EpicFightCapabilities.getEntityPatch(player, PlayerPatch.class);
        return hasSpiderTechniques(playerPatch);
    }

    public static boolean isSpiderWallMovementActive(ServerPlayer player) {
        PlayerPatch<?> playerPatch = player == null
            ? null
            : EpicFightCapabilities.getEntityPatch(player, PlayerPatch.class);
        return isSpiderWallMovementActive(playerPatch);
    }

    public static boolean isSpiderWallMovementActive(PlayerPatch<?> playerPatch) {
        SkillContainer container = findSpiderTechniques(playerPatch);
        if (container == null) {
            return false;
        }

        Integer wallRunning = readData(container, WomDataKeys.WALL_RUNNING, Integer.class);
        Boolean wallGlide = readData(container, WomDataKeys.WALL_GLIDE, Boolean.class);
        return Boolean.TRUE.equals(wallGlide)
            || wallRunning != null && (wallRunning.intValue() > -2 || wallRunning.intValue() == -3);
    }

    private static SkillContainer findSpiderTechniques(PlayerPatch<?> playerPatch) {
        if (!ModList.get().isLoaded(WOM_MOD_ID)
            || playerPatch == null
            || playerPatch.getSkillCapability() == null) {
            return null;
        }

        try (Stream<SkillContainer> containers = playerPatch.getSkillCapability().listSkillContainers()) {
            return containers.filter(WomSpiderClimbCompat::isSpiderTechniquesContainer).findFirst().orElse(null);
        } catch (RuntimeException | LinkageError ignored) {
            return null;
        }
    }

    private static boolean isSpiderTechniquesContainer(SkillContainer container) {
        if (container == null) {
            return false;
        }

        Skill skill = container.getSkill();
        return skill != null && SPIDER_TECHNIQUES_ID.equals(skill.getRegistryName());
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static <T> T readData(SkillContainer container, SkillDataKey<?> key, Class<T> valueType) {
        if (container == null || key == null) {
            return null;
        }

        try {
            Object value = container.getDataManager().getDataValue((SkillDataKey) key);
            return valueType.isInstance(value) ? valueType.cast(value) : null;
        } catch (RuntimeException | LinkageError ignored) {
            return null;
        }
    }

    private static SkillDataKey<?> resolveDataKey(String fieldName) {
        try {
            Class<?> dataKeysClass = Class.forName(
                "reascer.wom.skill.WOMSkillDataKeys",
                false,
                WomSpiderClimbCompat.class.getClassLoader()
            );
            Object fieldValue = dataKeysClass.getField(fieldName).get(null);
            if (fieldValue instanceof RegistryObject<?> registryObject) {
                Object key = registryObject.get();
                return key instanceof SkillDataKey<?> skillDataKey ? skillDataKey : null;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
        }
        return null;
    }

    private static final class WomDataKeys {
        private static final SkillDataKey<?> WALL_RUNNING = resolveDataKey("WALL_RUNNING");
        private static final SkillDataKey<?> WALL_GLIDE = resolveDataKey("WALL_GLIDE");
    }
}
