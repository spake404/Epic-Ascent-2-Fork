package com.tijon.epicascent.skill;

import com.tijon.epicascent.TijonsEpicAscentMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import yesman.epicfight.api.forgeevent.SkillBuildEvent;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

@Mod.EventBusSubscriber(modid = TijonsEpicAscentMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class EpicAscentSkills {
    public static Skill WALL_CLIMB;

    private EpicAscentSkills() {
    }

    @SubscribeEvent
    public static void buildSkills(SkillBuildEvent event) {
        SkillBuildEvent.ModRegistryWorker registry = event.createRegistryWorker(TijonsEpicAscentMod.MOD_ID);
        WALL_CLIMB = registry.build(
            "wall_climb",
            WallClimbSkill::new,
            Skill.createMoverBuilder().setResource(Skill.Resource.STAMINA)
        );
    }

    public static SkillContainer wallClimbContainer(ServerPlayer player) {
        if (player == null || WALL_CLIMB == null) {
            return null;
        }

        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
        if (patch == null) {
            return null;
        }

        return wallClimbContainer(patch);
    }

    public static SkillContainer wallClimbContainer(PlayerPatch<?> patch) {
        return patch == null || WALL_CLIMB == null ? null : patch.getSkill(WALL_CLIMB);
    }
}
