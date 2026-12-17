package net.efkrdnz.minefinityspiderman.server;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.efkrdnz.minefinityspiderman.network.SpiderSensePayload;
import net.efkrdnz.minefinityspiderman.registry.SpidermanSuits;
import net.efkrdnz.minefinityspiderman.sense.ThreatLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "minefinity_spiderman")
public final class SpiderSenseHandler {
    private static final double AMBIENT_RANGE = 20.0;
    private static final double PROJECTILE_RANGE = 28.0;
    private static final double IMMINENT_RANGE = 4.5;
    private static final int SCAN_INTERVAL_TICKS = 4;
    private static final Map<UUID, List<SpiderSensePayload.Threat>> LAST = new HashMap<>();

    private SpiderSenseHandler() {
    }

    @SubscribeEvent
    public static void onPlayerTick(Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 4 == 0) {
            if (!SuitAbilityHandler.isActive(player, SpidermanSuits.SPIDER_SENSE)) {
                if (LAST.remove(player.getUUID()) != null) {
                    PacketDistributor.sendToPlayer(player, SpiderSensePayload.EMPTY);
                }
            } else {
                List<SpiderSensePayload.Threat> threats = scan(player);
                List<SpiderSensePayload.Threat> previous = LAST.get(player.getUUID());
                if (!threats.equals(previous)) {
                    LAST.put(player.getUUID(), threats);
                    PacketDistributor.sendToPlayer(player, new SpiderSensePayload(threats));
                }
            }
        }
    }

    private static List<SpiderSensePayload.Threat> scan(ServerPlayer player) {
        double reach = Math.max(20.0, 28.0);
        AABB box = player.getBoundingBox().inflate(reach);
        Map<Integer, ThreatLevel> found = new HashMap<>();

        for (Entity entity : player.level().getEntities(player, box)) {
            ThreatLevel level = classify(player, entity);
            if (level != null) {
                found.merge(entity.getId(), level, ThreatLevel::or);
            }
        }

        List<SpiderSensePayload.Threat> threats = new ArrayList<>(found.size());
        found.forEach((id, levelx) -> threats.add(new SpiderSensePayload.Threat(id, levelx)));
        threats.sort(Comparator.<SpiderSensePayload.Threat>comparingInt(threat -> -threat.level().rank()).thenComparingInt(SpiderSensePayload.Threat::entityId));
        return threats.size() > 48 ? new ArrayList<>(threats.subList(0, 48)) : threats;
    }

    private static ThreatLevel classify(ServerPlayer player, Entity entity) {
        if (!entity.isAlive()) {
            return null;
        } else if (entity instanceof Projectile projectile) {
            return classifyProjectile(player, projectile);
        } else if (entity instanceof LivingEntity living && entity instanceof Enemy) {
            double distance = living.distanceTo(player);
            if (distance > 20.0) {
                return null;
            } else {
                boolean hunting = living instanceof Mob mob && mob.getTarget() == player;
                if (hunting && distance <= 4.5) {
                    return ThreatLevel.IMMINENT;
                } else {
                    return hunting ? ThreatLevel.HUNTING : ThreatLevel.AMBIENT;
                }
            }
        } else {
            return null;
        }
    }

    private static ThreatLevel classifyProjectile(ServerPlayer player, Projectile projectile) {
        if (projectile.getOwner() == player) {
            return null;
        }

        Vec3 toPlayer = player.position().add(0.0, player.getBbHeight() * 0.5, 0.0).subtract(projectile.position());
        double distance = toPlayer.length();
        if (!(distance > 28.0) && !(distance < 1.0E-4)) {
            Vec3 velocity = projectile.getDeltaMovement();
            double speed = velocity.length();
            if (speed < 0.05) {
                return null;
            }

            double closing = velocity.scale(1.0 / speed).dot(toPlayer.scale(1.0 / distance));
            return closing > 0.75 ? ThreatLevel.IMMINENT : null;
        } else {
            return null;
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent event) {
        LAST.remove(event.getEntity().getUUID());
    }
}
