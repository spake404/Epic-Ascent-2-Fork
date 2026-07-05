package com.tijon.epicascent.climb2;

import com.tijon.epicascent.skill.EpicAscentSkillDataKeys;
import com.tijon.epicascent.skill.EpicAscentSkills;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillDataKey;

public final class ClimbStaminaRuntime {
    private static final float MOVE_STAMINA_COST_PER_TICK = 0.05F;
    private static final int NO_STAMINA_ACTION = -1;

    private ClimbStaminaRuntime() {
    }

    @SuppressWarnings("unchecked")
    public static void tick(SkillContainer container, Skill skill) {
        boolean climbing = container.getDataManager().getDataValue((SkillDataKey<Boolean>) EpicAscentSkillDataKeys.WALL_CLIMBING.get());
        ClimbMovementMode movementMode = movementModeFromData(container);
        ClimbAnimationKey animation = animationFromData(container);
        if (!climbing || animation == null) {
            resetOneShotCharge(container);
            return;
        }

        if (movementMode != ClimbMovementMode.CONTINUOUS) {
            resetOneShotCharge(container);
            return;
        }

        if (isMovement(animation)) {
            resetOneShotCharge(container);
            container.getExecutor().consumeForSkill(skill, Skill.Resource.STAMINA, MOVE_STAMINA_COST_PER_TICK);
            return;
        }

        resetOneShotCharge(container);
    }

    public static boolean consumeAction(SkillContainer container, ClimbActionType action) {
        float cost = action.staminaCost();
        if (action == ClimbActionType.LEDGE_CLIMB_UP) {
            container.getExecutor().consumeForSkill(EpicAscentSkills.WALL_CLIMB, Skill.Resource.STAMINA, cost);
            return true;
        }
        return cost <= 0.0F
            || container.getExecutor().consumeForSkill(EpicAscentSkills.WALL_CLIMB, Skill.Resource.STAMINA, cost);
    }

    @SuppressWarnings("unchecked")
    private static ClimbAnimationKey animationFromData(SkillContainer container) {
        int animationId = container.getDataManager().getDataValue((SkillDataKey<Integer>) EpicAscentSkillDataKeys.CLIMB_ANIMATION.get());
        ClimbAnimationKey[] values = ClimbAnimationKey.values();
        return animationId >= 0 && animationId < values.length ? values[animationId] : null;
    }

    @SuppressWarnings("unchecked")
    private static ClimbMovementMode movementModeFromData(SkillContainer container) {
        int modeId = container.getDataManager().getDataValue((SkillDataKey<Integer>) EpicAscentSkillDataKeys.CLIMB_MOVEMENT_MODE.get());
        ClimbMovementMode[] values = ClimbMovementMode.values();
        return modeId >= 0 && modeId < values.length ? values[modeId] : ClimbMovementMode.CONTINUOUS;
    }

    private static boolean isMovement(ClimbAnimationKey animation) {
        return switch (animation) {
            case UP, DOWN, LEFT, RIGHT, UP_LEFT, UP_RIGHT, DOWN_LEFT, DOWN_RIGHT -> true;
            default -> false;
        };
    }

    @SuppressWarnings("unchecked")
    private static void resetOneShotCharge(SkillContainer container) {
        SkillDataKey<Integer> lastActionKey = (SkillDataKey<Integer>) EpicAscentSkillDataKeys.LAST_STAMINA_ACTION.get();
        int lastActionId = container.getDataManager().getDataValue(lastActionKey);
        if (lastActionId != NO_STAMINA_ACTION) {
            container.getDataManager().setDataSync(lastActionKey, NO_STAMINA_ACTION);
        }
    }
}
