package com.tijon.epicascent.animation;

import yesman.epicfight.api.animation.LivingMotion;

public enum EpicAscentLivingMotions implements LivingMotion {
    CLIMB_IDLE,
    CLIMB_IDLE_REVERSE,
    LEDGE_HANG_IDLE,
    CLIMB_UP,
    CLIMB_DOWN,
    CLIMB_LEFT,
    CLIMB_RIGHT,
    CLIMB_UP_LEFT,
    CLIMB_UP_RIGHT,
    CLIMB_DOWN_LEFT,
    CLIMB_DOWN_RIGHT,
    MONKEYBARS,
    MONKEYBARS_IDLE;

    private final int id;

    EpicAscentLivingMotions() {
        this.id = LivingMotion.ENUM_MANAGER.assign(this);
    }

    @Override
    public int universalOrdinal() {
        return id;
    }
}
