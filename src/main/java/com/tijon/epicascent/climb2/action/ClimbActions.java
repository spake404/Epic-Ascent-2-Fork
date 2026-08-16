package com.tijon.epicascent.climb2.action;

import com.tijon.epicascent.TijonsEpicAscentMod;
import com.tijon.epicascent.animation.EpicAscentAnimationConfig;
import com.tijon.epicascent.climb2.*;
import com.tijon.epicascent.climb2.movement.ClimbMovementDriver;
import com.tijon.epicascent.climb2.movement.ClimbMovementProfile;
import com.tijon.epicascent.climb2.movement.LeapCurveMode;
import com.tijon.epicascent.compat.wom.WomSpiderClimbCompat;
import com.tijon.epicascent.skill.EpicAscentSkills;
import com.tijon.epicascent.skill.EpicAscentSkillDataKeys;
import com.tijon.epicascent.skill.WallClimbSkill;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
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
import yesman.epicfight.api.utils.TimePairList;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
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
            case BACK_LEAP -> BackLeap.staminaCost();
            case TRANSFER_TO_HANG -> TransferToHang.staminaCost();
            case LEDGE_CLIMB_UP -> LedgeClimbUp.staminaCost();
            case LEDGE_DROP_DOWN -> LedgeDrop.staminaCost();
            case WALL_MOUNT, JUMP_WALL_MOUNT -> WallMount.staminaCost();
            default -> 0.0F;
        };
    }

    public static final class WallTransferLeft {
        private static final double TRANSFER_SIDE_DISTANCE = 0.50D;
        private static final double TRANSFER_ALONG_DISTANCE = 0.55D;

        private WallTransferLeft() {
        }

        public static void configureAnimation(ActionAnimation animation) {
            animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.MOVE_VERTICAL, true);
            animation.addProperty(ActionAnimationProperty.MOVE_ON_LINK, false);
            animation.addProperty(
                ActionAnimationProperty.MOVE_TIME,
                TimePairList.create(0.0F, EpicAscentAnimationConfig.WALL_TRANSFER_ANIMATION_DURATION)
            );
            animation.addProperty(
                ActionAnimationProperty.NO_GRAVITY_TIME,
                TimePairList.create(0.0F, EpicAscentAnimationConfig.WALL_TRANSFER_ANIMATION_DURATION)
            );
            animation.addProperty(ActionAnimationProperty.COORD_SET_BEGIN, WallTransferLeft::buildCoordOnBegin);
            animation.addProperty(ActionAnimationProperty.COORD_SET_TICK, null);
            animation.addProperty(ActionAnimationProperty.COORD_GET, MoveCoordFunctions.WORLD_COORD);
        }

        public static boolean finish(ServerPlayer player, ClimbSession session) {
            Vec3 previousWallNormal = session.wallNormal;
            Vec3 targetNormal = session.action.wallTransferTargetNormal;
            Vec3 targetAnchor = session.action.wallTransferTargetAnchor;
            logTransferFacing("finish_begin", player, previousWallNormal, targetNormal, targetAnchor, Vec3.ZERO);
            WallContact contact = null;
            if (targetAnchor.lengthSqr() > 1.0E-6D) {
                contact = WallContactSolver.findForNormal(player, targetAnchor, targetNormal);
            }
            if (contact == null) {
                contact = WallContactSolver.findForNormal(player, player.position(), targetNormal);
            }
            if (contact == null) {
                logTransferFacing("finish_no_contact", player, previousWallNormal, targetNormal, targetAnchor, Vec3.ZERO);
                return false;
            }

            Vec3 targetPos = contact.anchorPos();
            Vec3 targetMovement = targetPos.subtract(player.position());
            if (!player.level().noCollision(player, player.getBoundingBox().move(targetMovement))) {
                return false;
            }
            if (player.position().distanceToSqr(targetPos) > 0.0025D) {
                player.connection.teleport(
                    targetPos.x,
                    targetPos.y,
                    targetPos.z,
                    player.getYRot(),
                    player.getXRot()
                );
            }
            session.wallNormal = contact.wallNormal();
            session.anchorPos = targetPos;
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
            logTransferFacing("before_face_wall", player, previousWallNormal, targetNormal, targetAnchor, contact.wallNormal());
            ClimbSystem.faceWall(player, contact.wallNormal(), false);
            logTransferFacing("after_face_wall", player, previousWallNormal, targetNormal, targetAnchor, contact.wallNormal());
            ClimbActionRuntime.start(player, session, ClimbActionType.WALL_TRANSFER_IDLE_BRIDGE);
            return true;
        }

        private static void logTransferFacing(
            String stage,
            ServerPlayer player,
            Vec3 previousWallNormal,
            Vec3 targetNormal,
            Vec3 targetAnchor,
            Vec3 resolvedNormal
        ) {
            if (!ClimbDebug.ENABLED) {
                return;
            }

            ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:wall_transfer_debug] side=server stage={} player={} tick={} pos={} playerYaw={} headYaw={} modelYawO={} modelYaw={} previousWallNormal={} targetNormal={} targetAnchor={} resolvedNormal={}",
                stage,
                player.getGameProfile().getName(),
                player.tickCount,
                player.position(),
                player.getYRot(),
                player.getYHeadRot(),
                patch == null ? Float.NaN : patch.getYRotO(),
                patch == null ? Float.NaN : patch.getYRot(),
                previousWallNormal,
                targetNormal,
                targetAnchor,
                resolvedNormal
            );
        }

        private static void buildCoordOnBegin(
            DynamicAnimation self,
            LivingEntityPatch<?> entitypatch,
            TransformSheet transformSheet
        ) {
            Vec3 start = entitypatch.getOriginal().position();
            Vec3 end = findTargetPosition(entitypatch, start);
            TransformSheet sourceSheet = self.getCoord().copyAll();
            float moveStart = EpicAscentAnimationConfig.WALL_TRANSFER_MOVE_START;
            float moveEnd = EpicAscentAnimationConfig.WALL_TRANSFER_MOVE_END;
            float animationDuration = EpicAscentAnimationConfig.WALL_TRANSFER_ANIMATION_DURATION;
            float moveDuration = Math.max(0.001F, moveEnd - moveStart);
            int steps = Math.max(2, Mth.ceil(animationDuration * 20.0F));
            Keyframe[] keyframes = new Keyframe[steps + 1];
            float sourceBaseY = sourceSheet.getInterpolatedTranslation(0.0F).y;
            float sourceDuration = sourceSheet.maxFrameTime();

            for (int i = 0; i <= steps; i++) {
                float time = animationDuration * (i / (float) steps);
                float progress = Mth.clamp((time - moveStart) / moveDuration, 0.0F, 1.0F);
                double eased = progress * progress * (3.0D - 2.0D * progress);
                Vec3 horizontalPosition = start.lerp(end, eased);
                float sourceTime = Mth.clamp(time, 0.0F, sourceDuration);
                double verticalOffset = sourceSheet.getInterpolatedTranslation(sourceTime).y - sourceBaseY;
                Vec3 position = new Vec3(
                    horizontalPosition.x,
                    start.y + verticalOffset,
                    horizontalPosition.z
                );
                keyframes[i] = keyframe(time, position);
            }
            transformSheet.readFrom(new TransformSheet(keyframes));
        }

        private static Vec3 findTargetPosition(LivingEntityPatch<?> entitypatch, Vec3 start) {
            if (!(entitypatch.getOriginal() instanceof Player player)) {
                return start;
            }

            WallContact current = WallContactSolver.findBestContact(player, start, Vec3.ZERO, 0.0F, 0.0F);
            if (current == null) {
                return start;
            }

            Vec3 currentNormal = ClimbOrientation.normalizeHorizontal(current.wallNormal());
            Vec3 left = ClimbOrientation.wallRightAxis(currentNormal).scale(-1.0D);
            Vec3 targetNormal = left.scale(-1.0D);
            Vec3 targetProbePos = start
                .add(left.scale(TRANSFER_SIDE_DISTANCE))
                .add(currentNormal.scale(TRANSFER_ALONG_DISTANCE));
            WallContact target = WallContactSolver.findForNormal(player, targetProbePos, targetNormal);
            return target == null ? start : target.anchorPos();
        }

        private static Keyframe keyframe(float time, Vec3 position) {
            return new Keyframe(time, JointTransform.translation(Vec3f.fromDoubleVector(position)));
        }
    }

    public static final class WallTransferRight {
        private static final double TRANSFER_SIDE_DISTANCE = 0.50D;
        private static final double TRANSFER_ALONG_DISTANCE = 0.55D;

        private WallTransferRight() {
        }

        public static void configureAnimation(ActionAnimation animation) {
            animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.MOVE_VERTICAL, true);
            animation.addProperty(ActionAnimationProperty.MOVE_ON_LINK, false);
            animation.addProperty(
                ActionAnimationProperty.MOVE_TIME,
                TimePairList.create(0.0F, EpicAscentAnimationConfig.WALL_TRANSFER_RIGHT_ANIMATION_DURATION)
            );
            animation.addProperty(
                ActionAnimationProperty.NO_GRAVITY_TIME,
                TimePairList.create(0.0F, EpicAscentAnimationConfig.WALL_TRANSFER_RIGHT_ANIMATION_DURATION)
            );
            animation.addProperty(ActionAnimationProperty.COORD_SET_BEGIN, WallTransferRight::buildCoordOnBegin);
            animation.addProperty(ActionAnimationProperty.COORD_SET_TICK, null);
            animation.addProperty(ActionAnimationProperty.COORD_GET, MoveCoordFunctions.WORLD_COORD);
        }

        public static boolean finish(ServerPlayer player, ClimbSession session) {
            Vec3 previousWallNormal = session.wallNormal;
            Vec3 targetNormal = session.action.wallTransferTargetNormal;
            Vec3 targetAnchor = session.action.wallTransferTargetAnchor;
            logTransferFacing("finish_begin", player, previousWallNormal, targetNormal, targetAnchor, Vec3.ZERO);
            WallContact contact = null;
            if (targetAnchor.lengthSqr() > 1.0E-6D) {
                contact = WallContactSolver.findForNormal(player, targetAnchor, targetNormal);
            }
            if (contact == null) {
                contact = WallContactSolver.findForNormal(player, player.position(), targetNormal);
            }
            if (contact == null) {
                logTransferFacing("finish_no_contact", player, previousWallNormal, targetNormal, targetAnchor, Vec3.ZERO);
                return false;
            }

            Vec3 targetPos = contact.anchorPos();
            if (player.position().distanceToSqr(targetPos) > 0.0025D) {
                player.connection.teleport(
                    targetPos.x,
                    targetPos.y,
                    targetPos.z,
                    player.getYRot(),
                    player.getXRot()
                );
            }
            session.wallNormal = contact.wallNormal();
            session.anchorPos = targetPos;
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
            logTransferFacing("before_face_wall", player, previousWallNormal, targetNormal, targetAnchor, contact.wallNormal());
            ClimbSystem.faceWall(player, contact.wallNormal(), false);
            logTransferFacing("after_face_wall", player, previousWallNormal, targetNormal, targetAnchor, contact.wallNormal());
            ClimbActionRuntime.start(player, session, ClimbActionType.WALL_TRANSFER_RIGHT_IDLE_BRIDGE);
            return true;
        }

        private static void logTransferFacing(
            String stage,
            ServerPlayer player,
            Vec3 previousWallNormal,
            Vec3 targetNormal,
            Vec3 targetAnchor,
            Vec3 resolvedNormal
        ) {
            if (!ClimbDebug.ENABLED) {
                return;
            }

            ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:wall_transfer_debug] side=server direction=right stage={} player={} tick={} pos={} playerYaw={} headYaw={} modelYawO={} modelYaw={} previousWallNormal={} targetNormal={} targetAnchor={} resolvedNormal={}",
                stage,
                player.getGameProfile().getName(),
                player.tickCount,
                player.position(),
                player.getYRot(),
                player.getYHeadRot(),
                patch == null ? Float.NaN : patch.getYRotO(),
                patch == null ? Float.NaN : patch.getYRot(),
                previousWallNormal,
                targetNormal,
                targetAnchor,
                resolvedNormal
            );
        }

        private static void buildCoordOnBegin(
            DynamicAnimation self,
            LivingEntityPatch<?> entitypatch,
            TransformSheet transformSheet
        ) {
            Vec3 start = entitypatch.getOriginal().position();
            Vec3 end = findTargetPosition(entitypatch, start);
            TransformSheet sourceSheet = self.getCoord().copyAll();
            float moveStart = EpicAscentAnimationConfig.WALL_TRANSFER_MOVE_START;
            float moveEnd = EpicAscentAnimationConfig.WALL_TRANSFER_MOVE_END;
            float animationDuration = EpicAscentAnimationConfig.WALL_TRANSFER_RIGHT_ANIMATION_DURATION;
            float moveDuration = Math.max(0.001F, moveEnd - moveStart);
            int steps = Math.max(2, Mth.ceil(animationDuration * 20.0F));
            Keyframe[] keyframes = new Keyframe[steps + 1];
            float sourceBaseY = sourceSheet.getInterpolatedTranslation(0.0F).y;
            float sourceDuration = sourceSheet.maxFrameTime();

            for (int i = 0; i <= steps; i++) {
                float time = animationDuration * (i / (float) steps);
                float progress = Mth.clamp((time - moveStart) / moveDuration, 0.0F, 1.0F);
                double eased = progress * progress * (3.0D - 2.0D * progress);
                Vec3 horizontalPosition = start.lerp(end, eased);
                float sourceTime = Mth.clamp(time, 0.0F, sourceDuration);
                double verticalOffset = sourceSheet.getInterpolatedTranslation(sourceTime).y - sourceBaseY;
                Vec3 position = new Vec3(
                    horizontalPosition.x,
                    start.y + verticalOffset,
                    horizontalPosition.z
                );
                keyframes[i] = keyframe(time, position);
            }
            transformSheet.readFrom(new TransformSheet(keyframes));
        }

        private static Vec3 findTargetPosition(LivingEntityPatch<?> entitypatch, Vec3 start) {
            if (!(entitypatch.getOriginal() instanceof Player player)) {
                return start;
            }

            WallContact current = WallContactSolver.findBestContact(player, start, Vec3.ZERO, 0.0F, 0.0F);
            if (current == null) {
                return start;
            }

            Vec3 currentNormal = ClimbOrientation.normalizeHorizontal(current.wallNormal());
            Vec3 right = ClimbOrientation.wallRightAxis(currentNormal);
            Vec3 targetNormal = right.scale(-1.0D);
            Vec3 targetProbePos = start
                .add(right.scale(TRANSFER_SIDE_DISTANCE))
                .add(currentNormal.scale(TRANSFER_ALONG_DISTANCE));
            WallContact target = WallContactSolver.findForNormal(player, targetProbePos, targetNormal);
            return target == null ? start : target.anchorPos();
        }

        private static Keyframe keyframe(float time, Vec3 position) {
            return new Keyframe(time, JointTransform.translation(Vec3f.fromDoubleVector(position)));
        }
    }

    public static final class BackLeap {
        private BackLeap() {
        }

        public static float staminaCost() {
            return LeapUp.staminaCost();
        }

        public static void configureAnimation(ActionAnimation animation) {
            animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.MOVE_VERTICAL, true);
            animation.addProperty(ActionAnimationProperty.MOVE_ON_LINK, false);
            animation.addProperty(
                ActionAnimationProperty.MOVE_TIME,
                TimePairList.create(0.0F, EpicAscentAnimationConfig.BACK_LEAP_ANIMATION_DURATION)
            );
            animation.addProperty(
                ActionAnimationProperty.NO_GRAVITY_TIME,
                TimePairList.create(0.0F, EpicAscentAnimationConfig.BACK_LEAP_ANIMATION_DURATION)
            );
            animation.addProperty(ActionAnimationProperty.COORD_SET_BEGIN, BackLeap::buildCoordOnBegin);
            animation.addProperty(ActionAnimationProperty.COORD_SET_TICK, null);
            animation.addProperty(ActionAnimationProperty.COORD_GET, MoveCoordFunctions.WORLD_COORD);
        }

        public static boolean finish(ServerPlayer player, ClimbSession session) {
            Vec3 targetNormal = session.action.backLeapTargetNormal;
            Vec3 targetAnchor = session.action.backLeapTargetAnchor;
            if (targetNormal.lengthSqr() < 1.0E-6D || targetAnchor.lengthSqr() < 1.0E-6D) {
                return false;
            }

            WallContact contact = WallContactSolver.findForNormal(player, targetAnchor, targetNormal);
            if (contact == null || !contact.wallBlock().equals(session.action.backLeapTargetBlock)) {
                return false;
            }

            Vec3 targetPos = contact.anchorPos();
            if (player.position().distanceToSqr(targetPos) > 0.0025D) {
                player.connection.teleport(
                    targetPos.x,
                    targetPos.y,
                    targetPos.z,
                    player.getYRot(),
                    player.getXRot()
                );
            }
            session.wallNormal = contact.wallNormal();
            session.anchorPos = targetPos;
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
            ClimbSystem.faceWall(player, contact.wallNormal(), true);
            return true;
        }

        private static void buildCoordOnBegin(
            DynamicAnimation self,
            LivingEntityPatch<?> entitypatch,
            TransformSheet transformSheet
        ) {
            if (!(entitypatch.getOriginal() instanceof Player player)) {
                return;
            }

            Vec3 start = player.position();
            float animationDuration = EpicAscentAnimationConfig.BACK_LEAP_ANIMATION_DURATION;
            writeStationaryWorldCoord(transformSheet, start, animationDuration);
            WallContact current = WallContactSolver.findBestContact(player, start, Vec3.ZERO, 0.0F, 0.0F);
            BackLeapDetector.Target target = BackLeapDetector.findTarget(player, current);
            if (target == null) {
                return;
            }

            TransformSheet sourceSheet = self.getCoord().copyAll();
            float sourceDuration = sourceSheet.maxFrameTime();
            Vec3f sourceStart = sourceSheet.getInterpolatedTranslation(0.0F);
            Vec3f sourceEnd = sourceSheet.getInterpolatedTranslation(Math.min(animationDuration, sourceDuration));
            Vec3 wallNormal = ClimbOrientation.normalizeHorizontal(target.wallNormal());
            Vec3 wallRight = ClimbOrientation.wallRightAxis(wallNormal);
            Vec3 rawEndDelta = worldDelta(sourceStart, sourceEnd, wallRight, wallNormal);
            Vec3 targetAnchor = target.anchorPos();
            Vec3 endpointCorrection = new Vec3(
                targetAnchor.x - start.x - rawEndDelta.x,
                0.0D,
                targetAnchor.z - start.z - rawEndDelta.z
            );
            double targetVerticalDistance = targetAnchor.y - start.y;
            double sourceVerticalDistance = sourceEnd.y - sourceStart.y;
            int steps = Math.max(2, Mth.ceil(animationDuration * 20.0F));
            Keyframe[] keyframes = new Keyframe[steps + 1];

            for (int index = 0; index <= steps; index++) {
                float time = animationDuration * (index / (float) steps);
                float sourceTime = Mth.clamp(time, 0.0F, sourceDuration);
                Vec3f sourcePosition = sourceSheet.getInterpolatedTranslation(sourceTime);
                Vec3 rawDelta = worldDelta(sourceStart, sourcePosition, wallRight, wallNormal);
                float progress = Mth.clamp(time / animationDuration, 0.0F, 1.0F);
                float eased = progress * progress * (3.0F - 2.0F * progress);
                double verticalProgress = Math.abs(sourceVerticalDistance) < 1.0E-6D
                    ? eased
                    : Mth.clamp((sourcePosition.y - sourceStart.y) / sourceVerticalDistance, 0.0D, 1.0D);
                Vec3 position = start
                    .add(rawDelta.x, targetVerticalDistance * verticalProgress, rawDelta.z)
                    .add(endpointCorrection.scale(eased));
                keyframes[index] = keyframe(time, position);
            }

            transformSheet.readFrom(new TransformSheet(keyframes));
        }

        private static void writeStationaryWorldCoord(TransformSheet transformSheet, Vec3 position, float duration) {
            transformSheet.readFrom(new TransformSheet(new Keyframe[] {
                keyframe(0.0F, position),
                keyframe(duration, position)
            }));
        }

        private static Vec3 worldDelta(Vec3f start, Vec3f position, Vec3 wallRight, Vec3 wallNormal) {
            double outwardDistance = Math.max(0.0D, position.z - start.z);
            return wallRight.scale(position.x - start.x)
                .add(0.0D, position.y - start.y, 0.0D)
                .add(wallNormal.scale(outwardDistance));
        }

        private static Keyframe keyframe(float time, Vec3 position) {
            return new Keyframe(time, JointTransform.translation(Vec3f.fromDoubleVector(position)));
        }
    }

    /**
     * Exhausted-grab used by both BACK_LEAP and ordinary wall movement stamina exhaustion.
     */
    public static final class StaminaSlip {
        private static final double GROUND_PROBE_MARGIN = 0.05D;

        private StaminaSlip() {
        }

        public static void configureAnimation(ActionAnimation animation) {
            animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.MOVE_ON_LINK, false);
            animation.addProperty(
                ActionAnimationProperty.NO_GRAVITY_TIME,
                TimePairList.create(0.0F, EpicAscentAnimationConfig.STAMINA_SLIP_ANIMATION_DURATION + 1.0F)
            );
            // Hold the position the back-leap trajectory reached at the takeover frame.
            animation.addProperty(
                ActionAnimationProperty.COORD_GET,
                (self, entitypatch, coord, prevElapsed, elapsed) -> new Vec3f()
            );
        }

        public static void beginFromBackLeap(ServerPlayer player, ClimbSession session) {
            Vec3 takeoverPos = player.position();
            Vec3 targetNormal = session.action.backLeapTargetNormal;
            Vec3 requestedAnchor = session.action.backLeapTargetAnchor;
            if (targetNormal.lengthSqr() >= 1.0E-6D) {
                session.wallNormal = targetNormal;
            }
            session.anchorPos = takeoverPos;
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
            ClimbMovementDriver.applyVelocity(player, Vec3.ZERO);
            ClimbSystem.faceWall(player, session.wallNormal, true);
            ClimbSystem.debugAction(
                player,
                "back_leap exhausted -> stamina_slip basis=current_position pos={} requestedAnchor={} anchorDelta={} wallNormal={}",
                takeoverPos,
                requestedAnchor,
                requestedAnchor.subtract(takeoverPos),
                session.wallNormal
            );
            ClimbActionRuntime.start(player, session, ClimbActionType.STAMINA_SLIP);
        }

        public static void beginFromWallClimb(ServerPlayer player, ClimbSession session) {
            Vec3 slipStartPos = player.position();
            session.anchorPos = slipStartPos;
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
            ClimbMovementDriver.applyVelocity(player, Vec3.ZERO);
            ClimbSystem.faceWall(player, session.wallNormal, true);
            ClimbSystem.debugAction(
                player,
                "wall stamina exhausted -> stamina_slip basis=current_position pos={} wallNormal={}",
                slipStartPos,
                session.wallNormal
            );
            ClimbActionRuntime.start(player, session, ClimbActionType.STAMINA_SLIP);
        }

        public static void finishWithGroundFallRule(ServerPlayer player, ClimbSession session) {
            double groundDistance = groundDistanceBelow(player);
            double fallThreshold = EpicAscentAnimationConfig.WALL_STAMINA_FALL_MIN_GROUND_DISTANCE;
            if (groundDistance + 1.0E-4D >= fallThreshold) {
                Vec3 fallWallNormal = session.wallNormal;
                ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
                if (patch != null) {
                    patch.setAirborneState(true);
                }
                ClimbSystem.debugAction(
                    player,
                    "stamina slip finish groundDistance={} threshold={} branch=epicfight_fall",
                    groundDistance,
                    fallThreshold
                );
                ClimbSystem.beginWallFacingFall(player, session, fallWallNormal);
                ClimbRuntime.syncNow(player, session);
                return;
            }

            ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
            if (patch != null) {
                patch.setAirborneState(false);
            }
            session.action.staminaSlipShortDrop = true;
            player.setNoGravity(false);
            player.fallDistance = 0.0F;
            ClimbMovementDriver.applyVelocity(player, Vec3.ZERO);
            ClimbActionRuntime.releaseModelYaw(player);
            ClimbSystem.debugAction(
                player,
                "stamina slip finish groundDistance={} threshold={} branch=short_drop_no_fall",
                groundDistance,
                fallThreshold
            );
        }

        public static void tickShortDrop(ServerPlayer player, ClimbSession session, boolean timeout) {
            player.setNoGravity(false);
            boolean landed = player.onGround() || player.isInWaterOrBubble() || !player.isAlive();
            if (!landed && !timeout) {
                return;
            }

            ClimbSystem.debugAction(
                player,
                "wall stamina short drop finish landed={} timeout={} pos={}",
                landed,
                timeout,
                player.position()
            );
            session.clearAction();
            ClimbSystem.reset(player, session);
            ClimbRuntime.syncNow(player, session);
        }

        private static double groundDistanceBelow(ServerPlayer player) {
            double threshold = EpicAscentAnimationConfig.WALL_STAMINA_FALL_MIN_GROUND_DISTANCE;
            Vec3 start = new Vec3(player.getX(), player.getBoundingBox().minY + 1.0E-4D, player.getZ());
            Vec3 end = start.add(0.0D, -(threshold + GROUND_PROBE_MARGIN), 0.0D);
            BlockHitResult hit = player.level().clip(new ClipContext(
                start,
                end,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                player
            ));
            if (hit.getType() != HitResult.Type.BLOCK) {
                return Double.POSITIVE_INFINITY;
            }
            return Math.max(0.0D, start.y - hit.getLocation().y);
        }
    }

    public static final class StaminaFall {
        private StaminaFall() {
        }

        public static void configureAnimation(ActionAnimation animation) {
            animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.MOVE_ON_LINK, false);
            animation.addProperty(
                ActionAnimationProperty.COORD_GET,
                (self, entitypatch, coord, prevElapsed, elapsed) -> new Vec3f()
            );
        }

    }

    public static final class TransferToHang {
        private TransferToHang() {
        }

        public static float staminaCost() {
            return BackLeap.staminaCost();
        }

        public static double rootVisualHeightOffset(LivingEntityPatch<?> entitypatch) {
            if (entitypatch instanceof PlayerPatch<?> playerPatch) {
                SkillContainer container = EpicAscentSkills.wallClimbContainer(playerPatch);
                if (container != null) {
                    float offset = container.getDataManager().getDataValue(
                        EpicAscentSkillDataKeys.TRANSFER_HANG_ROOT_HEIGHT_OFFSET.get()
                    );
                    if (Float.isFinite(offset)) {
                        return offset;
                    }
                }
            }
            return EpicAscentAnimationConfig.TRANSFER_TO_HANG_ROOT_HEIGHT_OFFSET;
        }

        public static void configureAnimation(ActionAnimation animation) {
            animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.MOVE_VERTICAL, true);
            animation.addProperty(ActionAnimationProperty.MOVE_ON_LINK, false);
            animation.addProperty(
                ActionAnimationProperty.MOVE_TIME,
                TimePairList.create(0.0F, EpicAscentAnimationConfig.TRANSFER_TO_HANG_ANIMATION_DURATION)
            );
            animation.addProperty(
                ActionAnimationProperty.NO_GRAVITY_TIME,
                TimePairList.create(0.0F, EpicAscentAnimationConfig.TRANSFER_TO_HANG_ANIMATION_DURATION)
            );
            animation.addProperty(ActionAnimationProperty.COORD_SET_BEGIN, TransferToHang::buildCoordOnBegin);
            animation.addProperty(ActionAnimationProperty.COORD_SET_TICK, null);
            animation.addProperty(ActionAnimationProperty.COORD_GET, MoveCoordFunctions.WORLD_COORD);
        }

        public static boolean finish(ServerPlayer player, ClimbSession session) {
            Vec3 targetAnchor = session.action.transferHangTargetAnchor;
            if (targetAnchor.lengthSqr() < 1.0E-6D || !Double.isFinite(session.action.transferHangSurfaceY)) {
                return false;
            }

            CeilingContact contact = CeilingContactSolver.findStored(
                player,
                session.action.transferHangTargetBlock,
                session.action.transferHangSurfaceY,
                targetAnchor,
                session.action.transferHangClearance
            );
            if (contact == null) {
                return false;
            }

            Vec3 targetPos = contact.anchorPos();
            if (ClimbDebug.ENABLED) {
                TijonsEpicAscentMod.LOGGER.debug(
                    "[epicascent:transfer_hang_height] stage=finish player={} tick={} current={} target={} remainingY={} clearance={} surfaceY={}",
                    player.getGameProfile().getName(),
                    player.tickCount,
                    player.position(),
                    targetPos,
                    targetPos.y - player.getY(),
                    contact.clearance(),
                    contact.surfaceY()
                );
            }
            if (player.position().distanceToSqr(targetPos) > 0.0025D) {
                player.connection.teleport(
                    targetPos.x,
                    targetPos.y,
                    targetPos.z,
                    player.getYRot(),
                    player.getXRot()
                );
            }
            Vec3 moveDirection = session.action.transferHangMoveDirection;
            session.beginCeiling(contact, moveDirection);
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
            ClimbMovementDriver.applyVelocity(player, Vec3.ZERO);
            ClimbSystem.faceCeiling(player, moveDirection, true);
            return true;
        }

        private static void buildCoordOnBegin(
            DynamicAnimation self,
            LivingEntityPatch<?> entitypatch,
            TransformSheet transformSheet
        ) {
            if (!(entitypatch.getOriginal() instanceof Player player)) {
                return;
            }

            Vec3 start = player.position();
            float animationDuration = EpicAscentAnimationConfig.TRANSFER_TO_HANG_ANIMATION_DURATION;
            writeStationaryWorldCoord(transformSheet, start, animationDuration);
            TransferCoordData coordData = coordData(entitypatch, player, start);
            if (coordData.targetAnchor().lengthSqr() < 1.0E-6D
                || coordData.wallNormal().lengthSqr() < 1.0E-6D) {
                return;
            }

            TransformSheet sourceSheet = self.getCoord().copyAll();
            float sourceDuration = sourceSheet.maxFrameTime();
            Vec3f sourceStart = sourceSheet.getInterpolatedTranslation(0.0F);
            Vec3f sourceEnd = sourceSheet.getInterpolatedTranslation(Math.min(animationDuration, sourceDuration));
            Vec3 wallNormal = ClimbOrientation.normalizeHorizontal(coordData.wallNormal());
            Vec3 wallRight = ClimbOrientation.wallRightAxis(wallNormal);
            Vec3 rawEndDelta = worldDelta(sourceStart, sourceEnd, wallRight, wallNormal);
            Vec3 endpointCorrection = coordData.targetAnchor().subtract(start.add(rawEndDelta));
            int steps = Math.max(2, Mth.ceil(animationDuration * 20.0F));
            Keyframe[] keyframes = new Keyframe[steps + 1];

            for (int index = 0; index <= steps; index++) {
                float time = animationDuration * (index / (float) steps);
                float sourceTime = Mth.clamp(time, 0.0F, sourceDuration);
                Vec3f sourcePosition = sourceSheet.getInterpolatedTranslation(sourceTime);
                Vec3 rawPosition = start.add(worldDelta(sourceStart, sourcePosition, wallRight, wallNormal));
                float progress = Mth.clamp(time / animationDuration, 0.0F, 1.0F);
                float eased = progress * progress * (3.0F - 2.0F * progress);
                Vec3 position = rawPosition.add(endpointCorrection.scale(eased));
                keyframes[index] = keyframe(time, position);
            }

            transformSheet.readFrom(new TransformSheet(keyframes));
            if (ClimbDebug.ENABLED) {
                TijonsEpicAscentMod.LOGGER.debug(
                    "[epicascent:transfer_hang_height] stage=coord_built side={} tick={} start={} target={} rawEndDelta={} endpointCorrection={} duration={}",
                    player.level().isClientSide ? "client" : "server",
                    player.tickCount,
                    start,
                    coordData.targetAnchor(),
                    rawEndDelta,
                    endpointCorrection,
                    animationDuration
                );
            }
        }

        private static TransferCoordData coordData(
            LivingEntityPatch<?> entitypatch,
            Player player,
            Vec3 start
        ) {
            if (entitypatch instanceof PlayerPatch<?> playerPatch) {
                SkillContainer container = EpicAscentSkills.wallClimbContainer(playerPatch);
                if (container != null) {
                    Vec3 targetAnchor = container.getDataManager().getDataValue(
                        EpicAscentSkillDataKeys.CEILING_ANCHOR_POS.get()
                    );
                    Vec3 wallNormal = container.getDataManager().getDataValue(
                        EpicAscentSkillDataKeys.CLIMB_WALL_NORMAL.get()
                    );
                    if (targetAnchor.lengthSqr() >= 1.0E-6D && wallNormal.lengthSqr() >= 1.0E-6D) {
                        return new TransferCoordData(targetAnchor, wallNormal);
                    }
                }
            }

            WallContact current = WallContactSolver.findBestContact(player, start, Vec3.ZERO, 0.0F, 0.0F);
            BackLeapDetector.TransferTarget target = BackLeapDetector.findTransferTarget(player, current);
            return target == null
                ? new TransferCoordData(Vec3.ZERO, Vec3.ZERO)
                : new TransferCoordData(target.anchorPos(), target.wallNormal());
        }

        private static void writeStationaryWorldCoord(TransformSheet transformSheet, Vec3 position, float duration) {
            transformSheet.readFrom(new TransformSheet(new Keyframe[] {
                keyframe(0.0F, position),
                keyframe(duration, position)
            }));
        }

        private static Vec3 worldDelta(Vec3f start, Vec3f position, Vec3 wallRight, Vec3 wallNormal) {
            return wallRight.scale(position.x - start.x)
                .add(0.0D, position.y - start.y, 0.0D)
                .add(wallNormal.scale(position.z - start.z));
        }

        private static Keyframe keyframe(float time, Vec3 position) {
            return new Keyframe(time, JointTransform.translation(Vec3f.fromDoubleVector(position)));
        }

        private record TransferCoordData(Vec3 targetAnchor, Vec3 wallNormal) {
        }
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

        public static void configureAnimation(ActionAnimation animation) {
            animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.MOVE_VERTICAL, true);
            animation.addProperty(ActionAnimationProperty.MOVE_ON_LINK, false);
            animation.addProperty(ActionAnimationProperty.MOVE_TIME, TimePairList.create(0.0F, 10.0F));
            animation.addProperty(ActionAnimationProperty.NO_GRAVITY_TIME, TimePairList.create(0.0F, 10.0F));
            animation.addProperty(ActionAnimationProperty.COORD_SET_BEGIN, LedgeClimbUp::buildCoordOnBegin);
            animation.addProperty(ActionAnimationProperty.COORD_SET_TICK, null);
        }

        private static void buildCoordOnBegin(
            DynamicAnimation self,
            LivingEntityPatch<?> entitypatch,
            TransformSheet transformSheet
        ) {
            Vec3 startPos = entitypatch.getOriginal().position();
            LedgeClimbCoordData coordData = coordData(entitypatch);
            TransformSheet sourceSheet = self.getCoord().copyAll();
            float duration = sourceSheet.maxFrameTime();
            int steps = Math.max(2, Mth.ceil(duration * 20.0F));
            Keyframe[] keyframes = new Keyframe[steps + 1];

            Vec3 wallNormal = ClimbOrientation.normalizeHorizontal(coordData.wallNormal());
            Vec3 forward = wallNormal.scale(-1.0D);
            Vec3 right = new Vec3(forward.z, 0.0D, -forward.x);
            Vec3 localCorrection = wallNormal.lengthSqr() < 1.0E-6D
                ? Vec3.ZERO
                : new Vec3(
                    coordData.entryCorrection().dot(right),
                    coordData.entryCorrection().y,
                    coordData.entryCorrection().dot(forward)
                );

            for (int i = 0; i <= steps; i++) {
                float time = duration * (i / (float) steps);
                Vec3f sourceTranslation = sourceSheet.getInterpolatedTranslation(time);
                double correctionProgress = Mth.clamp(
                    time / EpicAscentAnimationConfig.LEDGE_CLIMB_ENTRY_ALIGN_DURATION,
                    0.0F,
                    1.0F
                );
                double easedCorrection = correctionProgress * correctionProgress * (3.0D - 2.0D * correctionProgress);
                Vec3 localPosition = new Vec3(sourceTranslation.x, sourceTranslation.y, sourceTranslation.z)
                    .add(localCorrection.scale(easedCorrection));
                keyframes[i] = keyframe(time, localPosition);
            }

            transformSheet.readFrom(new TransformSheet(keyframes));
            logCoord(entitypatch, startPos, coordData, localCorrection);
        }

        private static LedgeClimbCoordData coordData(LivingEntityPatch<?> entitypatch) {
            if (entitypatch.getOriginal().level().isClientSide) {
                return clientCoordData(entitypatch.getOriginal().tickCount);
            }
            if (!(entitypatch instanceof PlayerPatch<?> playerPatch)) {
                return new LedgeClimbCoordData(-1, Vec3.ZERO, Vec3.ZERO);
            }

            SkillContainer container = EpicAscentSkills.wallClimbContainer(playerPatch);
            if (container == null) {
                return new LedgeClimbCoordData(-1, Vec3.ZERO, Vec3.ZERO);
            }

            return new LedgeClimbCoordData(
                entitypatch.getOriginal().tickCount,
                container.getDataManager().getDataValue(EpicAscentSkillDataKeys.LEDGE_CLIMB_ENTRY_CORRECTION.get()),
                container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_WALL_NORMAL.get())
            );
        }

        private static LedgeClimbCoordData clientCoordData(int currentTick) {
            DirectLedgeClimbCurveCache.Snapshot snapshot = DirectLedgeClimbCurveCache.read(currentTick);
            return new LedgeClimbCoordData(
                snapshot.sequence(),
                snapshot.entryCorrection(),
                snapshot.wallNormal()
            );
        }

        private static Keyframe keyframe(float time, Vec3 position) {
            return new Keyframe(time, JointTransform.translation(Vec3f.fromDoubleVector(position)));
        }

        private static void logCoord(
            LivingEntityPatch<?> entitypatch,
            Vec3 startPos,
            LedgeClimbCoordData coordData,
            Vec3 localCorrection
        ) {
            if (!ClimbDebug.ENABLED) {
                return;
            }

            TijonsEpicAscentMod.LOGGER.debug(
                "[epicascent:low_wall_debug] stage=jump_ledge_coord_built side={} sequence={} tick={} startPos={} entryCorrection={} localCorrection={} wallNormal={} playerYaw={} correctionEndTime={}",
                entitypatch.getOriginal().level().isClientSide ? "client" : "server",
                coordData.sequence(),
                entitypatch.getOriginal().tickCount,
                startPos,
                coordData.entryCorrection(),
                localCorrection,
                coordData.wallNormal(),
                entitypatch.getOriginal().getYRot(),
                EpicAscentAnimationConfig.LEDGE_CLIMB_ENTRY_ALIGN_DURATION
            );
        }

        private record LedgeClimbCoordData(int sequence, Vec3 entryCorrection, Vec3 wallNormal) {
        }

    }

    public static final class DropDown {
        private DropDown() {
        }

        public static void configureAnimation(ActionAnimation animation) {
            animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.MOVE_VERTICAL, true);
            animation.addProperty(ActionAnimationProperty.MOVE_ON_LINK, false);
            animation.addProperty(
                ActionAnimationProperty.MOVE_TIME,
                TimePairList.create(0.0F, EpicAscentAnimationConfig.DROP_DOWN_ANIMATION_DURATION)
            );
            animation.addProperty(
                ActionAnimationProperty.NO_GRAVITY_TIME,
                TimePairList.create(0.0F, EpicAscentAnimationConfig.DROP_DOWN_ANIMATION_DURATION)
            );
            animation.addProperty(ActionAnimationProperty.COORD_SET_BEGIN, DropDown::buildCoordOnBegin);
            animation.addProperty(ActionAnimationProperty.COORD_SET_TICK, null);
            animation.addProperty(ActionAnimationProperty.COORD_GET, MoveCoordFunctions.WORLD_COORD);
        }

        public static void finish(ServerPlayer player, ClimbSession session) {
            if (ClimbGroundSupportDetector.hasSupport(player, session.wallNormal)) {
                ClimbSystem.reset(player, session);
                return;
            }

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
            session.beginWall(ClimbState.WALL_IDLE);
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
            ClimbSystem.faceWall(player, contact.wallNormal());
        }

        private static void buildCoordOnBegin(
            DynamicAnimation self,
            LivingEntityPatch<?> entitypatch,
            TransformSheet transformSheet
        ) {
            Vec3 start = entitypatch.getOriginal().position();
            float moveStart = EpicAscentAnimationConfig.dropDownMoveStart();
            float moveEnd = EpicAscentAnimationConfig.dropDownMoveEnd();
            float duration = Math.max(0.001F, moveEnd - moveStart);
            int steps = Math.max(2, Mth.ceil(duration * 20.0F));
            int startFrames = moveStart > 0.0F ? 2 : 1;
            Keyframe[] keyframes = new Keyframe[steps + startFrames];
            keyframes[0] = keyframe(0.0F, start);
            if (moveStart > 0.0F) {
                keyframes[1] = keyframe(moveStart, start);
            }

            for (int i = 1; i <= steps; i++) {
                float progress = i / (float) steps;
                double distanceProgress = distanceProgress(progress);
                float time = moveStart + duration * progress;
                Vec3 position = start.add(
                    0.0D,
                    -EpicAscentAnimationConfig.dropDownDistance() * distanceProgress,
                    0.0D
                );
                keyframes[i + startFrames - 1] = keyframe(time, position);
            }
            transformSheet.readFrom(new TransformSheet(keyframes));
        }

        private static double distanceProgress(float progress) {
            double fallEnd = EpicAscentAnimationConfig.dropDownFallEndProgress();
            double fallDistance = EpicAscentAnimationConfig.dropDownFallDistanceFraction();
            if (progress <= fallEnd) {
                double fallProgress = Mth.clamp(progress / fallEnd, 0.0D, 1.0D);
                return fallDistance * fallProgress * fallProgress;
            }

            double brakeEnd = EpicAscentAnimationConfig.dropDownBrakeEndProgress();
            if (progress < brakeEnd) {
                double brakeProgress = Mth.clamp((progress - fallEnd) / (brakeEnd - fallEnd), 0.0D, 1.0D);
                double easedBrake = 1.0D - Math.pow(1.0D - brakeProgress, 3.0D);
                return fallDistance + (1.0D - fallDistance) * easedBrake;
            }

            return 1.0D;
        }

        private static Keyframe keyframe(float time, Vec3 position) {
            return new Keyframe(time, JointTransform.translation(Vec3f.fromDoubleVector(position)));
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
            session.mode = ClimbMode.ACTION;
            session.state = ClimbState.NONE;
            session.stateTicks = 0;
            session.action.clear();
            session.clearInput();
            session.ledgeDropPending = true;
            session.ledgeDropStartTick = player.tickCount + 1;
            ClimbMovementDriver.applyVelocity(player, Vec3.ZERO);
            ClimbDebug.logLedgeDropStage("server_prepare_sync", player, session);
            return true;
        }

        public static boolean finish(ServerPlayer player, ClimbSession session) {
            if (!completeContactPull(player, session)) {
                return false;
            }
            ClimbActionRuntime.start(player, session, ClimbActionType.LEDGE_DROP_IDLE_BRIDGE);
            ClimbDebug.logLedgeDropStage("server_bridge_start", player, session);
            return true;
        }

        public static boolean updateContactPull(ServerPlayer player, ClimbSession session, float elapsed) {
            if (!session.action.ledgeDropContactLocked && !beginContactPull(player, session)) {
                return false;
            }
            if (session.action.ledgeDropPullComplete) {
                holdLockedContact(player, session);
                return true;
            }
            if (elapsed >= EpicAscentAnimationConfig.LEDGE_DROP_PULL_END_TIME) {
                completeContactPull(player, session);
                return true;
            }

            float pullDuration = Math.max(
                0.001F,
                EpicAscentAnimationConfig.LEDGE_DROP_PULL_END_TIME
                    - EpicAscentAnimationConfig.LEDGE_DROP_CONTACT_TIME
            );
            double progress = Mth.clamp(
                (elapsed - EpicAscentAnimationConfig.LEDGE_DROP_CONTACT_TIME) / pullDuration,
                0.0F,
                1.0F
            );
            Vec3 expectedPos = session.action.ledgeDropPullStartPos.lerp(session.anchorPos, progress);
            player.connection.teleport(
                expectedPos.x,
                expectedPos.y,
                expectedPos.z,
                player.getYRot(),
                player.getXRot()
            );
            player.setOnGround(false);
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
            ClimbMovementDriver.applyVelocity(player, Vec3.ZERO);
            ClimbSystem.faceWall(player, session.wallNormal, true);
            return true;
        }

        private static boolean beginContactPull(ServerPlayer player, ClimbSession session) {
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
                return false;
            }

            Vec3 targetPos = contact.anchorPos();
            Vec3 startPos = player.position();
            session.wallNormal = contact.wallNormal();
            session.anchorPos = targetPos;
            session.action.ledgeDropContactLocked = true;
            session.action.ledgeDropPullComplete = false;
            session.action.ledgeDropPullStartPos = startPos;
            player.setOnGround(false);
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
            ClimbSystem.faceWall(player, contact.wallNormal(), true);
            ClimbDebug.logLedgeDropStage("server_contact_acquired", player, session);
            return true;
        }

        private static boolean completeContactPull(ServerPlayer player, ClimbSession session) {
            if (session.action.ledgeDropPullComplete) {
                holdLockedContact(player, session);
                return true;
            }
            if (!session.action.ledgeDropContactLocked && !beginContactPull(player, session)) {
                return false;
            }

            Vec3 targetPos = session.anchorPos;
            if (player.position().distanceToSqr(targetPos) > 1.0E-6D) {
                player.connection.teleport(
                    targetPos.x,
                    targetPos.y,
                    targetPos.z,
                    player.getYRot(),
                    player.getXRot()
                );
            }
            session.action.ledgeDropPullComplete = true;
            player.setOnGround(false);
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
            ClimbMovementDriver.applyVelocity(player, Vec3.ZERO);
            ClimbSystem.faceWall(player, session.wallNormal, true);
            ClimbDebug.logLedgeDropStage("server_contact_locked", player, session);
            return true;
        }

        private static void holdLockedContact(ServerPlayer player, ClimbSession session) {
            Vec3 targetPos = session.anchorPos;
            if (targetPos.lengthSqr() >= 1.0E-6D && player.position().distanceToSqr(targetPos) > 1.0E-6D) {
                player.connection.teleport(
                    targetPos.x,
                    targetPos.y,
                    targetPos.z,
                    player.getYRot(),
                    player.getXRot()
                );
            }
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
            ClimbMovementDriver.applyVelocity(player, Vec3.ZERO);
            ClimbSystem.faceWall(player, session.wallNormal, true);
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
        private static final double INPUT_DOT = 0.60D;
        private static final double LEDGE_ENTRY_CROSSING_TOLERANCE = 0.03D;
        private static final double AIRBORNE_MOTION_EPSILON = 0.01D;
        private static final double LOCKED_WALL_TOP_TOLERANCE = 0.10D;
        private static final int LOW_WALL_JUMP_CANDIDATE_TICKS = 30;
        private static final float STAMINA_COST = 0.0F;

        private WallMount() {
        }

        public static boolean tryStart(ServerPlayer player, ClimbSession session, double previousY) {
            if (Math.abs(session.inputX) + Math.abs(session.inputY) < INPUT_DEADZONE) {
                return false;
            }

            float inputCameraYaw = inputCameraYaw(player, session);
            WallContact contact = WallContactSolver.findMountContact(
                player,
                session.inputX,
                session.inputY,
                inputCameraYaw
            );
            if (contact == null || !wantsMount(player, session, contact, inputCameraYaw)) {
                return false;
            }

            return tryStartWithContact(player, session, previousY, contact, true);
        }

        public static boolean tryStartFromSpiderExit(ServerPlayer player, ClimbSession session, double previousY) {
            if (player.onGround() || session.inputY < -INPUT_DEADZONE) {
                return false;
            }

            WallContact contact = WallContactSolver.findBestContact(
                player,
                player.position(),
                Vec3.ZERO,
                0.0F,
                0.0F
            );
            return contact != null && tryStartWithContact(player, session, previousY, contact, false);
        }

        private static boolean tryStartWithContact(
            ServerPlayer player,
            ClimbSession session,
            double previousY,
            WallContact contact,
            boolean allowSpiderYield
        ) {
            if (shouldYieldToVanillaClimbable(player, contact)) {
                if (ClimbDebug.ENABLED) {
                    BlockPos surfaceFront = contact.wallBlock().relative(contact.directionToWall().getOpposite());
                    TijonsEpicAscentMod.LOGGER.debug(
                        "[epicascent:vanilla_climbable_priority] player={} tick={} stage=mount_rejected wallBlock={} surfaceFront={}",
                        player.getGameProfile().getName(),
                        player.tickCount,
                        contact.wallBlock(),
                        surfaceFront
                    );
                }
                return false;
            }

            float inputCameraYaw = inputCameraYaw(player, session);

            LowWallClimbDetector.WallProfile wallProfile = LowWallClimbDetector.classify(player, contact);
            if (ClimbDebug.ENABLED && player.tickCount % 5 == 0) {
                TijonsEpicAscentMod.LOGGER.debug(
                    "[epicascent:low_wall_debug] stage=mount_decision player={} tick={} inputX={} inputY={} inputCameraYaw={} entityYaw={} class={} topY={} relativeHeight={} directionToWall={} wallBlock={} anchor={}",
                    player.getGameProfile().getName(),
                    player.tickCount,
                    session.inputX,
                    session.inputY,
                    inputCameraYaw,
                    player.getYRot(),
                    wallProfile.heightClass(),
                    wallProfile.wallTopY(),
                    wallProfile.relativeHeight(),
                    contact.directionToWall(),
                    contact.wallBlock(),
                    contact.anchorPos()
                );
            }
            if (ClimbDebug.ENABLED) {
                TijonsEpicAscentMod.LOGGER.debug(
                    "[epicascent:climb2:mount] player={} class={} topY={} relativeHeight={} wallBlock={} normal={}",
                    player.getGameProfile().getName(),
                    wallProfile.heightClass(),
                    wallProfile.wallTopY(),
                    wallProfile.relativeHeight(),
                    contact.wallBlock(),
                    contact.wallNormal()
                );
            }
            if (wallProfile.heightClass() == LowWallClimbDetector.HeightClass.UNKNOWN) {
                if (ClimbDebug.ENABLED) {
                    TijonsEpicAscentMod.LOGGER.debug(
                        "[epicascent:low_wall_debug] stage=unknown_rejected player={} tick={} directionToWall={} wallBlock={} surfaceBox={}",
                        player.getGameProfile().getName(),
                        player.tickCount,
                        contact.directionToWall(),
                        contact.wallBlock(),
                        contact.surfaceBox()
                    );
                }
                return false;
            }

            if (wallProfile.heightClass() == LowWallClimbDetector.HeightClass.TWO_BLOCK) {
                session.rememberLowWallJumpCandidate(
                    contact.wallBlock().getX(),
                    contact.wallBlock().getZ(),
                    wallProfile.wallTopY(),
                    player.tickCount + LOW_WALL_JUMP_CANDIDATE_TICKS
                );
            }

            if (matchesLowWallJumpCandidate(player, session, contact, wallProfile)) {
                LowWallClimbDetector.WallProfile lockedProfile = new LowWallClimbDetector.WallProfile(
                    LowWallClimbDetector.HeightClass.TWO_BLOCK,
                    session.lowWallJumpTopY,
                    session.lowWallJumpTopY - player.getY()
                );
                return tryStartJumpLedgeClimb(player, session, contact, lockedProfile, previousY);
            }

            if (wallProfile.heightClass() == LowWallClimbDetector.HeightClass.ONE_BLOCK) {
                return false;
            }

            if (allowSpiderYield
                && WomSpiderClimbCompat.shouldYieldWallMount(player, session.spiderClimbPriorityInput)) {
                if (ClimbDebug.ENABLED) {
                    TijonsEpicAscentMod.LOGGER.debug(
                        "[epicascent:wom_spider_priority] player={} tick={} result=yield wallBlock={} normal={}",
                        player.getGameProfile().getName(),
                        player.tickCount,
                        contact.wallBlock(),
                        contact.wallNormal()
                    );
                }
                return false;
            }

            boolean jumpWallMount = !player.onGround();
            session.beginWall(ClimbState.WALL_MOUNT);
            session.wallNormal = contact.wallNormal();
            session.mountTargetPos = contact.anchorPos();
            session.anchorPos = session.mountTargetPos;
            if (jumpWallMount) {
                player.setPos(session.mountTargetPos.x, session.mountTargetPos.y, session.mountTargetPos.z);
            }
            session.mountStartPos = player.position();
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
            ClimbSystem.faceWall(player, contact.wallNormal());
            ClimbActionRuntime.startWallMount(
                player,
                session,
                jumpWallMount ? ClimbActionType.JUMP_WALL_MOUNT : ClimbActionType.WALL_MOUNT
            );
            return true;
        }

        private static boolean shouldYieldToVanillaClimbable(ServerPlayer player, WallContact contact) {
            if (player.onClimbable()) {
                return true;
            }

            BlockPos surfaceFront = contact.wallBlock().relative(contact.directionToWall().getOpposite());
            for (int offsetY = -1; offsetY <= 1; offsetY++) {
                if (player.level().getBlockState(surfaceFront.offset(0, offsetY, 0)).is(BlockTags.CLIMBABLE)) {
                    return true;
                }
            }
            return false;
        }

        private static boolean tryStartJumpLedgeClimb(
            ServerPlayer player,
            ClimbSession session,
            WallContact mountContact,
            LowWallClimbDetector.WallProfile wallProfile,
            double previousY
        ) {
            double entryY = wallProfile.wallTopY() - EpicAscentAnimationConfig.LEDGE_CLIMB_ENTRY_BELOW_TOP;
            double triggerY = player.getY();
            if (!crossedLedgeEntryHeight(player, previousY, entryY)) {
                if (ClimbDebug.ENABLED && player.tickCount % 5 == 0) {
                    TijonsEpicAscentMod.LOGGER.debug(
                        "[epicascent:low_wall_debug] stage=waiting_for_jump_height player={} tick={} previousY={} currentY={} entryY={} deltaY={} onGround={} wallBlock={}",
                        player.getGameProfile().getName(),
                        player.tickCount,
                        previousY,
                        triggerY,
                        entryY,
                        player.getDeltaMovement().y,
                        player.onGround(),
                        mountContact.wallBlock()
                    );
                }
                return false;
            }

            LowWallClimbDetector.DirectLedgeEntry entry = LowWallClimbDetector.findLedgeEntry(
                player,
                mountContact,
                wallProfile
            );
            if (entry == null) {
                if (ClimbDebug.ENABLED && player.tickCount % 5 == 0) {
                    TijonsEpicAscentMod.LOGGER.debug(
                        "[epicascent:low_wall_debug] stage=jump_ledge_rejected player={} tick={} pos={} topY={} relativeHeight={} directionToWall={} wallBlock={} anchor={}",
                        player.getGameProfile().getName(),
                        player.tickCount,
                        player.position(),
                        wallProfile.wallTopY(),
                        wallProfile.relativeHeight(),
                        mountContact.directionToWall(),
                        mountContact.wallBlock(),
                        mountContact.anchorPos()
                    );
                }
                if (ClimbDebug.ENABLED) {
                    TijonsEpicAscentMod.LOGGER.debug(
                        "[epicascent:climb2:mount] player={} direct_ledge_blocked topY={} wallBlock={}",
                        player.getGameProfile().getName(),
                        wallProfile.wallTopY(),
                        mountContact.wallBlock()
                    );
                }
                return false;
            }

            SkillContainer container = EpicAscentSkills.wallClimbContainer(player);
            if (container == null || !WallClimbSkill.consumeActionStamina(container, ClimbActionType.LEDGE_CLIMB_UP)) {
                return false;
            }

            Vec3 entryPos = entry.position();
            WallContact entryContact = entry.contact();
            session.wallNormal = entryContact.wallNormal();
            session.anchorPos = entryContact.anchorPos();
            session.mountStartPos = player.position();
            session.mountTargetPos = entryPos;
            player.setNoGravity(true);
            player.fallDistance = 0.0F;
            ClimbSystem.faceWall(player, entryContact.wallNormal(), true);
            Vec3 entryCorrection = entryPos.subtract(session.mountStartPos);
            ClimbActionRuntime.startDirectLedgeClimb(player, session, entryCorrection);

            if (ClimbDebug.ENABLED) {
                TijonsEpicAscentMod.LOGGER.debug(
                    "[epicascent:low_wall_debug] stage=jump_ledge_started player={} tick={} startPos={} entryPos={} entryCorrection={} correctionDistance={} alignDuration={} previousY={} currentY={} entryY={} topY={} directionToWall={} mountBlock={} entryBlock={} entryAnchor={}",
                    player.getGameProfile().getName(),
                    player.tickCount,
                    session.mountStartPos,
                    entryPos,
                    entryCorrection,
                    entryCorrection.length(),
                    EpicAscentAnimationConfig.LEDGE_CLIMB_ENTRY_ALIGN_DURATION,
                    previousY,
                    triggerY,
                    entryY,
                    wallProfile.wallTopY(),
                    entryContact.directionToWall(),
                    mountContact.wallBlock(),
                    entryContact.wallBlock(),
                    entryContact.anchorPos()
                );
            }

            if (ClimbDebug.ENABLED) {
                TijonsEpicAscentMod.LOGGER.debug(
                    "[epicascent:climb2:mount] player={} direct_ledge_start entry={} topY={} anchor={} normal={}",
                    player.getGameProfile().getName(),
                    entryPos,
                    wallProfile.wallTopY(),
                    entryContact.anchorPos(),
                    entryContact.wallNormal()
                );
            }
            return true;
        }

        private static boolean matchesLowWallJumpCandidate(
            ServerPlayer player,
            ClimbSession session,
            WallContact contact,
            LowWallClimbDetector.WallProfile wallProfile
        ) {
            return session.lowWallJumpCandidate
                && player.tickCount <= session.lowWallJumpExpiresAtTick
                && contact.wallBlock().getX() == session.lowWallJumpBlockX
                && contact.wallBlock().getZ() == session.lowWallJumpBlockZ
                && Double.isFinite(wallProfile.wallTopY())
                && Math.abs(wallProfile.wallTopY() - session.lowWallJumpTopY) <= LOCKED_WALL_TOP_TOLERANCE;
        }

        private static boolean crossedLedgeEntryHeight(ServerPlayer player, double previousY, double entryY) {
            if (player.onGround() || !Double.isFinite(previousY)) {
                return false;
            }

            double currentY = player.getY();
            double verticalTravel = Math.abs(currentY - previousY);
            if (verticalTravel < AIRBORNE_MOTION_EPSILON
                && Math.abs(player.getDeltaMovement().y) < AIRBORNE_MOTION_EPSILON
                && player.fallDistance <= 0.0F) {
                return false;
            }

            double minY = Math.min(previousY, currentY) - LEDGE_ENTRY_CROSSING_TOLERANCE;
            double maxY = Math.max(previousY, currentY) + LEDGE_ENTRY_CROSSING_TOLERANCE;
            return entryY >= minY && entryY <= maxY;
        }

        public static float staminaCost() {
            return STAMINA_COST;
        }

        public static void configureAnimation(ActionAnimation animation) {
            animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.MOVE_VERTICAL, true);
            animation.addProperty(ActionAnimationProperty.MOVE_ON_LINK, false);
            animation.addProperty(
                ActionAnimationProperty.MOVE_TIME,
                TimePairList.create(0.0F, EpicAscentAnimationConfig.WALL_MOUNT_ANIMATION_DURATION)
            );
            animation.addProperty(
                ActionAnimationProperty.NO_GRAVITY_TIME,
                TimePairList.create(0.0F, EpicAscentAnimationConfig.WALL_MOUNT_ANIMATION_DURATION)
            );
            animation.addProperty(ActionAnimationProperty.COORD_SET_BEGIN, WallMount::buildCoordOnBegin);
            animation.addProperty(ActionAnimationProperty.COORD_SET_TICK, null);
            animation.addProperty(ActionAnimationProperty.COORD_GET, MoveCoordFunctions.WORLD_COORD);
        }

        public static void configureJumpAnimation(ActionAnimation animation) {
            animation.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
            animation.addProperty(ActionAnimationProperty.MOVE_VERTICAL, true);
            animation.addProperty(ActionAnimationProperty.MOVE_ON_LINK, false);
            animation.addProperty(
                ActionAnimationProperty.MOVE_TIME,
                TimePairList.create(0.0F, EpicAscentAnimationConfig.JUMP_WALL_MOUNT_ANIMATION_DURATION)
            );
            animation.addProperty(
                ActionAnimationProperty.NO_GRAVITY_TIME,
                TimePairList.create(0.0F, EpicAscentAnimationConfig.JUMP_WALL_MOUNT_ANIMATION_DURATION)
            );
            animation.addProperty(ActionAnimationProperty.COORD_SET_BEGIN, WallMount::buildJumpCoordOnBegin);
            animation.addProperty(ActionAnimationProperty.COORD_SET_TICK, null);
            animation.addProperty(ActionAnimationProperty.COORD_GET, MoveCoordFunctions.WORLD_COORD);
        }

        private static void buildCoordOnBegin(
            DynamicAnimation self,
            LivingEntityPatch<?> entitypatch,
            TransformSheet transformSheet
        ) {
            Vec3 start = entitypatch.getOriginal().position();
            Vec3 target = targetPosition(entitypatch, start);
            float animationDuration = EpicAscentAnimationConfig.WALL_MOUNT_ANIMATION_DURATION;
            float moveStart = EpicAscentAnimationConfig.WALL_MOUNT_MOVE_START;
            float moveDuration = Math.max(0.001F, EpicAscentAnimationConfig.WALL_MOUNT_MOVE_END - moveStart);
            int steps = Math.max(2, Mth.ceil(animationDuration * 20.0F));
            Keyframe[] keyframes = new Keyframe[steps + 1];

            for (int i = 0; i <= steps; i++) {
                float time = animationDuration * (i / (float) steps);
                float progress = Mth.clamp((time - moveStart) / moveDuration, 0.0F, 1.0F);
                double eased = progress * progress * (3.0D - 2.0D * progress);
                keyframes[i] = keyframe(time, start.lerp(target, eased));
            }

            transformSheet.readFrom(new TransformSheet(keyframes));
            if (ClimbDebug.ENABLED) {
                TijonsEpicAscentMod.LOGGER.debug(
                    "[epicascent:wall_mount_debug] stage=curve_begin side={} tick={} start={} target={} delta={} moveStart={} moveEnd={}",
                    entitypatch.isLogicalClient() ? "client" : "server",
                    entitypatch.getOriginal().tickCount,
                    start,
                    target,
                    target.subtract(start),
                    EpicAscentAnimationConfig.WALL_MOUNT_MOVE_START,
                    EpicAscentAnimationConfig.WALL_MOUNT_MOVE_END
                );
            }
        }

        private static void buildJumpCoordOnBegin(
            DynamicAnimation self,
            LivingEntityPatch<?> entitypatch,
            TransformSheet transformSheet
        ) {
            Vec3 start = entitypatch.getOriginal().position();
            Vec3 target = targetPosition(entitypatch, start);
            transformSheet.readFrom(new TransformSheet(new Keyframe[] {
                keyframe(0.0F, target),
                keyframe(EpicAscentAnimationConfig.JUMP_WALL_MOUNT_ANIMATION_DURATION, target)
            }));
            if (ClimbDebug.ENABLED) {
                TijonsEpicAscentMod.LOGGER.debug(
                    "[epicascent:jump_wall_mount] stage=curve_begin side={} tick={} start={} target={} delta={} wallDistanceLocked=true",
                    entitypatch.isLogicalClient() ? "client" : "server",
                    entitypatch.getOriginal().tickCount,
                    start,
                    target,
                    target.subtract(start)
                );
            }
        }

        private static Vec3 targetPosition(LivingEntityPatch<?> entitypatch, Vec3 fallback) {
            if (entitypatch.isLogicalClient()) {
                WallMountCurveCache.Snapshot snapshot = WallMountCurveCache.read(entitypatch.getOriginal().tickCount);
                if (snapshot.sequence() >= 0) {
                    return snapshot.targetPos();
                }
            }

            if (!(entitypatch instanceof PlayerPatch<?> playerPatch)) {
                return fallback;
            }
            SkillContainer container = EpicAscentSkills.wallClimbContainer(playerPatch);
            if (container == null) {
                return fallback;
            }
            int actionId = container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_ACTION.get());
            return actionId == ClimbActionType.WALL_MOUNT.ordinal()
                || actionId == ClimbActionType.JUMP_WALL_MOUNT.ordinal()
                ? container.getDataManager().getDataValue(EpicAscentSkillDataKeys.CLIMB_ANCHOR_POS.get())
                : fallback;
        }

        private static Keyframe keyframe(float time, Vec3 position) {
            return new Keyframe(time, JointTransform.translation(Vec3f.fromDoubleVector(position)));
        }

        private static float inputCameraYaw(ServerPlayer player, ClimbSession session) {
            return Float.isFinite(session.inputCameraYaw) ? session.inputCameraYaw : player.getYRot();
        }

        private static boolean wantsMount(
            ServerPlayer player,
            ClimbSession session,
            WallContact contact,
            float inputCameraYaw
        ) {
            if (Math.abs(session.inputX) + Math.abs(session.inputY) < INPUT_DEADZONE) {
                return false;
            }

            Vec3 wanted = ClimbOrientation.inputWorldVector(inputCameraYaw, session.inputX, session.inputY);
            Vec3 directionToWall = ClimbOrientation.directionVector(contact.directionToWall());
            if (wanted.lengthSqr() < 1.0E-6D
                || directionToWall.lengthSqr() < 1.0E-6D
                || wanted.dot(directionToWall) <= INPUT_DOT) {
                return false;
            }

            return true;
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
            animation.addProperty(ActionAnimationProperty.MOVE_TIME, TimePairList.create(0.0F, EpicAscentAnimationConfig.LEAP_UP_ANIMATION_DURATION));
            animation.addProperty(ActionAnimationProperty.NO_GRAVITY_TIME, TimePairList.create(0.0F, EpicAscentAnimationConfig.LEAP_UP_ANIMATION_DURATION));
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

            float moveStart = EpicAscentAnimationConfig.leapUpMoveStart();
            float moveEnd = EpicAscentAnimationConfig.leapUpMoveEnd();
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
            ClimbDebug.logLeapServer("plan_ready", player, session, Float.NaN, Float.NaN);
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

            float moveStart = EpicAscentAnimationConfig.leapUpMoveStart();
            float moveEnd = EpicAscentAnimationConfig.leapUpMoveEnd();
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
                curveMode,
                EpicAscentAnimationConfig.leapUpStartSpeed(),
                EpicAscentAnimationConfig.leapUpEndSpeed()
            );
            double wallStickDistance = EpicAscentAnimationConfig.leapUpWallStickSpeed() * durationSeconds * 20.0D * progress;
            Vec3 wallStick = wallNormal == null ? Vec3.ZERO : wallNormal.scale(-wallStickDistance);
            return new Vec3(0.0D, verticalDistance, 0.0D).add(wallStick);
        }

        private static double integratedSpeed(
            float progress,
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
            double fullCurveIntegral = switch (curveMode) {
                case EASE_OUT_CUBIC -> 0.25D;
                case QUADRATIC_DECAY -> 1.0D / 3.0D;
            };
            double fullDistanceInTicks = endSpeed + (startSpeed - endSpeed) * fullCurveIntegral;
            if (Math.abs(fullDistanceInTicks) < 1.0E-8D) {
                return 0.0D;
            }

            double targetDistance = switch (curveMode) {
                case EASE_OUT_CUBIC -> EpicAscentAnimationConfig.leapUpEaseOutCubicDistance();
                case QUADRATIC_DECAY -> EpicAscentAnimationConfig.leapUpQuadraticDecayDistance();
            };
            return distanceInTicks / fullDistanceInTicks * targetDistance;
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

}
