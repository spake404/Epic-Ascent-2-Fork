package com.tijon.epicascent.skill;

import com.tijon.epicascent.client.ClientClimbInputBridge;
import com.tijon.epicascent.climb2.ClimbMode;
import com.tijon.epicascent.climb2.ClimbSession;
import com.tijon.epicascent.climb2.action.ClimbActionType;
import com.tijon.epicascent.climb2.action.ClimbActions;
import com.tijon.epicascent.climb2.ClimbRuntime;
import com.tijon.epicascent.climb2.ClimbSkillAction;
import com.tijon.epicascent.climb2.ClimbState;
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
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

import java.util.UUID;

public class WallClimbSkill extends Skill {
    public static final UUID EVENT_UUID = UUID.fromString("45a5fb64-5b0f-4338-a9a5-e14110c7d8f2");
    private static final int NO_STAMINA_ACTION = -1;
    private static final double INPUT_DEADZONE = 0.15D;
    private static final float STAMINA_EPSILON = 1.0E-4F;

    public WallClimbSkill(SkillBuilder<? extends Skill> builder) {
        super(builder);
        this.consumption = 0.0F;
    }

    @Override
    public boolean isExecutableState(PlayerPatch<?> playerPatch) {
        if (playerPatch != null && playerPatch.getOriginal() instanceof ServerPlayer player) {
            ClimbSession session = ClimbRuntime.session(player);
            if (session.isActionMode() && session.action.type == ClimbActionType.JUMP_WALL_MOUNT) {
                return true;
            }
        }

        return super.isExecutableState(playerPatch);
    }

    @Override
    public void onInitiate(SkillContainer container) {
        super.onInitiate(container);
        registerDataIfMissing(container, EpicAscentSkillDataKeys.WALL_CLIMBING.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CLIMB_MODE.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CLIMB_STATE.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CLIMB_ACTION.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CLIMB_INPUT_X.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CLIMB_INPUT_Y.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.SPIDER_CLIMB_PRIORITY_INPUT.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.LEDGE_HANG_IDLE.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.WALL_TRANSFER_IDLE_REVERSE.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.WALL_TRANSFER_TARGET_NORMAL.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CLIMB_WALL_NORMAL.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.STAMINA_FALL_FACING_WALL.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CLIMB_ANCHOR_POS.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CEILING_NORMAL.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CEILING_ANCHOR_POS.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.CEILING_MOVE_DIRECTION.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.LEDGE_DROP_PULL_ACTIVE.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.LEDGE_DROP_PENDING.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.LEDGE_DROP_PULL_START_POS.get());
        registerDataIfMissing(container, EpicAscentSkillDataKeys.LAST_STAMINA_ACTION.get());
        registerClientHook(container);
    }

    @Override
    public void onRemoved(SkillContainer container) {
        unregisterClientHook(container);
        if (!container.getExecutor().isLogicalClient()) {
            ClimbRuntime.remove(container.getServerExecutor().getOriginal());
        }
        super.onRemoved(container);
    }

    @Override
    public void onRemoveClient(SkillContainer container) {
        unregisterClientHook(container);
        super.onRemoveClient(container);
    }

    @Override
    public void updateContainer(SkillContainer container) {
        super.updateContainer(container);
        if (container.getExecutor().isLogicalClient()) {
            return;
        }

        ClimbRuntime.tickFromSkill(container);
        tickStamina(container, this);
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

    @SuppressWarnings("unchecked")
    public static boolean consumeActionStamina(SkillContainer container, ClimbActionType action) {
        float cost = ClimbActions.staminaCost(action);
        if (action == ClimbActionType.LEDGE_CLIMB_UP
            || action == ClimbActionType.BACK_LEAP
            || action == ClimbActionType.TRANSFER_TO_HANG) {
            container.getExecutor().consumeForSkill(EpicAscentSkills.WALL_CLIMB, Skill.Resource.STAMINA, cost);
            return true;
        }
        return cost <= 0.0F
            || container.getExecutor().consumeForSkill(EpicAscentSkills.WALL_CLIMB, Skill.Resource.STAMINA, cost);
    }

    @SuppressWarnings("unchecked")
    private static void tickStamina(SkillContainer container, Skill skill) {
        boolean climbing = container.getDataManager().getDataValue((SkillDataKey<Boolean>) EpicAscentSkillDataKeys.WALL_CLIMBING.get());
        if (!climbing) {
            resetOneShotCharge(container);
            return;
        }

        if (isWallMoving(container)) {
            resetOneShotCharge(container);
            float staminaCost = ClimbActions.WallMove.staminaCostPerTick();
            boolean hadEnoughStamina = container.getExecutor().hasStamina(staminaCost);
            boolean consumed = container.getExecutor().consumeForSkill(skill, Skill.Resource.STAMINA, staminaCost);
            boolean exhausted = consumed
                ? container.getExecutor().getStamina() <= STAMINA_EPSILON
                : !hadEnoughStamina;
            if (exhausted) {
                container.getExecutor().setStamina(0.0F);
                ClimbSystem.triggerWallStaminaExhaustion(container.getServerExecutor().getOriginal());
            }
            return;
        }

        if (isCeilingMoving(container)) {
            resetOneShotCharge(container);
            container.getExecutor().consumeForSkill(skill, Skill.Resource.STAMINA, ClimbActions.WallMove.staminaCostPerTick());
            return;
        }

        resetOneShotCharge(container);
    }

    @SuppressWarnings("unchecked")
    private static boolean isWallMoving(SkillContainer container) {
        int modeId = container.getDataManager().getDataValue((SkillDataKey<Integer>) EpicAscentSkillDataKeys.CLIMB_MODE.get());
        int stateId = container.getDataManager().getDataValue((SkillDataKey<Integer>) EpicAscentSkillDataKeys.CLIMB_STATE.get());
        float inputX = container.getDataManager().getDataValue((SkillDataKey<Float>) EpicAscentSkillDataKeys.CLIMB_INPUT_X.get());
        float inputY = container.getDataManager().getDataValue((SkillDataKey<Float>) EpicAscentSkillDataKeys.CLIMB_INPUT_Y.get());
        return modeId == ClimbMode.WALL.ordinal()
            && stateId == ClimbState.WALL_MOVE.ordinal()
            && (Math.abs(inputX) >= INPUT_DEADZONE || Math.abs(inputY) >= INPUT_DEADZONE);
    }

    @SuppressWarnings("unchecked")
    private static boolean isCeilingMoving(SkillContainer container) {
        int modeId = container.getDataManager().getDataValue((SkillDataKey<Integer>) EpicAscentSkillDataKeys.CLIMB_MODE.get());
        int stateId = container.getDataManager().getDataValue((SkillDataKey<Integer>) EpicAscentSkillDataKeys.CLIMB_STATE.get());
        float inputX = container.getDataManager().getDataValue((SkillDataKey<Float>) EpicAscentSkillDataKeys.CLIMB_INPUT_X.get());
        float inputY = container.getDataManager().getDataValue((SkillDataKey<Float>) EpicAscentSkillDataKeys.CLIMB_INPUT_Y.get());
        return modeId == ClimbMode.CEILING.ordinal()
            && stateId == ClimbState.CEILING_MOVE.ordinal()
            && (Math.abs(inputX) >= INPUT_DEADZONE || Math.abs(inputY) >= INPUT_DEADZONE);
    }

    @SuppressWarnings("unchecked")
    private static void resetOneShotCharge(SkillContainer container) {
        SkillDataKey<Integer> lastActionKey = (SkillDataKey<Integer>) EpicAscentSkillDataKeys.LAST_STAMINA_ACTION.get();
        int lastActionId = container.getDataManager().getDataValue(lastActionKey);
        if (lastActionId != NO_STAMINA_ACTION) {
            container.getDataManager().setDataSync(lastActionKey, NO_STAMINA_ACTION);
        }
    }

    private static void registerClientHook(SkillContainer container) {
        DistExecutor.unsafeRunWhenOn(
            Dist.CLIENT,
            () -> () -> ClientClimbInputBridge.registerFromSkill(container)
        );
    }

    private static void unregisterClientHook(SkillContainer container) {
        DistExecutor.unsafeRunWhenOn(
            Dist.CLIENT,
            () -> () -> ClientClimbInputBridge.unregisterFromSkill(container)
        );
    }
}
