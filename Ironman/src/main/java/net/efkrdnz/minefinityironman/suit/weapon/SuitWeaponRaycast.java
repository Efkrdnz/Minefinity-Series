package net.efkrdnz.minefinityironman.suit.weapon;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import org.jetbrains.annotations.Nullable;

public final class SuitWeaponRaycast {
    private SuitWeaponRaycast() {
    }

    public static SuitWeaponRaycast.Trace firstLiving(ServerPlayer player, Vec3 origin, Vec3 direction, double range, double inflate) {
        Vec3 normalized = direction.lengthSqr() > 1.0E-7 ? direction.normalize() : player.getLookAngle();
        Vec3 terrainEnd = terrainEnd(player, origin, normalized, range);
        LivingEntity closest = null;
        Vec3 closestPoint = terrainEnd;
        double closestDistance = origin.distanceToSqr(terrainEnd);

        for (LivingEntity candidate : player.serverLevel()
            .getEntitiesOfClass(LivingEntity.class, new AABB(origin, terrainEnd).inflate(inflate), entity -> canDamage(player, entity))) {
            Optional<Vec3> intersection = candidate.getBoundingBox().inflate(inflate).clip(origin, terrainEnd);
            if (!intersection.isEmpty()) {
                double distance = origin.distanceToSqr(intersection.get());
                if (distance < closestDistance) {
                    closest = candidate;
                    closestPoint = intersection.get();
                    closestDistance = distance;
                }
            }
        }

        return new SuitWeaponRaycast.Trace(closestPoint, closest);
    }

    public static Vec3 terrainEnd(ServerPlayer player, Vec3 origin, Vec3 direction, double range) {
        Vec3 normalized = direction.lengthSqr() > 1.0E-7 ? direction.normalize() : player.getLookAngle();
        Vec3 maximumEnd = origin.add(normalized.scale(range));
        HitResult terrainHit = player.serverLevel().clip(new ClipContext(origin, maximumEnd, Block.COLLIDER, Fluid.NONE, player));
        return terrainHit.getType() == Type.MISS ? maximumEnd : terrainHit.getLocation();
    }

    public static List<LivingEntity> livingAlong(ServerPlayer player, Vec3 origin, Vec3 end, double radius) {
        return player.serverLevel()
            .getEntitiesOfClass(LivingEntity.class, new AABB(origin, end).inflate(radius), entity -> canDamage(player, entity))
            .stream()
            .filter(entity -> entity.getBoundingBox().inflate(radius).clip(origin, end).isPresent())
            .sorted(Comparator.comparingDouble(entity -> origin.distanceToSqr(entity.position())))
            .toList();
    }

    public static boolean canDamage(ServerPlayer player, LivingEntity candidate) {
        return candidate != player && candidate.isAlive() && !player.isAlliedTo(candidate) && !candidate.isAlliedTo(player);
    }

    public record Trace(Vec3 end, @Nullable LivingEntity target) {
    }
}
