package com.tijon.epicascent.climb;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.compat.EpicAscentAnimations;
import com.tijon.epicascent.compat.EpicFightCompat;
import com.tijon.epicascent.config.EpicAscentConfig;
import com.tijon.epicascent.network.ModNet;
import com.tijon.epicascent.network.S2CClimbSyncPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import yesman.epicfight.api.animation.JointTransform;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ClimbController {
    private static final double CLIMB_SPEED = 0.038D;
    private static final double CLIMB_SIDE_SPEED = 0.028D;
    private static final double DROP_SPEED = 0.10D;
    private static final double SLIDE_SPEED = 0.12D;
    private static final double LEAP_CLIMB_SPEED = 0.085D;
    private static final double LEAP_HEIGHT_SCALE = 0.70D;
    private static final double TOP_OUT_FORWARD_DEFAULT = 0.55D;
    private static final double TOP_OUT_UP_DEFAULT = 1.0D;
    private static final double LEDGE_DROP_DOWN_DEFAULT = -0.88D;
    private static final double LEDGE_DROP_FORWARD_DEFAULT = 0.00D;
    private static final double LEAP_END_UP_CORRECTION_DEFAULT = 2.128476D;
    private static final double DROP_END_UP_CORRECTION_DEFAULT = 0.0D;
    private static final double CLIMB_IDLE_ROOT_LOCAL_Y = 0.765728D;
    private static final double CLIMB_DROP_FIRST_ROOT_LOCAL_Y = 3.940914D;
    private static final float CLIMB_DROP_START_AT = 0.0F;
    private static final double DROP_ROOT_MAX_DELTA = 4.00D;
    private static final float LEAP_STAMINA_COST = 8.0F;
    private static final float BASE_STAMINA_DRAIN = 0.04F;
    private static final float MOVE_STAMINA_DRAIN = 0.07F;
    private static final float UP_BONUS_DRAIN = 0.05F;
    private static final float IDLE_STAMINA_DRAIN = 0.03F;
    private static final float VERTICAL_DRAIN_MULTIPLIER = 1.20F;
    private static final float DIAGONAL_DRAIN_MULTIPLIER = 1.12F;
    private static final float SIDE_DRAIN_MULTIPLIER = 0.86F;
    private static final float RAIN_DRAIN_MULTIPLIER = 1.30F;
    private static final float SLIPPERY_SURFACE_DRAIN_MULTIPLIER = 1.22F;
    private static final int MOUNT_TICKS_FALLBACK = 20;
    private static final int DISMOUNT_TICKS_FALLBACK = 7;
    private static final int MOUNT_TICKS_MIN = 16;
    private static final int MOUNT_TICKS_MAX = 30;
    private static final int MOUNT_MIN_COMMIT_TICKS = 6;
    private static final int DISMOUNT_TICKS_MIN = 5;
    private static final int DISMOUNT_TICKS_MAX = 24;
    private static final int DISMOUNT_MIN_COMMIT_TICKS = 4;
    private static final int LEAP_TICKS_FALLBACK = 10;
    private static final int LEAP_TICKS_MIN = 6;
    private static final int LEAP_TICKS_MAX = 20;
    private static final int LEAP_END_SETTLE_TICKS = 6;
    private static final int LEAP_ASCENT_STOP_TICKS = 4;
    private static final double LEAP_END_RESIDUAL_MAX = 0.18D;
    private static final double LEAP_ROOT_DRIVE_MIN_LOCAL_Y = 0.0D;
    private static final double LEAP_ROOT_DRIVE_MAX_LOCAL_Y = 3.50D;
    private static final double LEAP_ROOT_DRIVE_MAX_UP_STEP = 0.18D;
    private static final double LEAP_ROOT_DRIVE_MAX_DOWN_STEP = 0.20D;
    private static final double DROP_ROOT_DRIVE_MAX_UP_STEP = 0.10D;
    private static final double DROP_ROOT_DRIVE_MAX_DOWN_STEP = 0.26D;
    private static final double DROP_END_RESIDUAL_MAX = 0.20D;
    private static final double ACTION_ROOT_MAX_DELTA = 3.00D;
    private static final int JUMP_SLIP_TICKS_FALLBACK = 9;
    private static final int JUMP_SLIP_TICKS_MIN = 6;
    private static final int JUMP_SLIP_TICKS_MAX = 24;
    private static final int RAIN_SLIP_TICKS_FALLBACK = 10;
    private static final int RAIN_SLIP_TICKS_MIN = 6;
    private static final int RAIN_SLIP_TICKS_MAX = 24;
    private static final int LEDGE_DROP_TICKS_FALLBACK = 9;
    private static final int LEDGE_DROP_TICKS_MIN = 6;
    private static final int LEDGE_DROP_TICKS_MAX = 20;
    private static final int TOP_OUT_TICKS_FALLBACK = 11;
    private static final int TOP_OUT_TICKS_MIN = 8;
    private static final int TOP_OUT_TICKS_MAX = 24;
    private static final int ACTION_ANIM_REASSERT_COOLDOWN_TICKS = 2;
    private static final int MOUNT_FAILSAFE_TICKS = 12;
    private static final int WALL_LOSS_GRACE_TICKS = 20;
    private static final int WALL_SWITCH_CONFIRM_TICKS = 4;
    private static final int GROUND_DETACH_GRACE_TICKS = 14;
    private static final int LATCH_INTENT_TICKS = 5;
    private static final int APPROACH_INTENT_MEMORY_TICKS = 8;
    private static final int JUMP_LATCH_MEMORY_TICKS = 8;
    private static final int CLIENT_INPUT_TTL_TICKS = 20;
    private static final double INPUT_DEADZONE = 0.12D;
    private static final int INPUT_GRACE_TICKS = 2;
    private static final boolean DEBUG_PROBES = true;
    private static final float CLIMB_CYCLE_SPEED = 0.085F;
    private static final int IDLE_HYSTERESIS_TICKS = 1;
    private static final double WALL_CONTACT_SCAN = 0.10D;
    private static final double WALL_NEAR_SCAN = 0.24D;
    private static final double WALL_STICK_SCAN = 0.36D;
    private static final double LATCH_INPUT_DOT_THRESHOLD = 0.30D;
    private static final double JUMP_AWAY_INPUT_DOT_THRESHOLD = 0.40D;
    private static final double PULL_AWAY_INPUT_DOT_THRESHOLD = 0.45D;
    private static final double WALL_LOCK_INWARD_SPEED = 0.08D;
    private static final double WALL_LOCK_MOUNT_INWARD_SPEED = 0.05D;
    private static final double WALL_MODEL_GAP = 0.048D;
    private static final double INPUT_ACCEL = 0.22D;
    private static final double INPUT_DECEL = 1.00D;
    private static final double ANIM_INPUT_ACCEL = 0.42D;
    private static final double ANIM_INPUT_DECEL = 0.65D;
    private static final int DIRECTION_SWITCH_HOLD_TICKS = 0;
    private static final int DIRECTION_SWITCH_CONFIRM_TICKS = 0;
    private static final double DIRECTION_PICK_DEADZONE = 0.20D;
    private static final double JUMP_LATCH_MIN_UPWARD_VELOCITY = 0.08D;
    private static final double LEAP_INPUT_UP_THRESHOLD = 0.25D;
    private static final double DROP_INPUT_DOWN_THRESHOLD = 0.25D;
    private static final int ACTION_BUFFER_TICKS = 6;
    private static final int DROP_FINALIZE_TIMEOUT_TICKS = 20;
    private static final int DROP_GROUND_DETACH_ARM_TICKS = 30;
    private static final int DROP_TICKS_FALLBACK = 10;
    private static final int DROP_TICKS_MIN = 6;
    private static final int DROP_TICKS_MAX = 28;
    private static final int FLOOR_DISMOUNT_CONTACT_TICKS = 3;
    private static final double DROP_GROUND_FINISH_THRESHOLD = 0.28D;
    private static final int MOUNT_MISSING_REASSERT_TICKS = 3;
    private static final double CLIMBED_UP_LATCH_DELTA_Y = 0.20D;
    private static final boolean DEBUG_FORCE_LEAP_DROP_ALWAYS_TRUE = false;
    private static final double RAIN_SLIP_CHANCE = 0.70D;
    private static final double SURFACE_SLIP_CHANCE = 0.22D;
    private static final float SLIPPERY_FRICTION_THRESHOLD = 0.90F;
    private static final int SLIP_ROLL_INTERVAL_TICKS = 8;
    private static final int SLIP_COOLDOWN_TICKS = 36;
    private static final float SLIP_STAMINA_THRESHOLD = 5.0F;
    private static final float EXHAUSTION_FALL_STAMINA_THRESHOLD = 0.75F;
    private static final int ANIM_REASSERT_COOLDOWN_TICKS = 3;
    private static final float DIRECTION_SWITCH_BLEND_TIME = 0.14F;
    private static final double ANALOG_SPEED_MIN_SCALE = 0.30D;
    private static final double ANALOG_SPEED_ACCEL = 0.18D;
    private static final double ANALOG_SPEED_DECEL = 0.22D;
    private static final double LEDGE_DROP_INTENT_DOT_MIN = 0.58D;
    private static final double LEDGE_DROP_PRE_EDGE_DISTANCE = 0.03D;
    private static final double LEDGE_DROP_EDGE_DISTANCE = 0.58D;
    private static final double TOP_OUT_EARLY_TRIGGER_UP = 0.03D;
    private static final double TOP_OUT_INPUT_Y_MIN = 0.45D;
    private static final double TOP_OUT_INPUT_X_MAX = 0.35D;
    private static final int TOP_OUT_MIN_CLIMB_TICKS_AFTER_LATCH = 8;
    private static final double TOP_OUT_FORWARD_MIN = 0.08D;
    private static final double TOP_OUT_FORWARD_MAX_AUTO = 0.20D;
    private static final double TOP_OUT_MIN_DY = -0.04D;
    private static final double TOP_OUT_MAX_DY = 1.05D;
    private static final double TOP_OUT_MAX_HORIZONTAL = 1.10D;
    private static final double LEAP_TOP_OUT_MAX_DY = 0.85D;
    private static final double LEAP_TOP_OUT_MAX_HORIZONTAL = 0.85D;
    private static final double TOP_OUT_EDGE_VERTICAL_GAP_MIN = 0.35D;
    private static final int CORNER_TRANSFER_COOLDOWN_TICKS = 6;
    private static final double CORNER_TRANSFER_DOT_MAX = 0.35D;

    private static final Map<UUID, ClimbData> CLIMBERS = new ConcurrentHashMap<>();
    private static final Map<UUID, ClientInput> CLIENT_INPUTS = new ConcurrentHashMap<>();
    private ClimbController() {
    }

    public static void requestLeap(ServerPlayer player) {
        ClimbData data = CLIMBERS.computeIfAbsent(player.getUUID(), id -> new ClimbData());
        if (!canAcceptActionInput(data)) {
            if (DEBUG_PROBES) {
                TijonsEpicAscentMod.LOGGER.info("[epicascent:probe] {} action_req=LEAP ignored state={}", player.getGameProfile().getName(), data.state);
            }
            return;
        }
        data.leapRequested = true;
        data.leapBufferTicks = ACTION_BUFFER_TICKS;
        if (DEBUG_PROBES) {
            TijonsEpicAscentMod.LOGGER.info("[epicascent:probe] {} action_req=LEAP", player.getGameProfile().getName());
        }
    }

    public static void requestDrop(ServerPlayer player, float inputY, boolean shiftDown) {
        ClimbData data = CLIMBERS.computeIfAbsent(player.getUUID(), id -> new ClimbData());
        if (!canAcceptActionInput(data)) {
            if (DEBUG_PROBES) {
                TijonsEpicAscentMod.LOGGER.info(
                    "[epicascent:probe] {} action_req=DROP ignored state={} dropClip={} dropTicks={} leapTicks={} mountTicks={} dismountTicks={}",
                    player.getGameProfile().getName(),
                    data.state,
                    data.dropClipActive,
                    data.dropActionTicks,
                    data.leapActionTicks,
                    data.mountTicks,
                    data.dismountTicks
                );
            }
            return;
        }
        if (!DEBUG_FORCE_LEAP_DROP_ALWAYS_TRUE && !shiftDown) {
            if (DEBUG_PROBES) {
                TijonsEpicAscentMod.LOGGER.info(
                    "[epicascent:probe] {} action_req=DROP blocked shift={} inputY={}",
                    player.getGameProfile().getName(),
                    shiftDown,
                    String.format(java.util.Locale.ROOT, "%.2f", inputY)
                );
            }
            return;
        }
        data.dropRequested = true;
        data.dropBufferTicks = ACTION_BUFFER_TICKS;
        data.dropRequestInputY = inputY;
        data.dropRequestShiftDown = shiftDown;
        data.dropRequestServerTick = player.tickCount;
        if (DEBUG_PROBES) {
            TijonsEpicAscentMod.LOGGER.info(
                "[epicascent:probe] {} action_req=DROP inputY={} shift={}",
                player.getGameProfile().getName(),
                String.format(java.util.Locale.ROOT, "%.2f", inputY),
                shiftDown
            );
        }
    }

    public static void updateClientInput(ServerPlayer player, float x, float y) {
        ClientInput input = CLIENT_INPUTS.computeIfAbsent(player.getUUID(), id -> new ClientInput());
        input.x = Mth.clamp(x, -1.0F, 1.0F);
        input.y = Mth.clamp(y, -1.0F, 1.0F);
        input.expiresAtTick = player.tickCount + CLIENT_INPUT_TTL_TICKS;
    }

    public static void tick(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }

        if (!EpicFightCompat.isEpicFightLoaded()) {
            return;
        }

        PlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(serverPlayer, PlayerPatch.class);
        ClimbData data = CLIMBERS.computeIfAbsent(serverPlayer.getUUID(), id -> new ClimbData());

        if (!serverPlayer.isAlive()) {
            CLIMBERS.remove(serverPlayer.getUUID());
            CLIENT_INPUTS.remove(serverPlayer.getUUID());
            return;
        }

        boolean isLatchedState = data.state != ClimbState.NONE;

        if (serverPlayer.isPassenger() || serverPlayer.isInWaterOrBubble() || serverPlayer.isFallFlying()
            || serverPlayer.isSpectator() || (!isLatchedState && serverPlayer.getAbilities().flying)) {
            detach(serverPlayer, data, patch, true);
            return;
        }

        // While wall-latched, never allow creative flight toggle to take control from climb FSM.
        if (isLatchedState && serverPlayer.getAbilities().flying) {
            serverPlayer.getAbilities().flying = false;
            serverPlayer.onUpdateAbilities();
            if (DEBUG_PROBES) {
                probe(serverPlayer, data, "suppress_creative_flight_while_latched");
            }
        }

        if (data.reLatchCooldown > 0) {
            data.reLatchCooldown--;
        }

        if (!serverPlayer.onGround() && serverPlayer.getDeltaMovement().y > JUMP_LATCH_MIN_UPWARD_VELOCITY) {
            data.jumpLatchTicks = JUMP_LATCH_MEMORY_TICKS;
        } else if (data.jumpLatchTicks > 0) {
            data.jumpLatchTicks--;
        }

        Vec3 preferredWall = data.state == ClimbState.NONE ? Vec3.ZERO : data.wallNormal;
        Vec3 wallNormal = findWallNormal(serverPlayer, patch, preferredWall);
        if (wallNormal == null && data.state != ClimbState.NONE && data.wallNormal.lengthSqr() >= 1.0E-6D) {
            // Keep the current latched face authoritative when scan momentarily misses on uneven terrain.
            if (isNearWall(serverPlayer, data.wallNormal, WALL_STICK_SCAN)) {
                wallNormal = data.wallNormal;
            }
        }
        // Arm jump-latch when colliding with a valid wall face while airborne, even if vertical
        // velocity is no longer positive (e.g. at jump apex or slight downward entry).
        if (data.state == ClimbState.NONE
            && !serverPlayer.onGround()
            && wallNormal != null
            && serverPlayer.horizontalCollision) {
            data.jumpLatchTicks = Math.max(data.jumpLatchTicks, JUMP_LATCH_MEMORY_TICKS);
            if (DEBUG_PROBES && serverPlayer.tickCount % 2 == 0) {
                probe(serverPlayer, data, "jump_latch_arm airborne_wall_contact");
            }
        }

        if (data.state == ClimbState.NONE) {
            if (serverPlayer.isNoGravity()) {
                serverPlayer.setNoGravity(false);
            }
            double inputMagnitude = Math.abs(getInputX(serverPlayer, patch)) + Math.abs(getInputY(serverPlayer, patch));
            if (inputMagnitude > 0.25D) {
                data.approachIntentTicks = APPROACH_INTENT_MEMORY_TICKS;
            } else if (data.approachIntentTicks > 0) {
                data.approachIntentTicks--;
            }
            probeIdleDetection(serverPlayer, data, wallNormal);
            if (tryStartLedgeDrop(serverPlayer, data, patch, wallNormal)) {
                syncClient(serverPlayer, data);
                return;
            }
            tryStartClimb(serverPlayer, data, patch, wallNormal);
            syncClient(serverPlayer, data);
            return;
        }

        if (data.state == ClimbState.MOUNTING) {
            tickMounting(serverPlayer, data, patch, wallNormal);
            syncClient(serverPlayer, data);
            return;
        }

        if (data.state == ClimbState.LEDGE_DROPPING) {
            tickLedgeDropping(serverPlayer, data, patch, wallNormal);
            syncClient(serverPlayer, data);
            return;
        }

        if (data.state == ClimbState.DISMOUNTING) {
            tickDismounting(serverPlayer, data, patch);
            syncClient(serverPlayer, data);
            return;
        }

        if (data.state == ClimbState.SLIDING) {
            tickSliding(serverPlayer, data, patch, wallNormal);
            syncClient(serverPlayer, data);
            return;
        }

        if (data.state == ClimbState.FALLING) {
            tickFalling(serverPlayer, data, patch);
            syncClient(serverPlayer, data);
            return;
        }

        if (data.state == ClimbState.TOPPING_OUT) {
            tickTopOut(serverPlayer, data, patch);
            syncClient(serverPlayer, data);
            return;
        }

        if (wallNormal != null) {
            data.lostWallTicks = 0;
            boolean hasCurrentNormal = data.wallNormal != Vec3.ZERO && data.wallNormal.lengthSqr() >= 1.0E-6D;
            boolean stillTouchingCurrentWall = hasCurrentNormal && isTouchingWall(serverPlayer, data.wallNormal);

            if (!hasCurrentNormal) {
                data.wallNormal = wallNormal;
                data.wallSwitchMissTicks = 0;
            } else if (stillTouchingCurrentWall) {
                data.wallSwitchMissTicks = 0;
                data.candidateWallNormal = Vec3.ZERO;
                data.wallSwitchConfirmTicks = 0;
            } else {
                double alignment = wallNormal.dot(data.wallNormal);
                if (alignment > 0.90D) {
                    // Same wall face re-detected with minor scan jitter; keep lock stable.
                    data.wallSwitchMissTicks = 0;
                    data.candidateWallNormal = Vec3.ZERO;
                    data.wallSwitchConfirmTicks = 0;
                } else {
                    data.wallSwitchMissTicks++;
                    if (data.wallSwitchMissTicks > WALL_LOSS_GRACE_TICKS) {
                        if (data.candidateWallNormal.lengthSqr() < 1.0E-6D || wallNormal.dot(data.candidateWallNormal) < 0.95D) {
                            data.candidateWallNormal = wallNormal;
                            data.wallSwitchConfirmTicks = 1;
                        } else {
                            data.wallSwitchConfirmTicks++;
                            if (data.wallSwitchConfirmTicks >= WALL_SWITCH_CONFIRM_TICKS) {
                                data.wallNormal = data.candidateWallNormal;
                                data.wallSwitchMissTicks = 0;
                                data.wallSwitchConfirmTicks = 0;
                                data.candidateWallNormal = Vec3.ZERO;
                                probe(serverPlayer, data, "wall_switch -> " + fmtVec(data.wallNormal));
                            }
                        }
                    }
                }
            }
        } else {
            data.candidateWallNormal = Vec3.ZERO;
            data.wallSwitchConfirmTicks = 0;
            data.lostWallTicks++;
            if (data.lostWallTicks > WALL_LOSS_GRACE_TICKS) {
                // Reserve dismount for intentional actions; wall-loss should fall away.
                probe(serverPlayer, data, "wall_lost_grace_exceeded -> hard_drop");
                detach(serverPlayer, data, patch, true);
                return;
            }
        }

        Vec3 activeWallNormal = data.wallNormal.lengthSqr() < 1.0E-6D ? wallNormal : data.wallNormal;
        if (activeWallNormal == null) {
            probe(serverPlayer, data, "active_wall_null -> hard_drop");
            detach(serverPlayer, data, patch, true);
            syncClient(serverPlayer, data);
            return;
        }

        if (data.state != ClimbState.CLIMBING) {
            probe(serverPlayer, data, "invalid_state_in_climb_tick from=" + data.state + " -> hard_drop");
            detach(serverPlayer, data, patch, true);
            syncClient(serverPlayer, data);
            return;
        }
        data.climbTicks++;
        ensureEpicFightMode(serverPlayer, data, patch);
        // Keep SHIFT from applying vanilla crouch movement while wall-latched.
        serverPlayer.setShiftKeyDown(false);

        serverPlayer.fallDistance = 0.0F;
        serverPlayer.setNoGravity(true);
        alignToWall(serverPlayer, activeWallNormal);

        Vec3 upAxis = computeUpAxis(activeWallNormal);
        Vec3 sideAxis = activeWallNormal.cross(upAxis).normalize();

        if (!serverPlayer.onGround()) {
            data.hasBeenOffGroundSinceMount = true;
        }

        Vec3 currentBasePos = data.lockedClimbPos.lengthSqr() >= 1.0E-6D
            ? data.lockedClimbPos
            : serverPlayer.position();
        currentBasePos = clampBasePosToFloor(serverPlayer, currentBasePos);
        Vec3 solvedPinned = forcePinnedToWall(serverPlayer, currentBasePos, activeWallNormal);
        if (serverPlayer.position().distanceToSqr(solvedPinned) > 1.0E-4D) {
            serverPlayer.setPos(solvedPinned.x, solvedPinned.y, solvedPinned.z);
            serverPlayer.setDeltaMovement(Vec3.ZERO);
        }
        data.lockedClimbPos = currentBasePos;
        if (!data.climbedUpSinceLatch && currentBasePos.y >= data.latchBaseY + CLIMBED_UP_LATCH_DELTA_Y) {
            data.climbedUpSinceLatch = true;
        }
        boolean floorContact = hasFloorContactWhileLatched(serverPlayer, currentBasePos);

        if (floorContact) {
            data.floorContactTicks++;
        } else {
            data.floorContactTicks = 0;
        }

        if (data.groundDetachGraceTicks > 0) {
            data.groundDetachGraceTicks--;
        }
        if (data.dropGroundDetachArmTicks > 0) {
            data.dropGroundDetachArmTicks--;
        }
        if (data.slipCooldownTicks > 0) {
            data.slipCooldownTicks--;
        }
        if (data.cornerTransferCooldownTicks > 0) {
            data.cornerTransferCooldownTicks--;
        }

        // After triggering climb-drop, touching ground must always hard-detach (no dismount clip).
        if (data.dropGroundDetachArmTicks > 0 && (serverPlayer.onGround() || floorContact)) {
            probe(serverPlayer, data, "drop_ground_contact -> hard_drop");
            detach(serverPlayer, data, patch, true);
            return;
        }

        // Jump + away-from-wall input is an explicit jump-off dismount path.
        if (data.dropActionTicks <= 0
            && data.leapActionTicks <= 0
            && data.jumpSlipActionTicks <= 0
            && data.rainSlipActionTicks <= 0
            && data.groundDetachGraceTicks <= 0
            && data.leapRequested
            && isJumpAwayInput(serverPlayer, patch, activeWallNormal)) {
            data.leapRequested = false;
            data.leapBufferTicks = 0;
            probe(serverPlayer, data, "jump_away -> hard_drop");
            detach(serverPlayer, data, patch, true);
            return;
        }

        // Reaching the floor while latched should cleanly dismount to ground stance.
        if (data.dropActionTicks <= 0
            && data.leapActionTicks <= 0
            && data.jumpSlipActionTicks <= 0
            && data.rainSlipActionTicks <= 0
            && data.dropGroundDetachArmTicks <= 0
            && data.groundDetachGraceTicks <= 0
            && data.hasBeenOffGroundSinceMount
            && data.climbedUpSinceLatch
            && data.floorContactTicks >= FLOOR_DISMOUNT_CONTACT_TICKS
            && applyInputDeadzone(getInputY(serverPlayer, patch)) <= 0.10D) {
            probe(serverPlayer, data, "floor_contact_settle -> DISMOUNTING");
            detach(serverPlayer, data, patch, false);
            return;
        }

        // Pull-away dismount is only legal after true floor collision contact while latched.
        // Never evaluate while uninterruptible action clips (drop) are running.
        if (data.dropActionTicks <= 0
            && data.leapActionTicks <= 0
            && data.jumpSlipActionTicks <= 0
            && data.rainSlipActionTicks <= 0
            && data.dropGroundDetachArmTicks <= 0
            && data.groundDetachGraceTicks <= 0
            && data.hasBeenOffGroundSinceMount
            && (serverPlayer.onGround() || floorContact)
            && isExplicitGroundPullAwayInput(serverPlayer, patch, activeWallNormal)) {
            probe(serverPlayer, data, "pull_away_on_ground -> DISMOUNTING");
            detach(serverPlayer, data, patch, false);
            return;
        }

        // Safety net: if leap animation ended between tick gates, force-clear leap lock flags
        // so gameplay input is restored immediately (prevents post-leap frozen climbing).
        // IMPORTANT: return immediately after finalize so we don't reapply stale pre-leap
        // base coords later in this same tick (which causes a visible downward snap).
        if (finalizeLeapIfFinished(serverPlayer, data, patch, activeWallNormal, upAxis)) {
            syncClient(serverPlayer, data);
            return;
        }
        if (finalizeDropIfFinished(serverPlayer, data, patch, activeWallNormal, upAxis)) {
            syncClient(serverPlayer, data);
            return;
        }

        // Prefer explicit client key packets, but gracefully fall back to EF/vanilla axes
        // so forward/back climb still works if key packet Y drops for a tick.
        double inputX = applyInputDeadzone(getInputX(serverPlayer, patch));
        double inputY = applyInputDeadzone(getInputY(serverPlayer, patch));
        if (DEBUG_PROBES && serverPlayer.tickCount % 2 == 0) {
            probeInputSources(serverPlayer, data, patch, inputX, inputY);
        }
        double inputMagnitude = Math.abs(inputX) + Math.abs(inputY);
        if (inputMagnitude > 0.001D) {
            data.lastInputX = inputX;
            data.lastInputY = inputY;
            data.inputGraceTicks = INPUT_GRACE_TICKS;
        } else if (data.inputGraceTicks > 0) {
            inputX = data.lastInputX;
            inputY = data.lastInputY;
            data.inputGraceTicks--;
        } else {
            data.lastInputX = 0.0D;
            data.lastInputY = 0.0D;
        }

        data.smoothInputX = approach(data.smoothInputX, inputX, INPUT_ACCEL, INPUT_DECEL);
        data.smoothInputY = approach(data.smoothInputY, inputY, INPUT_ACCEL, INPUT_DECEL);
        data.animInputX = approach(data.animInputX, inputX, ANIM_INPUT_ACCEL, ANIM_INPUT_DECEL);
        data.animInputY = approach(data.animInputY, inputY, ANIM_INPUT_ACCEL, ANIM_INPUT_DECEL);
        data.analogSpeedScale = approach(
            data.analogSpeedScale,
            computeAnalogSpeedScale(data.animInputX, data.animInputY),
            ANALOG_SPEED_ACCEL,
            ANALOG_SPEED_DECEL
        );

        if (data.leapEndCorrectionTicks > 0) {
            applyPendingLeapEndCorrection(serverPlayer, data, activeWallNormal, upAxis);
            playAnim(data, patch, EpicAscentAnimations.CLIMB_IDLE, 0.08F);
            syncClient(serverPlayer, data);
            return;
        }

        if (data.leapActionTicks > 0 || isActionAnimationActive(patch, EpicAscentAnimations.CLIMB_LEAP)) {
            tickClimbLeap(serverPlayer, data, patch, activeWallNormal, upAxis);
            syncClient(serverPlayer, data);
            return;
        }

        if (data.dropActionTicks > 0 || isActionAnimationActive(patch, EpicAscentAnimations.CLIMB_DROP)) {
            tickClimbDrop(serverPlayer, data, patch, activeWallNormal, upAxis);
            syncClient(serverPlayer, data);
            return;
        }

        if (data.jumpSlipActionTicks > 0
            || isActionAnimationActive(patch, EpicAscentAnimations.CLIMB_JUMP_SLIP)
            || (data.actionRootTrackActive && "jumpslip".equals(data.actionRootTrackClip))) {
            tickPinnedActionClip(serverPlayer, data, patch, EpicAscentAnimations.CLIMB_JUMP_SLIP, true);
            syncClient(serverPlayer, data);
            return;
        }

        if (data.rainSlipActionTicks > 0
            || isActionAnimationActive(patch, EpicAscentAnimations.CLIMB_RAIN_SLIP)
            || (data.actionRootTrackActive && "rainslip".equals(data.actionRootTrackClip))) {
            tickPinnedActionClip(serverPlayer, data, patch, EpicAscentAnimations.CLIMB_RAIN_SLIP, false);
            syncClient(serverPlayer, data);
            return;
        }

        if (data.dropActionTicks <= 0 && data.leapRequested && data.leapBufferTicks > 0) {
            data.leapBufferTicks--;
            boolean hasUpInput = true;
            boolean hasCost = DEBUG_FORCE_LEAP_DROP_ALWAYS_TRUE || hasStamina(patch, LEAP_STAMINA_COST);
            if (DEBUG_PROBES && serverPlayer.tickCount % 2 == 0) {
                probe(serverPlayer, data, "leap_eval up=" + fmt(inputY) + " hasUp=" + hasUpInput + " stamina=" + hasCost + " buf=" + data.leapBufferTicks);
            }
            if (hasUpInput && hasCost) {
                data.leapRequested = false;
                data.leapBufferTicks = 0;
                clearActionRootTracking(data);
                if (!DEBUG_FORCE_LEAP_DROP_ALWAYS_TRUE) {
                    consumeStamina(patch, LEAP_STAMINA_COST);
                }
                playAnimForce(data, patch, EpicAscentAnimations.CLIMB_LEAP, 0.0F);
                data.dropActionTicks = 0;
                data.leapActionTicks = getAnimationTicksClamped(EpicAscentAnimations.CLIMB_LEAP, LEAP_TICKS_FALLBACK, LEAP_TICKS_MIN, LEAP_TICKS_MAX, 0);
                data.leapEndNotBeforeTick = serverPlayer.tickCount + data.leapActionTicks + LEAP_END_SETTLE_TICKS;
                data.leapClipActive = true;
                Vec3 leapStartBase = data.lockedClimbPos.lengthSqr() >= 1.0E-6D ? data.lockedClimbPos : serverPlayer.position();
                data.leapStartBaseY = leapStartBase.y;
                data.leapObservedRootY = Double.NaN;
                data.leapEndCorrectionTicks = 0;
                data.leapEndCorrectionStep = 0.0D;
                data.leapEndCorrectionRemaining = 0.0D;
                data.actionAnimReplayCooldown = 0;
                probe(serverPlayer, data, "leap_trigger");
                probeLeapRootBone(serverPlayer, data, patch, "start");
                return;
            }
            if (data.leapBufferTicks <= 0) {
                data.leapRequested = false;
            }
            if (DEBUG_PROBES && data.leapBufferTicks <= 0) {
                probe(serverPlayer, data, "leap_blocked need_up_input_or_stamina");
            }
        }

        if (data.dropActionTicks <= 0 && data.dropRequested && data.dropBufferTicks > 0) {
            data.dropBufferTicks--;
            boolean hasDownInput = DEBUG_FORCE_LEAP_DROP_ALWAYS_TRUE || inputY <= -DROP_INPUT_DOWN_THRESHOLD;
            boolean requestFresh = data.dropRequestServerTick > 0 && (serverPlayer.tickCount - data.dropRequestServerTick) <= ACTION_BUFFER_TICKS;
            boolean requestShift = data.dropRequestShiftDown;
            boolean canTrigger = requestFresh && requestShift;
            if (DEBUG_PROBES && serverPlayer.tickCount % 2 == 0) {
                probe(serverPlayer, data, "drop_eval y=" + fmt(inputY)
                    + " down=" + hasDownInput
                    + " reqShift=" + requestShift
                    + " reqFresh=" + requestFresh
                    + " req=true buf=" + data.dropBufferTicks);
            }
            if (canTrigger) {
                clearDropRequest(data);
                clearActionRootTracking(data);
                data.dropActionTicks = getAnimationTicksClamped(
                    EpicAscentAnimations.CLIMB_DROP,
                    DROP_TICKS_FALLBACK,
                    DROP_TICKS_MIN,
                    DROP_TICKS_MAX,
                    0
                );
                data.actionAnimReplayCooldown = 0;
                data.activeLocomotionKey = "";
                data.moveInputHeld = false;
                data.dropGroundDetachArmTicks = DROP_GROUND_DETACH_ARM_TICKS;
                data.dropClipActive = true;
                Vec3 dropStartBase = data.lockedClimbPos.lengthSqr() >= 1.0E-6D ? data.lockedClimbPos : serverPlayer.position();
                double dropStartOffsetY = getDropStartOffsetY();
                if (Math.abs(dropStartOffsetY) > 1.0E-6D) {
                    dropStartBase = clampBasePosToFloor(serverPlayer, dropStartBase.add(0.0D, dropStartOffsetY, 0.0D));
                    data.lockedClimbPos = dropStartBase;
                    Vec3 shiftedStartPos = forcePinnedToWall(serverPlayer, dropStartBase, activeWallNormal);
                    serverPlayer.setPos(shiftedStartPos.x, shiftedStartPos.y, shiftedStartPos.z);
                    serverPlayer.setDeltaMovement(Vec3.ZERO);
                }
                data.dropStartBaseY = dropStartBase.y;
                data.dropObservedRootY = Double.NaN;
                data.dropStartRootLocalY = Double.NaN;
                data.dropLastRootDeltaY = 0.0D;
                data.dropVisualRootOffsetY = Double.NaN;
                data.dropEndNotBeforeTick = serverPlayer.tickCount + data.dropActionTicks;
                playAnimForce(data, patch, EpicAscentAnimations.CLIMB_DROP, -CLIMB_DROP_START_AT);
                double sampledStartRoot = sampleDropRootLocalY(patch);
                probe(serverPlayer, data, "drop_trigger baseY=" + fmt(data.dropStartBaseY)
                    + " startRootY=" + fmt(data.dropStartRootLocalY)
                    + " sampledStartRootY=" + fmt(sampledStartRoot)
                    + " idleAlignOffsetY=" + fmt(data.dropVisualRootOffsetY)
                    + " startAt=" + fmt(CLIMB_DROP_START_AT));
                syncClient(serverPlayer, data);
                return;
            } else if (data.dropBufferTicks <= 0 || !requestFresh) {
                clearDropRequest(data);
                probe(serverPlayer, data, "drop_blocked need_shift_down_and_fresh_request");
            }
        }

        Vec3 moveOnWall;
        float staminaDrain;
        DirectionalAnim directional = new DirectionalAnim(null, 0, 0);
        double dropCurrentRootDeltaY = Double.NaN;
        double dropDesiredDown = Double.NaN;

        if (data.dropClipActive || data.dropActionTicks > 0) {
            if (data.dropActionTicks > 0) {
                data.dropActionTicks--;
            }
            if (data.dropActionTicks > 0
                && data.dropEndNotBeforeTick > 0
                && serverPlayer.tickCount > data.dropEndNotBeforeTick + DROP_FINALIZE_TIMEOUT_TICKS) {
                data.dropActionTicks = 0;
                probe(serverPlayer, data, "drop_timeout_force_finalize");
            }
            if (patch != null) {
                double localRootY = sampleDropRootLocalY(patch);
                if (!Double.isNaN(localRootY)) {
                    if (Double.isNaN(data.dropStartRootLocalY)) {
                        data.dropStartRootLocalY = localRootY;
                    }
                    dropCurrentRootDeltaY = Math.max(0.0D, localRootY - data.dropStartRootLocalY);
                    data.dropLastRootDeltaY = dropCurrentRootDeltaY;
                    data.dropObservedRootY = Double.isNaN(data.dropObservedRootY)
                        ? dropCurrentRootDeltaY
                        : Math.max(data.dropObservedRootY, dropCurrentRootDeltaY);
                    dropDesiredDown = Math.max(0.0D, data.dropObservedRootY - dropCurrentRootDeltaY);
                    sampleActionRootTrackingDelta(data, patch);
                    if (DEBUG_PROBES && serverPlayer.tickCount % 2 == 0) {
                        probe(serverPlayer, data, "drop_root_drive localY=" + fmt(localRootY)
                            + " startLocalY=" + fmt(data.dropStartRootLocalY)
                            + " rootDelta=" + fmt(dropCurrentRootDeltaY));
                    }
                }
            }
            if (patch != null) {
                boolean dropAnimActive = isActionAnimationActive(patch, EpicAscentAnimations.CLIMB_DROP);
                // Reassert whenever drop is not actively playing, not only when player is absent.
                // This prevents visual fallback to vanilla pose while drop physics are still running.
                if (data.dropActionTicks > 0 && !dropAnimActive && data.actionAnimReplayCooldown <= 0) {
                    playAnimForce(data, patch, EpicAscentAnimations.CLIMB_DROP, -CLIMB_DROP_START_AT);
                    data.actionAnimReplayCooldown = ACTION_ANIM_REASSERT_COOLDOWN_TICKS;
                    probe(serverPlayer, data, "drop_reassert");
                } else if (dropAnimActive) {
                    data.actionAnimReplayCooldown = 0;
                }
            }
            if (data.actionAnimReplayCooldown > 0) {
                data.actionAnimReplayCooldown--;
            }
            if (Double.isNaN(data.dropStartRootLocalY)) {
                moveOnWall = Vec3.ZERO;
            } else if (!Double.isNaN(dropDesiredDown)) {
                double targetY = data.dropStartBaseY - dropDesiredDown;
                moveOnWall = new Vec3(0.0D, targetY - currentBasePos.y, 0.0D);
            } else {
                moveOnWall = upAxis.scale(-DROP_SPEED * 1.15D);
            }
            staminaDrain = BASE_STAMINA_DRAIN + 0.02F;
        } else {
            // Use discrete directional intent from keys so movement direction and played animation stay in lockstep.
            DirectionalAnim desiredDirectional = pickDirectionalAnimation(data.animInputX, data.animInputY, DIRECTION_PICK_DEADZONE);
            directional = smoothDirectionalSelection(data, desiredDirectional, inputX, inputY);
            moveOnWall = movementFromDirectional(directional, upAxis, sideAxis, data.analogSpeedScale);
            if (DEBUG_PROBES && serverPlayer.tickCount % 2 == 0) {
                probe(serverPlayer, data, "directional anim=" + directional.animation
                    + " dir=(" + directional.dirX + "," + directional.dirY + ")"
                    + " upAxis=" + fmtVec(upAxis)
                    + " sideAxis=" + fmtVec(sideAxis)
                    + " move=" + fmtVec(moveOnWall));
            }

            staminaDrain = computeDeterministicStaminaDrain(serverPlayer, patch, directional, activeWallNormal);

            // Drive animation directly from held key input (not smoothed travel) so release stops immediately.
            playDirectionalMovementAnim(data, patch, directional, data.animInputX, data.animInputY, data.analogSpeedScale);

            // Top-out when climbing upward past a ledge.
            if (directional.dirY > 0 && tryStartTopOut(serverPlayer, data, patch, activeWallNormal)) {
                return;
            }

            // Only auto-stop downward climb when actually grounded.
            if (directional.dirY < 0
                && data.climbedUpSinceLatch
                && (serverPlayer.onGround() || data.floorContactTicks >= FLOOR_DISMOUNT_CONTACT_TICKS)) {
                probe(serverPlayer, data, "down_to_floor -> DISMOUNTING");
                detach(serverPlayer, data, patch, false);
                return;
            }
        }

        // Corner transfer before applying movement keeps the climb basis stable around wall edges.
        if (directional.animation != null && data.cornerTransferCooldownTicks <= 0) {
            Vec3 transferred = tryCornerTransfer(serverPlayer, data, activeWallNormal, directional);
            if (transferred != null) {
                activeWallNormal = transferred;
                data.wallNormal = transferred;
                data.cornerTransferCooldownTicks = CORNER_TRANSFER_COOLDOWN_TICKS;
                alignToWall(serverPlayer, activeWallNormal);
                upAxis = computeUpAxis(activeWallNormal);
                sideAxis = activeWallNormal.cross(upAxis).normalize();
                moveOnWall = movementFromDirectional(directional, upAxis, sideAxis, data.analogSpeedScale);
                probe(serverPlayer, data, "corner_transfer wall=" + fmtVec(activeWallNormal));
            }
        }

        SlipTrigger slipTrigger = shouldTriggerSlip(serverPlayer, data, patch, activeWallNormal, directional);
        if (slipTrigger != SlipTrigger.NONE) {
            startSlipAction(serverPlayer, data, patch, slipTrigger);
            syncClient(serverPlayer, data);
            return;
        }

        if (!consumeStamina(patch, staminaDrain)) {
            transitionState(serverPlayer, data, ClimbState.SLIDING, "stamina_depleted");
            data.slideTicks = 16;
            playAnim(data, patch, EpicAscentAnimations.CLIMB_DROP);
            probe(serverPlayer, data, "stamina_depleted -> SLIDING");
            return;
        }
        if (patch != null && patch.getStamina() <= EXHAUSTION_FALL_STAMINA_THRESHOLD) {
            transitionState(serverPlayer, data, ClimbState.SLIDING, "exhaustion_threshold");
            data.slideTicks = 18;
            playAnim(data, patch, EpicAscentAnimations.CLIMB_DROP);
            probe(serverPlayer, data, "exhaustion_threshold -> SLIDING");
            return;
        }

        serverPlayer.noPhysics = true;
        Vec3 prevBasePos = currentBasePos;
        Vec3 nextBasePos = prevBasePos.add(moveOnWall);
        nextBasePos = clampBasePosToFloor(serverPlayer, nextBasePos);
        Vec3 renderBasePos = nextBasePos;
        if (data.dropClipActive) {
            double trackedDropDelta = Double.isNaN(dropCurrentRootDeltaY) ? 0.0D : Math.max(0.0D, dropCurrentRootDeltaY);
            if (Math.abs(trackedDropDelta) > 1.0E-6D) {
                // Neutralize the clip's current root offset so the visible body starts from the
                // player's current root position, while the physical base descends separately.
                renderBasePos = nextBasePos.add(upAxis.scale(-trackedDropDelta));
            }
        }
        Vec3 nextPos = forcePinnedToWall(serverPlayer, renderBasePos, activeWallNormal);
        data.lockedClimbPos = nextBasePos;
        serverPlayer.setPos(nextPos.x, nextPos.y, nextPos.z);
        serverPlayer.setDeltaMovement(Vec3.ZERO);
        if (DEBUG_PROBES && serverPlayer.tickCount % 2 == 0) {
            probe(serverPlayer, data, "pos_delta from=" + fmtVec(prevBasePos)
                + " to=" + fmtVec(nextPos)
                + " dy=" + fmt(nextPos.y - prevBasePos.y));
        }
        probeMovement(serverPlayer, data, inputX, inputY, activeWallNormal, moveOnWall);
        probeTelemetry(serverPlayer, data, patch, activeWallNormal, directional, moveOnWall);
        syncClient(serverPlayer, data);
    }

    private static boolean tryStartLedgeDrop(ServerPlayer player, ClimbData data, PlayerPatch<?> patch, Vec3 wallNormal) {
        data.lastLedgeProbeResult = "init";
        if (data.reLatchCooldown > 0 || !player.onGround() || player.horizontalCollision) {
            data.lastLedgeProbeResult = "basic_fail";
            if (DEBUG_PROBES && player.tickCount % 10 == 0) {
                probe(player, data, "ledge_drop_gate basic_fail wall=" + fmtVec(wallNormal)
                    + " cooldown=" + data.reLatchCooldown
                    + " onGround=" + player.onGround()
                    + " collision=" + player.horizontalCollision);
            }
            return false;
        }

        Vec3 moveIntent = getMoveIntentFromInput(player, patch);
        if (moveIntent.lengthSqr() < 1.0E-6D) {
            data.lastLedgeProbeResult = "no_move_intent";
            if (DEBUG_PROBES && player.tickCount % 10 == 0) {
                probe(player, data, "ledge_drop_gate no_move_intent");
            }
            return false;
        }

        Vec3 flatIntent = new Vec3(moveIntent.x, 0.0D, moveIntent.z).normalize();
        Vec3 ledgeWallNormal = wallNormal;
        if (ledgeWallNormal == null) {
            ledgeWallNormal = findLedgeDropWallNormal(player, flatIntent);
        }
        if (ledgeWallNormal == null) {
            data.lastLedgeProbeResult = "no_wall_normal";
            if (DEBUG_PROBES && player.tickCount % 10 == 0) {
                probe(player, data, "ledge_drop_gate no_wall_normal_from_edge_scan");
            }
            return false;
        }

        // Require clear intent toward the ledge direction to avoid accidental drop-latch.
        double dot = flatIntent.dot(ledgeWallNormal);
        if (Math.abs(dot) < LEDGE_DROP_INTENT_DOT_MIN) {
            data.lastLedgeProbeResult = "dir_fail";
            if (DEBUG_PROBES && player.tickCount % 10 == 0) {
                probe(player, data, "ledge_drop_gate dir_fail dot=" + fmt(dot) + " absMin=" + fmt(LEDGE_DROP_INTENT_DOT_MIN));
            }
            return false;
        }

        double preEdge = player.getBbWidth() * 0.5D + LEDGE_DROP_PRE_EDGE_DISTANCE;
        double edgeNear = player.getBbWidth() * 0.5D + LEDGE_DROP_EDGE_DISTANCE;
        double edgeFar = edgeNear + 0.30D;
        Vec3 preEdgePos = player.position().add(flatIntent.scale(preEdge));
        Vec3 edgeNearPos = player.position().add(flatIntent.scale(edgeNear));
        Vec3 edgeFarPos = player.position().add(flatIntent.scale(edgeFar));
        // Trigger before exact lip: still supported at pre-edge, but floor height must drop at near/far probes.
        double preFloorY = resolveFloorY(player, preEdgePos);
        double edgeNearFloorY = resolveFloorY(player, edgeNearPos);
        double edgeFarFloorY = resolveFloorY(player, edgeFarPos);
        data.lastLedgePreFloorY = preFloorY;
        data.lastLedgeNearFloorY = edgeNearFloorY;
        data.lastLedgeFarFloorY = edgeFarFloorY;
        boolean preSupport = preFloorY > -9.0E8D;
        boolean nearDrops = edgeNearFloorY <= -9.0E8D || edgeNearFloorY <= preFloorY - 0.45D;
        boolean farDrops = edgeFarFloorY <= -9.0E8D || edgeFarFloorY <= preFloorY - 0.45D;
        if (!preSupport || (!nearDrops && !farDrops)) {
            data.lastLedgeProbeResult = "support_fail";
            if (DEBUG_PROBES && player.tickCount % 10 == 0) {
                probe(player, data, "ledge_drop_gate support_fail pre=" + preSupport
                    + " nearDrops=" + nearDrops
                    + " farDrops=" + farDrops
                    + " preDist=" + fmt(preEdge)
                    + " edgeNearDist=" + fmt(edgeNear)
                    + " edgeFarDist=" + fmt(edgeFar)
                    + " preFloor=" + fmt(preFloorY)
                    + " nearFloor=" + fmt(edgeNearFloorY)
                    + " farFloor=" + fmt(edgeFarFloorY));
            }
            return false;
        }

        Vec3 aheadPos = edgeNearPos;
        BlockPos aheadFeet = BlockPos.containing(aheadPos.x, player.getY() + 0.05D, aheadPos.z);
        BlockPos aheadHead = aheadFeet.above();
        if (!player.level().getBlockState(aheadFeet).isAir() || !player.level().getBlockState(aheadHead).isAir()) {
            data.lastLedgeProbeResult = "blocked_ahead";
            if (DEBUG_PROBES && player.tickCount % 10 == 0) {
                probe(player, data, "ledge_drop_gate blocked_ahead feet="
                    + player.level().getBlockState(aheadFeet).getBlock().builtInRegistryHolder().key().location()
                    + " head="
                    + player.level().getBlockState(aheadHead).getBlock().builtInRegistryHolder().key().location());
            }
            return false;
        }

        Vec3 targetBase = player.position()
            .add(flatIntent.scale(getLedgeDropForwardOffset()))
            .add(0.0D, getLedgeDropDownOffsetY(), 0.0D);
        targetBase = resolveLedgeDropTargetBase(player, targetBase, ledgeWallNormal);
        if (targetBase == null) {
            data.lastLedgeProbeResult = "target_no_wall";
            if (DEBUG_PROBES && player.tickCount % 10 == 0) {
                probe(player, data, "ledge_drop_gate no_wall_at_target target=" + fmtVec(targetBase));
            }
            return false;
        }

        if (patch != null) {
            data.restoreVanillaMode = patch.isVanillaMode();
            if (data.restoreVanillaMode) {
                patch.toEpicFightMode(true);
            }
        }

        transitionState(player, data, ClimbState.LEDGE_DROPPING, "ledge_drop_trigger");
        data.lastLedgeProbeResult = "triggered";
        data.wallNormal = ledgeWallNormal;
        data.ledgeDropTicks = getAnimationTicksClamped(
            EpicAscentAnimations.LEDGE_DROP_DOWN,
            LEDGE_DROP_TICKS_FALLBACK,
            LEDGE_DROP_TICKS_MIN,
            LEDGE_DROP_TICKS_MAX,
            0
        );
        data.ledgeDropTotalTicks = data.ledgeDropTicks;
        data.ledgeDropStartPos = player.position();
        data.ledgeDropTargetBase = targetBase;
        data.lockedClimbPos = targetBase;
        data.groundDetachGraceTicks = GROUND_DETACH_GRACE_TICKS;
        data.hasBeenOffGroundSinceMount = true;
        data.latchBaseY = targetBase.y;
        data.climbedUpSinceLatch = false;
        data.lastInputX = 0.0D;
        data.lastInputY = 0.0D;
        data.animInputX = 0.0D;
        data.animInputY = 0.0D;
        data.activeLocomotionKey = "";
        data.moveInputHeld = false;
        data.idleReplayCooldown = 0;
        data.locomotionReplayCooldown = 0;
        data.actionAnimReplayCooldown = 0;
        data.leapRequested = false;
        data.leapBufferTicks = 0;
        clearDropRequest(data);
        clearActionRootTracking(data);
        data.leapActionTicks = 0;
        data.leapClipActive = false;
        data.dropActionTicks = 0;
        data.dropClipActive = false;
        data.dropStartBaseY = 0.0D;
        data.dropObservedRootY = Double.NaN;
        data.dropStartRootLocalY = Double.NaN;
        data.dropLastRootDeltaY = Double.NaN;
        data.dropVisualRootOffsetY = Double.NaN;
        data.dropEndNotBeforeTick = 0;
        data.jumpSlipActionTicks = 0;
        data.jumpSlipStartRootLocalY = Double.NaN;
        data.jumpSlipAlignOffsetY = Double.NaN;
        data.rainSlipActionTicks = 0;
        data.lostWallTicks = 0;
        data.wallSwitchMissTicks = 0;
        data.wallSwitchConfirmTicks = 0;
        data.candidateWallNormal = Vec3.ZERO;
        data.latchIntentTicks = 0;
        data.approachIntentTicks = 0;
        data.intentWallNormal = Vec3.ZERO;

        player.fallDistance = 0.0F;
        player.setNoGravity(true);
        player.noPhysics = true;
        alignToWall(player, ledgeWallNormal);
        player.setDeltaMovement(Vec3.ZERO);
        beginActionRootTracking(player, data, patch, data.ledgeDropStartPos.y, "ledge_drop");
        playAnimForce(data, patch, EpicAscentAnimations.LEDGE_DROP_DOWN, 0.0F);
        probe(player, data, "state=NONE -> LEDGE_DROPPING wall=" + fmtVec(ledgeWallNormal));
        return true;
    }

    private static void tryStartClimb(ServerPlayer player, ClimbData data, PlayerPatch<?> patch, Vec3 wallNormal) {
        if (wallNormal == null) {
            if (DEBUG_PROBES && player.tickCount % 10 == 0 && player.horizontalCollision) {
                probe(player, data, "start_gate wallNormal=null while horizontalCollision=true");
            }
            data.latchIntentTicks = 0;
            data.intentWallNormal = Vec3.ZERO;
            return;
        }

        if (data.reLatchCooldown > 0) {
            if (DEBUG_PROBES && player.tickCount % 10 == 0 && player.horizontalCollision) {
                probe(player, data, "start_gate relatch_cooldown=" + data.reLatchCooldown + " wall=" + fmtVec(wallNormal));
            }
            return;
        }

        boolean touchingContact = isTouchingWall(player, wallNormal);
        Direction dir = Direction.getNearest(wallNormal.x, 0.0D, wallNormal.z).getOpposite();
        boolean touchingNear = hasWallAtOffset(player, dir, WALL_NEAR_SCAN);
        boolean pushingIntoWall = isPushingIntoWall(player, patch, wallNormal);
        if (DEBUG_PROBES && player.tickCount % 10 == 0) {
            probe(player, data, "start_gate wall=" + fmtVec(wallNormal)
                + " collision=" + player.horizontalCollision
                + " contact=" + touchingContact
                + " near=" + touchingNear
                + " push=" + pushingIntoWall);
        }

        if (!player.horizontalCollision && !touchingContact && !touchingNear && !pushingIntoWall) {
            boolean keepCharging = data.latchIntentTicks > 0
                && data.intentWallNormal.lengthSqr() >= 1.0E-6D
                && wallNormal.dot(data.intentWallNormal) > 0.90D
                && (touchingContact || touchingNear);
            if (keepCharging) {
                data.latchIntentTicks++;
            } else {
                data.latchIntentTicks = 0;
                data.intentWallNormal = Vec3.ZERO;
                return;
            }
        } else {
            // Seed latch only from explicit approach intent or collision.
            if (data.latchIntentTicks <= 0 && !player.horizontalCollision && !pushingIntoWall && data.approachIntentTicks <= 0) {
                return;
            }
            if (data.intentWallNormal.lengthSqr() < 1.0E-6D || wallNormal.dot(data.intentWallNormal) < 0.90D) {
                data.intentWallNormal = wallNormal;
                data.latchIntentTicks = 0;
            }
            data.latchIntentTicks++;
        }

        if (data.latchIntentTicks < LATCH_INTENT_TICKS) {
            return;
        }
        wallNormal = data.intentWallNormal.lengthSqr() >= 1.0E-6D ? data.intentWallNormal : wallNormal;

        // Hard BOTW-style behavior: touching any vertical solid face latches immediately.
        // Keep this unconditional to avoid input desync edge cases.

        if (!hasStamina(patch, 0.2F)) {
            return;
        }

        if (data.jumpLatchTicks > 0) {
            if (patch != null) {
                data.restoreVanillaMode = patch.isVanillaMode();
                if (data.restoreVanillaMode) {
                    patch.toEpicFightMode(true);
                }
            }

            transitionState(player, data, ClimbState.CLIMBING, "jump_latch");
            data.wallNormal = wallNormal;
            data.lostWallTicks = 0;
            data.wallSwitchMissTicks = 0;
            data.wallSwitchConfirmTicks = 0;
            data.candidateWallNormal = Vec3.ZERO;
            data.climbTicks = 0;
            data.hasBeenOffGroundSinceMount = true;
            data.latchBaseY = player.getY();
            data.climbedUpSinceLatch = false;
            data.groundDetachGraceTicks = 0;
            data.slideTicks = 0;
            data.dropActionTicks = 0;
            data.leapActionTicks = 0;
            data.leapClipActive = false;
            data.jumpSlipActionTicks = 0;
            data.jumpSlipStartRootLocalY = Double.NaN;
            data.jumpSlipAlignOffsetY = Double.NaN;
            data.rainSlipActionTicks = 0;
            data.ledgeDropTicks = 0;
            data.ledgeDropTotalTicks = 0;
            data.topOutTicks = 0;
            data.topOutTotalTicks = 0;
            data.mountTicks = 0;
            data.mountFailTicks = 0;
            data.mountReassertCount = 0;
            data.mountAnimMissingTicks = 0;
            data.dismountTicks = 0;
            data.dismountReplayCooldown = 0;
            data.latchIntentTicks = 0;
            data.approachIntentTicks = 0;
            data.intentWallNormal = Vec3.ZERO;
            data.idleInputTicks = -2; // briefly suppress immediate idle after jump-latch
            data.idleReplayCooldown = 0;
            data.locomotionReplayCooldown = 0;
            data.moveInputHeld = false;
            data.activeLocomotionKey = "";
            data.lastAnimKey = "";
            data.jumpLatchTicks = 0;
            data.leapBufferTicks = 0;
            clearDropRequest(data);
            clearActionRootTracking(data);
            data.dropClipActive = false;
            data.dropStartBaseY = 0.0D;
            data.dropObservedRootY = Double.NaN;
            data.dropStartRootLocalY = Double.NaN;
            data.dropLastRootDeltaY = Double.NaN;
            data.dropVisualRootOffsetY = Double.NaN;
            data.dropEndNotBeforeTick = 0;
            data.ledgeDropStartPos = Vec3.ZERO;
            data.ledgeDropTargetBase = Vec3.ZERO;
            data.topOutStartPos = Vec3.ZERO;
            data.topOutTargetPos = Vec3.ZERO;
            player.fallDistance = 0.0F;
            player.setNoGravity(true);
            player.noPhysics = true;
            alignToWall(player, wallNormal);
            Vec3 base = player.position();
            Vec3 pinned = forcePinnedToWall(player, base, wallNormal);
            data.lockedClimbPos = base;
            player.setPos(pinned.x, pinned.y, pinned.z);
            player.setDeltaMovement(Vec3.ZERO);
            startJumpSlipAction(player, data, patch);
            probeWallGap(player);
            probe(player, data, "jump_latch -> CLIMBING wall=" + fmtVec(wallNormal));
            syncClient(player, data);
            return;
        }

        if (patch != null) {
            data.restoreVanillaMode = patch.isVanillaMode();
            if (data.restoreVanillaMode) {
                patch.toEpicFightMode(true);
            }
        }

        transitionState(player, data, ClimbState.MOUNTING, "mount_start");
        data.wallNormal = wallNormal;
        data.mountTicks = getAnimationTicksClamped(EpicAscentAnimations.WALL_MOUNT, MOUNT_TICKS_FALLBACK, MOUNT_TICKS_MIN, MOUNT_TICKS_MAX, 1);
        data.mountTotalTicks = data.mountTicks;
        data.lostWallTicks = 0;
        data.wallSwitchMissTicks = 0;
        data.wallSwitchConfirmTicks = 0;
        data.candidateWallNormal = Vec3.ZERO;
        data.climbTicks = 0;
        data.hasBeenOffGroundSinceMount = !player.onGround();
        data.latchBaseY = player.getY();
        data.climbedUpSinceLatch = false;
        data.groundDetachGraceTicks = GROUND_DETACH_GRACE_TICKS;
        data.slideTicks = 0;
        data.dropActionTicks = 0;
        data.leapActionTicks = 0;
        data.leapClipActive = false;
        data.jumpSlipActionTicks = 0;
        data.jumpSlipStartRootLocalY = Double.NaN;
        data.jumpSlipAlignOffsetY = Double.NaN;
        data.rainSlipActionTicks = 0;
        data.ledgeDropTicks = 0;
        data.ledgeDropTotalTicks = 0;
        data.topOutTicks = 0;
        data.topOutTotalTicks = 0;
        data.latchIntentTicks = 0;
        data.approachIntentTicks = 0;
        data.intentWallNormal = Vec3.ZERO;
        data.mountReassertCount = 0;
        data.mountAnimMissingTicks = 0;
        data.moveInputHeld = false;
        data.activeLocomotionKey = "";
        data.lastAnimKey = "";
        data.idleReplayCooldown = 0;
        data.locomotionReplayCooldown = 0;
        data.leapBufferTicks = 0;
        clearDropRequest(data);
        clearActionRootTracking(data);
        data.dropClipActive = false;
        data.dropStartBaseY = 0.0D;
        data.dropObservedRootY = Double.NaN;
        data.dropStartRootLocalY = Double.NaN;
        data.dropLastRootDeltaY = Double.NaN;
        data.dropVisualRootOffsetY = Double.NaN;
        data.dropEndNotBeforeTick = 0;
        data.mountStartPos = player.position();
        data.ledgeDropStartPos = Vec3.ZERO;
        data.ledgeDropTargetBase = Vec3.ZERO;
        data.topOutStartPos = Vec3.ZERO;
        data.topOutTargetPos = Vec3.ZERO;
        data.lockedClimbPos = player.position();
        player.fallDistance = 0.0F;
        player.setNoGravity(true);
        player.noPhysics = true;
        alignToWall(player, wallNormal);
        // Do not snap instantly; tickMounting blends into the pinned location.
        player.setPos(data.mountStartPos.x, data.mountStartPos.y, data.mountStartPos.z);
        player.setDeltaMovement(Vec3.ZERO);
        probeWallGap(player);
        player.displayClientMessage(Component.literal("Epic Ascent: latched"), true);
        TijonsEpicAscentMod.LOGGER.info("Epic Ascent latch started for {}", player.getGameProfile().getName());
        probe(player, data, "state=NONE -> MOUNTING wall=" + fmtVec(wallNormal));
        playAnimForce(data, patch, EpicAscentAnimations.WALL_MOUNT, 0.0F);
    }

    private static void tickLedgeDropping(ServerPlayer player, ClimbData data, PlayerPatch<?> patch, Vec3 detectedWallNormal) {
        ensureEpicFightMode(player, data, patch);
        clearBufferedActions(data);
        if (detectedWallNormal != null && data.wallNormal.lengthSqr() < 1.0E-6D) {
            data.wallNormal = detectedWallNormal;
        }
        if (data.wallNormal.lengthSqr() < 1.0E-6D) {
            detach(player, data, patch, true);
            return;
        }

        player.fallDistance = 0.0F;
        player.setNoGravity(true);
        player.noPhysics = true;
        alignToWall(player, data.wallNormal);

        Vec3 targetPinned = forcePinnedToWall(player, data.ledgeDropTargetBase, data.wallNormal);
        int total = Math.max(1, data.ledgeDropTotalTicks);
        int elapsed = Math.max(0, total - data.ledgeDropTicks);
        double alpha = Mth.clamp((double) elapsed / (double) total, 0.0D, 1.0D);
        alpha = alpha * alpha * (3.0D - 2.0D * alpha);
        Vec3 start = data.ledgeDropStartPos.lengthSqr() >= 1.0E-6D ? data.ledgeDropStartPos : player.position();
        Vec3 blended = start.lerp(targetPinned, alpha);
        data.lockedClimbPos = new Vec3(blended.x, blended.y, blended.z);
        player.setPos(blended.x, blended.y, blended.z);
        player.setDeltaMovement(Vec3.ZERO);
        sampleActionRootTrackingDelta(data, patch);

        if (patch != null) {
            boolean present = patch.getAnimator().getPlayer(EpicAscentAnimations.LEDGE_DROP_DOWN).isPresent();
            if (!present && data.actionAnimReplayCooldown <= 0) {
                playAnimForce(data, patch, EpicAscentAnimations.LEDGE_DROP_DOWN, 0.0F);
                data.actionAnimReplayCooldown = ACTION_ANIM_REASSERT_COOLDOWN_TICKS;
                probe(player, data, "ledge_drop_reassert");
            } else if (present) {
                data.actionAnimReplayCooldown = 0;
            }
        }
        if (data.actionAnimReplayCooldown > 0) {
            data.actionAnimReplayCooldown--;
        }

        data.ledgeDropTicks--;
        if (data.ledgeDropTicks <= 0) {
            transitionState(player, data, ClimbState.CLIMBING, "ledge_drop_complete");
            Vec3 upAxis = computeUpAxis(data.wallNormal);
            Vec3 finalBase = applyTrackedRootDeltaToBase(data.ledgeDropTargetBase, data, upAxis, "ledge_drop");
            finalBase = clampBasePosToFloor(player, finalBase);
            Vec3 finalPinned = forcePinnedToWall(player, finalBase, data.wallNormal);
            data.lockedClimbPos = finalBase;
            player.setPos(finalPinned.x, finalPinned.y, finalPinned.z);
            player.setDeltaMovement(Vec3.ZERO);
            clearActionRootTracking(data);
            data.groundDetachGraceTicks = GROUND_DETACH_GRACE_TICKS;
            data.latchBaseY = finalBase.y;
            data.climbedUpSinceLatch = false;
            data.ledgeDropStartPos = Vec3.ZERO;
            data.ledgeDropTargetBase = Vec3.ZERO;
            data.ledgeDropTotalTicks = 0;
            playAnim(data, patch, EpicAscentAnimations.CLIMB_IDLE);
            probe(player, data, "state=LEDGE_DROPPING -> CLIMBING");
        }
    }

    private static void tickMounting(ServerPlayer player, ClimbData data, PlayerPatch<?> patch, Vec3 detectedWallNormal) {
        ensureEpicFightMode(player, data, patch);
        clearBufferedActions(data);

        if (detectedWallNormal != null && (data.wallNormal == Vec3.ZERO || data.wallNormal.lengthSqr() < 1.0E-6D)) {
            data.wallNormal = detectedWallNormal;
        }

        if (data.wallNormal.lengthSqr() < 1.0E-6D) {
            data.mountFailTicks++;
            if (data.mountFailTicks > MOUNT_FAILSAFE_TICKS) {
                detach(player, data, patch, true);
            }
            return;
        }

        data.mountFailTicks = 0;
        player.fallDistance = 0.0F;
        player.setNoGravity(true);
        player.noPhysics = true;
        alignToWall(player, data.wallNormal);
        Vec3 base = data.lockedClimbPos.lengthSqr() >= 1.0E-6D ? data.lockedClimbPos : player.position();
        Vec3 pinnedTarget = forcePinnedToWall(player, base, data.wallNormal);
        data.lockedClimbPos = base;
        int total = Math.max(1, data.mountTotalTicks);
        int elapsed = Math.max(0, total - data.mountTicks);
        double alpha = Mth.clamp((double) elapsed / (double) total, 0.0D, 1.0D);
        // Ease-in to hide wall snap while mount animation plays.
        alpha = alpha * alpha * (3.0D - 2.0D * alpha);
        Vec3 from = data.mountStartPos.lengthSqr() >= 1.0E-6D ? data.mountStartPos : player.position();
        Vec3 blended = from.lerp(pinnedTarget, alpha);
        player.setPos(blended.x, blended.y, blended.z);
        player.setDeltaMovement(Vec3.ZERO);

        boolean mountCommitted = data.mountTicks <= (MOUNT_TICKS_FALLBACK - MOUNT_MIN_COMMIT_TICKS);
        if (patch != null) {
            // Mount must fully play once latched; if EF drops the clip, restore from current progress.
            boolean mountAnimActive = isActionAnimationActive(patch, EpicAscentAnimations.WALL_MOUNT);
            if (mountAnimActive) {
                data.mountAnimMissingTicks = 0;
                data.mountReplayCooldown = 0;
            } else {
                data.mountAnimMissingTicks++;
                if (data.mountAnimMissingTicks >= MOUNT_MISSING_REASSERT_TICKS && data.mountReplayCooldown <= 0) {
                    float totalTime = EpicAscentAnimations.WALL_MOUNT.get().getTotalTime();
                    float startAt = 0.0F;
                    if (totalTime > 0.001F && data.mountTotalTicks > 0) {
                        float normalized = Mth.clamp(
                            (float) (data.mountTotalTicks - Math.max(0, data.mountTicks)) / (float) data.mountTotalTicks,
                            0.0F,
                            0.98F
                        );
                        startAt = -(totalTime * normalized);
                    }
                    playAnimForce(data, patch, EpicAscentAnimations.WALL_MOUNT, startAt);
                    data.mountReplayCooldown = 2;
                    data.mountReassertCount++;
                    data.mountAnimMissingTicks = 0;
                    probe(player, data, "mount_reassert_progress");
                }
            }
        }
        if (data.mountReplayCooldown > 0) {
            data.mountReplayCooldown--;
        }

        boolean mountAnimPresent = patch != null && patch.getAnimator().getPlayer(EpicAscentAnimations.WALL_MOUNT).isPresent();
        if (mountAnimPresent || data.mountAnimMissingTicks < MOUNT_MISSING_REASSERT_TICKS) {
            data.mountTicks--;
        }
        boolean mountEnded = patch == null
            || patch.getAnimator().getPlayer(EpicAscentAnimations.WALL_MOUNT).map(animPlayer -> animPlayer.isEnd()).orElse(false);
        if (data.mountTicks <= 0 && (mountEnded || data.mountTicks <= -20)) {
            transitionState(player, data, ClimbState.CLIMBING, "mount_complete");
            data.groundDetachGraceTicks = GROUND_DETACH_GRACE_TICKS;
            data.latchBaseY = data.lockedClimbPos.lengthSqr() >= 1.0E-6D ? data.lockedClimbPos.y : player.getY();
            data.climbedUpSinceLatch = false;
            if (!tryStartRainSlipAction(player, data, patch)) {
                // Enter wall-cling baseline immediately after mount completes.
                playAnim(data, patch, EpicAscentAnimations.CLIMB_IDLE);
            }
            probe(player, data, "state=MOUNTING -> CLIMBING");
        }
    }

    private static void tickSliding(ServerPlayer player, ClimbData data, PlayerPatch<?> patch, Vec3 wallNormal) {
        ensureEpicFightMode(player, data, patch);

        if (wallNormal == null) {
            detach(player, data, patch, true);
            return;
        }

        data.wallNormal = wallNormal;
        player.fallDistance = 0.0F;
        player.setNoGravity(true);
        player.noPhysics = true;
        alignToWall(player, wallNormal);

        Vec3 upAxis = computeUpAxis(wallNormal);
        Vec3 slide = upAxis.scale(-SLIDE_SPEED).add(wallNormal.scale(-0.03D));
        player.setDeltaMovement(slide);

        data.slideTicks--;
        if (data.slideTicks <= 0) {
            player.setNoGravity(false);
            transitionState(player, data, ClimbState.FALLING, "slide_timeout");
            data.reLatchCooldown = 10;
            probe(player, data, "state=SLIDING -> FALLING");
        }
    }

    private static void tickClimbLeap(ServerPlayer player, ClimbData data, PlayerPatch<?> patch, Vec3 wallNormal, Vec3 upAxis) {
        clearBufferedActions(data);
        data.leapClipActive = true;
        if (data.leapActionTicks > 0) {
            data.leapActionTicks--;
        }
        player.fallDistance = 0.0F;
        player.setNoGravity(true);
        player.noPhysics = true;
        alignToWall(player, wallNormal);
        if (shouldLogLeapRootBone() && player.tickCount % 2 == 0) {
            probeLeapRootBone(player, data, patch, "tick");
        }

        if (patch != null) {
            boolean leapPlayerPresent = patch.getAnimator().getPlayer(EpicAscentAnimations.CLIMB_LEAP).isPresent();
            if (!leapPlayerPresent && data.actionAnimReplayCooldown <= 0) {
                playAnimForce(data, patch, EpicAscentAnimations.CLIMB_LEAP, 0.0F);
                data.actionAnimReplayCooldown = ACTION_ANIM_REASSERT_COOLDOWN_TICKS;
                probe(player, data, "leap_reassert");
            } else if (leapPlayerPresent) {
                data.actionAnimReplayCooldown = 0;
            }
        }
        if (data.actionAnimReplayCooldown > 0) {
            data.actionAnimReplayCooldown--;
        }

        Vec3 base = data.lockedClimbPos.lengthSqr() >= 1.0E-6D ? data.lockedClimbPos : player.position();
        Vec3 nextBase;
        // Drive leap travel from Epic Fight root Y so settle/slide frames stay visible.
        // Fallback to legacy kinematic movement if root pose sampling is unavailable.
        double localRootY = sampleLeapRootLocalY(patch);
        if (!Double.isNaN(localRootY)) {
            double desiredUp = Mth.clamp(localRootY * LEAP_HEIGHT_SCALE, LEAP_ROOT_DRIVE_MIN_LOCAL_Y, LEAP_ROOT_DRIVE_MAX_LOCAL_Y);
            data.leapObservedRootY = desiredUp;
            double solverUp = base.y - data.leapStartBaseY;
            double upStep = Mth.clamp(desiredUp - solverUp, -LEAP_ROOT_DRIVE_MAX_DOWN_STEP, LEAP_ROOT_DRIVE_MAX_UP_STEP);
            nextBase = clampBasePosToFloor(player, base.add(upAxis.scale(upStep)));
            if (DEBUG_PROBES && player.tickCount % 2 == 0) {
                probe(player, data, "leap_root_drive localY=" + fmt(localRootY)
                    + " desiredUp=" + fmt(desiredUp)
                    + " solverUp=" + fmt(solverUp)
                    + " step=" + fmt(upStep));
            }
        } else {
            nextBase = base;
            // Hold the final leap frames for authored contact/settle posing.
            if (data.leapActionTicks > LEAP_ASCENT_STOP_TICKS) {
                nextBase = clampBasePosToFloor(player, base.add(upAxis.scale(LEAP_CLIMB_SPEED)));
            }
        }
        Vec3 nextPos = forcePinnedToWall(player, nextBase, wallNormal);
        data.lockedClimbPos = nextBase;
        player.setPos(nextPos.x, nextPos.y, nextPos.z);
        player.setDeltaMovement(Vec3.ZERO);

        // If leap reaches a valid top-out target, seamlessly chain into ledge climb-up.
        if (tryStartTopOutInternal(player, data, patch, wallNormal, false)) {
            probeLeapRootBone(player, data, patch, "handoff_top_out");
            probe(player, data, "leap_reach_top -> TOPPING_OUT");
            return;
        }

        if (DEBUG_PROBES && player.tickCount % 2 == 0) {
            probe(player, data, "leap_wall_move pos=" + fmtVec(nextPos) + " ticks=" + data.leapActionTicks);
        }

        boolean leapEnded = patch == null || !isActionAnimationActive(patch, EpicAscentAnimations.CLIMB_LEAP);
        if (data.leapActionTicks <= 0 && leapEnded) {
            finalizeLeapIfFinished(player, data, patch, wallNormal, upAxis);
        }
    }

    private static boolean finalizeLeapIfFinished(ServerPlayer player, ClimbData data, PlayerPatch<?> patch, Vec3 wallNormal, Vec3 upAxis) {
        if (player == null || data == null || wallNormal == null || upAxis == null) {
            return false;
        }
        if (!data.leapClipActive) {
            return false;
        }
        if (data.leapActionTicks > 0) {
            return false;
        }
        // Never finalize leap early; hold the terminal body correction until the authored clip window is over.
        if (player.tickCount < data.leapEndNotBeforeTick) {
            return false;
        }
        if (patch != null && isActionAnimationActive(patch, EpicAscentAnimations.CLIMB_LEAP)) {
            return false;
        }

        data.leapActionTicks = 0;
        data.leapClipActive = false;
        data.actionAnimReplayCooldown = 0;
        data.activeLocomotionKey = "";
        data.moveInputHeld = false;
        data.idleInputTicks = 0;
        data.leapEndNotBeforeTick = 0;

        double solverLeapUp = data.lockedClimbPos.y - data.leapStartBaseY;
        double finalRootCompensation = getLeapEndUpCorrection() * LEAP_HEIGHT_SCALE;
        // If root was sampled, log it for tuning, but final settle uses configured correction value
        // so visual end-pose and gameplay pose stay aligned after root reset.
        if (!Double.isNaN(data.leapObservedRootY)) {
            probe(player, data, "leap_end_root_sample solverUp=" + fmt(solverLeapUp)
                + " observedRootY=" + fmt(data.leapObservedRootY)
                + " cfgComp=" + fmt(finalRootCompensation));
        }
        if (Math.abs(finalRootCompensation) > 1.0E-6D) {
            Vec3 correctedBase = clampBasePosToFloor(player, data.lockedClimbPos.add(upAxis.scale(finalRootCompensation)));
            Vec3 correctedPos = forcePinnedToWall(player, correctedBase, wallNormal);
            data.lockedClimbPos = correctedBase;
            player.setPos(correctedPos.x, correctedPos.y, correctedPos.z);
            player.setDeltaMovement(Vec3.ZERO);
            probe(player, data, "leap_end_root_comp_applied comp=" + fmt(finalRootCompensation)
                + " finalY=" + fmt(correctedPos.y));
        }
        data.leapEndCorrectionTicks = 0;
        data.leapEndCorrectionStep = 0.0D;
        data.leapEndCorrectionRemaining = 0.0D;

        playAnim(data, patch, EpicAscentAnimations.CLIMB_IDLE, 0.08F);
        probeLeapRootBone(player, data, patch, "end");
        probe(player, data, "leap_complete -> CLIMBING");
        return true;
    }

    private static void tickClimbDrop(ServerPlayer player, ClimbData data, PlayerPatch<?> patch, Vec3 wallNormal, Vec3 upAxis) {
        clearBufferedActions(data);
        data.dropClipActive = true;
        if (data.dropActionTicks > 0) {
            data.dropActionTicks--;
        }
        player.fallDistance = 0.0F;
        player.setNoGravity(true);
        player.noPhysics = true;
        alignToWall(player, wallNormal);

        if (patch != null) {
            boolean dropPlayerPresent = patch.getAnimator().getPlayer(EpicAscentAnimations.CLIMB_DROP).isPresent();
            if (!dropPlayerPresent && data.actionAnimReplayCooldown <= 0) {
                playAnimForce(data, patch, EpicAscentAnimations.CLIMB_DROP, -CLIMB_DROP_START_AT);
                data.actionAnimReplayCooldown = ACTION_ANIM_REASSERT_COOLDOWN_TICKS;
                probe(player, data, "drop_reassert");
            } else if (dropPlayerPresent) {
                data.actionAnimReplayCooldown = 0;
            }
        }
        if (data.actionAnimReplayCooldown > 0) {
            data.actionAnimReplayCooldown--;
        }

        Vec3 base = data.lockedClimbPos.lengthSqr() >= 1.0E-6D ? data.lockedClimbPos : player.position();
        Vec3 nextBase;
        double localRootY = sampleDropRootLocalY(patch);
        double dropVisualOffsetY = Double.isNaN(data.dropVisualRootOffsetY) ? 0.0D : data.dropVisualRootOffsetY;
        double dropPhysicalOffsetY = 0.0D;
        if (!Double.isNaN(localRootY)) {
            if (isDropRootYOverrideEnabled()) {
                dropPhysicalOffsetY = getDropRootYOverride();
                data.dropVisualRootOffsetY = 0.0D;
                dropVisualOffsetY = 0.0D;
                if (DEBUG_PROBES && player.tickCount % 4 == 0) {
                    probe(player, data, "drop_root_override target=" + fmt(getDropRootYOverride())
                        + " localY=" + fmt(localRootY) + " physicalOffsetY=" + fmt(dropPhysicalOffsetY));
                }
            }
            if (Double.isNaN(data.dropStartRootLocalY)) {
                data.dropStartRootLocalY = localRootY;
                // Keep physical base untouched; stitch visuals with a fixed start offset from
                // the first active drop frame to the current idle root.
                if (!isDropRootYOverrideEnabled()) {
                    data.dropVisualRootOffsetY = CLIMB_IDLE_ROOT_LOCAL_Y - localRootY;
                    dropVisualOffsetY = data.dropVisualRootOffsetY;
                }
                data.dropLastRootDeltaY = 0.0D;
                data.dropObservedRootY = 0.0D;
                if (DEBUG_PROBES && player.tickCount % 2 == 0) {
                    probe(player, data, "drop_root_baseline localY=" + fmt(localRootY)
                        + " startAlignOffsetY=" + fmt(dropVisualOffsetY));
                }
            }
            double desiredDeltaY = Mth.clamp(localRootY - data.dropStartRootLocalY, -DROP_ROOT_MAX_DELTA, DROP_ROOT_MAX_DELTA);
            // Drop should never step upward at action start; only descend or hold.
            desiredDeltaY = Math.min(0.0D, desiredDeltaY);
            data.dropLastRootDeltaY = desiredDeltaY;
            data.dropObservedRootY = Double.isNaN(data.dropObservedRootY)
                ? desiredDeltaY
                : Math.min(data.dropObservedRootY, desiredDeltaY);
            // Leap-style root-driven movement: continuously move the physical anchor
            // to follow authored drop root delta.
            double solverDeltaY = base.y - data.dropStartBaseY;
            double step = Mth.clamp(
                desiredDeltaY - solverDeltaY,
                -DROP_ROOT_DRIVE_MAX_DOWN_STEP,
                DROP_ROOT_DRIVE_MAX_UP_STEP
            );
            nextBase = clampBasePosToFloor(player, base.add(upAxis.scale(step)));
            if (DEBUG_PROBES && player.tickCount % 2 == 0) {
                probe(player, data, "drop_root_drive localY=" + fmt(localRootY)
                    + " desiredDeltaY=" + fmt(desiredDeltaY)
                    + " solverDeltaY=" + fmt(solverDeltaY)
                    + " step=" + fmt(step));
            }
        } else {
            nextBase = base;
        }

        Vec3 playbackBase = nextBase;
        if (Math.abs(dropPhysicalOffsetY) > 1.0E-6D) {
            playbackBase = clampBasePosToFloor(player, nextBase.add(upAxis.scale(dropPhysicalOffsetY)));
        }

        // Pre-ground cutoff before rendering so we never draw a clipped frame into floor.
        boolean floorContactAtBase = hasFloorContactWhileLatched(player, nextBase);
        double floorYAtBase = resolveFloorY(player, nextBase);
        boolean nearGroundAtBase = floorYAtBase > -9.0E8D && nextBase.y <= floorYAtBase + DROP_GROUND_FINISH_THRESHOLD;
        if (player.onGround() || floorContactAtBase || nearGroundAtBase) {
            data.lockedClimbPos = nextBase;
            probe(player, data, "drop_pre_render_ground -> hard_drop");
            detach(player, data, patch, true);
            return;
        }

        Vec3 renderBase = playbackBase;
        if (Math.abs(dropVisualOffsetY) > 1.0E-6D) {
            renderBase = renderBase.add(upAxis.scale(dropVisualOffsetY));
        }
        // Guard against visual clipping into floor from root offset.
        double floorYRender = resolveFloorY(player, playbackBase);
        if (floorYRender > -9.0E8D && renderBase.y < floorYRender) {
            renderBase = new Vec3(renderBase.x, floorYRender, renderBase.z);
        }
        Vec3 nextPos = forcePinnedToWall(player, renderBase, wallNormal);
        // Keep solver anchor unshifted so override is fixed per-frame playback offset.
        data.lockedClimbPos = nextBase;
        player.setPos(nextPos.x, nextPos.y, nextPos.z);
        player.setDeltaMovement(Vec3.ZERO);

        // Never keep drop latched once we hit the floor during the clip.
        boolean floorContactNow = hasFloorContactWhileLatched(player, data.lockedClimbPos);
        double floorYNow = resolveFloorY(player, data.lockedClimbPos);
        boolean nearGroundNow = floorYNow > -9.0E8D && data.lockedClimbPos.y <= floorYNow + DROP_GROUND_FINISH_THRESHOLD;
        if (player.onGround() || floorContactNow || nearGroundNow) {
            probe(player, data, "drop_mid_clip_ground -> hard_drop");
            detach(player, data, patch, true);
            return;
        }

        if (DEBUG_PROBES && player.tickCount % 2 == 0) {
            probe(player, data, "drop_wall_move pos=" + fmtVec(nextPos) + " ticks=" + data.dropActionTicks
                + " visualOffsetY=" + fmt(dropVisualOffsetY));
        }

        boolean dropEnded = patch == null || !isActionAnimationActive(patch, EpicAscentAnimations.CLIMB_DROP);
        if ((data.dropActionTicks <= 0 && dropEnded)
            || (data.dropEndNotBeforeTick > 0 && player.tickCount > data.dropEndNotBeforeTick + DROP_FINALIZE_TIMEOUT_TICKS)) {
            finalizeDropIfFinished(player, data, patch, wallNormal, upAxis);
        }
    }

    private static boolean finalizeDropIfFinished(ServerPlayer player, ClimbData data, PlayerPatch<?> patch, Vec3 wallNormal, Vec3 upAxis) {
        if (player == null || data == null || wallNormal == null || upAxis == null) {
            return false;
        }
        if (!data.dropClipActive) {
            return false;
        }
        if (data.dropActionTicks > 0
            && (data.dropEndNotBeforeTick <= 0 || player.tickCount <= data.dropEndNotBeforeTick + DROP_FINALIZE_TIMEOUT_TICKS)) {
            return false;
        }
        if (player.tickCount < data.dropEndNotBeforeTick) {
            return false;
        }
        // Do not wait forever on animator active flag; after committed window expires we finalize
        // to guarantee control returns even if EF clip state lingers for a few ticks.

        boolean floorContact = hasFloorContactWhileLatched(player, data.lockedClimbPos);
        double floorY = resolveFloorY(player, data.lockedClimbPos);
        boolean nearGround = floorY > -9.0E8D && data.lockedClimbPos.y <= floorY + DROP_GROUND_FINISH_THRESHOLD;
        if (player.onGround() || floorContact || nearGround) {
            probe(player, data, "drop_complete_ground -> hard_drop");
            detach(player, data, patch, true);
            return true;
        }

        data.dropActionTicks = 0;
        data.dropClipActive = false;
        data.dropEndNotBeforeTick = 0;
        data.actionAnimReplayCooldown = 0;
        data.activeLocomotionKey = "";
        data.moveInputHeld = false;
        data.idleInputTicks = 0;

        double solverDropDelta = data.lockedClimbPos.y - data.dropStartBaseY;
        double finalRootCompensation = getDropEndUpCorrection();
        if (!Double.isNaN(data.dropObservedRootY)) {
            probe(player, data, "drop_end_root_sample solverDy=" + fmt(solverDropDelta)
                + " observedRootY=" + fmt(data.dropObservedRootY)
                + " startRootY=" + fmt(data.dropStartRootLocalY)
                + " cfgComp=" + fmt(finalRootCompensation));
        }
        double desiredDropDelta = Double.isNaN(data.dropLastRootDeltaY) ? solverDropDelta : data.dropLastRootDeltaY;
        double finalDropDeltaY = Mth.clamp(desiredDropDelta - solverDropDelta, -DROP_END_RESIDUAL_MAX, DROP_END_RESIDUAL_MAX);
        if (Math.abs(finalDropDeltaY) > 1.0E-6D) {
            Vec3 correctedBase = clampBasePosToFloor(player, data.lockedClimbPos.add(upAxis.scale(finalDropDeltaY)));
            Vec3 correctedPos = forcePinnedToWall(player, correctedBase, wallNormal);
            data.lockedClimbPos = correctedBase;
            player.setPos(correctedPos.x, correctedPos.y, correctedPos.z);
            player.setDeltaMovement(Vec3.ZERO);
            probe(player, data, "drop_end_root_commit deltaY=" + fmt(finalDropDeltaY)
                + " finalY=" + fmt(correctedPos.y));
        }
        clearActionRootTracking(data);
        floorContact = hasFloorContactWhileLatched(player, data.lockedClimbPos);
        floorY = resolveFloorY(player, data.lockedClimbPos);
        nearGround = floorY > -9.0E8D && data.lockedClimbPos.y <= floorY + DROP_GROUND_FINISH_THRESHOLD;
        if (player.onGround() || floorContact || nearGround) {
            probe(player, data, "drop_complete_ground_post_comp -> hard_drop");
            detach(player, data, patch, true);
            return true;
        }
        if (Math.abs(finalRootCompensation) > 1.0E-6D) {
            Vec3 correctedBase = clampBasePosToFloor(player, data.lockedClimbPos.add(upAxis.scale(finalRootCompensation)));
            Vec3 correctedPos = forcePinnedToWall(player, correctedBase, wallNormal);
            data.lockedClimbPos = correctedBase;
            player.setPos(correctedPos.x, correctedPos.y, correctedPos.z);
            player.setDeltaMovement(Vec3.ZERO);
            probe(player, data, "drop_end_root_comp_applied comp=" + fmt(finalRootCompensation)
                + " finalY=" + fmt(correctedPos.y));
        }
        data.dropStartBaseY = 0.0D;
        data.dropObservedRootY = Double.NaN;
        data.dropStartRootLocalY = Double.NaN;
        data.dropLastRootDeltaY = Double.NaN;
        data.dropVisualRootOffsetY = Double.NaN;

        playAnim(data, patch, EpicAscentAnimations.CLIMB_IDLE, 0.08F);
        probe(player, data, "drop_complete -> CLIMBING");
        return true;
    }

    private static void applyPendingLeapEndCorrection(ServerPlayer player, ClimbData data, Vec3 wallNormal, Vec3 upAxis) {
        if (data.leapEndCorrectionTicks <= 0 || upAxis == null || wallNormal == null) {
            return;
        }
        double step = data.leapEndCorrectionTicks <= 1
            ? data.leapEndCorrectionRemaining
            : data.leapEndCorrectionStep;
        data.leapEndCorrectionRemaining -= step;
        data.leapEndCorrectionTicks--;
        Vec3 correctedBase = clampBasePosToFloor(player, data.lockedClimbPos.add(upAxis.scale(step)));
        Vec3 correctedPos = forcePinnedToWall(player, correctedBase, wallNormal);
        data.lockedClimbPos = correctedBase;
        player.setPos(correctedPos.x, correctedPos.y, correctedPos.z);
        player.setDeltaMovement(Vec3.ZERO);
        if (data.leapEndCorrectionTicks <= 0) {
            data.leapEndCorrectionStep = 0.0D;
            data.leapEndCorrectionRemaining = 0.0D;
        }
        if (DEBUG_PROBES && player.tickCount % 2 == 0) {
            probe(player, data, "leap_end_blend step=" + fmt(step) + " remainTicks=" + data.leapEndCorrectionTicks + " pos=" + fmtVec(correctedPos));
        }
    }

    private static void startJumpSlipAction(ServerPlayer player, ClimbData data, PlayerPatch<?> patch) {
        data.jumpSlipActionTicks = getAnimationTicksClamped(
            EpicAscentAnimations.CLIMB_JUMP_SLIP,
            JUMP_SLIP_TICKS_FALLBACK,
            JUMP_SLIP_TICKS_MIN,
            JUMP_SLIP_TICKS_MAX,
            0
        );
        data.rainSlipActionTicks = 0;
        data.actionAnimReplayCooldown = 0;
        data.activeLocomotionKey = "";
        data.moveInputHeld = false;
        data.idleInputTicks = 0;
        double preSlipRootY = sampleDropRootLocalY(patch);
        data.jumpSlipStartRootLocalY = preSlipRootY;
        data.jumpSlipAlignOffsetY = Double.NaN;
        double startBaseY = data.lockedClimbPos.lengthSqr() >= 1.0E-6D ? data.lockedClimbPos.y : player.getY();
        beginActionRootTracking(player, data, patch, startBaseY, "jumpslip");
        playAnimForce(data, patch, EpicAscentAnimations.CLIMB_JUMP_SLIP, 0.0F);
        // Prime alignment in the same tick the clip starts so the first rendered jumpslip frame
        // is already rooted to current cling height.
        double firstFrameRootY = sampleDropRootLocalY(patch);
        if (!Double.isNaN(preSlipRootY) && !Double.isNaN(firstFrameRootY)) {
            data.jumpSlipAlignOffsetY = preSlipRootY - firstFrameRootY;
            if (DEBUG_PROBES) {
                probe(player, data, "jumpslip_prearm_align"
                    + " preRootY=" + fmt(preSlipRootY)
                    + " firstRootY=" + fmt(firstFrameRootY)
                    + " alignOffsetY=" + fmt(data.jumpSlipAlignOffsetY));
            }
        }
    }

    private static boolean tryStartRainSlipAction(ServerPlayer player, ClimbData data, PlayerPatch<?> patch) {
        if (data.slipCooldownTicks > 0) {
            return false;
        }
        if (!player.level().isRainingAt(player.blockPosition())) {
            return false;
        }
        if (player.getRandom().nextDouble() > RAIN_SLIP_CHANCE) {
            return false;
        }
        data.rainSlipActionTicks = getAnimationTicksClamped(
            EpicAscentAnimations.CLIMB_RAIN_SLIP,
            RAIN_SLIP_TICKS_FALLBACK,
            RAIN_SLIP_TICKS_MIN,
            RAIN_SLIP_TICKS_MAX,
            0
        );
        data.jumpSlipActionTicks = 0;
        data.actionAnimReplayCooldown = 0;
        data.activeLocomotionKey = "";
        data.moveInputHeld = false;
        data.idleInputTicks = 0;
        data.jumpSlipStartRootLocalY = Double.NaN;
        data.jumpSlipAlignOffsetY = Double.NaN;
        data.slipCooldownTicks = SLIP_COOLDOWN_TICKS;
        double startBaseY = data.lockedClimbPos.lengthSqr() >= 1.0E-6D ? data.lockedClimbPos.y : player.getY();
        beginActionRootTracking(player, data, patch, startBaseY, "rainslip");
        playAnimForce(data, patch, EpicAscentAnimations.CLIMB_RAIN_SLIP, 0.0F);
        if (DEBUG_PROBES) {
            probe(player, data, "rain_slip_trigger");
        }
        return true;
    }

    private static void tickPinnedActionClip(
        ServerPlayer player,
        ClimbData data,
        PlayerPatch<?> patch,
        AssetAccessor<? extends StaticAnimation> animation,
        boolean jumpSlip
    ) {
        clearBufferedActions(data);
        if (jumpSlip) {
            data.jumpSlipActionTicks--;
        } else {
            data.rainSlipActionTicks--;
        }

        player.fallDistance = 0.0F;
        player.setNoGravity(true);
        player.noPhysics = true;
        alignToWall(player, data.wallNormal);

        Vec3 base = data.lockedClimbPos.lengthSqr() >= 1.0E-6D ? data.lockedClimbPos : player.position();
        sampleActionRootTrackingDelta(data, patch);
        double physicalOffsetY = 0.0D;
        Vec3 pinned = forcePinnedToWall(player, base, data.wallNormal);
        double yOffset = jumpSlip ? getJumpSlipOffsetY() : getRainSlipOffsetY();
        double localRootY = sampleDropRootLocalY(patch);
        if (jumpSlip) {
            if (Double.isNaN(data.jumpSlipAlignOffsetY)
                && !Double.isNaN(data.jumpSlipStartRootLocalY)
                && !Double.isNaN(localRootY)) {
                data.jumpSlipAlignOffsetY = data.jumpSlipStartRootLocalY - localRootY;
                if (DEBUG_PROBES) {
                    probe(player, data, "jumpslip_start_align"
                        + " preRootY=" + fmt(data.jumpSlipStartRootLocalY)
                        + " firstRootY=" + fmt(localRootY)
                        + " alignOffsetY=" + fmt(data.jumpSlipAlignOffsetY));
                }
            }
            if (!Double.isNaN(data.jumpSlipAlignOffsetY)) {
                yOffset += data.jumpSlipAlignOffsetY;
            }
            if (isJumpSlipRootYOverrideEnabled()) {
                physicalOffsetY = getJumpSlipRootYOverride();
                if (DEBUG_PROBES && player.tickCount % 4 == 0) {
                    probe(player, data, "jumpslip_root_override target=" + fmt(getJumpSlipRootYOverride())
                        + " localY=" + fmt(localRootY) + " physicalOffsetY=" + fmt(physicalOffsetY));
                }
            }
        } else {
            if (isRainSlipRootYOverrideEnabled()) {
                physicalOffsetY = getRainSlipRootYOverride();
                if (DEBUG_PROBES && player.tickCount % 4 == 0) {
                    probe(player, data, "rainslip_root_override target=" + fmt(getRainSlipRootYOverride())
                        + " localY=" + fmt(localRootY) + " physicalOffsetY=" + fmt(physicalOffsetY));
                }
            }
        }
        Vec3 playbackBase = base;
        if (Math.abs(physicalOffsetY) > 1.0E-6D) {
            playbackBase = clampBasePosToFloor(player, base.add(0.0D, physicalOffsetY, 0.0D));
            pinned = forcePinnedToWall(player, playbackBase, data.wallNormal);
        }
        if (Math.abs(yOffset) > 1.0E-6D) {
            pinned = pinned.add(0.0D, yOffset, 0.0D);
        }
        // Keep solver anchor unshifted so override acts as fixed playback offset, not cumulative drift.
        data.lockedClimbPos = base;
        player.setPos(pinned.x, pinned.y, pinned.z);
        player.setDeltaMovement(Vec3.ZERO);

        int remaining = jumpSlip ? data.jumpSlipActionTicks : data.rainSlipActionTicks;
        if (patch != null) {
            boolean animPresent = patch.getAnimator().getPlayer(animation).isPresent();
            if (remaining > 0 && !animPresent && data.actionAnimReplayCooldown <= 0) {
                playAnimForce(data, patch, animation, 0.0F);
                data.actionAnimReplayCooldown = ACTION_ANIM_REASSERT_COOLDOWN_TICKS;
                probe(player, data, (jumpSlip ? "jumpslip" : "rainslip") + "_reassert");
            } else if (animPresent) {
                data.actionAnimReplayCooldown = 0;
            }
        }
        if (data.actionAnimReplayCooldown > 0) {
            data.actionAnimReplayCooldown--;
        }

        boolean ended = patch == null || !isActionAnimationActive(patch, animation);
        if (remaining <= 0 && (ended || remaining <= -8)) {
            if (jumpSlip) {
                data.jumpSlipActionTicks = 0;
                data.jumpSlipStartRootLocalY = Double.NaN;
                data.jumpSlipAlignOffsetY = Double.NaN;
            } else {
                data.rainSlipActionTicks = 0;
            }
            data.actionAnimReplayCooldown = 0;
            Vec3 upAxis = computeUpAxis(data.wallNormal);
            applyTrackedRootDeltaToPinnedWall(player, data, data.wallNormal, upAxis, jumpSlip ? "jumpslip" : "rainslip");
            playAnim(data, patch, EpicAscentAnimations.CLIMB_IDLE);
            probe(player, data, (jumpSlip ? "jumpslip" : "rainslip") + "_complete -> CLIMBING");
        }
    }

    private static void tickFalling(ServerPlayer player, ClimbData data, PlayerPatch<?> patch) {
        ensureEpicFightMode(player, data, patch);

        // Keep leap clip uninterruptible for its committed duration.
        if (data.leapActionTicks > 0) {
            data.leapActionTicks--;
            if (patch != null) {
                boolean leapPlayerPresent = patch.getAnimator().getPlayer(EpicAscentAnimations.CLIMB_LEAP).isPresent();
                if (!leapPlayerPresent && data.actionAnimReplayCooldown <= 0) {
                    playAnimForce(data, patch, EpicAscentAnimations.CLIMB_LEAP, 0.0F);
                    data.actionAnimReplayCooldown = ACTION_ANIM_REASSERT_COOLDOWN_TICKS;
                    probe(player, data, "leap_reassert");
                } else if (leapPlayerPresent) {
                    data.actionAnimReplayCooldown = 0;
                }
            }
            if (data.actionAnimReplayCooldown > 0) {
                data.actionAnimReplayCooldown--;
            }
            player.setNoGravity(false);
            player.noPhysics = false;
            player.fallDistance = 0.0F;
            if (DEBUG_PROBES && player.tickCount % 2 == 0) {
                probe(player, data, "leap_lock ticks=" + data.leapActionTicks + " vel=" + fmtVec(player.getDeltaMovement()));
            }
            return;
        }

        finishDetach(player, data, patch, true);
    }

    private static void tickDismounting(ServerPlayer player, ClimbData data, PlayerPatch<?> patch) {
        ensureEpicFightMode(player, data, patch);
        clearBufferedActions(data);

        if (data.wallNormal.lengthSqr() >= 1.0E-6D) {
            Vec3 pinned = data.dismountHoldPos.lengthSqr() >= 1.0E-6D
                ? data.dismountHoldPos
                : forcePinnedToWall(player, player.position(), data.wallNormal);
            data.dismountHoldPos = pinned;
            data.lockedClimbPos = pinned;
            player.setPos(pinned.x, pinned.y, pinned.z);
            alignToWall(player, data.wallNormal);
            player.setNoGravity(true);
            player.noPhysics = true;
            player.setDeltaMovement(Vec3.ZERO);
            if (DEBUG_PROBES && player.tickCount % 4 == 0) {
                probe(player, data, "dismount_hold pos=" + fmtVec(pinned) + " wall=" + fmtVec(data.wallNormal));
            }
        } else {
            player.setDeltaMovement(Vec3.ZERO);
        }

        if (patch != null) {
            boolean dismountPlayerPresent = patch.getAnimator().getPlayer(EpicAscentAnimations.WALL_DISMOUNT).isPresent();
            if (!dismountPlayerPresent) {
                if (data.dismountReplayCooldown <= 0) {
                    playAnimForce(data, patch, EpicAscentAnimations.WALL_DISMOUNT, 0.0F);
                    data.dismountReplayCooldown = 3;
                    probe(player, data, "dismount_reassert");
                }
            } else {
                data.dismountReplayCooldown = 0;
            }
        }
        if (data.dismountReplayCooldown > 0) {
            data.dismountReplayCooldown--;
        }

        data.dismountTicks--;
        boolean dismountEnded = patch != null
            && patch.getAnimator().getPlayer(EpicAscentAnimations.WALL_DISMOUNT).map(animPlayer -> animPlayer.isEnd()).orElse(false);
        boolean dismountCommitted = data.dismountTicks <= (DISMOUNT_TICKS_FALLBACK - DISMOUNT_MIN_COMMIT_TICKS);

        if (!(dismountCommitted && dismountEnded) && data.dismountTicks > 0) {
            return;
        }

        finishDetach(player, data, patch, false);
    }

    private static Vec3 findWallNormal(Player player, PlayerPatch<?> patch, Vec3 preferredWallNormal) {
        if (preferredWallNormal != null && preferredWallNormal.lengthSqr() >= 1.0E-6D) {
            if (isTouchingWall(player, preferredWallNormal) || isNearWall(player, preferredWallNormal, WALL_STICK_SCAN)) {
                return preferredWallNormal.normalize();
            }
        }

        Direction bestDir = null;
        double bestScore = Double.NEGATIVE_INFINITY;

        for (Direction dir : Direction.Plane.HORIZONTAL) {
            boolean contact = hasWallAtOffset(player, dir, WALL_CONTACT_SCAN);
            boolean near = contact || hasWallAtOffset(player, dir, WALL_NEAR_SCAN);
            if (!near) {
                continue;
            }

            double score = contact ? 2.0D : 1.0D;
            // Keep face selection camera-agnostic to avoid look-direction drift while latched.
            // We only care whether the face is solid and near enough.
            if (preferredWallNormal != null && preferredWallNormal.lengthSqr() >= 1.0E-6D) {
                Vec3 candidateNormal = Vec3.atLowerCornerOf(dir.getOpposite().getNormal()).normalize();
                score += Math.max(0.0D, candidateNormal.dot(preferredWallNormal.normalize())) * 0.25D;
            }

            if (score > bestScore) {
                bestScore = score;
                bestDir = dir;
            }
        }

        if (bestDir == null) {
            return null;
        }
        return Vec3.atLowerCornerOf(bestDir.getOpposite().getNormal()).normalize();
    }

    private static void ensureEpicFightMode(ServerPlayer player, ClimbData data, PlayerPatch<?> patch) {
        if (patch == null) {
            return;
        }
        if (patch.isVanillaMode()) {
            patch.toEpicFightMode(true);
            if (DEBUG_PROBES) {
                probe(player, data, "force_epicfight_mode");
            }
        }
    }

    private static boolean isTouchingWall(Player player, Vec3 wallNormal) {
        Direction dir = Direction.getNearest(wallNormal.x, 0.0D, wallNormal.z).getOpposite();
        if (dir.getAxis().isVertical()) {
            return false;
        }

        return hasWallAtOffset(player, dir, WALL_CONTACT_SCAN);
    }

    private static boolean isNearWall(Player player, Vec3 wallNormal, double offset) {
        Direction dir = Direction.getNearest(wallNormal.x, 0.0D, wallNormal.z).getOpposite();
        if (dir.getAxis().isVertical()) {
            return false;
        }
        return hasWallAtOffset(player, dir, offset);
    }

    private static boolean isNearWallAtPos(Player player, Vec3 referencePos, Vec3 wallNormal, double offset) {
        Direction dir = Direction.getNearest(wallNormal.x, 0.0D, wallNormal.z).getOpposite();
        if (dir.getAxis().isVertical()) {
            return false;
        }
        return hasWallAtOffsetFromPos(player, referencePos, dir, offset);
    }

    private static boolean hasWallAtOffset(Player player, Direction dir, double scanOffset) {
        if (dir.getAxis().isVertical()) {
            return false;
        }

        double scan = player.getBbWidth() * 0.5D + scanOffset;
        double baseX = player.getX() + dir.getStepX() * scan;
        double baseZ = player.getZ() + dir.getStepZ() * scan;

        // Sample across torso width and along body height for stable wall contact.
        double lateralStep = player.getBbWidth() * 0.34D;
        double[] laterals = new double[]{-lateralStep, 0.0D, lateralStep};
        double[] heights = new double[]{
            player.getY() + 0.2D,
            player.getY() + player.getBbHeight() * 0.55D,
            player.getY() + player.getBbHeight() * 0.9D
        };

        double perpX = dir.getStepZ();
        double perpZ = -dir.getStepX();

        for (double lateral : laterals) {
            double sampleX = baseX + perpX * lateral;
            double sampleZ = baseZ + perpZ * lateral;

            for (double y : heights) {
                BlockPos samplePos = BlockPos.containing(sampleX, y, sampleZ);
                if (isSolidClimbSurface(player, samplePos)) {
                    return true;
                }
            }
        }

        return false;
    }

    private static boolean hasWallAtOffsetFromPos(Player player, Vec3 referencePos, Direction dir, double scanOffset) {
        if (dir.getAxis().isVertical()) {
            return false;
        }

        double scan = player.getBbWidth() * 0.5D + scanOffset;
        double baseX = referencePos.x + dir.getStepX() * scan;
        double baseZ = referencePos.z + dir.getStepZ() * scan;

        double lateralStep = player.getBbWidth() * 0.34D;
        double[] laterals = new double[] {-lateralStep, 0.0D, lateralStep};
        double[] heights = new double[] {
            referencePos.y + 0.2D,
            referencePos.y + player.getBbHeight() * 0.55D,
            referencePos.y + player.getBbHeight() * 0.9D
        };

        double perpX = dir.getStepZ();
        double perpZ = -dir.getStepX();

        for (double lateral : laterals) {
            double sampleX = baseX + perpX * lateral;
            double sampleZ = baseZ + perpZ * lateral;

            for (double y : heights) {
                BlockPos samplePos = BlockPos.containing(sampleX, y, sampleZ);
                if (isSolidClimbSurface(player, samplePos)) {
                    return true;
                }
            }
        }

        return false;
    }

    private static boolean isSolidClimbSurface(Player player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        if (state.isAir() || !state.blocksMotion()) {
            return false;
        }

        // Auto-support modded full "square" blocks while rejecting odd/non-cubic shapes.
        // This keeps climb rules future-proof without manually tagging block IDs.
        VoxelShape shape = state.getCollisionShape(player.level(), pos);
        if (shape.isEmpty()) {
            return false;
        }

        if (!state.isCollisionShapeFullBlock(player.level(), pos)) {
            return false;
        }

        return true;
    }

    private static boolean isPushingIntoWall(Player player, PlayerPatch<?> patch, Vec3 wallNormal) {
        if (wallNormal == null) {
            return false;
        }

        Vec3 moveIntent = getMoveIntentFromInput(player, patch);
        if (moveIntent.lengthSqr() < 1.0E-6D) {
            return false;
        }

        Vec3 intoWall = wallNormal.scale(-1.0D).normalize();
        return moveIntent.dot(intoWall) >= LATCH_INPUT_DOT_THRESHOLD;
    }

    private static boolean isJumpAwayInput(Player player, PlayerPatch<?> patch, Vec3 wallNormal) {
        if (wallNormal == null) {
            return false;
        }

        Vec3 moveIntent = getMoveIntentFromInput(player, patch);
        if (moveIntent.lengthSqr() < 1.0E-6D) {
            return false;
        }

        // "Away from wall" means movement aligns with wall normal.
        return moveIntent.dot(wallNormal.normalize()) >= JUMP_AWAY_INPUT_DOT_THRESHOLD;
    }

    private static boolean isPullAwayInput(Player player, PlayerPatch<?> patch, Vec3 wallNormal) {
        if (wallNormal == null) {
            return false;
        }

        Vec3 moveIntent = getMoveIntentFromInput(player, patch);
        if (moveIntent.lengthSqr() < 1.0E-6D) {
            return false;
        }

        return moveIntent.dot(wallNormal.normalize()) >= PULL_AWAY_INPUT_DOT_THRESHOLD;
    }

    private static boolean isExplicitGroundPullAwayInput(Player player, PlayerPatch<?> patch, Vec3 wallNormal) {
        // Preserve S as down-climb while latched. Ground dismount requires deliberate "away"
        // intent without active down-climb input, so accidental S presses do not dismount.
        if (!isPullAwayInput(player, patch, wallNormal)) {
            return false;
        }
        double inputY = applyInputDeadzone(getInputY(player, patch));
        return inputY > -0.20D;
    }

    private static Vec3 getIntentDirection(Player player, PlayerPatch<?> patch) {
        Vec3 moveIntent = getMoveIntentFromInput(player, patch);
        if (moveIntent.lengthSqr() >= 1.0E-6D) {
            return moveIntent;
        }

        Vec3 look = player.getLookAngle();
        Vec3 horizontalLook = new Vec3(look.x, 0.0D, look.z);
        if (horizontalLook.lengthSqr() < 1.0E-6D) {
            Direction facing = player.getDirection();
            return Vec3.atLowerCornerOf(facing.getNormal()).normalize();
        }
        return horizontalLook.normalize();
    }

    private static Vec3 getMoveIntentFromInput(Player player, PlayerPatch<?> patch) {
        double inputX = applyInputDeadzone(getInputX(player, patch));
        double inputY = applyInputDeadzone(getInputY(player, patch));
        if (Math.abs(inputX) + Math.abs(inputY) < 0.001D) {
            return Vec3.ZERO;
        }

        ClimbData climbData = CLIMBERS.get(player.getUUID());
        if (climbData != null
            && climbData.state != ClimbState.NONE
            && climbData.wallNormal != null
            && climbData.wallNormal.lengthSqr() >= 1.0E-6D) {
            // While latched, intent mapping is wall-frame based (camera-agnostic).
            Vec3 intoWall = climbData.wallNormal.normalize().scale(-1.0D);
            Vec3 right = new Vec3(intoWall.z, 0.0D, -intoWall.x);
            if (right.lengthSqr() < 1.0E-6D) {
                right = new Vec3(1.0D, 0.0D, 0.0D);
            } else {
                right = right.normalize();
            }
            Vec3 move = right.scale(inputX).add(intoWall.scale(inputY));
            if (move.lengthSqr() < 1.0E-6D) {
                return Vec3.ZERO;
            }
            return move.normalize();
        }

        float yawRad = player.getYRot() * ((float) Math.PI / 180.0F);
        Vec3 forward = new Vec3(-Mth.sin(yawRad), 0.0D, Mth.cos(yawRad));
        Vec3 right = new Vec3(forward.z, 0.0D, -forward.x);
        Vec3 move = right.scale(inputX).add(forward.scale(inputY));
        if (move.lengthSqr() < 1.0E-6D) {
            return Vec3.ZERO;
        }
        return move.normalize();
    }

    private static void probeIdleDetection(ServerPlayer player, ClimbData data, Vec3 wallNormal) {
        if (!DEBUG_PROBES || player.tickCount % 10 != 0) {
            return;
        }

        Direction facing = player.getDirection();
        if (facing.getAxis().isVertical()) {
            facing = Direction.NORTH;
        }
        double scan = player.getBbWidth() * 0.5D + WALL_CONTACT_SCAN;
        BlockPos frontFeet = BlockPos.containing(
            player.getX() + facing.getStepX() * scan,
            player.getY() + 0.2D,
            player.getZ() + facing.getStepZ() * scan
        );
        BlockPos frontChest = frontFeet.above();
        BlockState feetState = player.level().getBlockState(frontFeet);
        BlockState chestState = player.level().getBlockState(frontChest);
        probe(player, data, "idle_scan wall=" + fmtVec(wallNormal)
            + " collision=" + player.horizontalCollision
            + " face=" + facing.getName()
            + " feet=" + feetState.getBlock().builtInRegistryHolder().key().location()
            + " feetFull=" + feetState.isCollisionShapeFullBlock(player.level(), frontFeet)
            + " chest=" + chestState.getBlock().builtInRegistryHolder().key().location()
            + " chestFull=" + chestState.isCollisionShapeFullBlock(player.level(), frontChest));
    }

    private static double getInputX(Player player, PlayerPatch<?> patch) {
        return getInputX(player, patch, isStrictWASDInput(player));
    }

    private static double getInputX(Player player, PlayerPatch<?> patch, boolean strictWASDOnly) {
        ClimbData data = CLIMBERS.get(player.getUUID());
        if (isGameplayInputSuppressed(data)) {
            return 0.0D;
        }

        ClientInput input = CLIENT_INPUTS.get(player.getUUID());
        if (input != null && player.tickCount <= input.expiresAtTick) {
            // Packet input is authoritative while fresh; avoid mixing zero X/Y from packet
            // with stale patch values, which causes false diagonals.
            return Mth.clamp(input.x, -1.0D, 1.0D);
        }

        if (patch != null) {
            double patchX = Mth.clamp(patch.dx, -1.0D, 1.0D);
            if (!strictWASDOnly || Math.abs(patchX) > 1.0E-3D) {
                return patchX;
            }
        }

        double vanillaX = Mth.clamp(player.xxa, -1.0D, 1.0D);
        if (!strictWASDOnly || Math.abs(vanillaX) > 1.0E-3D) {
            return vanillaX;
        }

        return 0.0D;
    }

    private static double getInputY(Player player, PlayerPatch<?> patch) {
        return getInputY(player, patch, isStrictWASDInput(player));
    }

    private static double getInputY(Player player, PlayerPatch<?> patch, boolean strictWASDOnly) {
        ClimbData data = CLIMBERS.get(player.getUUID());
        if (isGameplayInputSuppressed(data)) {
            return 0.0D;
        }

        ClientInput input = CLIENT_INPUTS.get(player.getUUID());
        if (input != null && player.tickCount <= input.expiresAtTick) {
            // Packet input is authoritative while fresh; avoid mixing zero X/Y from packet
            // with stale patch values, which causes false diagonals.
            return Mth.clamp(input.y, -1.0D, 1.0D);
        }

        if (patch != null) {
            double patchY = Mth.clamp(patch.dz, -1.0D, 1.0D);
            if (!strictWASDOnly || Math.abs(patchY) > 1.0E-3D) {
                return patchY;
            }
        }

        double vanillaY = Mth.clamp(player.zza, -1.0D, 1.0D);
        if (!strictWASDOnly || Math.abs(vanillaY) > 1.0E-3D) {
            return vanillaY;
        }

        return 0.0D;
    }

    private static double applyInputDeadzone(double value) {
        return Math.abs(value) < INPUT_DEADZONE ? 0.0D : value;
    }

    private static boolean isStrictWASDInput(Player player) {
        ClimbData data = CLIMBERS.get(player.getUUID());
        if (data == null) {
            return false;
        }

        return data.state == ClimbState.MOUNTING
            || data.state == ClimbState.LEDGE_DROPPING
            || data.state == ClimbState.CLIMBING
            || data.state == ClimbState.TOPPING_OUT
            || data.state == ClimbState.SLIDING
            || data.state == ClimbState.DISMOUNTING;
    }

    private static boolean isGameplayInputSuppressed(ClimbData data) {
        if (data == null) {
            return false;
        }
        return data.state == ClimbState.MOUNTING
            || data.state == ClimbState.LEDGE_DROPPING
            || data.state == ClimbState.TOPPING_OUT
            || data.state == ClimbState.DISMOUNTING
            || data.dropClipActive
            || data.dropActionTicks > 0
            || data.leapActionTicks > 0
            || data.leapClipActive
            || data.jumpSlipActionTicks > 0
            || data.rainSlipActionTicks > 0;
    }

    private static boolean hasFloorContactWhileLatched(ServerPlayer player, Vec3 basePos) {
        double floorY = resolveFloorY(player, basePos);
        return floorY > -9.0E8D && basePos.y <= floorY + 0.03D;
    }

    private static Vec3 clampBasePosToFloor(ServerPlayer player, Vec3 basePos) {
        double floorY = resolveFloorY(player, basePos);
        if (floorY <= -9.0E8D) {
            return basePos;
        }

        double minY = floorY + 0.02D;
        if (basePos.y >= minY) {
            return basePos;
        }

        return new Vec3(basePos.x, minY, basePos.z);
    }

    private static double resolveFloorY(Player player, Vec3 basePos) {
        double side = player.getBbWidth() * 0.26D;
        double[] offsets = new double[] {0.0D, side, -side};
        double best = -1.0E9D;

        for (double ox : offsets) {
            for (double oz : offsets) {
                BlockPos below = BlockPos.containing(basePos.x + ox, basePos.y - 0.06D, basePos.z + oz);
                BlockState belowState = player.level().getBlockState(below);
                if (!belowState.blocksMotion()) {
                    continue;
                }
                if (!belowState.isCollisionShapeFullBlock(player.level(), below)) {
                    continue;
                }

                double floor = below.getY() + 1.0D;
                if (floor > best) {
                    best = floor;
                }
            }
        }

        return best;
    }

    private static boolean hasSolidSupportBelow(Player player, Vec3 pos) {
        BlockPos below = BlockPos.containing(pos.x, pos.y - 0.08D, pos.z);
        BlockState belowState = player.level().getBlockState(below);
        return belowState.blocksMotion() && belowState.isCollisionShapeFullBlock(player.level(), below);
    }

    private static double approach(double current, double target, double accel, double decel) {
        double diff = target - current;
        if (Math.abs(diff) < 1.0E-4D) {
            return target;
        }
        double step = Math.abs(target) > Math.abs(current) ? accel : decel;
        step = Mth.clamp(step, 0.01D, 1.0D);
        return current + Mth.clamp(diff, -step, step);
    }

    private static boolean tryStartTopOut(ServerPlayer player, ClimbData data, PlayerPatch<?> patch, Vec3 wallNormal) {
        return tryStartTopOutInternal(player, data, patch, wallNormal, true);
    }

    private static boolean tryStartTopOutInternal(
        ServerPlayer player,
        ClimbData data,
        PlayerPatch<?> patch,
        Vec3 wallNormal,
        boolean requireUpInput
    ) {
        // Require deliberate upward intent (not side/neutral) to avoid accidental top-out.
        if (requireUpInput) {
            if (data.climbTicks < TOP_OUT_MIN_CLIMB_TICKS_AFTER_LATCH) {
                if (DEBUG_PROBES && player.tickCount % 8 == 0) {
                    probe(player, data, "top_out_gate latch_delay climbTicks=" + data.climbTicks);
                }
                return false;
            }
            double inputX = applyInputDeadzone(getInputX(player, patch));
            double inputY = applyInputDeadzone(getInputY(player, patch));
            if (inputY < TOP_OUT_INPUT_Y_MIN || Math.abs(inputX) > TOP_OUT_INPUT_X_MAX) {
                if (DEBUG_PROBES && player.tickCount % 8 == 0) {
                    probe(player, data, "top_out_gate input_fail x=" + fmt(inputX) + " y=" + fmt(inputY)
                        + " minY=" + fmt(TOP_OUT_INPUT_Y_MIN) + " maxX=" + fmt(TOP_OUT_INPUT_X_MAX));
                }
                return false;
            }
        }
        if (!isNearTopEdgeForTopOut(player, wallNormal)) {
            if (DEBUG_PROBES && player.tickCount % 8 == 0) {
                probe(player, data, "top_out_gate edge_fail wall=" + fmtVec(wallNormal));
            }
            return false;
        }

        Vec3 ontoLedge = wallNormal.normalize().scale(-1.0D);
        // Probe from a little below the lip so top-out starts before exact edge contact.
        Vec3 probeBase = player.position().add(0.0D, TOP_OUT_EARLY_TRIGGER_UP, 0.0D);
        double forwardOffset = Mth.clamp(getTopOutForwardOffset(), TOP_OUT_FORWARD_MIN, TOP_OUT_FORWARD_MAX_AUTO);
        double topOutUpOffset = Math.max(0.20D, getTopOutUpOffsetY());
        Vec3 rawTarget = probeBase
            .add(ontoLedge.scale(forwardOffset))
            .add(0.0D, topOutUpOffset, 0.0D);

        Vec3 targetPos = resolveTopOutTargetSmart(player, probeBase, wallNormal, rawTarget, forwardOffset, topOutUpOffset);
        if (targetPos == null) {
            if (DEBUG_PROBES && player.tickCount % 8 == 0) {
                probe(player, data, "top_out_gate space_fail target=" + fmtVec(rawTarget));
            }
            return false;
        }
        if (!isTopOutTransitionWindow(player, targetPos, !requireUpInput)) {
            if (DEBUG_PROBES && player.tickCount % 8 == 0) {
                Vec3 delta = targetPos.subtract(player.position());
                probe(player, data, "top_out_gate window_fail dy=" + fmt(delta.y)
                    + " horizontal=" + fmt(Math.sqrt(delta.x * delta.x + delta.z * delta.z))
                    + " leap=" + (!requireUpInput));
            }
            return false;
        }

        transitionState(player, data, ClimbState.TOPPING_OUT, "top_out_trigger");
        data.topOutTicks = getAnimationTicksClamped(
            EpicAscentAnimations.LEDGE_CLIMB_UP,
            TOP_OUT_TICKS_FALLBACK,
            TOP_OUT_TICKS_MIN,
            TOP_OUT_TICKS_MAX,
            0
        );
        data.topOutTotalTicks = data.topOutTicks;
        data.topOutStartPos = player.position();
        data.topOutTargetPos = targetPos;
        data.dropActionTicks = 0;
        data.dropClipActive = false;
        data.dropStartBaseY = 0.0D;
        data.dropObservedRootY = Double.NaN;
        data.dropStartRootLocalY = Double.NaN;
        data.dropLastRootDeltaY = Double.NaN;
        data.dropVisualRootOffsetY = Double.NaN;
        data.dropEndNotBeforeTick = 0;
        data.leapActionTicks = 0;
        data.leapClipActive = false;
        data.jumpSlipActionTicks = 0;
        data.jumpSlipStartRootLocalY = Double.NaN;
        data.jumpSlipAlignOffsetY = Double.NaN;
        data.rainSlipActionTicks = 0;
        data.leapRequested = false;
        data.leapBufferTicks = 0;
        clearDropRequest(data);
        clearActionRootTracking(data);
        data.actionAnimReplayCooldown = 0;
        data.idleReplayCooldown = 0;
        data.locomotionReplayCooldown = 0;
        data.activeLocomotionKey = "";
        data.moveInputHeld = false;
        player.fallDistance = 0.0F;
        player.setNoGravity(true);
        player.noPhysics = true;
        player.setDeltaMovement(Vec3.ZERO);
        beginActionRootTracking(player, data, patch, data.topOutStartPos.y, "top_out");
        playAnimForce(data, patch, EpicAscentAnimations.LEDGE_CLIMB_UP, 0.0F);
        Vec3 delta = targetPos.subtract(player.position());
        probe(player, data, "state=CLIMBING -> TOPPING_OUT dy=" + fmt(delta.y)
            + " horizontal=" + fmt(Math.sqrt(delta.x * delta.x + delta.z * delta.z))
            + " target=" + fmtVec(targetPos));
        return true;
    }

    private static Vec3 resolveTopOutTargetSmart(
        ServerPlayer player,
        Vec3 probeBase,
        Vec3 wallNormal,
        Vec3 fallbackRawTarget,
        double forwardOffset,
        double upOffset
    ) {
        Vec3 best = resolveTopOutTarget(player, fallbackRawTarget);
        double bestScore = scoreTopOutCandidate(player, best);

        Vec3 ontoLedge = wallNormal.normalize().scale(-1.0D);
        Vec3 sideAxis = wallNormal.cross(new Vec3(0.0D, 1.0D, 0.0D));
        if (sideAxis.lengthSqr() < 1.0E-6D) {
            sideAxis = new Vec3(1.0D, 0.0D, 0.0D);
        } else {
            sideAxis = sideAxis.normalize();
        }

        double[] forwards = new double[] {
            forwardOffset,
            Math.max(TOP_OUT_FORWARD_MIN, forwardOffset - 0.08D),
            Math.max(TOP_OUT_FORWARD_MIN, forwardOffset - 0.14D),
            Math.min(TOP_OUT_FORWARD_MAX_AUTO, forwardOffset + 0.06D)
        };
        double[] sideOffsets = new double[] {0.0D, 0.08D, -0.08D, 0.16D, -0.16D};
        double[] upOffsets = new double[] {upOffset, Math.max(0.20D, upOffset - 0.20D), upOffset + 0.20D};

        for (double f : forwards) {
            for (double s : sideOffsets) {
                for (double u : upOffsets) {
                    Vec3 raw = probeBase.add(ontoLedge.scale(f)).add(sideAxis.scale(s)).add(0.0D, u, 0.0D);
                    Vec3 candidate = resolveTopOutTarget(player, raw);
                    if (candidate == null) {
                        continue;
                    }
                    double score = scoreTopOutCandidate(player, candidate);
                    if (score < bestScore) {
                        best = candidate;
                        bestScore = score;
                    }
                }
            }
        }

        return best;
    }

    private static double scoreTopOutCandidate(ServerPlayer player, Vec3 candidate) {
        if (player == null || candidate == null) {
            return Double.POSITIVE_INFINITY;
        }
        Vec3 delta = candidate.subtract(player.position());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        // Favor close horizontal candidates and a small positive rise.
        double verticalPenalty = Math.abs(delta.y - 0.55D) * 0.35D;
        return horizontal + verticalPenalty;
    }

    private static boolean isTopOutTransitionWindow(ServerPlayer player, Vec3 targetPos, boolean leapHandoff) {
        if (player == null || targetPos == null) {
            return false;
        }
        Vec3 delta = targetPos.subtract(player.position());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        if (delta.y < TOP_OUT_MIN_DY || delta.y > TOP_OUT_MAX_DY || horizontal > TOP_OUT_MAX_HORIZONTAL) {
            return false;
        }
        if (leapHandoff) {
            return delta.y <= LEAP_TOP_OUT_MAX_DY && horizontal <= LEAP_TOP_OUT_MAX_HORIZONTAL;
        }
        return true;
    }

    private static boolean isNearTopEdgeForTopOut(ServerPlayer player, Vec3 wallNormal) {
        if (player == null || wallNormal == null || wallNormal.lengthSqr() < 1.0E-6D) {
            return false;
        }
        Direction towardWall = Direction.getNearest(wallNormal.x, 0.0D, wallNormal.z).getOpposite();
        if (towardWall.getAxis().isVertical()) {
            return false;
        }

        double scan = player.getBbWidth() * 0.5D + WALL_CONTACT_SCAN;
        double fx = towardWall.getStepX() * scan;
        double fz = towardWall.getStepZ() * scan;
        Vec3 base = player.position();

        Vec3 lowerProbe = new Vec3(base.x + fx, base.y + player.getBbHeight() * 0.35D, base.z + fz);
        Vec3 upperProbe = new Vec3(base.x + fx, base.y + player.getBbHeight() * 0.88D, base.z + fz);

        boolean lowerSolid = isSolidClimbSurface(player, BlockPos.containing(lowerProbe));
        boolean upperSolid = isSolidClimbSurface(player, BlockPos.containing(upperProbe));
        if (!lowerSolid || upperSolid) {
            return false;
        }

        double lowerFloor = resolveFloorY(player, lowerProbe);
        double upperFloor = resolveFloorY(player, upperProbe);
        if (lowerFloor <= -9.0E8D || upperFloor <= -9.0E8D) {
            return true;
        }
        return (upperFloor - lowerFloor) >= TOP_OUT_EDGE_VERTICAL_GAP_MIN;
    }

    private static Vec3 resolveTopOutTarget(ServerPlayer player, Vec3 rawTarget) {
        // Search nearby heights so tiny terrain/contact jitter doesn't block top-out.
        double[] yAdjust = new double[] {0.0D, 0.12D, -0.12D, 0.24D, -0.24D};
        for (double y : yAdjust) {
            Vec3 candidate = rawTarget.add(0.0D, y, 0.0D);
            BlockPos feet = BlockPos.containing(candidate);
            BlockPos head = feet.above();
            BlockPos floor = feet.below();
            boolean feetClear = player.level().getBlockState(feet).isAir();
            boolean headClear = player.level().getBlockState(head).isAir();
            boolean hasFloor = player.level().getBlockState(floor).blocksMotion();
            if (feetClear && headClear && hasFloor) {
                return candidate;
            }
        }
        return null;
    }

    private static Vec3 findLedgeDropWallNormal(Player player, Vec3 flatIntent) {
        if (flatIntent == null || flatIntent.lengthSqr() < 1.0E-6D) {
            return null;
        }

        double[] forwardChecks = new double[] {
            player.getBbWidth() * 0.5D + 0.45D,
            player.getBbWidth() * 0.5D + 0.65D,
            player.getBbWidth() * 0.5D + 0.90D
        };
        double[] yChecks = new double[] {-0.35D, -0.65D, -1.05D};

        for (double forward : forwardChecks) {
            for (double yOff : yChecks) {
                Vec3 probePos = player.position().add(flatIntent.scale(forward)).add(0.0D, yOff, 0.0D);
                Vec3 best = null;
                double bestDot = -1.0D;
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    Vec3 toward = new Vec3(dir.getStepX(), 0.0D, dir.getStepZ());
                    BlockPos block = BlockPos.containing(
                        probePos.x + toward.x * 0.35D,
                        probePos.y,
                        probePos.z + toward.z * 0.35D
                    );
                    if (!isSolidClimbSurface(player, block)) {
                        continue;
                    }

                    Vec3 candidate = toward.scale(-1.0D).normalize();
                    double dot = Math.abs(candidate.dot(flatIntent));
                    if (dot > bestDot) {
                        bestDot = dot;
                        best = candidate;
                    }
                }

                if (best != null && bestDot >= LEDGE_DROP_INTENT_DOT_MIN) {
                    return best;
                }
            }
        }

        return null;
    }

    private static Vec3 resolveLedgeDropTargetBase(Player player, Vec3 rawTargetBase, Vec3 wallNormal) {
        if (rawTargetBase == null || wallNormal == null) {
            return null;
        }

        double[] yAdjust = new double[] {0.0D, -0.20D, -0.40D, 0.16D, -0.60D};
        for (double y : yAdjust) {
            Vec3 candidate = rawTargetBase.add(0.0D, y, 0.0D);
            if (isNearWallAtPos(player, candidate, wallNormal, WALL_STICK_SCAN)
                || isNearWallAtPos(player, candidate, wallNormal, WALL_STICK_SCAN + 0.18D)) {
                return candidate;
            }
        }
        return null;
    }

    private static void tickTopOut(ServerPlayer player, ClimbData data, PlayerPatch<?> patch) {
        ensureEpicFightMode(player, data, patch);
        clearBufferedActions(data);
        player.fallDistance = 0.0F;
        player.setNoGravity(true);
        player.noPhysics = true;
        if (data.wallNormal.lengthSqr() >= 1.0E-6D) {
            alignToWall(player, data.wallNormal);
        }

        int total = Math.max(1, data.topOutTotalTicks);
        int elapsed = Math.max(0, total - data.topOutTicks);
        double alpha = Mth.clamp((double) elapsed / (double) total, 0.0D, 1.0D);
        alpha = alpha * alpha * (3.0D - 2.0D * alpha);
        Vec3 start = data.topOutStartPos.lengthSqr() >= 1.0E-6D ? data.topOutStartPos : player.position();
        Vec3 target = data.topOutTargetPos.lengthSqr() >= 1.0E-6D ? data.topOutTargetPos : player.position();
        Vec3 blended = start.lerp(target, alpha);
        data.lockedClimbPos = blended;
        player.setPos(blended.x, blended.y, blended.z);
        player.setDeltaMovement(Vec3.ZERO);
        sampleActionRootTrackingDelta(data, patch);

        if (patch != null) {
            boolean present = patch.getAnimator().getPlayer(EpicAscentAnimations.LEDGE_CLIMB_UP).isPresent();
            if (!present && data.actionAnimReplayCooldown <= 0) {
                playAnimForce(data, patch, EpicAscentAnimations.LEDGE_CLIMB_UP, 0.0F);
                data.actionAnimReplayCooldown = ACTION_ANIM_REASSERT_COOLDOWN_TICKS;
                probe(player, data, "top_out_reassert");
            } else if (present) {
                data.actionAnimReplayCooldown = 0;
            }
        }
        if (data.actionAnimReplayCooldown > 0) {
            data.actionAnimReplayCooldown--;
        }

        data.topOutTicks--;
        if (data.topOutTicks <= 0) {
            Vec3 finalTarget = data.topOutTargetPos.lengthSqr() >= 1.0E-6D ? data.topOutTargetPos : player.position();
            Vec3 upAxis = new Vec3(0.0D, 1.0D, 0.0D);
            finalTarget = applyTrackedRootDeltaToBase(finalTarget, data, upAxis, "top_out");
            clearActionRootTracking(data);
            player.setPos(finalTarget.x, finalTarget.y, finalTarget.z);
            data.topOutStartPos = Vec3.ZERO;
            data.topOutTargetPos = Vec3.ZERO;
            data.topOutTotalTicks = 0;
            finishDetach(player, data, patch, true);
            probe(player, data, "state=TOPPING_OUT -> NONE");
        }
    }

    private static float computeDeterministicStaminaDrain(
        ServerPlayer player,
        PlayerPatch<?> patch,
        DirectionalAnim directional,
        Vec3 wallNormal
    ) {
        float drain = IDLE_STAMINA_DRAIN;
        if (directional != null && directional.animation != null) {
            drain = BASE_STAMINA_DRAIN + MOVE_STAMINA_DRAIN;
            if (directional.dirY > 0) {
                drain *= VERTICAL_DRAIN_MULTIPLIER;
                drain += UP_BONUS_DRAIN;
            } else if (directional.dirY < 0) {
                drain *= 0.92F;
            }
            if (directional.dirX != 0 && directional.dirY == 0) {
                drain *= SIDE_DRAIN_MULTIPLIER;
            } else if (directional.dirX != 0) {
                drain *= DIAGONAL_DRAIN_MULTIPLIER;
            }
        }

        if (player.level().isRainingAt(player.blockPosition())) {
            drain *= RAIN_DRAIN_MULTIPLIER;
        }
        if (isSlipperyClimbSurface(player, wallNormal)) {
            drain *= SLIPPERY_SURFACE_DRAIN_MULTIPLIER;
        }
        return Math.max(0.01F, drain);
    }

    private static SlipTrigger shouldTriggerSlip(
        ServerPlayer player,
        ClimbData data,
        PlayerPatch<?> patch,
        Vec3 wallNormal,
        DirectionalAnim directional
    ) {
        if (data == null || patch == null || data.slipCooldownTicks > 0) {
            return SlipTrigger.NONE;
        }
        if (directional == null || directional.animation == null) {
            return SlipTrigger.NONE;
        }
        if (data.state != ClimbState.CLIMBING || isGameplayInputSuppressed(data)) {
            return SlipTrigger.NONE;
        }
        if (data.climbTicks % SLIP_ROLL_INTERVAL_TICKS != 0) {
            return SlipTrigger.NONE;
        }

        float stamina = patch.getStamina();
        boolean raining = player.level().isRainingAt(player.blockPosition());
        boolean slipperySurface = isSlipperyClimbSurface(player, wallNormal);
        data.lastSlipRaining = raining;
        data.lastSlipSurface = slipperySurface;
        data.lastSlipStamina = stamina;
        if (!raining && !slipperySurface && stamina > SLIP_STAMINA_THRESHOLD) {
            return SlipTrigger.NONE;
        }

        double chance = 0.0D;
        if (raining) {
            chance += RAIN_SLIP_CHANCE * 0.55D;
        }
        if (slipperySurface) {
            chance += SURFACE_SLIP_CHANCE;
        }
        if (stamina <= SLIP_STAMINA_THRESHOLD) {
            chance += Mth.clamp((SLIP_STAMINA_THRESHOLD - stamina) / SLIP_STAMINA_THRESHOLD, 0.10D, 0.45D);
        }
        if (directional.dirY > 0) {
            chance += 0.05D;
        }
        chance = Mth.clamp(chance, 0.0D, 0.90D);
        boolean trigger = player.getRandom().nextDouble() < chance;
        data.lastSlipChance = chance;
        if (DEBUG_PROBES && player.tickCount % 8 == 0) {
            probe(player, data, "slip_eval chance=" + fmt(chance)
                + " stamina=" + fmt(stamina)
                + " rain=" + raining
                + " slippery=" + slipperySurface
                + " trigger=" + trigger);
        }
        if (!trigger) {
            return SlipTrigger.NONE;
        }
        if (raining) {
            return SlipTrigger.RAIN;
        }
        return SlipTrigger.DRY;
    }

    private static void startSlipAction(ServerPlayer player, ClimbData data, PlayerPatch<?> patch, SlipTrigger trigger) {
        if (trigger == SlipTrigger.DRY) {
            // Dry slips use physics slide; do not play rain-slip clip.
            transitionState(player, data, ClimbState.SLIDING, "dry_slip");
            data.slideTicks = 14;
            data.slipCooldownTicks = SLIP_COOLDOWN_TICKS;
            playAnim(data, patch, EpicAscentAnimations.CLIMB_DROP);
            probe(player, data, "dry_slip_trigger");
            return;
        }

        data.rainSlipActionTicks = getAnimationTicksClamped(
            EpicAscentAnimations.CLIMB_RAIN_SLIP,
            RAIN_SLIP_TICKS_FALLBACK,
            RAIN_SLIP_TICKS_MIN,
            RAIN_SLIP_TICKS_MAX,
            0
        );
        data.jumpSlipActionTicks = 0;
        data.jumpSlipStartRootLocalY = Double.NaN;
        data.jumpSlipAlignOffsetY = Double.NaN;
        data.actionAnimReplayCooldown = 0;
        data.activeLocomotionKey = "";
        data.moveInputHeld = false;
        data.idleInputTicks = 0;
        data.slipCooldownTicks = SLIP_COOLDOWN_TICKS;
        double startBaseY = data.lockedClimbPos.lengthSqr() >= 1.0E-6D ? data.lockedClimbPos.y : player.getY();
        beginActionRootTracking(player, data, patch, startBaseY, "rainslip");
        playAnimForce(data, patch, EpicAscentAnimations.CLIMB_RAIN_SLIP, 0.0F);
        probe(player, data, "rain_slip_trigger");
    }

    private static boolean isSlipperyClimbSurface(Player player, Vec3 wallNormal) {
        BlockState wallState = getLatchedWallState(player, wallNormal);
        if (wallState == null) {
            return false;
        }
        if (wallState.is(BlockTags.ICE)) {
            return true;
        }
        float friction = wallState.getBlock().getFriction();
        return friction >= SLIPPERY_FRICTION_THRESHOLD;
    }

    private static BlockState getLatchedWallState(Player player, Vec3 wallNormal) {
        if (player == null || wallNormal == null || wallNormal.lengthSqr() < 1.0E-6D) {
            return null;
        }
        Direction towardWall = Direction.getNearest(wallNormal.x, 0.0D, wallNormal.z).getOpposite();
        if (towardWall.getAxis().isVertical()) {
            return null;
        }
        BlockPos pos = findWallBlockForLock(player, towardWall);
        return pos == null ? null : player.level().getBlockState(pos);
    }

    private static Vec3 tryCornerTransfer(ServerPlayer player, ClimbData data, Vec3 currentWallNormal, DirectionalAnim directional) {
        if (directional == null || directional.dirX == 0) {
            return null;
        }
        Vec3 upAxis = computeUpAxis(currentWallNormal);
        Vec3 sideAxis = currentWallNormal.cross(upAxis).normalize();
        double sign = directional.dirX > 0 ? 1.0D : -1.0D;
        Vec3 probeBase = player.position().add(sideAxis.scale(sign * (player.getBbWidth() * 0.52D + 0.20D)));
        Vec3 best = null;
        double bestDot = 1.0D;
        for (Direction candidate : Direction.Plane.HORIZONTAL) {
            Vec3 candidateNormal = Vec3.atLowerCornerOf(candidate.getOpposite().getNormal()).normalize();
            double dot = Math.abs(candidateNormal.dot(currentWallNormal));
            if (dot > CORNER_TRANSFER_DOT_MAX) {
                continue;
            }
            Direction towardCandidate = Direction.getNearest(candidateNormal.x, 0.0D, candidateNormal.z).getOpposite();
            if (!hasWallAtOffsetFromPos(player, probeBase, towardCandidate, WALL_CONTACT_SCAN)) {
                continue;
            }
            if (dot < bestDot) {
                bestDot = dot;
                best = candidateNormal;
            }
        }
        return best;
    }

    private static Vec3 computeUpAxis(Vec3 wallNormal) {
        Vec3 up = new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 projected = up.subtract(wallNormal.scale(up.dot(wallNormal)));
        if (projected.lengthSqr() < 1.0E-6D) {
            return up;
        }
        return projected.normalize();
    }

    private static Vec3 forcePinnedToWall(Player player, Vec3 basePos, Vec3 wallNormal) {
        if (player == null || basePos == null || wallNormal == null || wallNormal.lengthSqr() < 1.0E-6D) {
            return basePos;
        }

        Vec3 strict = enforceStrictWallDistance(player, basePos, wallNormal);
        if (strict != null) {
            return strict;
        }

        // Fallback when wall face can't be resolved this tick.
        return basePos.add(wallNormal.normalize().scale(-(player.getBbWidth() * 0.5D + getWallModelGap())));
    }

    private static double getWallModelGap() {
        if (EpicAscentConfig.DEBUG_WALL_MODEL_GAP == null) {
            return WALL_MODEL_GAP;
        }
        return EpicAscentConfig.DEBUG_WALL_MODEL_GAP.get();
    }

    private static double getLedgeDropDownOffsetY() {
        if (EpicAscentConfig.LEDGE_DROP_DOWN_OFFSET_Y == null) {
            return LEDGE_DROP_DOWN_DEFAULT;
        }
        return EpicAscentConfig.LEDGE_DROP_DOWN_OFFSET_Y.get();
    }

    private static double getLedgeDropForwardOffset() {
        if (EpicAscentConfig.LEDGE_DROP_FORWARD_OFFSET == null) {
            return LEDGE_DROP_FORWARD_DEFAULT;
        }
        return EpicAscentConfig.LEDGE_DROP_FORWARD_OFFSET.get();
    }

    private static double getTopOutUpOffsetY() {
        if (EpicAscentConfig.TOP_OUT_UP_OFFSET_Y == null) {
            return TOP_OUT_UP_DEFAULT;
        }
        return EpicAscentConfig.TOP_OUT_UP_OFFSET_Y.get();
    }

    private static double getTopOutForwardOffset() {
        if (EpicAscentConfig.TOP_OUT_FORWARD_OFFSET == null) {
            return TOP_OUT_FORWARD_DEFAULT;
        }
        return EpicAscentConfig.TOP_OUT_FORWARD_OFFSET.get();
    }

    private static double getLeapEndUpCorrection() {
        if (EpicAscentConfig.LEAP_END_UP_CORRECTION == null) {
            return LEAP_END_UP_CORRECTION_DEFAULT;
        }
        return EpicAscentConfig.LEAP_END_UP_CORRECTION.get();
    }

    private static double getDropEndUpCorrection() {
        if (EpicAscentConfig.DROP_END_UP_CORRECTION == null) {
            return DROP_END_UP_CORRECTION_DEFAULT;
        }
        return EpicAscentConfig.DROP_END_UP_CORRECTION.get();
    }

    private static double getDropStartOffsetY() {
        if (EpicAscentConfig.DROP_START_OFFSET_Y == null) {
            return -0.18D;
        }
        return EpicAscentConfig.DROP_START_OFFSET_Y.get();
    }

    private static double getJumpSlipOffsetY() {
        if (EpicAscentConfig.JUMP_SLIP_OFFSET_Y == null) {
            return 0.0D;
        }
        return EpicAscentConfig.JUMP_SLIP_OFFSET_Y.get();
    }

    private static double getRainSlipOffsetY() {
        if (EpicAscentConfig.RAIN_SLIP_OFFSET_Y == null) {
            return 0.0D;
        }
        return EpicAscentConfig.RAIN_SLIP_OFFSET_Y.get();
    }

    private static boolean isJumpSlipRootYOverrideEnabled() {
        return EpicAscentConfig.JUMP_SLIP_ROOT_Y_OVERRIDE_ENABLED != null
            && EpicAscentConfig.JUMP_SLIP_ROOT_Y_OVERRIDE_ENABLED.get();
    }

    private static double getJumpSlipRootYOverride() {
        if (EpicAscentConfig.JUMP_SLIP_ROOT_Y_OVERRIDE == null) {
            return 0.0D;
        }
        return EpicAscentConfig.JUMP_SLIP_ROOT_Y_OVERRIDE.get();
    }

    private static boolean isRainSlipRootYOverrideEnabled() {
        return EpicAscentConfig.RAIN_SLIP_ROOT_Y_OVERRIDE_ENABLED != null
            && EpicAscentConfig.RAIN_SLIP_ROOT_Y_OVERRIDE_ENABLED.get();
    }

    private static double getRainSlipRootYOverride() {
        if (EpicAscentConfig.RAIN_SLIP_ROOT_Y_OVERRIDE == null) {
            return 0.0D;
        }
        return EpicAscentConfig.RAIN_SLIP_ROOT_Y_OVERRIDE.get();
    }

    private static boolean isDropRootYOverrideEnabled() {
        return EpicAscentConfig.DROP_ROOT_Y_OVERRIDE_ENABLED != null
            && EpicAscentConfig.DROP_ROOT_Y_OVERRIDE_ENABLED.get();
    }

    private static double getDropRootYOverride() {
        if (EpicAscentConfig.DROP_ROOT_Y_OVERRIDE == null) {
            return 0.0D;
        }
        return EpicAscentConfig.DROP_ROOT_Y_OVERRIDE.get();
    }

    private static void beginActionRootTracking(ServerPlayer player, ClimbData data, PlayerPatch<?> patch, double startBaseY, String clipKey) {
        if (data == null) {
            return;
        }
        data.actionRootTrackActive = true;
        data.actionRootTrackClip = clipKey == null ? "" : clipKey;
        data.actionRootStartBaseY = startBaseY;
        data.actionRootStartLocalY = sampleDropRootLocalY(patch);
        data.actionRootObservedLocalY = data.actionRootStartLocalY;
        if (DEBUG_PROBES) {
            probe(player, data, "root_track_begin clip=" + data.actionRootTrackClip
                + " baseY=" + fmt(startBaseY)
                + " startLocalY=" + fmt(data.actionRootStartLocalY));
        }
    }

    private static double sampleActionRootTrackingDelta(ClimbData data, PlayerPatch<?> patch) {
        if (data == null || !data.actionRootTrackActive) {
            return Double.NaN;
        }
        double localY = sampleDropRootLocalY(patch);
        if (!Double.isNaN(localY)) {
            if (Double.isNaN(data.actionRootStartLocalY)) {
                data.actionRootStartLocalY = localY;
            }
            data.actionRootObservedLocalY = localY;
        }
        if (Double.isNaN(data.actionRootStartLocalY) || Double.isNaN(data.actionRootObservedLocalY)) {
            return Double.NaN;
        }
        return data.actionRootObservedLocalY - data.actionRootStartLocalY;
    }

    private static Vec3 applyTrackedRootDeltaToBase(Vec3 base, ClimbData data, Vec3 upAxis) {
        return applyTrackedRootDeltaToBase(base, data, upAxis, null);
    }

    private static Vec3 applyTrackedRootDeltaToBase(Vec3 base, ClimbData data, Vec3 upAxis, String clipKey) {
        if (base == null || data == null || upAxis == null || upAxis.lengthSqr() < 1.0E-6D || !data.actionRootTrackActive) {
            return base;
        }
        if (clipKey != null && !clipKey.isEmpty() && !clipKey.equals(data.actionRootTrackClip)) {
            return base;
        }
        double deltaY = sampleActionRootTrackingDelta(data, null);
        if (Double.isNaN(deltaY) || Math.abs(deltaY) <= 1.0E-6D) {
            return base;
        }
        deltaY = Mth.clamp(deltaY, -ACTION_ROOT_MAX_DELTA, ACTION_ROOT_MAX_DELTA);
        return base.add(upAxis.scale(deltaY));
    }

    private static void applyTrackedRootDeltaToPinnedWall(ServerPlayer player, ClimbData data, Vec3 wallNormal, Vec3 upAxis, String clipKey) {
        if (player == null || data == null || wallNormal == null || wallNormal.lengthSqr() < 1.0E-6D || upAxis == null || upAxis.lengthSqr() < 1.0E-6D) {
            clearActionRootTracking(data);
            return;
        }
        if (clipKey != null && !clipKey.isEmpty() && !clipKey.equals(data.actionRootTrackClip)) {
            if (DEBUG_PROBES) {
                probe(player, data, "root_track_skip clip_mismatch expected=" + clipKey + " actual=" + data.actionRootTrackClip);
            }
            clearActionRootTracking(data);
            return;
        }
        Vec3 base = data.lockedClimbPos.lengthSqr() >= 1.0E-6D ? data.lockedClimbPos : player.position();
        Vec3 correctedBase = applyTrackedRootDeltaToBase(base, data, upAxis, clipKey);
        correctedBase = clampBasePosToFloor(player, correctedBase);
        Vec3 correctedPos = forcePinnedToWall(player, correctedBase, wallNormal);
        data.lockedClimbPos = correctedBase;
        player.setPos(correctedPos.x, correctedPos.y, correctedPos.z);
        player.setDeltaMovement(Vec3.ZERO);
        if (DEBUG_PROBES) {
            double deltaY = sampleActionRootTrackingDelta(data, null);
            probe(player, data, "root_track_commit clip=" + clipKey + " deltaY=" + fmt(deltaY) + " finalY=" + fmt(correctedPos.y));
        }
        clearActionRootTracking(data);
    }

    private static void clearActionRootTracking(ClimbData data) {
        if (data == null) {
            return;
        }
        data.actionRootTrackActive = false;
        data.actionRootTrackClip = "";
        data.actionRootStartBaseY = 0.0D;
        data.actionRootStartLocalY = Double.NaN;
        data.actionRootObservedLocalY = Double.NaN;
    }

    private static double sampleLeapRootLocalY(PlayerPatch<?> patch) {
        if (patch == null) {
            return Double.NaN;
        }
        try {
            Pose pose = patch.getAnimator().getPose(1.0F);
            JointTransform localRoot = pose.orElseEmpty(patch.getArmature().rootJoint.getName());
            Vec3f local = localRoot.translation();
            return local.y;
        } catch (Throwable ignored) {
            return Double.NaN;
        }
    }

    private static double sampleDropRootLocalY(PlayerPatch<?> patch) {
        return sampleLeapRootLocalY(patch);
    }

    private static boolean shouldLogLeapRootBone() {
        return EpicAscentConfig.DEBUG_LOG_LEAP_ROOT_BONE != null && EpicAscentConfig.DEBUG_LOG_LEAP_ROOT_BONE.get();
    }

    private static void probeLeapRootBone(ServerPlayer player, ClimbData data, PlayerPatch<?> patch, String phase) {
        if (!DEBUG_PROBES || !shouldLogLeapRootBone() || player == null || data == null || patch == null) {
            return;
        }

        try {
            Pose pose = patch.getAnimator().getPose(1.0F);
            JointTransform localRoot = pose.orElseEmpty(patch.getArmature().rootJoint.getName());
            Vec3f local = localRoot.translation();
            OpenMatrix4f worldMatrix = patch.getArmature().getBoundTransformFor(pose, patch.getArmature().rootJoint);
            Vec3f world = worldMatrix.toTranslationVector();

            if (!data.leapRootCaptureActive || "start".equals(phase)) {
                data.leapRootCaptureActive = true;
                data.leapRootStartLocalX = local.x;
                data.leapRootStartLocalY = local.y;
                data.leapRootStartLocalZ = local.z;
                data.leapRootStartWorldX = world.x;
                data.leapRootStartWorldY = world.y;
                data.leapRootStartWorldZ = world.z;
            }

            double dLocalX = local.x - data.leapRootStartLocalX;
            double dLocalY = local.y - data.leapRootStartLocalY;
            double dLocalZ = local.z - data.leapRootStartLocalZ;
            double dWorldX = world.x - data.leapRootStartWorldX;
            double dWorldY = world.y - data.leapRootStartWorldY;
            double dWorldZ = world.z - data.leapRootStartWorldZ;

            TijonsEpicAscentMod.LOGGER.info(
                "[epicascent:root] {} phase={} tick={} leapTicks={} local=({}, {}, {}) localDelta=({}, {}, {}) world=({}, {}, {}) worldDelta=({}, {}, {})",
                player.getGameProfile().getName(),
                phase,
                player.tickCount,
                data.leapActionTicks,
                fmt(local.x), fmt(local.y), fmt(local.z),
                fmt(dLocalX), fmt(dLocalY), fmt(dLocalZ),
                fmt(world.x), fmt(world.y), fmt(world.z),
                fmt(dWorldX), fmt(dWorldY), fmt(dWorldZ)
            );

            if ("end".equals(phase) || "handoff_top_out".equals(phase)) {
                data.leapRootCaptureActive = false;
            }
        } catch (Throwable t) {
            TijonsEpicAscentMod.LOGGER.warn("[epicascent:root] {} phase={} failed: {}",
                player.getGameProfile().getName(),
                phase,
                t.toString());
        }
    }

    private static void probeWallGap(ServerPlayer player) {
        if (!DEBUG_PROBES || EpicAscentConfig.DEBUG_LOG_WALL_MODEL_GAP == null || !EpicAscentConfig.DEBUG_LOG_WALL_MODEL_GAP.get()) {
            return;
        }
        TijonsEpicAscentMod.LOGGER.info("[epicascent:probe] {} wall_model_gap={}",
            player.getGameProfile().getName(),
            fmt(getWallModelGap()));
    }

    private static Vec3 enforceStrictWallDistance(Player player, Vec3 basePos, Vec3 wallNormal) {
        Direction towardWall = Direction.getNearest(wallNormal.x, 0.0D, wallNormal.z).getOpposite();
        if (towardWall.getAxis().isVertical()) {
            return basePos;
        }

        BlockPos wallPos = findWallBlockForLock(player, towardWall);
        if (wallPos == null) {
            return null;
        }

        double targetDistance = player.getBbWidth() * 0.5D + getWallModelGap();
        double x = basePos.x;
        double z = basePos.z;

        switch (towardWall) {
            case NORTH -> {
                double faceZ = wallPos.getZ() + 1.0D;
                z = faceZ + targetDistance;
            }
            case SOUTH -> {
                double faceZ = wallPos.getZ();
                z = faceZ - targetDistance;
            }
            case WEST -> {
                double faceX = wallPos.getX() + 1.0D;
                x = faceX + targetDistance;
            }
            case EAST -> {
                double faceX = wallPos.getX();
                x = faceX - targetDistance;
            }
            default -> {
                return basePos;
            }
        }

        return new Vec3(x, basePos.y, z);
    }

    private static BlockPos findWallBlockForLock(Player player, Direction towardWall) {
        if (towardWall.getAxis().isVertical()) {
            return null;
        }

        double scan = player.getBbWidth() * 0.5D + 0.22D;
        double x = player.getX() + towardWall.getStepX() * scan;
        double z = player.getZ() + towardWall.getStepZ() * scan;
        double[] heights = new double[] {
            player.getY() + 0.20D,
            player.getY() + player.getBbHeight() * 0.55D,
            player.getY() + player.getBbHeight() * 0.90D
        };

        for (double y : heights) {
            BlockPos pos = BlockPos.containing(x, y, z);
            if (isSolidClimbSurface(player, pos)) {
                return pos;
            }
        }

        return null;
    }

    private static void alignToWall(Player player, Vec3 wallNormal) {
        if (wallNormal == null || wallNormal.lengthSqr() < 1.0E-6D) {
            return;
        }

        Vec3 intoWall = wallNormal.scale(-1.0D);
        float yaw = (float) (Mth.atan2(intoWall.x, intoWall.z) * (180.0D / Math.PI));
        // Torso lock only: never overwrite camera yaw while latched.
        player.setYBodyRot(yaw);
        player.yBodyRotO = yaw;
    }

    private static void playDirectionalMovementAnim(ClimbData data, PlayerPatch<?> patch, DirectionalAnim directional, double inputX, double inputY, double analogSpeedScale) {
        if (directional.animation == null) {
            data.idleInputTicks++;
            data.moveInputHeld = false;
            data.activeDirX = 0;
            data.activeDirY = 0;
            data.pendingDirX = 0;
            data.pendingDirY = 0;
            data.pendingDirConfirmTicks = 0;
            data.directionSwitchHoldTicks = 0;
            data.locomotionReplayCooldown = 0;
            if (data.idleInputTicks >= IDLE_HYSTERESIS_TICKS) {
                playAnim(data, patch, EpicAscentAnimations.CLIMB_IDLE);
                if (patch != null) {
                    boolean idlePlayerPresent = patch.getAnimator().getPlayer(EpicAscentAnimations.CLIMB_IDLE).isPresent();
                    if (!idlePlayerPresent) {
                        if (data.idleReplayCooldown <= 0) {
                            playAnimForce(data, patch, EpicAscentAnimations.CLIMB_IDLE, 0.0F);
                            data.idleReplayCooldown = 3;
                        }
                    } else {
                        data.idleReplayCooldown = 0;
                    }
                }
            }
            if (data.idleReplayCooldown > 0) {
                data.idleReplayCooldown--;
            }
            return;
        }

        data.idleInputTicks = 0;
        data.idleReplayCooldown = 0;
        AssetAccessor<? extends StaticAnimation> animation = directional.animation;

        String nextKey = animation.toString();
        String previousKey = data.activeLocomotionKey;
        boolean switchedClip = data.moveInputHeld && !previousKey.isEmpty() && !nextKey.equals(previousKey);
        if (!nextKey.equals(data.activeLocomotionKey) || !data.moveInputHeld) {
            if (switchedClip) {
                playLocomotionSwitchAnim(data, patch, animation);
            } else {
                playLocomotionAnim(data, patch, animation);
            }
            data.activeLocomotionKey = nextKey;
        }
        if (patch != null) {
            boolean locomotionPresent = patch.getAnimator().getPlayer(animation).isPresent();
            if (!locomotionPresent) {
                if (data.locomotionReplayCooldown <= 0) {
                    playLocomotionAnim(data, patch, animation);
                    data.locomotionReplayCooldown = ANIM_REASSERT_COOLDOWN_TICKS;
                    if (DEBUG_PROBES) {
                        TijonsEpicAscentMod.LOGGER.info("[epicascent:probe] locomotion_reassert anim={}", nextKey);
                    }
                }
            } else {
                data.locomotionReplayCooldown = 0;
            }
        }
        if (data.locomotionReplayCooldown > 0) {
            data.locomotionReplayCooldown--;
        }

        float speed = (float) Mth.clamp(analogSpeedScale, ANALOG_SPEED_MIN_SCALE, 1.0D);
        float directionAnimScale;
        if (directional.dirX != 0 && directional.dirY == 0) {
            // Side-climb clips should read slower and heavier.
            directionAnimScale = 0.28F;
        } else if (directional.dirX != 0) {
            directionAnimScale = 0.50F;
        } else if (directional.dirY < 0) {
            directionAnimScale = 0.92F;
        } else {
            directionAnimScale = 1.12F;
        }
        float phaseStep = CLIMB_CYCLE_SPEED * directionAnimScale * speed;
        float prevPhase = data.locomotionPhase;
        data.locomotionPhase = (data.locomotionPhase + phaseStep) % 1.0F;
        if (data.locomotionPhase < prevPhase && DEBUG_PROBES) {
            TijonsEpicAscentMod.LOGGER.info(
                "[epicascent:probe] loop_wrap in({},{}) phaseStep={}",
                fmt(inputX), fmt(inputY), fmt(phaseStep)
            );
        }
        data.moveInputHeld = true;
    }

    private static DirectionalAnim smoothDirectionalSelection(ClimbData data, DirectionalAnim desired, double rawInputX, double rawInputY) {
        if (Math.abs(rawInputX) + Math.abs(rawInputY) < 0.05D) {
            data.activeDirX = 0;
            data.activeDirY = 0;
            data.pendingDirX = 0;
            data.pendingDirY = 0;
            data.pendingDirConfirmTicks = 0;
            data.directionSwitchHoldTicks = 0;
            return new DirectionalAnim(null, 0, 0);
        }

        if (desired.animation == null) {
            data.activeDirX = 0;
            data.activeDirY = 0;
            data.pendingDirX = 0;
            data.pendingDirY = 0;
            data.pendingDirConfirmTicks = 0;
            data.directionSwitchHoldTicks = 0;
            return desired;
        }

        if (data.activeDirX == 0 && data.activeDirY == 0) {
            data.activeDirX = desired.dirX;
            data.activeDirY = desired.dirY;
            data.pendingDirX = 0;
            data.pendingDirY = 0;
            data.pendingDirConfirmTicks = 0;
            data.directionSwitchHoldTicks = DIRECTION_SWITCH_HOLD_TICKS;
            return desired;
        }

        if (desired.dirX == data.activeDirX && desired.dirY == data.activeDirY) {
            data.pendingDirX = 0;
            data.pendingDirY = 0;
            data.pendingDirConfirmTicks = 0;
            data.directionSwitchHoldTicks = DIRECTION_SWITCH_HOLD_TICKS;
            return desired;
        }

        double rawMagnitude = Math.abs(rawInputX) + Math.abs(rawInputY);
        if (data.directionSwitchHoldTicks > 0 && rawMagnitude < 1.30D) {
            data.directionSwitchHoldTicks--;
            return directionalFromAxes(data.activeDirX, data.activeDirY);
        }

        if (DIRECTION_SWITCH_CONFIRM_TICKS <= 0) {
            data.activeDirX = desired.dirX;
            data.activeDirY = desired.dirY;
            data.pendingDirX = 0;
            data.pendingDirY = 0;
            data.pendingDirConfirmTicks = 0;
            data.directionSwitchHoldTicks = DIRECTION_SWITCH_HOLD_TICKS;
            return desired;
        }

        if (data.pendingDirX != desired.dirX || data.pendingDirY != desired.dirY) {
            data.pendingDirX = desired.dirX;
            data.pendingDirY = desired.dirY;
            data.pendingDirConfirmTicks = DIRECTION_SWITCH_CONFIRM_TICKS;
            return directionalFromAxes(data.activeDirX, data.activeDirY);
        }

        if (data.pendingDirConfirmTicks > 0) {
            data.pendingDirConfirmTicks--;
            return directionalFromAxes(data.activeDirX, data.activeDirY);
        }

        data.activeDirX = desired.dirX;
        data.activeDirY = desired.dirY;
        data.pendingDirX = 0;
        data.pendingDirY = 0;
        data.pendingDirConfirmTicks = 0;
        data.directionSwitchHoldTicks = DIRECTION_SWITCH_HOLD_TICKS;
        return desired;
    }

    private static Vec3 movementFromDirectional(DirectionalAnim directional, Vec3 upAxis, Vec3 sideAxis, double analogSpeedScale) {
        if (directional.animation == null) {
            return Vec3.ZERO;
        }

        double up = directional.dirY;
        double side = directional.dirX;
        // Keep diagonals strong enough to read visually while staying below cardinal max.
        double norm = (up != 0.0D && side != 0.0D) ? 0.88D : 1.0D;
        double speedScale = Mth.clamp(analogSpeedScale, ANALOG_SPEED_MIN_SCALE, 1.0D);
        return upAxis.scale(up * CLIMB_SPEED * norm * speedScale).add(sideAxis.scale(side * CLIMB_SIDE_SPEED * norm * speedScale));
    }

    private static double computeAnalogSpeedScale(double inputX, double inputY) {
        double magnitude = Math.min(1.0D, Math.sqrt(inputX * inputX + inputY * inputY));
        double normalized = Mth.clamp((magnitude - DIRECTION_PICK_DEADZONE) / (1.0D - DIRECTION_PICK_DEADZONE), 0.0D, 1.0D);
        return Mth.lerp(normalized, ANALOG_SPEED_MIN_SCALE, 1.0D);
    }

    private static double movementFactor(DirectionalAnim directional) {
        if (directional.animation == null) {
            return 0.0D;
        }
        double up = directional.dirY;
        double side = directional.dirX;
        return Math.min(1.0D, Math.sqrt(up * up + side * side));
    }

    private static DirectionalAnim pickDirectionalAnimation(double inputX, double inputY, double deadzone) {
        // Invert X mapping so left/right locomotion matches player expectation on wall.
        double x = -inputX;
        // Requested by testing: swap NE<->NW and SE<->SW clips.
        if (inputY > deadzone && x > deadzone) return new DirectionalAnim(EpicAscentAnimations.CLIMB_NE, 1, 1);
        if (inputY > deadzone && x < -deadzone) return new DirectionalAnim(EpicAscentAnimations.CLIMB_NW, -1, 1);
        if (inputY < -deadzone && x > deadzone) return new DirectionalAnim(EpicAscentAnimations.CLIMB_SE, 1, -1);
        if (inputY < -deadzone && x < -deadzone) return new DirectionalAnim(EpicAscentAnimations.CLIMB_SW, -1, -1);
        if (inputY > deadzone) return new DirectionalAnim(EpicAscentAnimations.CLIMB_UP, 0, 1);
        if (inputY < -deadzone) return new DirectionalAnim(EpicAscentAnimations.CLIMB_DOWN, 0, -1);
        if (x > deadzone) return new DirectionalAnim(EpicAscentAnimations.CLIMB_LEFT, 1, 0);
        if (x < -deadzone) return new DirectionalAnim(EpicAscentAnimations.CLIMB_RIGHT, -1, 0);
        return new DirectionalAnim(null, 0, 0);
    }

    private static DirectionalAnim directionalFromAxes(int dirX, int dirY) {
        if (dirY > 0 && dirX > 0) return new DirectionalAnim(EpicAscentAnimations.CLIMB_NE, 1, 1);
        if (dirY > 0 && dirX < 0) return new DirectionalAnim(EpicAscentAnimations.CLIMB_NW, -1, 1);
        if (dirY < 0 && dirX > 0) return new DirectionalAnim(EpicAscentAnimations.CLIMB_SE, 1, -1);
        if (dirY < 0 && dirX < 0) return new DirectionalAnim(EpicAscentAnimations.CLIMB_SW, -1, -1);
        if (dirY > 0) return new DirectionalAnim(EpicAscentAnimations.CLIMB_UP, 0, 1);
        if (dirY < 0) return new DirectionalAnim(EpicAscentAnimations.CLIMB_DOWN, 0, -1);
        if (dirX > 0) return new DirectionalAnim(EpicAscentAnimations.CLIMB_LEFT, 1, 0);
        if (dirX < 0) return new DirectionalAnim(EpicAscentAnimations.CLIMB_RIGHT, -1, 0);
        return new DirectionalAnim(null, 0, 0);
    }

    private static void playLocomotionAnim(ClimbData data, PlayerPatch<?> patch, AssetAccessor<? extends StaticAnimation> animation) {
        if (animation == null) {
            return;
        }

        float total = animation.get().getTotalTime();
        if (total <= 0.001F) {
            playAnimForce(data, patch, animation, 0.0F);
            return;
        }

        float startAt = data.locomotionPhase * total;
        // Force is required here: if EF interrupts the player but key/state are unchanged,
        // key-based de-dup would otherwise skip replay and leave vanilla pose active.
        playAnimForce(data, patch, animation, -startAt);
    }

    private static void playLocomotionSwitchAnim(ClimbData data, PlayerPatch<?> patch, AssetAccessor<? extends StaticAnimation> animation) {
        if (patch == null || animation == null) {
            return;
        }

        // On directional switches we want an actual visual blend instead of a hard force-cut.
        // This intentionally favors smoothness over perfect phase carry.
        patch.playAnimationSynchronized(animation, DIRECTION_SWITCH_BLEND_TIME);
        // Give the synchronized blend a couple ticks to register before the EF "not present"
        // reassert path force-restarts the clip and destroys the transition.
        data.locomotionReplayCooldown = Math.max(data.locomotionReplayCooldown, 2);
        data.lastAnimKey = animation.toString();
        if (DEBUG_PROBES) {
            TijonsEpicAscentMod.LOGGER.info("[epicascent:probe] anim_blend_switch={} t={}",
                data.lastAnimKey,
                String.format(java.util.Locale.ROOT, "%.3f", DIRECTION_SWITCH_BLEND_TIME));
        }
    }

    private static void playAnim(ClimbData data, PlayerPatch<?> patch, AssetAccessor<? extends StaticAnimation> animation) {
        playAnim(data, patch, animation, 0.05F);
    }

    private static void playAnim(ClimbData data, PlayerPatch<?> patch, AssetAccessor<? extends StaticAnimation> animation, float transitionOrStartTime) {
        if (patch == null || animation == null) {
            return;
        }

        String key = animation.toString();
        if (key.equals(data.lastAnimKey)) {
            return;
        }

        patch.playAnimationSynchronized(animation, transitionOrStartTime);
        data.lastAnimKey = key;
        if (DEBUG_PROBES) {
            TijonsEpicAscentMod.LOGGER.info("[epicascent:probe] anim={} t={}", key, String.format(java.util.Locale.ROOT, "%.3f", transitionOrStartTime));
        }
    }

    private static void playAnimForce(ClimbData data, PlayerPatch<?> patch, AssetAccessor<? extends StaticAnimation> animation, float transitionOrStartTime) {
        if (patch == null || animation == null) {
            return;
        }

        patch.playAnimationSynchronized(animation, transitionOrStartTime);
        data.lastAnimKey = animation.toString();
        if (DEBUG_PROBES) {
            TijonsEpicAscentMod.LOGGER.info("[epicascent:probe] anim_force={} t={}", data.lastAnimKey, String.format(java.util.Locale.ROOT, "%.3f", transitionOrStartTime));
        }
    }

    private static boolean hasStamina(PlayerPatch<?> patch, float amount) {
        return patch == null || patch.getStamina() >= amount;
    }

    private static boolean consumeStamina(PlayerPatch<?> patch, float amount) {
        if (patch == null) {
            return true;
        }

        float current = patch.getStamina();
        if (current < amount) {
            patch.setStamina(0.0F);
            return false;
        }

        patch.setStamina(current - amount);
        return true;
    }

    private static int getAnimationTicks(AssetAccessor<? extends StaticAnimation> animation, int fallback, int extraTicks) {
        if (animation == null) {
            return fallback;
        }

        float total = animation.get().getTotalTime();
        if (total <= 0.001F) {
            return fallback;
        }

        return Math.max(1, Mth.ceil(total * 20.0F) + Math.max(0, extraTicks));
    }

    private static int getAnimationTicksClamped(AssetAccessor<? extends StaticAnimation> animation, int fallback, int min, int max, int extraTicks) {
        return Mth.clamp(getAnimationTicks(animation, fallback, extraTicks), min, max);
    }

    private static boolean isActionAnimationActive(PlayerPatch<?> patch, AssetAccessor<? extends StaticAnimation> animation) {
        if (patch == null || animation == null) {
            return false;
        }
        return patch.getAnimator().getPlayer(animation).map(player -> !player.isEnd()).orElse(false);
    }

    private static boolean canAcceptActionInput(ClimbData data) {
        if (data == null || data.state != ClimbState.CLIMBING) {
            return false;
        }
        return data.mountTicks <= 0
            && data.dismountTicks <= 0
            && data.ledgeDropTicks <= 0
            && data.topOutTicks <= 0
            && !data.dropClipActive
            && data.dropActionTicks <= 0
            && data.leapActionTicks <= 0
            && data.leapEndCorrectionTicks <= 0
            && data.jumpSlipActionTicks <= 0
            && data.rainSlipActionTicks <= 0;
    }

    private static void clearBufferedActions(ClimbData data) {
        data.leapRequested = false;
        data.leapBufferTicks = 0;
        clearDropRequest(data);
    }

    private static void clearDropRequest(ClimbData data) {
        data.dropRequested = false;
        data.dropBufferTicks = 0;
        data.dropRequestInputY = 0.0F;
        data.dropRequestShiftDown = false;
        data.dropRequestServerTick = 0;
    }

    private static void detach(ServerPlayer player, ClimbData data, PlayerPatch<?> patch, boolean hardDrop) {
        if (data.state == ClimbState.NONE) {
            return;
        }

        boolean wasActiveClimb = data.state == ClimbState.CLIMBING
            || data.state == ClimbState.MOUNTING
            || data.state == ClimbState.LEDGE_DROPPING
            || data.state == ClimbState.TOPPING_OUT;
        if (wasActiveClimb && !hardDrop) {
            transitionState(player, data, ClimbState.DISMOUNTING, "detach_soft");
            data.dismountTicks = getAnimationTicksClamped(EpicAscentAnimations.WALL_DISMOUNT, DISMOUNT_TICKS_FALLBACK, DISMOUNT_TICKS_MIN, DISMOUNT_TICKS_MAX, 1);
            data.leapRequested = false;
            data.leapBufferTicks = 0;
            clearDropRequest(data);
            clearActionRootTracking(data);
            data.slideTicks = 0;
            data.dropActionTicks = 0;
            data.dropClipActive = false;
            data.dropStartBaseY = 0.0D;
            data.dropObservedRootY = Double.NaN;
            data.dropStartRootLocalY = Double.NaN;
            data.dropLastRootDeltaY = Double.NaN;
            data.dropVisualRootOffsetY = Double.NaN;
            data.dropEndNotBeforeTick = 0;
            data.leapActionTicks = 0;
            data.leapClipActive = false;
            data.leapStartBaseY = 0.0D;
            data.leapObservedRootY = Double.NaN;
            data.leapEndCorrectionTicks = 0;
            data.leapEndCorrectionStep = 0.0D;
            data.leapEndCorrectionRemaining = 0.0D;
            data.leapRootCaptureActive = false;
            data.ledgeDropTicks = 0;
            data.ledgeDropTotalTicks = 0;
            data.topOutTicks = 0;
            data.topOutTotalTicks = 0;
            data.actionAnimReplayCooldown = 0;
            data.climbTicks = 0;
            data.mountTicks = 0;
            data.mountFailTicks = 0;
            data.mountReassertCount = 0;
            data.mountAnimMissingTicks = 0;
            data.lostWallTicks = 0;
            data.mountTotalTicks = 0;
            data.mountStartPos = Vec3.ZERO;
            data.ledgeDropStartPos = Vec3.ZERO;
            data.ledgeDropTargetBase = Vec3.ZERO;
            data.topOutStartPos = Vec3.ZERO;
            data.topOutTargetPos = Vec3.ZERO;
            data.wallSwitchMissTicks = 0;
            data.wallSwitchConfirmTicks = 0;
            data.candidateWallNormal = Vec3.ZERO;
            data.idleInputTicks = 0;
            data.idleReplayCooldown = 0;
            data.locomotionReplayCooldown = 0;
            data.locomotionPhase = 0.0F;
            data.lastInputX = 0.0D;
            data.lastInputY = 0.0D;
            data.inputGraceTicks = 0;
            data.smoothInputX = 0.0D;
            data.smoothInputY = 0.0D;
            data.animInputX = 0.0D;
            data.animInputY = 0.0D;
            data.analogSpeedScale = 1.0D;
            data.activeDirX = 0;
            data.activeDirY = 0;
            data.pendingDirX = 0;
            data.pendingDirY = 0;
            data.pendingDirConfirmTicks = 0;
            data.directionSwitchHoldTicks = 0;
            data.hasBeenOffGroundSinceMount = false;
            data.latchBaseY = 0.0D;
            data.climbedUpSinceLatch = false;
            data.groundDetachGraceTicks = 0;
            data.latchIntentTicks = 0;
            data.approachIntentTicks = 0;
            data.intentWallNormal = Vec3.ZERO;
            data.moveInputHeld = false;
            data.activeLocomotionKey = "";
            data.loopCarryPending = false;
            data.loopCarryUp = 0.0D;
            data.loopCarrySide = 0.0D;
            data.dropGroundDetachArmTicks = 0;
            data.floorContactTicks = 0;
            data.slipCooldownTicks = 0;
            data.cornerTransferCooldownTicks = 0;
            data.lastLedgeProbeResult = "dismount";
            data.lastLedgePreFloorY = -1.0E9D;
            data.lastLedgeNearFloorY = -1.0E9D;
            data.lastLedgeFarFloorY = -1.0E9D;
            data.lastSlipChance = 0.0D;
            data.lastSlipRaining = false;
            data.lastSlipSurface = false;
            data.lastSlipStamina = 0.0F;
            data.dismountHoldPos = forcePinnedToWall(player, player.position(), data.wallNormal);
            data.lockedClimbPos = data.dismountHoldPos;
            player.setPos(data.dismountHoldPos.x, data.dismountHoldPos.y, data.dismountHoldPos.z);
            alignToWall(player, data.wallNormal);
            player.setNoGravity(true);
            player.noPhysics = true;
            player.setDeltaMovement(Vec3.ZERO);
            player.hasImpulse = false;
            data.reLatchCooldown = 8;
            data.dismountReplayCooldown = 0;
            playAnimForce(data, patch, EpicAscentAnimations.WALL_DISMOUNT, 0.0F);
            probe(player, data, "state=DISMOUNTING ticks=" + data.dismountTicks);
            syncClient(player, data);
            return;
        }

        finishDetach(player, data, patch, hardDrop);
    }

    private static void finishDetach(ServerPlayer player, ClimbData data, PlayerPatch<?> patch, boolean hardDrop) {
        transitionState(player, data, ClimbState.NONE, "detach_finish");
        data.slideTicks = 0;
        data.dropActionTicks = 0;
        data.leapActionTicks = 0;
        data.leapClipActive = false;
        data.leapStartBaseY = 0.0D;
        data.leapObservedRootY = Double.NaN;
        data.leapEndCorrectionTicks = 0;
        data.leapEndCorrectionStep = 0.0D;
        data.leapEndCorrectionRemaining = 0.0D;
        data.leapRootCaptureActive = false;
        data.ledgeDropTicks = 0;
        data.ledgeDropTotalTicks = 0;
        data.topOutTicks = 0;
        data.topOutTotalTicks = 0;
        data.actionAnimReplayCooldown = 0;
        data.climbTicks = 0;
        data.wallNormal = Vec3.ZERO;
        data.leapRequested = false;
        data.leapBufferTicks = 0;
        clearDropRequest(data);
        clearActionRootTracking(data);
        data.dropClipActive = false;
        data.dropStartBaseY = 0.0D;
        data.dropObservedRootY = Double.NaN;
        data.dropStartRootLocalY = Double.NaN;
        data.dropLastRootDeltaY = Double.NaN;
        data.dropVisualRootOffsetY = Double.NaN;
        data.dropEndNotBeforeTick = 0;
        data.dismountTicks = 0;
        data.reLatchCooldown = hardDrop ? 10 : 6;
        data.mountTicks = 0;
        data.mountFailTicks = 0;
        data.mountReassertCount = 0;
        data.mountAnimMissingTicks = 0;
        data.mountTotalTicks = 0;
        data.mountStartPos = Vec3.ZERO;
        data.ledgeDropStartPos = Vec3.ZERO;
        data.ledgeDropTargetBase = Vec3.ZERO;
        data.topOutStartPos = Vec3.ZERO;
        data.topOutTargetPos = Vec3.ZERO;
        data.lostWallTicks = 0;
        data.wallSwitchMissTicks = 0;
        data.wallSwitchConfirmTicks = 0;
        data.candidateWallNormal = Vec3.ZERO;
        data.lastAnimKey = "";
        data.idleInputTicks = 0;
        data.idleReplayCooldown = 0;
        data.locomotionReplayCooldown = 0;
        data.locomotionPhase = 0.0F;
        data.lastInputX = 0.0D;
        data.lastInputY = 0.0D;
        data.inputGraceTicks = 0;
        data.smoothInputX = 0.0D;
        data.smoothInputY = 0.0D;
        data.animInputX = 0.0D;
        data.animInputY = 0.0D;
        data.analogSpeedScale = 1.0D;
        data.activeDirX = 0;
        data.activeDirY = 0;
        data.pendingDirX = 0;
        data.pendingDirY = 0;
        data.pendingDirConfirmTicks = 0;
        data.directionSwitchHoldTicks = 0;
        data.hasBeenOffGroundSinceMount = false;
        data.latchBaseY = 0.0D;
        data.climbedUpSinceLatch = false;
        data.groundDetachGraceTicks = 0;
        data.latchIntentTicks = 0;
        data.approachIntentTicks = 0;
        data.intentWallNormal = Vec3.ZERO;
        data.moveInputHeld = false;
        data.activeLocomotionKey = "";
        data.loopCarryPending = false;
        data.loopCarryUp = 0.0D;
        data.loopCarrySide = 0.0D;
        data.dropGroundDetachArmTicks = 0;
        data.floorContactTicks = 0;
        data.slipCooldownTicks = 0;
        data.cornerTransferCooldownTicks = 0;
        data.lastLedgeProbeResult = "none";
        data.lastLedgePreFloorY = -1.0E9D;
        data.lastLedgeNearFloorY = -1.0E9D;
        data.lastLedgeFarFloorY = -1.0E9D;
        data.lastSlipChance = 0.0D;
        data.lastSlipRaining = false;
        data.lastSlipSurface = false;
        data.lastSlipStamina = 0.0F;
        data.dismountHoldPos = Vec3.ZERO;
        data.lockedClimbPos = Vec3.ZERO;

        player.setNoGravity(false);
        player.noPhysics = false;

        if (patch != null && data.restoreVanillaMode) {
            patch.toVanillaMode(true);
        }
        data.restoreVanillaMode = false;
        probe(player, data, "detach hardDrop=" + hardDrop);
        syncClient(player, data);
    }

    private static void syncClient(ServerPlayer player, ClimbData data) {
        if (player.connection == null) {
            return;
        }

        boolean latched = data.state == ClimbState.MOUNTING
            || data.state == ClimbState.LEDGE_DROPPING
            || data.state == ClimbState.CLIMBING
            || data.state == ClimbState.TOPPING_OUT
            || data.state == ClimbState.DISMOUNTING
            || data.state == ClimbState.SLIDING
            || (data.state == ClimbState.FALLING && (data.leapActionTicks > 0 || data.leapClipActive || data.jumpSlipActionTicks > 0 || data.rainSlipActionTicks > 0));
        Vec3 wall = latched ? data.wallNormal : Vec3.ZERO;
        boolean dismounting = data.state == ClimbState.DISMOUNTING;
        boolean inputLocked = isUninterruptibleClipActive(data);
        boolean hardSnapAnchor = requiresHardAnchorSnap(data);
        Vec3 anchor;
        if (latched) {
            if (dismounting && data.dismountHoldPos.lengthSqr() >= 1.0E-6D) {
                anchor = data.dismountHoldPos;
            } else if (data.state == ClimbState.MOUNTING
                || data.state == ClimbState.LEDGE_DROPPING
                || data.state == ClimbState.TOPPING_OUT
                || data.leapActionTicks > 0
                || data.leapClipActive
                || data.leapEndCorrectionTicks > 0
                || data.dropClipActive
                || data.dropActionTicks > 0
                || data.jumpSlipActionTicks > 0
                || data.rainSlipActionTicks > 0) {
                // During transitional/action clips, mirror actual runtime position to avoid camera lag/snap.
                anchor = player.position();
            } else if (data.lockedClimbPos.lengthSqr() >= 1.0E-6D) {
                anchor = forcePinnedToWall(player, data.lockedClimbPos, wall);
            } else {
                anchor = player.position();
            }
        } else {
            anchor = Vec3.ZERO;
        }
        ModNet.CHANNEL.sendTo(
            new S2CClimbSyncPacket(latched, dismounting, inputLocked, hardSnapAnchor, wall, anchor),
            player.connection.connection,
            net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT
        );
    }

    private static boolean isUninterruptibleClipActive(ClimbData data) {
        if (data == null) {
            return false;
        }
        return data.state == ClimbState.MOUNTING
            || data.state == ClimbState.LEDGE_DROPPING
            || data.state == ClimbState.TOPPING_OUT
            || data.state == ClimbState.DISMOUNTING
            || data.dropClipActive
            || data.dropActionTicks > 0
            || data.leapActionTicks > 0
            || data.leapClipActive
            || data.leapEndCorrectionTicks > 0
            || data.jumpSlipActionTicks > 0
            || data.rainSlipActionTicks > 0
            || (data.state == ClimbState.FALLING && (data.leapActionTicks > 0 || data.leapClipActive));
    }

    private static void transitionState(ServerPlayer player, ClimbData data, ClimbState to, String reason) {
        if (data == null || to == null) {
            return;
        }
        ClimbState from = data.state;
        if (from == to) {
            return;
        }
        if (!isTransitionAllowed(from, to)) {
            if (DEBUG_PROBES && player != null) {
                probe(player, data, "fsm_block " + from + " -> " + to + " reason=" + reason);
            }
            return;
        }
        data.state = to;
        if (DEBUG_PROBES && player != null) {
            probe(player, data, "fsm " + from + " -> " + to + " reason=" + reason);
        }
    }

    private static boolean isTransitionAllowed(ClimbState from, ClimbState to) {
        if (from == null || to == null) {
            return false;
        }
        return switch (from) {
            case NONE -> to == ClimbState.MOUNTING || to == ClimbState.CLIMBING || to == ClimbState.LEDGE_DROPPING || to == ClimbState.NONE;
            case MOUNTING -> to == ClimbState.CLIMBING || to == ClimbState.NONE;
            case LEDGE_DROPPING -> to == ClimbState.CLIMBING || to == ClimbState.NONE;
            case CLIMBING -> to == ClimbState.TOPPING_OUT || to == ClimbState.DISMOUNTING || to == ClimbState.SLIDING || to == ClimbState.NONE;
            case TOPPING_OUT -> to == ClimbState.NONE;
            case DISMOUNTING -> to == ClimbState.NONE;
            case SLIDING -> to == ClimbState.FALLING || to == ClimbState.NONE;
            case FALLING -> to == ClimbState.NONE;
        };
    }

    private static boolean requiresHardAnchorSnap(ClimbData data) {
        if (data == null) {
            return false;
        }
        // Reserve hard snaps for state transitions that must stay frame-locked.
        // In-motion clips like leap/drop/slip should camera-follow smoothly.
        return data.state == ClimbState.MOUNTING
            || data.state == ClimbState.LEDGE_DROPPING
            || data.state == ClimbState.TOPPING_OUT
            || data.state == ClimbState.DISMOUNTING;
    }

    private static void probeMovement(ServerPlayer player, ClimbData data, double inputX, double inputY, Vec3 wallNormal, Vec3 motion) {
        if (!DEBUG_PROBES) {
            return;
        }

        String signature = "state=" + data.state
            + " in(" + fmt(inputX) + "," + fmt(inputY) + ")"
            + " crouch=" + player.isCrouching()
            + " wall=" + fmtVec(wallNormal)
            + " motion=" + fmtVec(motion);

        if (!signature.equals(data.lastProbeSignature)) {
            data.lastProbeSignature = signature;
            TijonsEpicAscentMod.LOGGER.info("[epicascent:probe] {} {}", player.getGameProfile().getName(), signature);
        }
    }

    private static void probeTelemetry(
        ServerPlayer player,
        ClimbData data,
        PlayerPatch<?> patch,
        Vec3 wallNormal,
        DirectionalAnim directional,
        Vec3 motion
    ) {
        if (!DEBUG_PROBES || player == null || data == null || player.tickCount % 2 != 0) {
            return;
        }
        Vec3 base = data.lockedClimbPos.lengthSqr() >= 1.0E-6D ? data.lockedClimbPos : player.position();
        Vec3 anchor = forcePinnedToWall(player, base, wallNormal);
        double anchorErr = player.position().distanceTo(anchor);
        Vec3 intent = getMoveIntentFromInput(player, EpicFightCapabilities.getEntityPatch(player, PlayerPatch.class));
        double stamina = patch != null ? patch.getStamina() : -1.0D;
        String clip = data.lastAnimKey == null || data.lastAnimKey.isBlank() ? "none" : data.lastAnimKey;
        TijonsEpicAscentMod.LOGGER.info(
            "[epicascent:telemetry] tick={} state={} anchorErr={} wall={} intent={} clip={} stamina={} ledge={} ledgeFloors=({},{},{}) slip=({},{},{},{}) move={}",
            player.tickCount,
            data.state,
            fmt(anchorErr),
            fmtVec(wallNormal),
            fmtVec(intent),
            clip,
            fmt(stamina),
            data.lastLedgeProbeResult,
            fmt(data.lastLedgePreFloorY),
            fmt(data.lastLedgeNearFloorY),
            fmt(data.lastLedgeFarFloorY),
            fmt(data.lastSlipChance),
            data.lastSlipRaining,
            data.lastSlipSurface,
            fmt(data.lastSlipStamina),
            fmtVec(motion)
        );
    }

    private static void probeInputSources(ServerPlayer player, ClimbData data, PlayerPatch<?> patch, double resolvedX, double resolvedY) {
        ClientInput input = CLIENT_INPUTS.get(player.getUUID());
        double packetX = 0.0D;
        double packetY = 0.0D;
        int packetTtl = -1;
        if (input != null) {
            packetX = input.x;
            packetY = input.y;
            packetTtl = input.expiresAtTick - player.tickCount;
        }

        double patchX = patch != null ? patch.dx : 0.0D;
        double patchY = patch != null ? patch.dz : 0.0D;
        double vanillaX = player.xxa;
        double vanillaY = player.zza;

        TijonsEpicAscentMod.LOGGER.info("[epicascent:probe] {} input_sources resolved=({}, {}) packet=({}, {}) ttl={} patch=({}, {}) vanilla=({}, {})",
            player.getGameProfile().getName(),
            fmt(resolvedX), fmt(resolvedY),
            fmt(packetX), fmt(packetY),
            packetTtl,
            fmt(patchX), fmt(patchY),
            fmt(vanillaX), fmt(vanillaY));
    }

    private static void probe(Player player, ClimbData data, String message) {
        if (!DEBUG_PROBES) {
            return;
        }

        String line = "[epicascent:probe] " + player.getGameProfile().getName() + " " + message;
        if (!line.equals(data.lastProbeSignature)) {
            data.lastProbeSignature = line;
            TijonsEpicAscentMod.LOGGER.info(line);
        }
    }

    private static String fmtVec(Vec3 vec) {
        if (vec == null) {
            return "null";
        }
        return "(" + fmt(vec.x) + "," + fmt(vec.y) + "," + fmt(vec.z) + ")";
    }

    private static String fmt(double value) {
        return String.format(java.util.Locale.ROOT, "%.2f", value);
    }

    private static final class ClimbData {
        private ClimbState state = ClimbState.NONE;
        private Vec3 wallNormal = Vec3.ZERO;
        private int slideTicks;
        private int climbTicks;
        private int reLatchCooldown;
        private int mountTicks;
        private int mountTotalTicks;
        private int dismountTicks;
        private int mountFailTicks;
        private int mountReplayCooldown;
        private int mountReassertCount;
        private int mountAnimMissingTicks;
        private int dismountReplayCooldown;
        private int lostWallTicks;
        private int wallSwitchMissTicks;
        private int wallSwitchConfirmTicks;
        private int idleInputTicks;
        private int inputGraceTicks;
        private boolean leapRequested;
        private boolean dropRequested;
        private int leapBufferTicks;
        private int dropBufferTicks;
        private float dropRequestInputY;
        private boolean dropRequestShiftDown;
        private int dropRequestServerTick;
        private boolean restoreVanillaMode;
        private String lastAnimKey = "";
        private String lastProbeSignature = "";
        private float locomotionPhase;
        private Vec3 candidateWallNormal = Vec3.ZERO;
        private double lastInputX;
        private double lastInputY;
        private double smoothInputX;
        private double smoothInputY;
        private double animInputX;
        private double animInputY;
        private double analogSpeedScale = 1.0D;
        private int activeDirX;
        private int activeDirY;
        private int pendingDirX;
        private int pendingDirY;
        private int pendingDirConfirmTicks;
        private int directionSwitchHoldTicks;
        private int idleReplayCooldown;
        private int locomotionReplayCooldown;
        private boolean hasBeenOffGroundSinceMount;
        private double latchBaseY;
        private boolean climbedUpSinceLatch;
        private int groundDetachGraceTicks;
        private int latchIntentTicks;
        private int approachIntentTicks;
        private int jumpLatchTicks;
        private int dropActionTicks;
        private boolean dropClipActive;
        private int dropEndNotBeforeTick;
        private double dropStartBaseY;
        private double dropObservedRootY = Double.NaN;
        private double dropStartRootLocalY = Double.NaN;
        private double dropLastRootDeltaY = Double.NaN;
        private double dropVisualRootOffsetY = Double.NaN;
        private int leapActionTicks;
        private int leapEndNotBeforeTick;
        private boolean leapClipActive;
        private double leapStartBaseY;
        private double leapObservedRootY = Double.NaN;
        private int leapEndCorrectionTicks;
        private double leapEndCorrectionStep;
        private double leapEndCorrectionRemaining;
        private boolean leapRootCaptureActive;
        private double leapRootStartLocalX;
        private double leapRootStartLocalY;
        private double leapRootStartLocalZ;
        private double leapRootStartWorldX;
        private double leapRootStartWorldY;
        private double leapRootStartWorldZ;
        private int jumpSlipActionTicks;
        private int rainSlipActionTicks;
        private double jumpSlipStartRootLocalY = Double.NaN;
        private double jumpSlipAlignOffsetY = Double.NaN;
        private int ledgeDropTicks;
        private int ledgeDropTotalTicks;
        private int topOutTicks;
        private int topOutTotalTicks;
        private int actionAnimReplayCooldown;
        private Vec3 intentWallNormal = Vec3.ZERO;
        private Vec3 mountStartPos = Vec3.ZERO;
        private Vec3 dismountHoldPos = Vec3.ZERO;
        private Vec3 lockedClimbPos = Vec3.ZERO;
        private Vec3 ledgeDropStartPos = Vec3.ZERO;
        private Vec3 ledgeDropTargetBase = Vec3.ZERO;
        private Vec3 topOutStartPos = Vec3.ZERO;
        private Vec3 topOutTargetPos = Vec3.ZERO;
        private boolean moveInputHeld;
        private String activeLocomotionKey = "";
        private boolean loopCarryPending;
        private double loopCarryUp;
        private double loopCarrySide;
        private int dropGroundDetachArmTicks;
        private int floorContactTicks;
        private int slipCooldownTicks;
        private int cornerTransferCooldownTicks;
        private String lastLedgeProbeResult = "none";
        private double lastLedgePreFloorY = -1.0E9D;
        private double lastLedgeNearFloorY = -1.0E9D;
        private double lastLedgeFarFloorY = -1.0E9D;
        private double lastSlipChance;
        private boolean lastSlipRaining;
        private boolean lastSlipSurface;
        private float lastSlipStamina;
        private boolean actionRootTrackActive;
        private String actionRootTrackClip = "";
        private double actionRootStartBaseY;
        private double actionRootStartLocalY = Double.NaN;
        private double actionRootObservedLocalY = Double.NaN;
    }

    private record DirectionalAnim(AssetAccessor<? extends StaticAnimation> animation, int dirX, int dirY) {
    }

    private enum SlipTrigger {
        NONE,
        RAIN,
        DRY
    }

    private static final class ClientInput {
        private float x;
        private float y;
        private int expiresAtTick;
    }
}
