package com.tijon.epicascent.client;

import com.tijon.epicascent.animation.EpicAscentLivingMotions;

final class ClientClimbMotionSelector {
    private static final float INPUT_DEADZONE = 0.15F;

    private ClientClimbMotionSelector() {
    }

    static EpicAscentLivingMotions motionForInput(float inputX, float inputY) {
        float x = Math.abs(inputX) < INPUT_DEADZONE ? 0.0F : inputX;
        float y = Math.abs(inputY) < INPUT_DEADZONE ? 0.0F : inputY;

        if (y > 0.0F && x < 0.0F) return EpicAscentLivingMotions.CLIMB_UP_LEFT;
        if (y > 0.0F && x > 0.0F) return EpicAscentLivingMotions.CLIMB_UP_RIGHT;
        if (y < 0.0F && x < 0.0F) return EpicAscentLivingMotions.CLIMB_DOWN_LEFT;
        if (y < 0.0F && x > 0.0F) return EpicAscentLivingMotions.CLIMB_DOWN_RIGHT;
        if (y > 0.0F) return EpicAscentLivingMotions.CLIMB_UP;
        if (y < 0.0F) return EpicAscentLivingMotions.CLIMB_DOWN;
        if (x < 0.0F) return EpicAscentLivingMotions.CLIMB_LEFT;
        if (x > 0.0F) return EpicAscentLivingMotions.CLIMB_RIGHT;
        return EpicAscentLivingMotions.CLIMB_IDLE;
    }
}
