package net.efkrdnz.minefinitygauntlet.procedures;

import java.util.List;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.entity.BlackholeEntity;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModEntities;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;

@EventBusSubscriber
public class SingularityTickProcedure {
    @SubscribeEvent
    public static void onPlayerTick(Post event) {
        execute(event.getEntity());
    }

    public static void execute(Entity entity) {
        if (entity != null) {
            Level level = entity.level();
            boolean holding = entity instanceof Player player
                && GauntletStones.hasCarriedStone(player, 0)
                && entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).singularity;
            if (!level.isClientSide()) {
                Vec3 playerPos = entity.position();
                AABB searchBox = new AABB(
                    playerPos.x - 100.0, playerPos.y - 100.0, playerPos.z - 100.0, playerPos.x + 100.0, playerPos.y + 100.0, playerPos.z + 100.0
                );
                List<BlackholeEntity> nearbyHoles = level.getEntitiesOfClass(BlackholeEntity.class, searchBox, e -> {
                    Entity owner = e.getOwner();
                    return owner != null && owner.getUUID().equals(entity.getUUID());
                });
                if (!holding) {
                    for (BlackholeEntity blackhole : nearbyHoles) {
                        if (blackhole.isCharging()) {
                            blackhole.setCharging(false);
                        }
                    }
                } else {
                    BlackholeEntity targetBlackhole = null;
                    Vec3 playerLook = entity.getLookAngle();
                    Vec3 eyePos = entity.getEyePosition();

                    for (BlackholeEntity blackhole : nearbyHoles) {
                        if (blackhole.isCharging()
                            && isPlayerLookingAtBlackhole(eyePos, playerLook, blackhole)
                            && (targetBlackhole == null || blackhole.distanceTo(entity) < targetBlackhole.distanceTo(entity))) {
                            targetBlackhole = blackhole;
                        }
                    }

                    if (targetBlackhole != null) {
                        int currentSize = targetBlackhole.getEntityData().get(BlackholeEntity.DATA_size);
                        targetBlackhole.getEntityData().set(BlackholeEntity.DATA_size, currentSize + 1);
                    } else {
                        Vec3 spawnPos = playerPos.add(playerLook.scale(5.0));
                        Vec3 horizontalVelocity = new Vec3(playerLook.x, 0.0, playerLook.z).normalize().scale(0.15);
                        BlackholeEntity blackhole = new BlackholeEntity(MinefinityGauntletModEntities.BLACKHOLE.get(), level);
                        blackhole.moveTo(spawnPos.x, spawnPos.y + 1.5, spawnPos.z, 0.0F, 0.0F);
                        blackhole.setYRot(entity.getYRot());
                        blackhole.yBodyRot = entity.getYRot();
                        blackhole.setYHeadRot(entity.getYRot());
                        blackhole.getEntityData().set(BlackholeEntity.DATA_size, 1);
                        blackhole.setOwner(entity);
                        blackhole.setTargetDirection(playerLook);
                        blackhole.setInitialVelocity(horizontalVelocity);
                        blackhole.setCharging(true);
                        level.addFreshEntity(blackhole);
                    }

                    if (level instanceof ServerLevel serverLevel && entity.tickCount % 2 == 0) {
                        Vec3 handPos = playerPos.add(0.0, entity.getEyeHeight() - 0.3, 0.0);
                        Vec3 rightVec = playerLook.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
                        Vec3 particlePos = handPos.add(rightVec.scale(0.5)).add(playerLook.scale(0.3));
                        serverLevel.sendParticles(ParticleTypes.PORTAL, particlePos.x, particlePos.y, particlePos.z, 3, 0.1, 0.1, 0.1, 0.02);
                    }
                }
            }
        }
    }

    private static boolean isPlayerLookingAtBlackhole(Vec3 eyePos, Vec3 lookVec, BlackholeEntity blackhole) {
        Vec3 blackholePos = blackhole.position().add(0.0, blackhole.getBbHeight() * 0.5, 0.0);
        Vec3 toBlackhole = blackholePos.subtract(eyePos);
        double distance = toBlackhole.length();
        if (distance < 0.1) {
            return true;
        }

        Vec3 toBlackholeNorm = toBlackhole.normalize();
        double dotProduct = lookVec.dot(toBlackholeNorm);
        double angle = Math.acos(Math.max(-1.0, Math.min(1.0, dotProduct)));
        double angleDegrees = Math.toDegrees(angle);
        int size = blackhole.getEntityData().get(BlackholeEntity.DATA_size);
        float visualRadius = 0.5F + size * 0.115F;
        double angularSize = Math.atan(visualRadius / distance);
        double angularSizeDegrees = Math.toDegrees(angularSize);
        double tolerance = angularSizeDegrees + 5.0;
        return angleDegrees <= tolerance;
    }
}
