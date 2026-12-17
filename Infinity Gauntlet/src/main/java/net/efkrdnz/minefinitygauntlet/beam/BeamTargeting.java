package net.efkrdnz.minefinitygauntlet.beam;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class BeamTargeting {
    private static final int MAX_POWER_TARGETS = 16;

    private BeamTargeting() {
    }

    public static BeamTargeting.BeamTrace trace(Level level, LivingEntity source, BeamAbilityType type) {
        return trace(level, source, type, 1.0F);
    }

    public static BeamTargeting.BeamTrace trace(Level level, LivingEntity source, BeamAbilityType type, float partialTick) {
        Vec3 eye = source.getEyePosition(partialTick);
        Vec3 viewDirection = source.getViewVector(partialTick).normalize();
        Vec3 palm = BeamOrigin.worldPalm(source, viewDirection, partialTick);
        Vec3 maximumAim = eye.add(viewDirection.scale(type.range()));
        BlockHitResult aimHit = clip(level, source, eye, maximumAim);
        Vec3 aimedEnd = aimHit.getType() == Type.MISS ? maximumAim : aimHit.getLocation();
        if (type == BeamAbilityType.SOUL) {
            LivingEntity target = findSoulTarget(level, source, eye, palm, viewDirection, partialTick, type);
            if (target != null) {
                Vec3 targetPoint = target.getPosition(partialTick).add(0.0, target.getBbHeight() * 0.56, 0.0);
                Vec3 direction = targetPoint.subtract(palm).normalize();
                return new BeamTargeting.BeamTrace(palm, direction, targetPoint, List.of(target), false);
            }
        }

        BlockHitResult palmHit = clip(level, source, palm, aimedEnd);
        Vec3 beamEnd = palmHit.getType() == Type.MISS ? aimedEnd : palmHit.getLocation();
        Vec3 beamVector = beamEnd.subtract(palm);
        Vec3 beamDirection = beamVector.lengthSqr() < 1.0E-7 ? viewDirection : beamVector.normalize();
        List<LivingEntity> targets = type == BeamAbilityType.POWER ? findPowerTargets(level, source, palm, beamEnd, type.hitRadius()) : List.of();
        boolean hitBlock = palmHit.getType() != Type.MISS || aimHit.getType() != Type.MISS;
        return new BeamTargeting.BeamTrace(palm, beamDirection, beamEnd, targets, hitBlock);
    }

    private static List<LivingEntity> findPowerTargets(Level level, LivingEntity source, Vec3 start, Vec3 end, double hitRadius) {
        AABB searchBounds = new AABB(start, end).inflate(hitRadius + 1.0);
        List<BeamTargeting.EntityIntersection> intersections = new ArrayList<>();

        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, searchBounds, entity -> canHit(source, entity))) {
            AABB hitBox = candidate.getBoundingBox().inflate(hitRadius);
            Optional<Vec3> clipped = hitBox.clip(start, end);
            if (!clipped.isEmpty() || hitBox.contains(start)) {
                Vec3 point = clipped.orElse(start);
                intersections.add(new BeamTargeting.EntityIntersection(candidate, point, start.distanceToSqr(point)));
            }
        }

        intersections.sort(Comparator.comparingDouble(BeamTargeting.EntityIntersection::distanceSquared));
        return intersections.stream().limit(16L).map(BeamTargeting.EntityIntersection::entity).toList();
    }

    private static LivingEntity findSoulTarget(
        Level level, LivingEntity source, Vec3 eye, Vec3 palm, Vec3 viewDirection, float partialTick, BeamAbilityType type
    ) {
        AABB searchBounds = source.getBoundingBox().expandTowards(viewDirection.scale(type.range())).inflate(4.0);
        LivingEntity bestTarget = null;
        double bestScore = Double.MAX_VALUE;

        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, searchBounds, entity -> canHit(source, entity))) {
            Vec3 targetPoint = candidate.getPosition(partialTick).add(0.0, candidate.getBbHeight() * 0.56, 0.0);
            Vec3 toTarget = targetPoint.subtract(eye);
            double distance = toTarget.length();
            if (!(distance < 0.35) && !(distance > type.range())) {
                double alongAim = toTarget.dot(viewDirection);
                if (!(alongAim <= 0.0)) {
                    double missDistance = Math.sqrt(Math.max(0.0, toTarget.lengthSqr() - alongAim * alongAim));
                    double assistRadius = type.hitRadius() + Math.min(1.35, distance * 0.055) + candidate.getBbWidth() * 0.25;
                    if (!(missDistance > assistRadius) && hasClearPath(level, source, eye, targetPoint) && hasClearPath(level, source, palm, targetPoint)) {
                        double score = missDistance / assistRadius + distance / type.range() * 0.075;
                        if (score < bestScore) {
                            bestScore = score;
                            bestTarget = candidate;
                        }
                    }
                }
            }
        }

        return bestTarget;
    }

    static boolean hasClearPath(Level level, LivingEntity source, Vec3 start, Vec3 end) {
        BlockHitResult hit = clip(level, source, start, end);
        return hit.getType() == Type.MISS || start.distanceToSqr(hit.getLocation()) + 0.04 >= start.distanceToSqr(end);
    }

    private static BlockHitResult clip(Level level, LivingEntity source, Vec3 start, Vec3 end) {
        return level.clip(new ClipContext(start, end, Block.COLLIDER, Fluid.NONE, source));
    }

    static boolean canHit(LivingEntity source, LivingEntity candidate) {
        return candidate != source && candidate.isAlive() && !candidate.isSpectator() && candidate.isPickable();
    }

    public record BeamTrace(Vec3 start, Vec3 direction, Vec3 end, List<LivingEntity> targets, boolean hitBlock) {
        public LivingEntity primaryTarget() {
            return this.targets.isEmpty() ? null : this.targets.getFirst();
        }
    }

    private record EntityIntersection(LivingEntity entity, Vec3 point, double distanceSquared) {
    }
}
