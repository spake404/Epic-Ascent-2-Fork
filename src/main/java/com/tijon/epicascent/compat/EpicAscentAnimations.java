package com.tijon.epicascent.compat;

import com.tijon.epicascent.TijonsEpicAscentMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.model.armature.HumanoidArmature;

@Mod.EventBusSubscriber(modid = TijonsEpicAscentMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class EpicAscentAnimations {
    private static final AssetAccessor<HumanoidArmature> EPIC_ASCENT_BIPED = Armatures.getOrCreate(
        ResourceLocation.fromNamespaceAndPath(TijonsEpicAscentMod.MOD_ID, "entity/biped"),
        HumanoidArmature::new
    );

    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_IDLE;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_UP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_DOWN;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_LEFT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_RIGHT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_NE;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_NW;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_SE;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_SW;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_DROP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_LEAP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_JUMP_SLIP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> CLIMB_RAIN_SLIP;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> WALL_MOUNT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> WALL_DISMOUNT;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> LEDGE_DROP_DOWN;
    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> LEDGE_CLIMB_UP;

    private EpicAscentAnimations() {
    }

    @SubscribeEvent
    public static void registerAnimations(AnimationManager.AnimationRegistryEvent event) {
        event.newBuilder(TijonsEpicAscentMod.MOD_ID, builder -> {
            CLIMB_IDLE = builder.nextAccessor("biped/climb/climbidle", accessor -> staticAnim(true, accessor));
            CLIMB_UP = builder.nextAccessor("biped/climb/climbup", accessor -> staticAnim(true, accessor));
            CLIMB_DOWN = builder.nextAccessor("biped/climb/climbdown", accessor -> staticAnim(true, accessor));
            CLIMB_LEFT = builder.nextAccessor("biped/climb/climbleft", accessor -> staticAnim(true, accessor));
            CLIMB_RIGHT = builder.nextAccessor("biped/climb/climbright", accessor -> staticAnim(true, accessor));
            CLIMB_NE = builder.nextAccessor("biped/climb/climbne", accessor -> staticAnim(true, accessor));
            CLIMB_NW = builder.nextAccessor("biped/climb/climbnw", accessor -> staticAnim(true, accessor));
            CLIMB_SE = builder.nextAccessor("biped/climb/climbse", accessor -> staticAnim(true, accessor));
            CLIMB_SW = builder.nextAccessor("biped/climb/climbsw", accessor -> staticAnim(true, accessor));
            CLIMB_DROP = builder.nextAccessor("biped/climb/climbdrop", accessor -> staticAnim(true, accessor));
            CLIMB_LEAP = builder.nextAccessor("biped/climb/climbleap", accessor -> staticAnim(false, accessor));
            CLIMB_JUMP_SLIP = builder.nextAccessor("biped/climb/jumpslip", accessor -> staticAnim(false, accessor));
            CLIMB_RAIN_SLIP = builder.nextAccessor("biped/climb/rainslip", accessor -> staticAnim(false, accessor));
            WALL_MOUNT = builder.nextAccessor("biped/climb/wallmount", accessor -> staticAnim(false, accessor));
            WALL_DISMOUNT = builder.nextAccessor("biped/climb/walldismount", accessor -> staticAnim(false, accessor));
            LEDGE_DROP_DOWN = builder.nextAccessor("biped/climb/ledgedropdown", accessor -> staticAnim(false, accessor));
            LEDGE_CLIMB_UP = builder.nextAccessor("biped/climb/ledgeclimbup", accessor -> staticAnim(false, accessor));
        });
    }

    private static StaticAnimation staticAnim(boolean repeat, AnimationManager.AnimationAccessor<StaticAnimation> accessor) {
        return new StaticAnimation(0.05F, repeat, accessor, EPIC_ASCENT_BIPED);
    }
}
