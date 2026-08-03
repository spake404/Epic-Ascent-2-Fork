package com.tijon.epicascent.climb2.action;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

public final class ClimbActionContext {
    public ClimbActionType type = ClimbActionType.NONE;
    public int startedTick;
    public boolean leapToLedge;
    public boolean ledgeDropContactLocked;
    public boolean ledgeDropPullComplete;
    public float leapToLedgeTime;
    public Vec3 leapTargetPos = Vec3.ZERO;
    public Vec3 leapLedgeProbePos = Vec3.ZERO;
    public Vec3 ledgeClimbEntryCorrection = Vec3.ZERO;
    public Vec3 ledgeDropPullStartPos = Vec3.ZERO;
    public Vec3 wallNormal = Vec3.ZERO;
    public Vec3 anchorPos = Vec3.ZERO;
    public Vec3 wallTransferTargetNormal = Vec3.ZERO;
    public Vec3 wallTransferTargetAnchor = Vec3.ZERO;
    public Vec3 backLeapTargetNormal = Vec3.ZERO;
    public Vec3 backLeapTargetAnchor = Vec3.ZERO;
    public BlockPos backLeapTargetBlock = BlockPos.ZERO;
    public boolean backLeapExhausted;
    public boolean staminaSlipShortDrop;
    public Vec3 transferHangTargetAnchor = Vec3.ZERO;
    public Vec3 transferHangWallNormal = Vec3.ZERO;
    public Vec3 transferHangMoveDirection = Vec3.ZERO;
    public BlockPos transferHangTargetBlock = BlockPos.ZERO;
    public double transferHangSurfaceY = Double.NaN;
    public double transferHangClearance = Double.NaN;
    public float transferHangRootHeightOffset;

    public boolean isActive() {
        return type != ClimbActionType.NONE;
    }

    public void set(ClimbActionType type, int startedTick, Vec3 wallNormal, Vec3 anchorPos) {
        this.type = type == null ? ClimbActionType.NONE : type;
        this.startedTick = startedTick;
        this.leapToLedge = false;
        this.ledgeDropContactLocked = false;
        this.ledgeDropPullComplete = false;
        this.leapToLedgeTime = 0.0F;
        this.leapTargetPos = Vec3.ZERO;
        this.leapLedgeProbePos = Vec3.ZERO;
        this.ledgeClimbEntryCorrection = Vec3.ZERO;
        this.ledgeDropPullStartPos = Vec3.ZERO;
        this.wallNormal = wallNormal == null ? Vec3.ZERO : wallNormal;
        this.anchorPos = anchorPos == null ? Vec3.ZERO : anchorPos;
        this.wallTransferTargetNormal = Vec3.ZERO;
        this.wallTransferTargetAnchor = Vec3.ZERO;
        this.backLeapTargetNormal = Vec3.ZERO;
        this.backLeapTargetAnchor = Vec3.ZERO;
        this.backLeapTargetBlock = BlockPos.ZERO;
        this.backLeapExhausted = false;
        this.staminaSlipShortDrop = false;
        this.transferHangTargetAnchor = Vec3.ZERO;
        this.transferHangWallNormal = Vec3.ZERO;
        this.transferHangMoveDirection = Vec3.ZERO;
        this.transferHangTargetBlock = BlockPos.ZERO;
        this.transferHangSurfaceY = Double.NaN;
        this.transferHangClearance = Double.NaN;
        this.transferHangRootHeightOffset = 0.0F;
    }

    public void clear() {
        type = ClimbActionType.NONE;
        startedTick = 0;
        leapToLedge = false;
        ledgeDropContactLocked = false;
        ledgeDropPullComplete = false;
        leapToLedgeTime = 0.0F;
        leapTargetPos = Vec3.ZERO;
        leapLedgeProbePos = Vec3.ZERO;
        ledgeClimbEntryCorrection = Vec3.ZERO;
        ledgeDropPullStartPos = Vec3.ZERO;
        wallNormal = Vec3.ZERO;
        anchorPos = Vec3.ZERO;
        wallTransferTargetNormal = Vec3.ZERO;
        wallTransferTargetAnchor = Vec3.ZERO;
        backLeapTargetNormal = Vec3.ZERO;
        backLeapTargetAnchor = Vec3.ZERO;
        backLeapTargetBlock = BlockPos.ZERO;
        backLeapExhausted = false;
        staminaSlipShortDrop = false;
        transferHangTargetAnchor = Vec3.ZERO;
        transferHangWallNormal = Vec3.ZERO;
        transferHangMoveDirection = Vec3.ZERO;
        transferHangTargetBlock = BlockPos.ZERO;
        transferHangSurfaceY = Double.NaN;
        transferHangClearance = Double.NaN;
        transferHangRootHeightOffset = 0.0F;
    }
}
