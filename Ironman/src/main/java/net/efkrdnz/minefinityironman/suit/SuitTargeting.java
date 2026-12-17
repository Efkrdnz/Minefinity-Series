package net.efkrdnz.minefinityironman.suit;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.efkrdnz.minefinityironman.network.suit.TargetingSnapshotPayload;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class SuitTargeting {
    private static final double SENSOR_RANGE = 48.0;
    private static final double ZOOM_RANGE = 96.0;
    static final double SINGLE_LOCK_DOT = 0.82;
    static final double MULTI_LOCK_DOT = 0.05;
    static final double RETAIN_LOCK_DOT = 0.62;
    private static final double NO_ARC_LIMIT = -1.0;

    private SuitTargeting() {
    }

    public static void beginLock(ServerPlayer player, SuitState state) {
        if (hasLockState(state)) {
            state.clearLock();
            SuitController.status(player, "Target lock cleared");
        } else {
            List<LivingEntity> candidates = acquireTargets(player, state, "", false, true);
            if (candidates.isEmpty()) {
                SuitController.status(player, explainNoTargets(player, state, "", false));
            } else {
                state.setLockCandidates(entityIds(candidates), false, "");
                SuitController.status(player, "Acquiring " + candidates.getFirst().getName().getString());
            }
        }
    }

    public static void beginMultiLock(ServerPlayer player, SuitState state) {
        beginMultiLock(player, state, "");
    }

    public static void beginMultiLock(ServerPlayer player, SuitState state, String requestedType) {
        if (hasLockState(state)) {
            state.clearLock();
            SuitController.status(player, "Target locks cleared");
        } else {
            String typeFilter = normalizeRequestedType(requestedType);
            List<LivingEntity> candidates = acquireTargets(player, state, typeFilter, true, true);
            if (candidates.isEmpty()) {
                SuitController.status(player, explainNoTargets(player, state, typeFilter, true));
            } else {
                state.setLockCandidates(entityIds(candidates), true, typeFilter);
                SuitController.status(player, "Acquiring " + candidates.size() + " target" + (candidates.size() == 1 ? "" : "s") + typeSuffix(typeFilter));
            }
        }
    }

    public static List<LivingEntity> acquireImmediately(ServerPlayer player, SuitState state, String requestedType, boolean multiple) {
        if (state.helmetClosed() && IronManSuitAccess.hasHelmet(player)) {
            state.setHelmetVision(true);
            String typeFilter = normalizeRequestedType(requestedType);
            List<LivingEntity> targets = acquireTargets(player, state, typeFilter, multiple, true);
            if (targets.isEmpty()) {
                state.clearLock();
                return List.of();
            } else {
                state.setAcquiredTargets(entityIds(targets), multiple, typeFilter);
                sendSnapshot(player, state);
                return targets;
            }
        } else {
            return List.of();
        }
    }

    public static void tick(ServerPlayer player, SuitState state) {
        if (state.helmetClosed() && state.helmetVision() && IronManSuitAccess.hasHelmet(player)) {
            if (!state.lockCandidateIds().isEmpty()) {
                List<Integer> validCandidates = new ArrayList<>();

                for (int entityId : state.lockCandidateIds()) {
                    if (player.serverLevel().getEntity(entityId) instanceof LivingEntity candidate
                        && validForAcquisition(player, candidate, state)
                        && (state.multiTargetLock() || insideAimCone(player, candidate, 0.62))) {
                        validCandidates.add(entityId);
                    }
                }

                state.retainLockCandidates(validCandidates);
                if (state.lockCandidateIds().isEmpty()) {
                    state.clearLock();
                    SuitController.status(player, "Target acquisition lost");
                } else {
                    state.advanceLockProgress();
                    if (state.lockProgressTicks() >= 10) {
                        int count = state.lockCandidateIds().size();
                        String name = targetName(player, state.lockCandidateIds().getFirst());
                        state.completeLockCandidates();
                        SuitController.status(player, count == 1 ? "Target locked: " + name : count + " targets locked" + typeSuffix(state.targetTypeFilter()));
                    }
                }
            }

            if (!state.lockedTargetIds().isEmpty()) {
                double range = state.zoomEnabled() ? 96.0 : 48.0;
                List<Integer> retained = new ArrayList<>();

                for (int entityId : state.lockedTargetIds()) {
                    if (player.serverLevel().getEntity(entityId) instanceof LivingEntity target
                        && baseValid(player, target)
                        && matchesRequestedSelection(player, target, state)
                        && player.distanceToSqr(target) <= range * range) {
                        retained.add(entityId);
                    }
                }

                state.retainLockedTargets(retained);
                if (state.lockedTargetIds().isEmpty()) {
                    state.clearLock();
                }
            }
        } else {
            if (hasLockState(state)) {
                state.clearLock();
            }
        }
    }

    public static void sendSnapshot(ServerPlayer player, SuitState state) {
        if (state.helmetVision() && state.helmetClosed() && IronManSuitAccess.hasHelmet(player)) {
            double range = state.zoomEnabled() ? 96.0 : 48.0;
            List<Integer> selectedIds = new ArrayList<>(state.lockedTargetIds());
            selectedIds.addAll(state.lockCandidateIds());
            List<TargetingSnapshotPayload.TargetInfo> contacts = player.serverLevel()
                .getEntitiesOfClass(
                    LivingEntity.class,
                    player.getBoundingBox().inflate(range),
                    candidate -> baseValid(player, candidate) && (valid(player, candidate, state.targetFilter()) || selectedIds.contains(candidate.getId()))
                )
                .stream()
                .sorted(
                    Comparator.<LivingEntity>comparingInt(candidate -> selectedIds.contains(candidate.getId()) ? 0 : 1)
                        .thenComparingDouble(player::distanceToSqr)
                )
                .limit(48L)
                .map(
                    candidate -> new TargetingSnapshotPayload.TargetInfo(candidate.getId(), classification(candidate, player), player.hasLineOfSight(candidate))
                )
                .toList();
            PacketDistributor.sendToPlayer(player, new TargetingSnapshotPayload(contacts));
        } else {
            PacketDistributor.sendToPlayer(player, new TargetingSnapshotPayload(List.of()));
        }
    }

    public static LivingEntity bestCandidate(ServerPlayer player, SuitState state, boolean requireLineOfSight) {
        List<LivingEntity> candidates = acquireTargets(player, state, "", false, requireLineOfSight);
        return candidates.isEmpty() ? null : candidates.getFirst();
    }

    public static List<LivingEntity> lockedTargets(ServerPlayer player, SuitState state) {
        double range = state.zoomEnabled() ? 96.0 : 48.0;
        List<LivingEntity> targets = new ArrayList<>();

        for (int entityId : state.lockedTargetIds()) {
            if (player.serverLevel().getEntity(entityId) instanceof LivingEntity target
                && baseValid(player, target)
                && player.distanceToSqr(target) <= range * range) {
                targets.add(target);
            }
        }

        return List.copyOf(targets);
    }

    public static String normalizeRequestedType(String requestedType) {
        if (requestedType == null) {
            return "";
        }

        String normalized = requestedType.toLowerCase(Locale.ROOT).trim().replace(' ', '_').replace('-', '_');
        normalized = normalized.replaceAll("[^a-z0-9_:.]", "");
        return normalized.length() <= 64 ? normalized : normalized.substring(0, 64);
    }

    private static List<LivingEntity> acquireTargets(ServerPlayer player, SuitState state, String typeFilter, boolean multiple, boolean requireLineOfSight) {
        double range = state.zoomEnabled() ? 96.0 : 48.0;
        Vec3 eye = player.getEyePosition();
        Vec3 view = player.getViewVector(1.0F).normalize();
        double minimumDot = arcFor(typeFilter, multiple);
        int limit = multiple ? 8 : 1;
        return player.serverLevel()
            .getEntitiesOfClass(
                LivingEntity.class,
                player.getBoundingBox().inflate(range),
                candidate -> baseValid(player, candidate)
                    && (typeFilter.isBlank() ? valid(player, candidate, state.targetFilter()) : typeMatches(candidate, typeFilter))
                    && (!requireLineOfSight || player.hasLineOfSight(candidate))
            )
            .stream()
            .filter(candidate -> insideAimCone(player, candidate, minimumDot))
            .sorted(Comparator.comparingDouble(candidate -> acquisitionScore(candidate, eye, view, range)))
            .limit(limit)
            .toList();
    }

    private static double arcFor(String typeFilter, boolean multiple) {
        if (!typeFilter.isBlank()) {
            return -1.0;
        } else {
            return multiple ? 0.05 : 0.82;
        }
    }

    public static String explainNoTargets(ServerPlayer player, SuitState state, String requestedType, boolean multiple) {
        String typeFilter = normalizeRequestedType(requestedType);
        double range = state.zoomEnabled() ? 96.0 : 48.0;
        double minimumDot = arcFor(typeFilter, multiple);
        String noun = typeFilter.isBlank() ? "targets" : readable(typeFilter);
        if (!typeFilter.isBlank() && !isKnownEntityType(typeFilter)) {
            return "Unrecognized target type: " + noun + ".";
        }

        List<LivingEntity> matching = player.serverLevel()
            .getEntitiesOfClass(
                LivingEntity.class,
                player.getBoundingBox().inflate(range),
                candidate -> baseValid(player, candidate)
                    && (typeFilter.isBlank() ? valid(player, candidate, state.targetFilter()) : typeMatches(candidate, typeFilter))
            );
        if (matching.isEmpty()) {
            return typeFilter.isBlank()
                ? "No valid targets within " + (int)range + " blocks. Filter is " + state.targetFilter().displayName() + "."
                : "No " + noun + " within " + (int)range + " blocks.";
        }

        List<LivingEntity> visible = matching.stream().filter(player::hasLineOfSight).toList();
        if (visible.isEmpty()) {
            return matching.size() + " " + noun + " in range, but none in line of sight.";
        }

        long inArc = visible.stream().filter(candidate -> insideAimCone(player, candidate, minimumDot)).count();
        return inArc == 0L ? visible.size() + " " + noun + " visible, but outside the targeting arc." : "Targeting could not complete for " + noun + ".";
    }

    public static boolean isKnownEntityType(String typeFilter) {
        for (ResourceLocation key : BuiltInRegistries.ENTITY_TYPE.keySet()) {
            if (typeFilter.indexOf(58) >= 0 ? key.toString().equals(typeFilter) : key.getPath().equals(typeFilter)) {
                return true;
            }
        }

        return false;
    }

    private static String readable(String typeFilter) {
        String path = typeFilter.indexOf(58) >= 0 ? typeFilter.substring(typeFilter.indexOf(58) + 1) : typeFilter;
        return path.replace('_', ' ');
    }

    private static double acquisitionScore(LivingEntity candidate, Vec3 eye, Vec3 view, double range) {
        Vec3 offset = candidate.getBoundingBox().getCenter().subtract(eye);
        double distance = offset.length();
        double alignment = distance < 0.001 ? 1.0 : offset.scale(1.0 / distance).dot(view);
        return (1.0 - alignment) * 8.0 + distance / range;
    }

    private static boolean validForAcquisition(ServerPlayer player, LivingEntity candidate, SuitState state) {
        double range = state.zoomEnabled() ? 96.0 : 48.0;
        return baseValid(player, candidate)
            && matchesRequestedSelection(player, candidate, state)
            && player.hasLineOfSight(candidate)
            && player.distanceToSqr(candidate) <= range * range;
    }

    private static boolean matchesRequestedSelection(ServerPlayer player, LivingEntity candidate, SuitState state) {
        return state.targetTypeFilter().isBlank() ? valid(player, candidate, state.targetFilter()) : typeMatches(candidate, state.targetTypeFilter());
    }

    private static boolean typeMatches(LivingEntity candidate, String requestedType) {
        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(candidate.getType());
        String requested = normalizeRequestedType(requestedType);
        if (requested.isBlank()) {
            return true;
        }

        if (requested.indexOf(58) >= 0) {
            return key.toString().equals(requested);
        }

        String path = key.getPath();
        if (path.equals(requested)) {
            return true;
        }

        for (String singular : singularForms(requested)) {
            if (path.equals(singular)) {
                return true;
            }
        }

        return false;
    }

    private static List<String> singularForms(String value) {
        List<String> forms = new ArrayList<>();
        if (value.endsWith("s") && value.length() > 1) {
            forms.add(value.substring(0, value.length() - 1));
        }

        if ((value.endsWith("ches") || value.endsWith("shes") || value.endsWith("xes") || value.endsWith("ses")) && value.length() > 2) {
            forms.add(value.substring(0, value.length() - 2));
        }

        if (value.endsWith("ies") && value.length() > 3) {
            forms.add(value.substring(0, value.length() - 3) + "y");
        }

        if (value.endsWith("ie") && value.length() > 2) {
            forms.add(value.substring(0, value.length() - 2) + "y");
        }

        forms.add(value + "e");
        return forms;
    }

    private static boolean insideAimCone(ServerPlayer player, LivingEntity candidate, double minimumDot) {
        Vec3 offset = candidate.getBoundingBox().getCenter().subtract(player.getEyePosition());
        return offset.lengthSqr() > 0.01 && offset.normalize().dot(player.getViewVector(1.0F).normalize()) >= minimumDot;
    }

    private static boolean baseValid(ServerPlayer player, LivingEntity candidate) {
        return candidate != player && candidate.isAlive() && !candidate.isSpectator() && candidate.isPickable() && !player.isAlliedTo(candidate);
    }

    private static boolean valid(ServerPlayer player, LivingEntity candidate, TargetFilter filter) {
        if (!baseValid(player, candidate)) {
            return false;
        }

        boolean hostile = candidate instanceof Enemy || candidate instanceof Mob mob && mob.getTarget() == player;
        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(candidate.getType());
        boolean flying = candidate instanceof FlyingMob || type.getPath().contains("phantom");
        boolean boss = candidate instanceof EnderDragon || candidate instanceof WitherBoss || candidate.getMaxHealth() >= 100.0F;

        return switch (filter) {
            case HOSTILES -> hostile;
            case FLYING -> flying && hostile;
            case GROUND -> !flying && hostile;
            case BOSSES -> boss;
            case PLAYERS -> candidate instanceof Player;
            case ALL_VALID -> true;
        };
    }

    private static List<Integer> entityIds(List<LivingEntity> entities) {
        return entities.stream().map(Entity::getId).toList();
    }

    private static boolean hasLockState(SuitState state) {
        return !state.lockedTargetIds().isEmpty() || !state.lockCandidateIds().isEmpty();
    }

    private static String targetName(ServerPlayer player, int entityId) {
        Entity target = player.serverLevel().getEntity(entityId);
        return target == null ? "unknown" : target.getName().getString();
    }

    private static String typeSuffix(String typeFilter) {
        return typeFilter.isBlank() ? "" : " • " + typeFilter.replace('_', ' ');
    }

    private static int classification(LivingEntity entity, ServerPlayer player) {
        if (!(entity instanceof EnderDragon) && !(entity instanceof WitherBoss) && !(entity.getMaxHealth() >= 100.0F)) {
            if (entity instanceof Mob mob && mob.getTarget() == player) {
                return 3;
            } else if (entity instanceof Enemy) {
                return 2;
            } else {
                return player.isAlliedTo(entity) ? 0 : 1;
            }
        } else {
            return 4;
        }
    }
}
