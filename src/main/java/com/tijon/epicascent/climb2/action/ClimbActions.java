package com.tijon.epicascent.climb2.action;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.animation.EpicAscentAnimationConfig;
import com.tijon.epicascent.animation.EpicAscentAnimations;
import com.tijon.epicascent.climb2.*;
import com.tijon.epicascent.climb2.movement.ClimbMovementDriver;
import com.tijon.epicascent.climb2.movement.ClimbMovementProfile;
import com.tijon.epicascent.climb2.movement.LeapCurveMode;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import yesman.epicfight.api.animation.JointTransform;
import yesman.epicfight.api.animation.Keyframe;
import yesman.epicfight.api.animation.TransformSheet;
import yesman.epicfight.api.animation.property.AnimationProperty;
import yesman.epicfight.api.animation.property.AnimationProperty.ActionAnimationProperty;
import yesman.epicfight.api.animation.property.MoveCoordFunctions;
import yesman.epicfight.api.animation.types.ActionAnimation;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.utils.TimePairList;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

public final class ClimbActions {
    private ClimbActions() {
    }

    public static float staminaCost(ClimbActionType action) {
        if (action == null) {
            return 0.0F;
        }

        return switch (action) {
            case LEAP_UP -> LeapUp.staminaCost();
            case LEDGE_CLIMB_UP -> LedgeClimbUp.staminaCost();
            case STEP_UP, STEP_UP_LEFT, STEP_UP_RIGHT,
                STEP_DOWN, STEP_LEFT, STEP_RIGHT, STEP_DOWN_LEFT, STEP_DOWN_RIGHT -> StepMove.staminaCost(action);
            case LEDGE_DROP_DOWN -> LedgeDrop.staminaCost();
            case WALL_MOUNT -> WallMount.staminaCost();
            default -> 0.0F;
        };
    }

    public static final class WallMove {
        private static final float STAMINA_COST_PER_TICK = 0.05F;

        private WallMove() {
        }

        public static float staminaCostPerTick() {
            return STAMINA_COST_PER_TICK;
        }
    }

    public static final class LedgeClimbUp {
        private static final float STAMINA_COST = 2.0F;

        private LedgeClimbUp() {
        }

        public static float staminaCost() {
            return STAMINA_COST;
        }
    }

    public static final class LedgeDrop {
        private static final int HOLD_TICKS = 10;
        private static final int MISS_GRACE_TICKS = 5;
        private static final float STAMINA_COST = 0.0F;

        private LedgeDrop() {
        }

        public static ActionAnimation configureAnimation(ActionAnimation animation) {
            animation.addProperty(AnimationProperty.StaticAnimationProperty.NO_PHYSICS, true);
            return animation;
        }

        public static float staminaCost() {
            return STAMINA_COST;
        }

        public static boolean tickHold(ServerPlayer player, ClimbSession session) {
            if (session.ledgeDropPlayedForHold) {
                return true;
            }

            WallContact dropContact = LedgeDropDetector.findDropContact(player, session.inputX, session.inputY);
            if (dropContact == null) {
                if (session.ledgeDropContact != null
                    && session.ledgeDropHoldTicks > 0
                    && session.ledgeDropMissTicks < MISS_GRACE_TICKS) {
                    session.ledgeDropMissTicks++;
                    return true;
                }

                clearHold(session);
                return false;
            }

            session.ledgeDropHoldTicks++;
            session.ledgeDropContact = dropContact;
            session.ledgeDropMissTicks = 0;
            if (session.ledgeDropHoldTicks < HOLD_TICKS) {
                return true;
            }

            session.wallNormal = dropContact.wallNormal();
            session.anchorPos = dropContact.anchorPos();
            clearHold(session);
            orientToWall(player, dropContact.wallNormal());
            ClimbActionRuntime.start(player, session, ClimbActionType.LEDGE_DROP_DOWN);
            return true;
        }

        public static void finish(ServerPlayer player, ClimbSession session, ClimbState nextState) {
            WallContact contact = WallContactSolver.findForNormal(player, player.position(), session.wallNormal);
            if (contact == null) {
                contact = WallContactSolver.findBestContact(
                    player,
                    player.position(),
                    session.wallNormal,
                    0.0F,
                    0.0F
                );
            }
            if (contact == null) {
                ClimbSystem.reset(player, session);
                return;
            }

            session.wallNormal = contact.wallNormal();
            session.anchorPos = contact.anchorPos();
            session.beginWall(nextState);
            session.ledgeHangIdle = false;
            player.setOnGround(false);
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
            ClimbSystem.faceWall(player, contact.wallNormal());
        }

        private static float orientToWall(ServerPlayer player, Vec3 wallNormal) {
            if (wallNormal == null || wallNormal.lengthSqr() < 1.0E-6D) {
                return player.getYRot();
            }

            float yaw = ClimbOrientation.modelYawFacingWall(wallNormal);
            player.setYRot(yaw);
            player.yRotO = yaw;
            player.yBodyRot = yaw;
            player.yBodyRotO = yaw;
            player.setYHeadRot(yaw);
            player.yHeadRotO = yaw;

            ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
            if (patch != null) {
                patch.setModelYRot(yaw, true);
            }
            return yaw;
        }

        private static void clearHold(ClimbSession session) {
            session.ledgeDropHoldTicks = 0;
            session.ledgeDropContact = null;
            session.ledgeDropMissTicks = 0;
            session.ledgeDropPlayedForHold = false;
        }
    }

    public static final class WallMount {
        private static final double INPUT_DEADZONE = 0.25D;
        private static final double INPUT_DOT = 0.35D;
        private static final int TICKS_FALLBACK = 28;
        private static final float STAMINA_COST = 0.0F;

        private WallMount() {
        }

        public static boolean tryStart(ServerPlayer player, ClimbSession session) {
            WallContact contact = WallContactSolver.findMountContact(player);
            if (contact == null || !wantsMount(player, session, contact)) {
                return false;
            }

            session.beginWall(ClimbState.WALL_MOUNT);
            session.wallNormal = contact.wallNormal();
            session.mountStartPos = player.position();
            session.mountTargetPos = contact.anchorPos();
            session.anchorPos = session.mountTargetPos;
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
            applyCorrection(player, session);
            ClimbSystem.faceWall(player, contact.wallNormal());
            ClimbActionRuntime.start(player, session, ClimbActionType.WALL_MOUNT);
            return true;
        }

        public static float staminaCost() {
            return STAMINA_COST;
        }

        public static boolean tickAction(ServerPlayer player, ClimbSession session) {
            applyCorrection(player, session);
            if (session.stateTicks + 1 < ticks()) {
                return false;
            }

            ClimbActionRuntime.finish(player, session, false);
            return true;
        }

        public static void applyCorrection(ServerPlayer player, ClimbSession session) {
            ClimbMovementDriver.applyMountCorrection(player, session);
        }

        private static boolean wantsMount(ServerPlayer player, ClimbSession session, WallContact contact) {
            if (Math.abs(session.inputX) + Math.abs(session.inputY) < INPUT_DEADZONE) {
                return false;
            }

            Vec3 wanted = ClimbOrientation.inputWorldVector(player.getYRot(), session.inputX, session.inputY);
            Vec3 directionToWall = ClimbOrientation.directionVector(contact.directionToWall());
            return wanted.lengthSqr() > 1.0E-6D
                && directionToWall.lengthSqr() > 1.0E-6D
                && wanted.dot(directionToWall) > INPUT_DOT;
        }

        private static int ticks() {
            return animationTicks(
                EpicAscentAnimations.WALL_MOUNT,
                TICKS_FALLBACK,
                EpicAscentAnimationConfig.WALL_MOUNT_PLAY_SPEED
            );
        }
    }

    public static final class StepMove {
        private static final int MOVE_EVENT_TICKS = Math.max(1, Mth.ceil(EpicAscentAnimationConfig.STEP_MOVE_EVENT_TIME * 20.0F));
        private static final int ACTION_TICKS = 18;
        private static final float UP_STAMINA_COST = 0.5F;
        private static final float SIDE_OR_DOWN_STAMINA_COST = 0.2F;

        private StepMove() {
        }

        public static void onActionStart(ServerPlayer player, ClimbSession session, ClimbActionType action) {
            ClimbSystem.debugStep(player, "action start action={} tick={} pos={} wallNormal={} anchor={}",
                action,
                player.tickCount,
                player.position(),
                session.wallNormal,
                session.anchorPos
            );
        }

        public static float staminaCost(ClimbActionType action) {
            return switch (action) {
                case STEP_UP, STEP_UP_LEFT, STEP_UP_RIGHT -> UP_STAMINA_COST;
                case STEP_DOWN, STEP_LEFT, STEP_RIGHT, STEP_DOWN_LEFT, STEP_DOWN_RIGHT -> SIDE_OR_DOWN_STAMINA_COST;
                default -> 0.0F;
            };
        }

        public static void onAnimationBegin(ServerPlayer player, ClimbSession session, ClimbActionType action) {
            ClimbSystem.debugStep(player, "animation begin action={} tick={} pos={} wallNormal={} anchor={}",
                action,
                player.tickCount,
                player.position(),
                session.wallNormal,
                session.anchorPos
            );
        }

        public static boolean tickAction(ServerPlayer player, ClimbSession session) {
            if (!session.action.type.isStepMove()) {
                return false;
            }

            int age = player.tickCount - session.action.startedTick;
            if (!session.action.stepMoved && age >= MOVE_EVENT_TICKS) {
                ClimbSystem.debugStep(player, "fallback step event action={} age={} tick={} pos={} wallNormal={} anchor={}",
                    session.action.type,
                    age,
                    player.tickCount,
                    player.position(),
                    session.wallNormal,
                    session.anchorPos
                );
                onStepMove(player, session.action.type);
            }
            if (age < ACTION_TICKS) {
                return false;
            }

            ClimbSystem.debugStep(player, "step action finish action={} age={} moved={} pos={} wallNormal={} anchor={}",
                session.action.type,
                age,
                session.action.stepMoved,
                player.position(),
                session.wallNormal,
                session.anchorPos
            );
            ClimbActionRuntime.finish(player, session, false);
            return true;
        }

        public static void onStepMove(ServerPlayer player, ClimbActionType action) {
            if (player == null || action == null || !action.isStepMove()) {
                return;
            }

            ClimbSession session = ClimbRuntime.session(player);
            if (!session.isActionMode() || session.action.type != action) {
                ClimbSystem.debugStep(player, "step ignored mismatch eventAction={} mode={} state={} activeAction={} moved={}",
                    action,
                    session.mode,
                    session.state,
                    session.action.type,
                    session.action.stepMoved
                );
                return;
            }
            if (session.action.stepMoved) {
                ClimbSystem.debugStep(player, "step ignored duplicate action={} age={} pos={}",
                    action,
                    player.tickCount - session.action.startedTick,
                    player.position()
                );
                return;
            }

            session.action.stepMoved = true;
            if (!ClimbMovementDriver.applyStepMove(player, session, action)) {
                ClimbSystem.debugStep(player, "step failed action={} pos={} wallNormal={} anchor={}",
                    action,
                    player.position(),
                    session.wallNormal,
                    session.anchorPos
                );
                ClimbActionRuntime.finish(player, session, false);
            } else {
                ClimbSystem.debugStep(player, "step moved action={} pos={} wallNormal={} anchor={}",
                    action,
                    player.position(),
                    session.wallNormal,
                    session.anchorPos
                );
            }
        }

    }

    public static final class LeapUp {
        private static final float STAMINA_COST = 2.0F;
        private static final int WALL_PATH_SAMPLES = 64;
        private static final int WALL_PATH_REFINEMENT_STEPS = 6;
        private static final int ENTRY_PROGRESS_REFINEMENT_STEPS = 8;
        private static final double MATCHING_WALL_DOT = 0.95D;

        private LeapUp() {
        }

        public static float staminaCost() {
            return STAMINA_COST;
        }

        public static void configureAnimation(ActionAnimation animation) {
            animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.MOVE_VERTICAL, true);
            animation.addProperty(ActionAnimationProperty.MOVE_ON_LINK, false);
            animation.addProperty(ActionAnimationProperty.MOVE_TIME, TimePairList.create(0.0F, EpicAscentAnimationConfig.LEAP_UP_MOVE_END));
            animation.addProperty(ActionAnimationProperty.NO_GRAVITY_TIME, TimePairList.create(0.0F, EpicAscentAnimationConfig.LEAP_UP_MOVE_END));
            animation.addProperty(ActionAnimationProperty.COORD_SET_BEGIN, LeapUp::buildCoordOnBegin);
            animation.addProperty(ActionAnimationProperty.COORD_SET_TICK, null);
            animation.addProperty(ActionAnimationProperty.COORD_GET, MoveCoordFunctions.WORLD_COORD);
        }

        static void prepareServerPlan(ServerPlayer player, ClimbSession session) {
            Vec3 start = player.position();
            LeapCurveMode curveMode = session.leapCurveMode;
            WallContact contact = WallTransitionSolver.resolveStableContact(player, session);
            Vec3 wallNormal = session.wallNormal;
            Vec3 normalCorrection = Vec3.ZERO;

            if (contact != null) {
                session.wallNormal = contact.wallNormal();
                session.anchorPos = contact.anchorPos();
                session.action.wallNormal = contact.wallNormal();
                session.action.anchorPos = contact.anchorPos();
                wallNormal = contact.wallNormal();
                normalCorrection = normalDistanceCorrection(start, contact.anchorPos(), contact.wallNormal());
                player.setNoGravity(true);
                player.fallDistance = 0.0F;
                ClimbSystem.faceWall(player, contact.wallNormal());
            }

            float moveStart = EpicAscentAnimationConfig.LEAP_UP_MOVE_START;
            float moveEnd = EpicAscentAnimationConfig.LEAP_UP_MOVE_END;
            float duration = Math.max(0.001F, moveEnd - moveStart);
            Vec3 correctedStart = start.add(normalCorrection);
            LeapLimit leapLimit = findWallLimitedProgress(player, correctedStart, duration, curveMode, wallNormal);

            session.action.leapToLedge = leapLimit.ledgeReached();
            session.action.leapToLedgeTime = moveStart + duration * leapLimit.progress();
            session.action.leapTargetPos = correctedStart.add(
                displacementAt(leapLimit.progress(), duration, curveMode, wallNormal)
            );
            session.action.leapLedgeProbePos = correctedStart.add(
                displacementAt(leapLimit.ledgeProbeProgress(), duration, curveMode, wallNormal)
            );
        }

        static boolean prepareLedgeTransition(ServerPlayer player, ClimbSession session) {
            if (!session.action.leapToLedge || session.action.leapLedgeProbePos.lengthSqr() < 1.0E-6D) {
                return false;
            }

            Vec3 entryPos = session.action.leapTargetPos;
            Vec3 entryMovement = entryPos.subtract(player.position());
            if (!player.level().noCollision(player, player.getBoundingBox().move(entryMovement))) {
                return false;
            }

            WallContact contact = WallContactSolver.findForNormal(
                player,
                entryPos,
                session.action.wallNormal
            );
            if (contact == null || !LedgeDetector.canStartClimbUp(player, entryPos, contact)) {
                return false;
            }

            player.connection.teleport(entryPos.x, entryPos.y, entryPos.z, player.getYRot(), player.getXRot());
            player.setDeltaMovement(Vec3.ZERO);
            player.hurtMarked = true;
            session.wallNormal = contact.wallNormal();
            session.anchorPos = contact.anchorPos();
            return true;
        }

        static void onRuntimeTick(ServerPlayer player, ClimbSession session) {
            if (!ClimbDebug.ENABLED || session.action.type != ClimbActionType.LEAP_UP) {
                return;
            }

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

        static void onAnimationBegin(ServerPlayer player, ClimbSession session, ClimbActionType action) {
            if (!ClimbDebug.ENABLED || action != ClimbActionType.LEAP_UP) {
                return;
            }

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

        private static void buildCoordOnBegin(DynamicAnimation self, LivingEntityPatch<?> entitypatch, TransformSheet transformSheet) {
            transformSheet.readFrom(buildCoord(self, entitypatch));
        }

        private static TransformSheet buildCoord(DynamicAnimation self, LivingEntityPatch<?> entitypatch) {
            Vec3 start = entitypatch.getOriginal().position();
            Vec3 wallNormal = Vec3.ZERO;
            Vec3 normalCorrection = Vec3.ZERO;
            LeapCurveMode curveMode = LeapCurveMode.EASE_OUT_CUBIC;

            if (entitypatch.getOriginal() instanceof Player player) {
                WallContact contact = WallContactSolver.findBestContact(player, start, Vec3.ZERO, 0.0F, 0.0F);
                if (contact != null) {
                    wallNormal = contact.wallNormal();
                    normalCorrection = normalDistanceCorrection(start, contact.anchorPos(), contact.wallNormal());
                }
            }

            float moveStart = EpicAscentAnimationConfig.LEAP_UP_MOVE_START;
            float moveEnd = EpicAscentAnimationConfig.LEAP_UP_MOVE_END;
            float duration = Math.max(0.001F, moveEnd - moveStart);
            Vec3 correctedStart = start.add(normalCorrection);
            LeapLimit leapLimit = entitypatch.getOriginal() instanceof Player player
                ? findWallLimitedProgress(player, correctedStart, duration, curveMode, wallNormal)
                : LeapLimit.fullDistance();
            float wallLimitedProgress = leapLimit.progress();
            int steps = Math.max(2, Mth.ceil(duration * 20.0F));
            Keyframe[] keyframes = new Keyframe[steps + 2];
            keyframes[0] = keyframe(0.0F, correctedStart);
            keyframes[1] = keyframe(moveStart, correctedStart);

            for (int i = 1; i <= steps; i++) {
                float progress = i / (float) steps;
                float time = moveStart + duration * progress;
                Vec3 displacement = displacementAt(Math.min(progress, wallLimitedProgress), duration, curveMode, wallNormal);
                keyframes[i + 1] = keyframe(time, correctedStart.add(displacement));
            }

            if (ClimbDebug.ENABLED && entitypatch.getOriginal() instanceof ServerPlayer player) {
                TijonsEpicAscentMod.LOGGER.debug(
                    "[epicascent:climb2] leap coord built player={} start={} end={} curve={} wallNormal={} normalCorrection={} wallLimitedProgress={} keyframes={}",
                    player.getGameProfile().getName(),
                    start,
                    keyframes[keyframes.length - 1].transform().translation(),
                    curveMode,
                    wallNormal,
                    normalCorrection,
                    wallLimitedProgress,
                    keyframes.length
                );
            }

            return new TransformSheet(keyframes);
        }

        private static LeapLimit findWallLimitedProgress(
            Player player,
            Vec3 correctedStart,
            float duration,
            LeapCurveMode curveMode,
            Vec3 wallNormal
        ) {
            Vec3 normalizedWall = ClimbOrientation.normalizeHorizontal(wallNormal);
            if (normalizedWall.lengthSqr() < 1.0E-6D) {
                return LeapLimit.fullDistance();
            }

            float lastValid = 0.0F;
            for (int sample = 1; sample <= WALL_PATH_SAMPLES; sample++) {
                float progress = sample / (float) WALL_PATH_SAMPLES;
                Vec3 candidate = correctedStart.add(displacementAt(progress, duration, curveMode, normalizedWall));
                LeapPathState state = leapPathState(player, candidate, normalizedWall);
                if (state != LeapPathState.SUPPORTED) {
                    float refinedProgress = refineLastSupportedProgress(
                        player,
                        correctedStart,
                        duration,
                        curveMode,
                        normalizedWall,
                        lastValid,
                        progress
                    );
                    if (state == LeapPathState.LEDGE) {
                        WallContact ledgeContact = WallContactSolver.findForNormal(player, candidate, normalizedWall);
                        float entryProgress = findLedgeEntryProgress(
                            player,
                            correctedStart,
                            duration,
                            curveMode,
                            normalizedWall,
                            progress,
                            ledgeContact
                        );
                        if (entryProgress >= 0.0F) {
                            return new LeapLimit(entryProgress, true, entryProgress);
                        }
                    }
                    return new LeapLimit(refinedProgress, false, refinedProgress);
                }
                lastValid = progress;
            }

            return LeapLimit.fullDistance();
        }

        private static float findLedgeEntryProgress(
            Player player,
            Vec3 correctedStart,
            float duration,
            LeapCurveMode curveMode,
            Vec3 wallNormal,
            float detectedProgress,
            WallContact ledgeContact
        ) {
            if (ledgeContact == null) {
                return -1.0F;
            }

            double targetY = ledgeTopY(player, ledgeContact) - EpicAscentAnimationConfig.LEDGE_CLIMB_ENTRY_BELOW_TOP;
            Vec3 fullTarget = correctedStart.add(displacementAt(1.0F, duration, curveMode, wallNormal));
            if (fullTarget.y + 1.0E-4D < targetY) {
                return -1.0F;
            }

            float low = detectedProgress;
            float high = 1.0F;
            for (int step = 0; step < ENTRY_PROGRESS_REFINEMENT_STEPS; step++) {
                float middle = (low + high) * 0.5F;
                Vec3 candidate = correctedStart.add(displacementAt(middle, duration, curveMode, wallNormal));
                if (candidate.y < targetY) {
                    low = middle;
                } else {
                    high = middle;
                }
            }

            Vec3 entryPos = correctedStart.add(displacementAt(high, duration, curveMode, wallNormal));
            return leapPathState(player, entryPos, wallNormal) == LeapPathState.LEDGE ? high : -1.0F;
        }

        private static double ledgeTopY(Player player, WallContact contact) {
            VoxelShape collisionShape = player.level().getBlockState(contact.wallBlock()).getCollisionShape(
                player.level(),
                contact.wallBlock(),
                CollisionContext.of(player)
            );
            double localTop = collisionShape.isEmpty() ? 1.0D : collisionShape.max(Direction.Axis.Y);
            return contact.wallBlock().getY() + localTop;
        }

        private static float refineLastSupportedProgress(
            Player player,
            Vec3 correctedStart,
            float duration,
            LeapCurveMode curveMode,
            Vec3 wallNormal,
            float validProgress,
            float invalidProgress
        ) {
            float low = validProgress;
            float high = invalidProgress;
            for (int step = 0; step < WALL_PATH_REFINEMENT_STEPS; step++) {
                float middle = (low + high) * 0.5F;
                Vec3 candidate = correctedStart.add(displacementAt(middle, duration, curveMode, wallNormal));
                if (leapPathState(player, candidate, wallNormal) == LeapPathState.SUPPORTED) {
                    low = middle;
                } else {
                    high = middle;
                }
            }
            return low;
        }

        private static LeapPathState leapPathState(Player player, Vec3 position, Vec3 wallNormal) {
            WallContact contact = WallContactSolver.findForNormal(player, position, wallNormal);
            if (contact == null || contact.wallNormal().normalize().dot(wallNormal) < MATCHING_WALL_DOT) {
                return LeapPathState.BLOCKED;
            }

            Vec3 movement = position.subtract(player.position());
            if (!player.level().noCollision(player, player.getBoundingBox().move(movement))) {
                return LeapPathState.BLOCKED;
            }

            if (LedgeDetector.canStartClimbUp(player, position, contact)) {
                return LeapPathState.LEDGE;
            }

            return LeapPathState.SUPPORTED;
        }

        private enum LeapPathState {
            SUPPORTED,
            LEDGE,
            BLOCKED
        }

        private record LeapLimit(float progress, boolean ledgeReached, float ledgeProbeProgress) {
            private static LeapLimit fullDistance() {
                return new LeapLimit(1.0F, false, 1.0F);
            }
        }

        private static Keyframe keyframe(float time, Vec3 position) {
            return new Keyframe(time, JointTransform.translation(Vec3f.fromDoubleVector(position)));
        }

        private static Vec3 displacementAt(float progress, float durationSeconds, LeapCurveMode curveMode, Vec3 wallNormal) {
            double verticalDistance = integratedSpeed(
                progress,
                durationSeconds,
                curveMode,
                EpicAscentAnimationConfig.LEAP_UP_START_SPEED,
                EpicAscentAnimationConfig.LEAP_UP_END_SPEED
            );
            double wallStickDistance = EpicAscentAnimationConfig.LEAP_UP_WALL_STICK_SPEED * durationSeconds * 20.0D * progress;
            Vec3 wallStick = wallNormal == null ? Vec3.ZERO : wallNormal.scale(-wallStickDistance);
            return new Vec3(0.0D, verticalDistance, 0.0D).add(wallStick);
        }

        private static double integratedSpeed(
            float progress,
            float durationSeconds,
            LeapCurveMode curveMode,
            float startSpeed,
            float endSpeed
        ) {
            double p = Mth.clamp(progress, 0.0F, 1.0F);
            double curveIntegral = switch (curveMode) {
                case EASE_OUT_CUBIC -> (1.0D - Math.pow(1.0D - p, 4.0D)) / 4.0D;
                case QUADRATIC_DECAY -> p - p * p + (p * p * p) / 3.0D;
            };
            double distanceInTicks = endSpeed * p + (startSpeed - endSpeed) * curveIntegral;
            return distanceInTicks * durationSeconds * 20.0D;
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
    }

    private static int animationTicks(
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
