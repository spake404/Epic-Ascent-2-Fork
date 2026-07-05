package com.tijon.epicascent.climb2;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.compat.EpicAscentAnimations;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.common.AnimatorControlPacket;
import yesman.epicfight.network.server.SPAnimatorControl;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

public final class ClimbActionRuntime {
    private static final int MOUNT_TICKS_FALLBACK = 28;
    private static final int ACTION_TIMEOUT_TICKS = 80;
    private static final int STEP_MOVE_EVENT_TICKS = Math.max(1, Mth.ceil(EpicAscentAnimations.STEP_MOVE_EVENT_TIME * 20.0F));
    private static final int STEP_ACTION_TICKS = 18;

    private ClimbActionRuntime() {
    }

    public static void start(ServerPlayer player, ClimbSession session, ClimbActionType action) {
        session.beginAction(action, player.tickCount);
        session.clearInput();
        lockModelYaw(player, session, action, true);

        if (action.takesOverVelocity() || action.isStepMove()) {
            ClimbMovementDriver.applyVelocity(player, Vec3.ZERO);
        }

        if (action == ClimbActionType.LEDGE_CLIMB_UP || action.isStepMove()) {
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
        } else if (!action.returnsToWall()) {
            player.setNoGravity(false);
            ClimbMovementDriver.applyVelocity(player, Vec3.ZERO);
        }

        if (action.isStepMove()) {
            ClimbSystem.debugStep(player, "action start action={} tick={} pos={} wallNormal={} anchor={}",
                action,
                player.tickCount,
                player.position(),
                session.wallNormal,
                session.anchorPos
            );
        }

        playAnimation(player, action);
    }

    public static void tick(ServerPlayer player, ClimbSession session) {
        if (!session.action.isActive()) {
            ClimbSystem.reset(player, session);
            return;
        }

        if (session.action.type == ClimbActionType.WALL_MOUNT) {
            ClimbMovementDriver.applyMountCorrection(player, session);
            if (session.stateTicks + 1 >= mountTicks()) {
                finish(player, session, false);
                return;
            }
        }

        if (session.action.type.isStepMove() && !session.action.stepMoved
            && player.tickCount - session.action.startedTick >= STEP_MOVE_EVENT_TICKS) {
            ClimbSystem.debugStep(player, "fallback step event action={} age={} tick={} pos={} wallNormal={} anchor={}",
                session.action.type,
                player.tickCount - session.action.startedTick,
                player.tickCount,
                player.position(),
                session.wallNormal,
                session.anchorPos
            );
            ClimbSystem.onStepMove(player, session.action.type);
        }
        if (session.action.type.isStepMove() && player.tickCount - session.action.startedTick >= STEP_ACTION_TICKS) {
            ClimbSystem.debugStep(player, "step action finish action={} age={} moved={} pos={} wallNormal={} anchor={}",
                session.action.type,
                player.tickCount - session.action.startedTick,
                session.action.stepMoved,
                player.position(),
                session.wallNormal,
                session.anchorPos
            );
            finish(player, session, false);
            return;
        }

        if (ClimbDebug.ENABLED && session.action.type == ClimbActionType.LEAP_UP) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:climb2] leap runtime tick player={} stateTicks={} age={} delta={} mode={} state={} action={}",
                player.getGameProfile().getName(),
                session.stateTicks,
                player.tickCount - session.action.startedTick,
                player.getDeltaMovement(),
                session.mode,
                session.state,
                session.action.type
            );
        }

        if (player.tickCount - session.action.startedTick > ACTION_TIMEOUT_TICKS) {
            finish(player, session, true);
        }
    }

    public static void onAnimationBegin(ServerPlayer player, ClimbSession session, ClimbActionType action) {
        if (!matches(session, action)) {
            return;
        }

        session.action.startedTick = player.tickCount;
        lockModelYaw(player, session, action, false);
        if (action == ClimbActionType.LEAP_UP
            || action == ClimbActionType.WALL_MOUNT
            || action == ClimbActionType.LEDGE_CLIMB_UP
            || action.isStepMove()) {
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
        }

        if (action.isStepMove()) {
            ClimbSystem.debugStep(player, "animation begin action={} tick={} pos={} wallNormal={} anchor={}",
                action,
                player.tickCount,
                player.position(),
                session.wallNormal,
                session.anchorPos
            );
        }

        if (ClimbDebug.ENABLED && action == ClimbActionType.LEAP_UP) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:climb2] leap begin player={} pos={} delta={} wallNormal={} anchor={} normalOffset={} actionWallNormal={} actionAnchor={} actionNormalOffset={}",
                player.getGameProfile().getName(),
                player.position(),
                player.getDeltaMovement(),
                session.wallNormal,
                session.anchorPos,
                normalOffset(player.position(), session.anchorPos, session.wallNormal),
                session.action.wallNormal,
                session.action.anchorPos,
                normalOffset(player.position(), session.action.anchorPos, session.action.wallNormal)
            );
        }
    }

    public static void onAnimationTick(ServerPlayer player, ClimbSession session, ClimbActionType action, float prevElapsed, float elapsed) {
        if (!matches(session, action)) {
            return;
        }

        if (shouldLockModelYaw(action)) {
            lockModelYaw(player, session, action, false);
            return;
        }

        if (action == ClimbActionType.LEDGE_CLIMB_UP) {
            return;
        }

    }

    public static void onLeapMovementEvent(
        ServerPlayer player,
        ClimbSession session,
        float prevElapsed,
        float elapsed,
        float moveStart,
        float moveEnd,
        float startSpeed,
        float endSpeed,
        float wallStickSpeed
    ) {
        if (!matches(session, ClimbActionType.LEAP_UP)) {
            if (ClimbDebug.ENABLED) {
                TijonsEpicAscentMod.LOGGER.debug(
                    "[epicascent:climb2] leap event ignored: session mismatch player={} mode={} state={} action={}",
                    player.getGameProfile().getName(),
                    session.mode,
                    session.state,
                    session.action.type
                );
            }
            return;
        }

        WallContact contact = WallTransitionSolver.resolveStableContact(player, session);
        if (contact == null) {
            if (ClimbDebug.ENABLED) {
                TijonsEpicAscentMod.LOGGER.debug(
                    "[epicascent:climb2] leap event ignored: no wall contact player={} pos={} wallNormal={} anchor={}",
                    player.getGameProfile().getName(),
                    player.position(),
                    session.wallNormal,
                    session.anchorPos
                );
            }
            return;
        }

        session.wallNormal = contact.wallNormal();
        session.anchorPos = contact.anchorPos();
        player.setNoGravity(true);
        player.fallDistance = 0.0F;
        ClimbSystem.faceWall(player, contact.wallNormal());
        Vec3 velocity = leapVelocity(
            session,
            player.position(),
            contact.wallNormal(),
            contact.anchorPos(),
            prevElapsed,
            elapsed,
            moveStart,
            moveEnd,
            startSpeed,
            endSpeed,
            wallStickSpeed
        );
        if (ClimbDebug.ENABLED) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:climb2] leap event apply player={} prevElapsed={} elapsed={} window={}-{} speed={}->{} wallStick={} pos={} contactNormal={} anchor={} normalOffset={} actionAnchor={} actionNormalOffset={} velocity={} beforeDelta={}",
                player.getGameProfile().getName(),
                prevElapsed,
                elapsed,
                moveStart,
                moveEnd,
                startSpeed,
                endSpeed,
                wallStickSpeed,
                player.position(),
                contact.wallNormal(),
                contact.anchorPos(),
                normalOffset(player.position(), contact.anchorPos(), contact.wallNormal()),
                session.action.anchorPos,
                normalOffset(player.position(), session.action.anchorPos, session.action.wallNormal),
                velocity,
                player.getDeltaMovement()
            );
        }
        ClimbMovementDriver.applyVelocity(player, velocity);
        if (ClimbDebug.ENABLED) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:climb2] leap event applied player={} pos={} afterDelta={} contactNormal={} anchor={} normalOffset={}",
                player.getGameProfile().getName(),
                player.position(),
                player.getDeltaMovement(),
                contact.wallNormal(),
                contact.anchorPos(),
                normalOffset(player.position(), contact.anchorPos(), contact.wallNormal())
            );
        }
    }

    public static boolean onAnimationEnd(ServerPlayer player, ClimbSession session, ClimbActionType action) {
        if (!matches(session, action)) {
            return false;
        }

        finish(player, session, false);
        return true;
    }

    public static void finish(ServerPlayer player, ClimbSession session, boolean timeout) {
        ClimbActionType action = session.action.type;
        session.clearAction();

        if (action.returnsToWall() && !timeout) {
            session.beginWall(ClimbState.WALL_IDLE);
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
            return;
        }

        ClimbSystem.reset(player, session);
    }

    public static void releaseModelYaw(ServerPlayer player) {
        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
        if (patch != null) {
            patch.disableModelYRot(true);
        }
    }

    public static void onWallFacingTick(ServerPlayer player, Vec3 wallNormal) {
        setModelYaw(player, wallNormal, false);
    }

    private static boolean matches(ClimbSession session, ClimbActionType action) {
        return session.isActionMode() && session.action.type == action;
    }

    private static void lockModelYaw(ServerPlayer player, ClimbSession session, ClimbActionType action, boolean sendPacket) {
        if (!shouldLockModelYaw(action) || session.wallNormal.lengthSqr() < 1.0E-6D) {
            return;
        }

        setModelYaw(player, session.wallNormal, sendPacket);
    }

    private static void setModelYaw(ServerPlayer player, Vec3 wallNormal, boolean sendPacket) {
        if (wallNormal == null || wallNormal.lengthSqr() < 1.0E-6D) {
            return;
        }

        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
        if (patch != null) {
            patch.setModelYRot(ClimbOrientation.modelYawFacingWall(wallNormal), sendPacket);
        }
    }

    private static boolean shouldLockModelYaw(ClimbActionType action) {
        return action == ClimbActionType.WALL_MOUNT || action == ClimbActionType.WALL_DISMOUNT;
    }

    private static Vec3 leapVelocity(
        ClimbSession session,
        Vec3 position,
        Vec3 wallNormal,
        Vec3 anchor,
        float prevElapsedSeconds,
        float elapsedSeconds,
        float moveStart,
        float moveEnd,
        float startSpeed,
        float endSpeed,
        float wallStickSpeed
    ) {
        Vec3 wallStick = wallNormal == null ? Vec3.ZERO : wallNormal.scale(-wallStickSpeed);
        float frameStep = Math.max(0.0F, elapsedSeconds - prevElapsedSeconds);
        float sampleElapsed = Math.min(elapsedSeconds + frameStep, moveEnd);
        double duration = Math.max(0.001D, moveEnd - moveStart);
        double t = Mth.clamp((sampleElapsed - moveStart) / duration, 0.0D, 1.0D);
        double speedFactor = switch (session.leapCurveMode) {
            case EASE_OUT_CUBIC -> 1.0D - easeOutCubic(t);
            case QUADRATIC_DECAY -> {
                double remaining = 1.0D - t;
                yield remaining * remaining;
            }
        };
        double verticalSpeed = Mth.lerp(speedFactor, endSpeed, startSpeed);
        return new Vec3(0.0D, verticalSpeed, 0.0D)
            .add(wallStick);
    }

    public static void applyLeapWallDistanceOnBegin(ServerPlayer player, ClimbSession session) {
        if (!matches(session, ClimbActionType.LEAP_UP)) {
            return;
        }

        WallContact contact = WallTransitionSolver.resolveStableContact(player, session);
        if (contact == null) {
            return;
        }

        session.wallNormal = contact.wallNormal();
        session.anchorPos = contact.anchorPos();
        player.setNoGravity(true);
        player.fallDistance = 0.0F;
        ClimbSystem.faceWall(player, contact.wallNormal());

        Vec3 correction = normalDistanceCorrection(player.position(), contact.anchorPos(), contact.wallNormal());
        Vec3 before = player.getDeltaMovement();
        ClimbMovementDriver.applyVelocity(player, new Vec3(0.0D, before.y, 0.0D).add(correction));

        if (ClimbDebug.ENABLED) {
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:climb2] leap begin wall distance player={} pos={} contactNormal={} anchor={} normalOffset={} correction={} beforeDelta={} afterDelta={}",
                player.getGameProfile().getName(),
                player.position(),
                contact.wallNormal(),
                contact.anchorPos(),
                normalOffset(player.position(), contact.anchorPos(), contact.wallNormal()),
                correction,
                before,
                player.getDeltaMovement()
            );
        }
    }

    private static double normalOffset(Vec3 position, Vec3 anchor, Vec3 wallNormal) {
        Vec3 normal = ClimbOrientation.normalizeHorizontal(wallNormal);
        if (position == null || anchor == null || normal.lengthSqr() < 1.0E-6D || anchor.lengthSqr() < 1.0E-6D) {
            return 0.0D;
        }

        return anchor.subtract(position).dot(normal);
    }

    private static Vec3 normalDistanceCorrection(Vec3 position, Vec3 anchor, Vec3 wallNormal) {
        Vec3 normal = ClimbOrientation.normalizeHorizontal(wallNormal);
        if (position == null || anchor == null || normal.lengthSqr() < 1.0E-6D || anchor.lengthSqr() < 1.0E-6D) {
            return Vec3.ZERO;
        }

        double correction = Mth.clamp(
            anchor.subtract(position).dot(normal),
            -ClimbMovementProfile.WALL_CORRECTION_LIMIT,
            ClimbMovementProfile.WALL_CORRECTION_LIMIT
        );
        return normal.scale(correction);
    }

    private static double easeOutCubic(double t) {
        double remaining = 1.0D - t;
        return 1.0D - remaining * remaining * remaining;
    }

    private static void playAnimation(ServerPlayer player, ClimbActionType action) {
        AssetAccessor<? extends StaticAnimation> animation = action.animation();
        if (animation == null) {
            return;
        }

        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
        if (patch == null) {
            return;
        }

        patch.playAnimationSynchronized(animation, 0.0F);
        EpicFightNetworkManager.sendToPlayer(
            new SPAnimatorControl(AnimatorControlPacket.Action.PLAY, animation, player.getId(), 0.0F, false),
            player
        );
    }

    private static int mountTicks() {
        return getAnimationTicks(
            EpicAscentAnimations.WALL_MOUNT,
            MOUNT_TICKS_FALLBACK,
            EpicAscentAnimations.WALL_MOUNT_PLAY_SPEED
        );
    }

    private static int getAnimationTicks(
        AssetAccessor<? extends StaticAnimation> animation,
        int fallback,
        float playSpeed
    ) {
        if (animation == null) {
            return fallback;
        }

        float totalTime = animation.get().getTotalTime();
        if (totalTime <= 0.001F) {
            return fallback;
        }

        float effectiveSpeed = Math.max(0.001F, playSpeed);
        return Math.max(1, Mth.ceil((totalTime / effectiveSpeed) * 20.0F));
    }
}
