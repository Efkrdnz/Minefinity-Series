package net.efkrdnz.minefinityspiderman.server;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import net.efkrdnz.minefinityspiderman.link.WebAnchor;
import net.efkrdnz.minefinityspiderman.link.WebAnchorContext;
import net.efkrdnz.minefinityspiderman.link.WebCollisionSource;
import net.efkrdnz.minefinityspiderman.link.WebGrounding;
import net.efkrdnz.minefinityspiderman.link.WebLine;
import net.efkrdnz.minefinityspiderman.link.WebRope;
import net.efkrdnz.minefinityspiderman.network.WebLinkSyncPayload;
import net.efkrdnz.minefinityspiderman.restraint.WebRestraint;
import net.efkrdnz.minefinityspiderman.restraint.WebRestraintHandler;
import net.efkrdnz.minefinityspiderman.suit.SpidermanSuitAccess;
import net.efkrdnz.minefinityspiderman.suit.WebStyle;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent.Post;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "minefinity_spiderman")
public final class WebLinkHandler {
    private static final double RANGE = 48.0;
    private static final double WEB_HIT_RADIUS = 0.55;
    private static final double MIN_LINK_LENGTH = 1.0;
    private static final double PULL_STRENGTH = 0.16;
    private static final double MAX_IMPULSE = 0.75;
    private static final double OUTWARD_DAMPING = 0.85;
    private static final double RESTRAINT_PER_LINK = 1.5;
    private static final int MAX_LINES_PER_PLAYER = 24;
    private static final int SYNC_RADIUS = 128;
    private static final Map<ResourceKey<Level>, Map<Integer, WebLine>> LINES = new HashMap<>();
    private static final Map<UUID, Deque<Integer>> OWNED = new HashMap<>();
    private static final double ENTITY_GRIP_MARGIN = 0.3;
    private static final Map<String, WebAnchor> PENDING = new HashMap<>();
    private static int nextLineId = 1;

    private WebLinkHandler() {
    }

    private static List<WebRope> collidableRopes(Level level, AABB box) {
        Map<Integer, WebLine> levelLines = LINES.get(level.dimension());
        if (levelLines != null && !levelLines.isEmpty()) {
            WebGrounding.Lookup lookup = lookupFor(levelLines);
            List<WebRope> ropes = new ArrayList<>();

            for (WebLine line : levelLines.values()) {
                WebRope rope = line.rope();
                if (rope != null
                    && rope.isSettled()
                    && WebGrounding.isWalkable(line.start(), line.end(), lookup)
                    && WebCollisionSource.bounds(rope).intersects(box)) {
                    ropes.add(rope);
                }
            }

            return ropes;
        } else {
            return List.of();
        }
    }

    private static WebGrounding.Lookup lookupFor(final Map<Integer, WebLine> levelLines) {
        return new WebGrounding.Lookup() {
            @Override
            public WebAnchor start(int lineId) {
                WebLine line = levelLines.get(lineId);
                return line == null ? null : line.start();
            }

            @Override
            public WebAnchor end(int lineId) {
                WebLine line = levelLines.get(lineId);
                return line == null ? null : line.end();
            }
        };
    }

    public static boolean beginLink(ServerPlayer player, WebShooterArm arm) {
        WebAnchor anchor = raycastAnchor(player);
        if (anchor == null) {
            PENDING.remove(pendingKey(player, arm));
            return false;
        } else {
            PENDING.put(pendingKey(player, arm), anchor);
            return true;
        }
    }

    public static boolean completeLink(ServerPlayer player, WebShooterArm arm) {
        WebAnchor start = PENDING.remove(pendingKey(player, arm));
        if (start != null && player.level() instanceof ServerLevel level) {
            WebAnchor end = raycastAnchor(player);
            if (end == null) {
                return false;
            }

            WebAnchorContext context = contextFor(level);
            Vec3 startPoint = start.position(context);
            Vec3 endPoint = end.position(context);
            if (startPoint != null && endPoint != null) {
                double length = startPoint.distanceTo(endPoint);
                if (length < 1.0) {
                    return false;
                }

                WebLine line = new WebLine(
                    nextLineId++,
                    player.getUUID(),
                    start,
                    end,
                    length,
                    SpidermanSuitAccess.poweredSuit(player).map(suit -> suit.webStyle() == WebStyle.SYMBIOTE).orElse(false)
                );
                lines(level).put(line.id(), line);
                trackOwnership(level, player.getUUID(), line.id());
                syncLine(level, line, true);
                return true;
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    private static WebAnchor raycastAnchor(ServerPlayer player) {
        if (player.level() instanceof ServerLevel level) {
            Vec3 eye = player.getEyePosition();
            Vec3 end = eye.add(player.getLookAngle().scale(48.0));
            BlockHitResult blockHit = level.clip(new ClipContext(eye, end, Block.COLLIDER, Fluid.NONE, player));
            Vec3 limit = blockHit.getType() == Type.BLOCK ? blockHit.getLocation() : end;
            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                level, player, eye, limit, new AABB(eye, limit).inflate(1.0), candidate -> candidate != player && candidate.isPickable() && candidate.isAlive()
            );
            if (entityHit != null) {
                Entity target = entityHit.getEntity();
                Vec3 struck = target.getBoundingBox().inflate(0.3).clip(eye, limit).orElse(target.position());
                return new WebAnchor.OnEntity(target.getId(), struck.subtract(target.position()));
            } else {
                WebAnchor webAnchor = raycastWeb(level, eye, limit);
                if (webAnchor != null) {
                    return webAnchor;
                } else {
                    return blockHit.getType() == Type.BLOCK ? new WebAnchor.OnBlock(blockHit.getLocation()) : null;
                }
            }
        } else {
            return null;
        }
    }

    public static Vec3 raycastLinePoint(ServerLevel level, Vec3 from, Vec3 to, double radius) {
        WebLinkHandler.WebHit hit = raycastLine(level, from, to, radius);
        return hit == null ? null : hit.point();
    }

    private static WebAnchor raycastWeb(ServerLevel level, Vec3 from, Vec3 to) {
        WebLinkHandler.WebHit hit = raycastLine(level, from, to, 0.55);
        return hit == null ? null : new WebAnchor.OnWeb(hit.lineId(), hit.t());
    }

    private static WebLinkHandler.WebHit raycastLine(ServerLevel level, Vec3 from, Vec3 to, double radius) {
        Map<Integer, WebLine> levelLines = LINES.get(level.dimension());
        if (levelLines != null && !levelLines.isEmpty()) {
            Vec3 ray = to.subtract(from);
            double rayLength = ray.length();
            if (rayLength < 1.0E-4) {
                return null;
            }

            Vec3 direction = ray.scale(1.0 / rayLength);
            WebLinkHandler.WebHit best = null;
            double bestAlong = Double.MAX_VALUE;

            for (WebLine line : levelLines.values()) {
                if (line.rope() != null) {
                    int points = line.rope().pointCount();

                    for (int index = 0; index < points; index++) {
                        Vec3 point = line.rope().point(index);
                        double along = point.subtract(from).dot(direction);
                        if (!(along < 0.0) && !(along > rayLength) && !(along >= bestAlong) && !(point.distanceTo(from.add(direction.scale(along))) > radius)) {
                            bestAlong = along;
                            best = new WebLinkHandler.WebHit(line.id(), (double)index / (points - 1), point);
                        }
                    }
                }
            }

            return best;
        } else {
            return null;
        }
    }

    @SubscribeEvent
    public static void onLevelTick(Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            Map<Integer, WebLine> levelLines = LINES.get(level.dimension());
            if (levelLines != null && !levelLines.isEmpty()) {
                WebAnchorContext context = contextFor(level);
                Map<LivingEntity, Integer> boundCounts = new HashMap<>();
                Iterator<Entry<Integer, WebLine>> iterator = levelLines.entrySet().iterator();

                while (iterator.hasNext()) {
                    WebLine line = iterator.next().getValue();
                    line.age();
                    if (line.reelsTogether()) {
                        line.contract();
                    }

                    if (!line.isExpired() && line.simulate(context)) {
                        applyConstraint(line, context, boundCounts);
                    } else {
                        iterator.remove();
                        releaseOwnership(line);
                        syncLine(level, line, false);
                    }
                }

                boundCounts.forEach((entity, count) -> WebRestraintHandler.holdRestraint(entity, count.intValue() * 1.5));
            }
        }
    }

    private static void applyConstraint(WebLine line, WebAnchorContext context, Map<LivingEntity, Integer> boundCounts) {
        Vec3 startPoint = line.start().position(context);
        Vec3 endPoint = line.end().position(context);
        if (startPoint != null && endPoint != null) {
            LivingEntity startEntity = livingAt(line.start(), context);
            LivingEntity endEntity = livingAt(line.end(), context);
            if (startEntity != null || endEntity != null) {
                if (startEntity != null && line.end().isFixed()) {
                    boundCounts.merge(startEntity, 1, Integer::sum);
                }

                if (endEntity != null && line.start().isFixed()) {
                    boundCounts.merge(endEntity, 1, Integer::sum);
                }

                Vec3 span = endPoint.subtract(startPoint);
                double distance = span.length();
                double excess = distance - line.restLength();
                if (!(excess <= 0.0) && !(distance < 1.0E-4)) {
                    Vec3 direction = span.scale(1.0 / distance);
                    double correction = excess * 0.16;
                    if (startEntity != null && endEntity != null) {
                        double startMass = WebRestraint.threshold(startEntity);
                        double endMass = WebRestraint.threshold(endEntity);
                        double total = startMass + endMass;
                        if (total <= 0.0) {
                            total = 1.0;
                        }

                        push(startEntity, direction, correction * (endMass / total));
                        push(endEntity, direction.scale(-1.0), correction * (startMass / total));
                    } else if (startEntity != null) {
                        push(startEntity, direction, correction);
                    } else {
                        push(endEntity, direction.scale(-1.0), correction);
                    }
                }
            }
        }
    }

    private static void push(LivingEntity entity, Vec3 toward, double magnitude) {
        Vec3 velocity = entity.getDeltaMovement();
        double outward = -velocity.dot(toward);
        if (outward > 0.0) {
            velocity = velocity.add(toward.scale(outward * 0.85));
        }

        velocity = velocity.add(toward.scale(Math.min(magnitude, 0.75)));
        entity.setDeltaMovement(velocity);
        entity.hasImpulse = true;
        entity.hurtMarked = true;
        entity.fallDistance = 0.0F;
    }

    private static LivingEntity livingAt(WebAnchor anchor, WebAnchorContext context) {
        if (anchor instanceof WebAnchor.OnEntity onEntity) {
            return context.entity(onEntity.entityId()) instanceof LivingEntity living ? living : null;
        } else {
            return null;
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            resend(player);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            resend(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent event) {
        UUID playerId = event.getEntity().getUUID();
        PENDING.keySet().removeIf(key -> key.startsWith(playerId.toString()));
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LINES.clear();
        OWNED.clear();
        PENDING.clear();
        nextLineId = 1;
    }

    private static void resend(ServerPlayer player) {
        if (player.level() instanceof ServerLevel level) {
            Map<Integer, WebLine> levelLines = LINES.get(level.dimension());
            if (levelLines != null) {
                for (WebLine line : new ArrayList<>(levelLines.values())) {
                    PacketDistributor.sendToPlayer(player, WebLinkSyncPayload.of(line, true));
                }
            }
        }
    }

    private static void trackOwnership(ServerLevel level, UUID owner, int lineId) {
        Deque<Integer> owned = OWNED.computeIfAbsent(owner, ignored -> new ArrayDeque<>());
        owned.addLast(lineId);

        while (owned.size() > 24) {
            int oldest = owned.removeFirst();
            WebLine removed = lines(level).remove(oldest);
            if (removed != null) {
                syncLine(level, removed, false);
            }
        }
    }

    private static void releaseOwnership(WebLine line) {
        Deque<Integer> owned = OWNED.get(line.owner());
        if (owned != null) {
            owned.remove(line.id());
            if (owned.isEmpty()) {
                OWNED.remove(line.owner());
            }
        }
    }

    private static Map<Integer, WebLine> lines(ServerLevel level) {
        return LINES.computeIfAbsent(level.dimension(), ignored -> new HashMap<>());
    }

    private static void syncLine(ServerLevel level, WebLine line, boolean active) {
        WebAnchorContext context = contextFor(level);
        Vec3 midpoint = midpoint(line, context);
        if (midpoint == null) {
            midpoint = Vec3.ZERO;
        }

        PacketDistributor.sendToPlayersNear(level, null, midpoint.x, midpoint.y, midpoint.z, 128.0, WebLinkSyncPayload.of(line, active));
    }

    private static Vec3 midpoint(WebLine line, WebAnchorContext context) {
        Vec3 start = line.start().position(context);
        Vec3 end = line.end().position(context);
        if (start != null && end != null) {
            return start.lerp(end, 0.5);
        } else {
            return start != null ? start : end;
        }
    }

    private static String pendingKey(ServerPlayer player, WebShooterArm arm) {
        return player.getUUID() + ":" + arm.wireName();
    }

    private static WebAnchorContext contextFor(final ServerLevel level) {
        return new WebAnchorContext() {
            @Override
            public Entity entity(int entityId) {
                return level.getEntity(entityId);
            }

            @Override
            public Vec3 webPoint(int lineId, double t) {
                Map<Integer, WebLine> levelLines = WebLinkHandler.LINES.get(level.dimension());
                if (levelLines == null) {
                    return null;
                }

                WebLine line = levelLines.get(lineId);
                return line == null ? null : line.sample(t);
            }
        };
    }

    public static List<WebLine> linesIn(ServerLevel level) {
        Map<Integer, WebLine> levelLines = LINES.get(level.dimension());
        return levelLines == null ? List.of() : List.copyOf(levelLines.values());
    }

    static {
        WebCollisionSource.setServerProvider(WebLinkHandler::collidableRopes);
    }

    private record WebHit(int lineId, double t, Vec3 point) {
    }
}
