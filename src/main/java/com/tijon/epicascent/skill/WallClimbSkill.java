package com.tijon.epicascent.skill;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.climb2.ClimbActionType;
import com.tijon.epicascent.climb2.ClimbRuntime;
import com.tijon.epicascent.climb2.ClimbSkillAction;
import com.tijon.epicascent.climb2.ClimbStaminaRuntime;
import com.tijon.epicascent.climb2.ClimbSystem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillBuilder;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillDataKey;

import java.util.UUID;

public class WallClimbSkill extends Skill {
    public static final UUID EVENT_UUID = UUID.fromString("45a5fb64-5b0f-4338-a9a5-e14110c7d8f2");

    public WallClimbSkill(SkillBuilder<? extends Skill> builder) {
        super(builder);
        this.consumption = 0.0F;
    }

    @Override
    public void onInitiate(SkillContainer container) {
        super.onInitiate(container);
        registerDataIfMissing(container, EpicAscentSkillDataKeys.WALL_CLIMBING.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CLIMB_MODE.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CLIMB_STATE.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CLIMB_INPUT_X.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CLIMB_INPUT_Y.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CLIMB_ANIMATION.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CLIMB_STEP_MOVEMENT.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CLIMB_MOVEMENT_MODE.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CLIMB_WALL_NORMAL.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CLIMB_ANCHOR_POS.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.LAST_STAMINA_ACTION.get());
        runClientHook("registerFromSkill", container);
    }

    @Override
    public void onRemoved(SkillContainer container) {
        runClientHook("unregisterFromSkill", container);
        super.onRemoved(container);
    }

    @Override
    public void onRemoveClient(SkillContainer container) {
        runClientHook("unregisterFromSkill", container);
        super.onRemoveClient(container);
    }

    @Override
    public void updateContainer(SkillContainer container) {
        super.updateContainer(container);
        if (container.getExecutor().isLogicalClient()) {
            return;
        }

        ClimbRuntime.tickFromSkill(container);
        ClimbStaminaRuntime.tick(container, this);
    }

    @Override
    public void executeOnServer(SkillContainer container, FriendlyByteBuf args) {
        if (args == null || args.readableBytes() <= 0) {
            return;
        }

        ClimbSkillAction action = args.readEnum(ClimbSkillAction.class);
        ServerPlayer player = container.getServerExecutor().getOriginal();

        switch (action) {
            case LEAP_UP -> ClimbSystem.requestAction(player, ClimbActionType.LEAP_UP);
            case DROP_DOWN -> {
                float inputY = args.readableBytes() >= Float.BYTES ? args.readFloat() : 0.0F;
                boolean shiftDown = args.readableBytes() > 0 && args.readBoolean();
                ClimbSystem.requestDrop(player, inputY, shiftDown);
            }
            case TOGGLE_LEAP_CURVE -> ClimbSystem.toggleLeapCurve(player);
            case TOGGLE_MOVEMENT_MODE -> ClimbSystem.toggleMovementMode(player);
            case EVENT_WINDOW_MOVE -> {
                if (args.readableBytes() <= 0) {
                    return;
                }
                ClimbActionType moveAction = args.readEnum(ClimbActionType.class);
                ClimbSystem.onEventContinuousAnimationTrigger(player, moveAction);
            }
        }
    }

    @Override
    public boolean canExecute(SkillContainer container) {
        return container != null && container.getExecutor().getOriginal().isAlive();
    }

    @Override
    public ResourceLocation getSkillTexture() {
        return ResourceLocation.fromNamespaceAndPath("minecraft", "textures/block/ladder.png");
    }

    private static void registerDataIfMissing(SkillContainer container, SkillDataKey<?> key) {
        if (!container.getDataManager().hasData(key)) {
            container.getDataManager().registerData(key);
        }
    }

    private static void runClientHook(String methodName, SkillContainer container) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            try {
                Class<?> hooks = Class.forName("com.tijon.epicascent.client.ClientClimbInputBridge");
                hooks.getMethod(methodName, SkillContainer.class).invoke(null, container);
            } catch (ReflectiveOperationException exception) {
                TijonsEpicAscentMod.LOGGER.error("[epicascent:climb2] failed to run client skill hook {}", methodName, exception);
            }
        });
    }
}
