package net.efkrdnz.minefinitygauntlet.law.runtime;

import com.mojang.authlib.GameProfile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.efkrdnz.minefinitygauntlet.ability.AbilitySupport;
import net.efkrdnz.minefinitygauntlet.ability.DespawnAttackCredit;
import net.efkrdnz.minefinitygauntlet.ability.fx.AbilityFx;
import net.efkrdnz.minefinitygauntlet.law.UniversalLawAccess;
import net.efkrdnz.minefinitygauntlet.law.model.LawElseIfBranch;
import net.efkrdnz.minefinitygauntlet.law.model.LawEntityMatcher;
import net.efkrdnz.minefinitygauntlet.law.model.LawEntityMatcherType;
import net.efkrdnz.minefinitygauntlet.law.model.LawNode;
import net.efkrdnz.minefinitygauntlet.law.model.LawScope;
import net.efkrdnz.minefinitygauntlet.law.model.UniversalLaw;
import net.efkrdnz.minefinitygauntlet.law.model.UniversalLawIds;
import net.efkrdnz.minefinitygauntlet.law.model.UniversalLawValidator;
import net.efkrdnz.minefinitygauntlet.law.runtime.cataclysm.LawCataclysmService;
import net.efkrdnz.minefinitygauntlet.law.runtime.cataclysm.TimelineTombstoneSavedData;
import net.efkrdnz.minefinitygauntlet.law.storage.UniversalLawSavedData;
import net.efkrdnz.minefinitygauntlet.network.EntityErasureNetwork;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class UniversalLawEngine {
    private static final int GLOBAL_EXECUTIONS_PER_TICK = 64;
    private static final int GLOBAL_ACTIONS_PER_TICK = 256;
    private static final int GLOBAL_ENTITY_MUTATIONS_PER_TICK = 512;
    private static final int GLOBAL_FX_BATCHES_PER_TICK = 96;
    private static final int MAX_DELAYED_BRANCHES = 256;
    private static final int MAX_DELAYED_PER_TICK = 32;
    private static final int MAX_TRACE_LINES = 16;
    private static final int MAX_TARGET_COOLDOWN_ENTRIES = 16384;
    private static final int MAX_DAMAGE = 40;
    private static final int MAX_HEAL = 40;
    private static final int MAX_BARRIER_HEALTH = 20;
    private static final double MAX_PULL_FORCE = 3.0;
    private static final double MAX_KNOCKBACK_FORCE = 4.0;
    private static final Map<MinecraftServer, UniversalLawEngine.IndexState> INDEXES = new WeakHashMap<>();
    private static final Map<MinecraftServer, UniversalLawEngine.RuntimeState> RUNTIMES = new WeakHashMap<>();
    private static final ThreadLocal<ArrayDeque<UUID>> EXECUTION_STACK = ThreadLocal.withInitial(ArrayDeque::new);
    private static final ThreadLocal<Map<UUID, Integer>> ERASURE_DROP_SUPPRESSION = ThreadLocal.withInitial(HashMap::new);

    private UniversalLawEngine() {
    }

    public static void fire(LawEventContext context) {
        if (!context.simulated()) {
            for (UniversalLaw law : index(context.level().getServer()).byTrigger().getOrDefault(context.triggerType(), List.of())) {
                if (matchesEvent(law, context)) {
                    execute(law, context, false, false);
                }
            }
        }
    }

    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        UniversalLawEngine.RuntimeState runtime = runtime(server);
        runtime.beginTick(now);
        LawWorldRuleService.beginTick(server, now);
        processDelayed(server, runtime, now);
        UniversalLawEngine.IndexState index = index(server);

        for (UniversalLaw law : index.byTrigger().getOrDefault(UniversalLawIds.WHILE_ENABLED, List.of())) {
            refreshWorldRules(server, law);
        }

        LawCataclysmService.tick(server);

        for (UniversalLaw law : index.byTrigger().getOrDefault(UniversalLawIds.INTERVAL, List.of())) {
            ServerPlayer owner = server.getPlayerList().getPlayer(law.ownerUuid());
            if (owner != null) {
                if (!runtimeAuthority(owner, law)) {
                    disableForAuthorityLoss(server, law, owner);
                } else {
                    ServerLevel executionLevel = intervalLevel(server, owner, law);
                    if (executionLevel != null) {
                        int interval = Mth.clamp(integer(law.trigger().parameters(), 200, "interval_ticks", "IntervalTicks"), 20, 72000);
                        Integer scheduledRevision = runtime.intervalRevisions.get(law.id());
                        if (scheduledRevision == null || scheduledRevision != law.revision()) {
                            runtime.intervalRevisions.put(law.id(), law.revision());
                            runtime.nextInterval.put(law.id(), now + interval);
                        }

                        long next = runtime.nextInterval.get(law.id());
                        if (now >= next) {
                            runtime.nextInterval.put(law.id(), now + interval);
                            LawEventContext context = LawEventContext.of(
                                executionLevel, UniversalLawIds.INTERVAL, owner, owner, null, owner.position(), owner.blockPosition(), 0.0F
                            );
                            execute(law, context, false, false);
                        }
                    }
                }
            }
        }

        if (now % 200L == 0L) {
            pruneRuntime(runtime, index.all(), now);
        }
    }

    private static void refreshWorldRules(MinecraftServer server, UniversalLaw law) {
        ServerPlayer onlineOwner = server.getPlayerList().getPlayer(law.ownerUuid());
        if (law.scope() == LawScope.PERSONAL) {
            UniversalLawSavedData.get(server).toggle(law.id(), false, law.revision());
            invalidate(server);
            if (onlineOwner != null) {
                AbilitySupport.actionbar(onlineOwner, "Universal Law disabled: world rules require Dimension or World scope");
            }
        } else if (onlineOwner != null && !runtimeAuthority(onlineOwner, law)) {
            disableForAuthorityLoss(server, law, onlineOwner);
        } else {
            if (onlineOwner == null && law.scope() != LawScope.PERSONAL && server.getProfileCache() != null) {
                Optional<GameProfile> profile = server.getProfileCache().get(law.ownerUuid());
                if (profile.isPresent() && !server.getPlayerList().isOp(profile.get())) {
                    UniversalLawSavedData.get(server).toggle(law.id(), false, law.revision());
                    invalidate(server);
                    return;
                }
            }

            for (LawNode node : law.body()) {
                if (UniversalLawIds.WORLD_RULES.contains(node.typeId())) {
                    offerWorldRule(server, law, node);
                }
            }
        }
    }

    private static void offerWorldRule(MinecraftServer server, UniversalLaw law, LawNode node) {
        if (law.scope() != LawScope.WORLD) {
            if (law.scope() == LawScope.DIMENSION && law.scopeDimension().isPresent()) {
                ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, law.scopeDimension().get()));
                if (level != null) {
                    LawWorldRuleService.offer(server, level, law, node);
                }
            } else {
                ServerPlayer owner = server.getPlayerList().getPlayer(law.ownerUuid());
                if (owner != null) {
                    LawWorldRuleService.offer(server, owner.serverLevel(), law, node);
                }
            }
        } else {
            for (ServerLevel level : server.getAllLevels()) {
                LawWorldRuleService.offer(server, level, law, node);
            }
        }
    }

    public static void invalidate(MinecraftServer server) {
        LawWorldRuleService.clear(server);
        synchronized (INDEXES) {
            INDEXES.remove(server);
        }

        synchronized (RUNTIMES) {
            UniversalLawEngine.RuntimeState runtime = RUNTIMES.get(server);
            if (runtime != null) {
                Map<UUID, Integer> revisions = new HashMap<>();

                for (UniversalLaw law : UniversalLawSavedData.get(server).list()) {
                    if (law.enabled()) {
                        revisions.put(law.id(), law.revision());
                    }
                }

                for (LawCataclysmService.JobSnapshot job : LawCataclysmService.jobs(server)) {
                    if (!revisions.containsKey(job.lawUuid()) || job.lawRevision() != revisions.get(job.lawUuid())) {
                        LawCataclysmService.cancelLaw(server, job.lawUuid());
                    }
                }

                runtime.delayed.removeIf(branch -> !revisions.containsKey(branch.lawId()) || revisions.get(branch.lawId()) != branch.revision());
                runtime.nextInterval.keySet().removeIf(id -> !revisions.containsKey(id) || !revisions.get(id).equals(runtime.intervalRevisions.get(id)));
                runtime.intervalRevisions.keySet().retainAll(revisions.keySet());
                runtime.exiledPlayers.keySet().removeIf(id -> !revisions.containsKey(id) || !revisions.get(id).equals(runtime.exiledRevisions.get(id)));
                runtime.exiledRevisions.keySet().retainAll(runtime.exiledPlayers.keySet());
            }
        }
    }

    public static void clear(MinecraftServer server) {
        synchronized (INDEXES) {
            INDEXES.remove(server);
        }

        synchronized (RUNTIMES) {
            RUNTIMES.remove(server);
        }
    }

    public static UniversalLawEngine.DryRunResult dryRun(UniversalLaw law, ServerPlayer player) {
        if (!UniversalLawValidator.validate(law).valid()) {
            return new UniversalLawEngine.DryRunResult(false, 0, 0, "The draft is not valid yet.");
        }

        if (!law.ownerUuid().equals(player.getUUID())) {
            return new UniversalLawEngine.DryRunResult(false, 0, 0, "The draft owner does not match this player.");
        }

        LawEventContext context = LawEventContext.of(
                player.serverLevel(), law.trigger().typeId(), player, player, player, player.position(), player.blockPosition(), 1.0F
            )
            .asSimulation();
        UniversalLawEngine.ExecutionResult result = execute(law, context, true, true);
        return new UniversalLawEngine.DryRunResult(result.executed(), result.targets(), result.actions(), result.message());
    }

    public static UniversalLawEngine.ExecutionResult dispatchManual(ServerPlayer player, UniversalLaw law) {
        UniversalLaw stored = UniversalLawSavedData.get(player.server).get(law.id()).orElse(null);
        if (stored != null && stored.revision() == law.revision()) {
            law = stored;
            if (!law.ownerUuid().equals(player.getUUID())) {
                return new UniversalLawEngine.ExecutionResult(false, 0, 0, "Only this law's owner may invoke it.");
            }

            if (!UniversalLawValidator.validate(law).valid()) {
                return new UniversalLawEngine.ExecutionResult(false, 0, 0, "This law is invalid and cannot execute.");
            }

            if (!law.enabled()) {
                return new UniversalLawEngine.ExecutionResult(false, 0, 0, "Enable this law before invoking it.");
            }

            if (!law.trigger().typeId().equals(UniversalLawIds.MANUAL)) {
                return new UniversalLawEngine.ExecutionResult(false, 0, 0, "This law does not use a Manual trigger.");
            }

            LawEventContext context = LawEventContext.of(
                player.serverLevel(), UniversalLawIds.MANUAL, player, player, null, player.position(), player.blockPosition(), 0.0F
            );
            return runtimeAuthority(player, law) && scopeMatches(law, context)
                ? execute(law, context, false, false)
                : new UniversalLawEngine.ExecutionResult(false, 0, 0, "This law cannot execute with its current scope and authority.");
        } else {
            return new UniversalLawEngine.ExecutionResult(false, 0, 0, "This law changed or was removed; refresh the manager before invoking it.");
        }
    }

    public static Optional<UniversalLawEngine.AuditEntry> lastAudit(UUID lawId) {
        synchronized (RUNTIMES) {
            return RUNTIMES.values()
                .stream()
                .map(runtime -> runtime.audit.get(lawId))
                .filter(entries -> entries != null && !entries.isEmpty())
                .map(ArrayDeque::getLast)
                .max(Comparator.comparingLong(UniversalLawEngine.AuditEntry::gameTime));
        }
    }

    public static boolean enforcePlayerTimeline(ServerPlayer player) {
        if (TimelineTombstoneSavedData.get(player.server).contains(player.getUUID())) {
            player.server.execute(() -> player.connection.disconnect(Component.literal("This timeline permanently rejects your presence.")));
            return true;
        }

        UniversalLawEngine.RuntimeState runtime = runtime(player.server);
        Map<UUID, Integer> active = new HashMap<>();

        for (UniversalLaw law : UniversalLawSavedData.get(player.server).list()) {
            if (law.enabled()) {
                active.put(law.id(), law.revision());
            }
        }

        runtime.exiledPlayers.keySet().removeIf(id -> !active.containsKey(id) || !active.get(id).equals(runtime.exiledRevisions.get(id)));
        runtime.exiledRevisions.keySet().retainAll(runtime.exiledPlayers.keySet());

        for (Set<UUID> players : runtime.exiledPlayers.values()) {
            if (players.contains(player.getUUID())) {
                player.server.execute(() -> player.connection.disconnect(Component.literal("This timeline still rejects your presence.")));
                return true;
            }
        }

        return false;
    }

    public static boolean suppressesErasureDrops(LivingEntity entity) {
        Map<UUID, Integer> suppressed = ERASURE_DROP_SUPPRESSION.get();
        boolean result = suppressed.containsKey(entity.getUUID());
        if (suppressed.isEmpty()) {
            ERASURE_DROP_SUPPRESSION.remove();
        }

        return result;
    }

    private static UniversalLawEngine.ExecutionResult execute(UniversalLaw law, LawEventContext event, boolean simulated, boolean ignoreEnabled) {
        long started = System.nanoTime();
        MinecraftServer server = event.level().getServer();
        ServerPlayer owner = server.getPlayerList().getPlayer(law.ownerUuid());
        if (owner == null) {
            return result(false, 0, 0, "Owner is offline; the law remained dormant.");
        }

        if (!ignoreEnabled && !law.enabled()) {
            return result(false, 0, 0, "Law is disabled.");
        }

        if (!simulated && !runtimeAuthority(owner, law)) {
            disableForAuthorityLoss(server, law, owner);
            return result(false, 0, 0, "Owner no longer has authority for this scope.");
        }

        ArrayDeque<UUID> stack = EXECUTION_STACK.get();
        int maximumDepth = Math.min(12, Math.max(1, law.limits().maxRecursionDepth()));
        if (simulated || !stack.contains(law.id()) && stack.size() < maximumDepth) {
            long now = server.overworld().getGameTime();
            UniversalLawEngine.RuntimeState runtime = simulated ? new UniversalLawEngine.RuntimeState() : runtime(server);
            if (!simulated && !cooldownReady(runtime, law, now)) {
                return result(false, 0, 0, "The law is still cooling down.");
            }

            if (!simulated && !withinBudgets(runtime, law, now)) {
                return result(false, 0, 0, "The law's per-tick safety budget is exhausted.");
            }

            if (!simulated) {
                runtime.lastExecution.put(law.id(), now);
            }

            UniversalLawEngine.Frame frame = new UniversalLawEngine.Frame(law, owner, event, simulated, runtime);
            stack.addLast(law.id());

            try {
                executeSequence(law.body(), 0, frame, 1);
                String message = frame.actions == 0
                    ? (simulated ? "Dry run stopped before any action matched." : "No action matched this event.")
                    : (simulated ? "Dry run matched " : "Law executed on ") + frame.matchedTargets + " target(s) with " + frame.actions + " action(s).";
                if (!simulated) {
                    recordAffectedTargets(runtime, law, frame.affectedTargets, now);
                }

                if (!simulated) {
                    appendAudit(
                        runtime,
                        law.id(),
                        new UniversalLawEngine.AuditEntry(
                            now,
                            event.triggerType(),
                            frame.matchedTargets,
                            frame.actions,
                            System.nanoTime() - started,
                            false,
                            message,
                            List.copyOf(frame.trace)
                        )
                    );
                }

                return result(frame.actions > 0, frame.matchedTargets, frame.actions, message);
            } catch (RuntimeException exception) {
                String message = "Law halted safely: " + safeMessage(exception);
                if (!simulated) {
                    appendAudit(
                        runtime,
                        law.id(),
                        new UniversalLawEngine.AuditEntry(
                            now,
                            event.triggerType(),
                            frame.matchedTargets,
                            frame.actions,
                            System.nanoTime() - started,
                            false,
                            message,
                            List.copyOf(frame.trace)
                        )
                    );
                }

                MinefinityGauntletMod.LOGGER.error("Universal Law {} ({}) failed", law.name(), law.id(), exception);
                return result(false, frame.matchedTargets, frame.actions, message);
            } finally {
                stack.removeLast();
                if (stack.isEmpty()) {
                    EXECUTION_STACK.remove();
                }
            }
        } else {
            return result(false, 0, 0, "Recursion guard suppressed a repeated law trigger.");
        }
    }

    private static void executeSequence(List<LawNode> nodes, int start, UniversalLawEngine.Frame frame, int depth) {
        if (depth <= 13) {
            for (int index = start; index < nodes.size(); index++) {
                LawNode node = nodes.get(index);
                ResourceLocation id = node.typeId();
                if (UniversalLawIds.TARGET_MODIFIERS.contains(id)) {
                    frame.targets = modifyTargets(id, node.parameters(), frame);
                    frame.selectorApplied = true;
                    frame.matchedTargets = Math.max(frame.matchedTargets, frame.targets.size());
                    trace(frame, "Target set now contains " + frame.targets.size() + " entity(s)");
                    if (!node.children().isEmpty()) {
                        executeSequence(node.children(), 0, frame, depth + 1);
                    }
                } else if (isTarget(id)) {
                    frame.targets = selectTargets(id, node.parameters(), frame);
                    frame.selectorApplied = true;
                    frame.matchedTargets = Math.max(frame.matchedTargets, frame.targets.size());
                    trace(frame, "Selected " + frame.targets.size() + " target(s)");
                    if (!node.children().isEmpty()) {
                        executeSequence(node.children(), 0, frame, depth + 1);
                    }
                } else if (isCondition(id)) {
                    boolean passed = testCondition(id, node.parameters(), frame);
                    trace(frame, (passed ? "Passed " : "Failed ") + readable(id));
                    List<LawNode> branch = passed ? node.children() : List.of();
                    boolean alternateMatched = false;
                    if (!passed) {
                        for (LawElseIfBranch elseIf : node.elseIfBranches()) {
                            LawNode predicate = elseIf.condition();
                            if (isCondition(predicate.typeId()) && testCondition(predicate.typeId(), predicate.parameters(), frame)) {
                                branch = elseIf.body();
                                alternateMatched = true;
                                trace(frame, "Passed else if " + readable(predicate.typeId()));
                                break;
                            }
                        }

                        if (!alternateMatched) {
                            branch = node.otherwise();
                        }
                    }

                    if (!branch.isEmpty()) {
                        executeSequence(branch, 0, frame, depth + 1);
                    } else if (!passed && node.children().isEmpty() && node.elseIfBranches().isEmpty() && node.otherwise().isEmpty()) {
                        return;
                    }
                } else if (!id.equals(UniversalLawIds.FLOW_WAIT) && !id.equals(UniversalLawIds.TIME_DELAY)) {
                    if (UniversalLawIds.isAction(id)) {
                        boolean acted = claimAction(frame) && performAction(node, frame);
                        if (acted) {
                            frame.actions++;
                        }

                        trace(frame, (acted ? "Applied " : "Skipped ") + readable(id));
                        if (!node.children().isEmpty()) {
                            executeSequence(node.children(), 0, frame, depth + 1);
                        }
                    }
                } else {
                    List<LawNode> branch = !node.children().isEmpty() ? node.children() : List.copyOf(nodes.subList(index + 1, nodes.size()));
                    if (frame.simulated) {
                        if (id.equals(UniversalLawIds.TIME_DELAY)) {
                            frame.actions++;
                        }

                        executeSequence(branch, 0, frame, depth + 1);
                    } else {
                        int ticks = Mth.clamp(integer(node.parameters(), 20, "ticks", "Ticks"), 1, 1200);
                        boolean scheduled = claimAction(frame) && schedule(frame, branch, ticks);
                        if (scheduled && id.equals(UniversalLawIds.TIME_DELAY)) {
                            frame.actions++;
                            emitActionFx(id, livingTargets(frame.targets), frame);
                        }

                        trace(frame, scheduled ? "Scheduled branch after " + ticks + " ticks" : "Skipped delayed branch: queue or tick budget exhausted");
                    }

                    if (node.children().isEmpty()) {
                        return;
                    }
                }
            }
        }
    }

    private static List<Entity> selectTargets(ResourceLocation id, CompoundTag parameters, UniversalLawEngine.Frame frame) {
        if (id.equals(UniversalLawIds.TARGET_SELF)) {
            return List.of(frame.owner);
        }

        if (id.equals(UniversalLawIds.TARGET_ACTOR)) {
            return bounded(entities(frame.event.actor()), frame);
        }

        if (id.equals(UniversalLawIds.TARGET_SUBJECT)) {
            return bounded(entities(frame.event.subject()), frame);
        }

        if (id.equals(UniversalLawIds.TARGET_ATTACKER)) {
            return bounded(entities(frame.event.attacker()), frame);
        }

        double radius = Mth.clamp(number(parameters, 16.0, "radius", "Radius"), 1.0, 32.0);
        int limit = Math.min(
            frame.law.limits().maxEntityResults(),
            Mth.clamp(integer(parameters, id.equals(UniversalLawIds.TARGET_NEAREST_HOSTILE) ? 1 : 16, "limit", "Limit"), 1, 64)
        );
        ServerLevel level = selectionLevel(frame);
        Vec3 center = selectionCenter(frame, level);
        LawEntityMatcher matcher = selectorMatcher(id, parameters, frame);
        if (matcher != null) {
            double matcherRadius = switch (matcher.type()) {
                case ENTITY_UUID, PLAYER_UUID, PLAYER_NAME -> 0.0;
                default -> radius;
            };
            List<Entity> matched = LawEntityMatcherService.find(level, level.getServer(), center, matcherRadius, limit, matcher, frame.law.ownerUuid());
            if (frame.law.scope() != LawScope.WORLD) {
                matched = matched.stream().filter(entity -> entity.level() == level).toList();
            }

            return bounded(matched, frame);
        } else {
            AABB bounds = new AABB(center, center).inflate(radius);
            List<LivingEntity> candidates = level.getEntitiesOfClass(
                    LivingEntity.class,
                    bounds,
                    entity -> entity.isAlive() && entity != frame.owner && !(entity instanceof Player) && isHostile(entity, frame.owner)
                )
                .stream()
                .sorted(Comparator.comparingDouble(entity -> entity.distanceToSqr(center)))
                .limit(limit)
                .toList();
            return List.copyOf(candidates);
        }
    }

    private static List<Entity> modifyTargets(ResourceLocation id, CompoundTag parameters, UniversalLawEngine.Frame frame) {
        Optional<LawEntityMatcher> matcher = LawEntityMatcherService.matcher(parameters);
        if (matcher.isEmpty()) {
            return frame.targets;
        }

        if (id.equals(UniversalLawIds.TARGET_EXCEPT)) {
            return LawEntityMatcherService.subtract(frame.targets, matcher.get(), frame.law.ownerUuid());
        }

        if (id.equals(UniversalLawIds.FILTER_MATCHER)) {
            return LawEntityMatcherService.filter(frame.targets, matcher.get(), frame.law.ownerUuid());
        }

        ServerLevel level = selectionLevel(frame);
        double radius = Mth.clamp(number(parameters, 32.0, "radius", "Radius"), 1.0, 32.0);
        int limit = Math.min(frame.law.limits().maxEntityResults(), 64);

        double matcherRadius = switch (matcher.get().type()) {
            case ENTITY_UUID, PLAYER_UUID, PLAYER_NAME -> 0.0;
            default -> radius;
        };
        List<Entity> additions = LawEntityMatcherService.find(
            level, level.getServer(), selectionCenter(frame, level), matcherRadius, limit, matcher.get(), frame.law.ownerUuid()
        );
        if (frame.law.scope() != LawScope.WORLD) {
            additions = additions.stream().filter(entity -> entity.level() == level).toList();
        }

        return LawEntityMatcherService.union(frame.targets, additions, limit);
    }

    @Nullable
    private static LawEntityMatcher selectorMatcher(ResourceLocation id, CompoundTag parameters, UniversalLawEngine.Frame frame) {
        if (id.equals(UniversalLawIds.TARGET_MATCHER)) {
            return LawEntityMatcherService.matcher(parameters).orElse(null);
        }

        LawEntityMatcherType type;
        String value;
        if (id.equals(UniversalLawIds.TARGET_ENTITY_TYPE)) {
            type = LawEntityMatcherType.ENTITY_TYPE;
            value = rawText(parameters, "minecraft:pig", "entity_type");
        } else if (id.equals(UniversalLawIds.TARGET_ENTITY_UUID)) {
            type = LawEntityMatcherType.ENTITY_UUID;
            value = rawText(parameters, "", "entity_uuid");
        } else if (id.equals(UniversalLawIds.TARGET_PLAYER_NAME)) {
            type = LawEntityMatcherType.PLAYER_NAME;
            value = rawText(parameters, "", "player_name");
        } else {
            if (!id.equals(UniversalLawIds.TARGET_PLAYER_UUID)) {
                return null;
            }

            type = LawEntityMatcherType.PLAYER_UUID;
            value = rawText(parameters, "", "player_uuid");
        }

        UUID matcherId = UUID.nameUUIDFromBytes((id + "\u0000" + value).getBytes(StandardCharsets.UTF_8));
        return new LawEntityMatcher(matcherId, type, value);
    }

    private static boolean testCondition(ResourceLocation id, CompoundTag parameters, UniversalLawEngine.Frame frame) {
        if (id.equals(UniversalLawIds.CONDITION_HEALTH_BELOW)) {
            double threshold = number(parameters, 8.0, "health", "Health", "threshold");
            return livingTargets(actionTargets(parameters, frame))
                .stream()
                .anyMatch(target -> threshold <= 1.0 ? target.getHealth() / Math.max(1.0F, target.getMaxHealth()) < threshold : target.getHealth() < threshold);
        }

        if (id.equals(UniversalLawIds.CONDITION_TARGET_HOSTILE)) {
            return livingTargets(actionTargets(parameters, frame)).stream().anyMatch(target -> isHostile(target, frame.owner));
        }

        if (id.equals(UniversalLawIds.CONDITION_CHANCE)) {
            if (frame.simulated) {
                return true;
            }

            double chance = Mth.clamp(number(parameters, 0.5, "chance", "Chance"), 0.0, 1.0);
            return frame.owner.getRandom().nextDouble() < chance;
        } else {
            if (id.equals(UniversalLawIds.CONDITION_SNEAKING)) {
                return frame.owner.isShiftKeyDown();
            }

            if (!id.equals(UniversalLawIds.CONDITION_NIGHT)) {
                return false;
            }

            long time = Math.floorMod(frame.event.level().getDayTime(), 24000L);
            return time >= 13000L && time <= 23000L;
        }
    }

    private static boolean performAction(LawNode node, UniversalLawEngine.Frame frame) {
        ResourceLocation id = node.typeId();
        CompoundTag parameters = node.parameters();
        if (UniversalLawIds.WORLD_RULES.contains(id)) {
            if (!frame.simulated) {
                offerWorldRule(frame.event.level().getServer(), frame.law, node);
            }

            return true;
        } else {
            List<Entity> requestedTargets = actionTargets(parameters, frame);
            List<Entity> entityTargets = eligibleActionTargets(id, requestedTargets, frame);
            List<LivingEntity> targets = livingTargets(entityTargets);
            frame.matchedTargets = Math.max(frame.matchedTargets, entityTargets.size());
            if (id.equals(UniversalLawIds.MIND_MESSAGE)) {
                boolean acted = sendMessage(parameters, targets, frame);
                if (acted && !frame.simulated) {
                    emitActionFx(id, targets, frame);
                }

                return acted;
            } else {
                boolean areaAction = id.equals(UniversalLawIds.POWER_EXPLOSION)
                    || id.equals(UniversalLawIds.REALITY_DESTROY_BLOCKS)
                    || id.equals(UniversalLawIds.REALITY_REPLACE_BLOCKS);
                if (entityTargets.isEmpty() && !areaAction) {
                    return false;
                }

                if (frame.simulated) {
                    return true;
                }

                boolean acted;
                if (id.equals(UniversalLawIds.POWER_EXPLOSION)) {
                    acted = catastrophicExplosion(parameters, entityTargets, frame);
                } else if (id.equals(UniversalLawIds.REALITY_DESTROY_BLOCKS) || id.equals(UniversalLawIds.REALITY_REPLACE_BLOCKS)) {
                    acted = catastrophicBlocks(id, parameters, entityTargets, frame);
                } else if (id.equals(UniversalLawIds.REALITY_ERASE_ENTITY)
                    || id.equals(UniversalLawIds.TIME_ERASE_ENTITY)
                    || id.equals(UniversalLawIds.TIME_ERASE_TIMELINE)) {
                    acted = eraseTargets(id, parameters, entityTargets, frame);
                } else if (id.equals(UniversalLawIds.SPACE_TELEPORT_OWNER)) {
                    acted = teleport(parameters, targets, frame);
                } else if (id.equals(UniversalLawIds.SPACE_TELEPORT_COORDINATES)) {
                    acted = teleportCoordinates(parameters, targets, frame);
                } else if (id.equals(UniversalLawIds.SPACE_PULL)) {
                    acted = pull(parameters, targets, frame);
                } else if (id.equals(UniversalLawIds.POWER_DAMAGE)) {
                    acted = damage(parameters, targets, frame);
                } else if (id.equals(UniversalLawIds.POWER_KNOCKBACK)) {
                    acted = knockback(parameters, targets, frame);
                } else if (id.equals(UniversalLawIds.POWER_EMPOWER)) {
                    acted = empower(parameters, targets, frame);
                } else if (id.equals(UniversalLawIds.REALITY_HEAL)) {
                    acted = heal(parameters, targets, frame);
                } else if (id.equals(UniversalLawIds.REALITY_EFFECT)) {
                    acted = effect(parameters, targets, frame);
                } else if (id.equals(UniversalLawIds.TIME_SLOW)) {
                    acted = slow(parameters, targets, frame);
                } else if (id.equals(UniversalLawIds.TIME_ACCELERATE)) {
                    acted = accelerate(parameters, targets, frame);
                } else if (id.equals(UniversalLawIds.SOUL_BARRIER)) {
                    acted = barrier(parameters, targets, frame);
                } else if (id.equals(UniversalLawIds.SOUL_LIFE_TRANSFER)) {
                    acted = transferLife(parameters, targets, frame);
                } else if (id.equals(UniversalLawIds.SOUL_CLEANSE)) {
                    acted = cleanse(parameters, targets, frame);
                } else if (id.equals(UniversalLawIds.MIND_GLOW)) {
                    acted = glow(parameters, targets, frame);
                } else if (id.equals(UniversalLawIds.MIND_CLEAR_AGGRO)) {
                    acted = clearAggro(targets, frame);
                } else if (id.equals(UniversalLawIds.MIND_SCRAMBLE)) {
                    acted = scramble(parameters, targets, frame);
                } else {
                    acted = false;
                }

                if (acted) {
                    emitActionFx(id, targets, frame);
                }

                return acted;
            }
        }
    }

    private static boolean catastrophicExplosion(CompoundTag parameters, List<Entity> targets, UniversalLawEngine.Frame frame) {
        ServerLevel level = frame.event.level();
        CompoundTag safe = parameters.copy();
        if (!safe.contains("center", 8)) {
            String targetSource = text(parameters, "selection", "target", "Target");
            safe.putString("center", targetSource.equals("owner") ? "owner" : "selection");
        }

        Vec3 center = catastrophicCenter(safe, targets, frame, level);
        if (center == null) {
            return false;
        }

        safe.putInt("_law_revision", frame.law.revision());
        safe.putBoolean("_respect_explosion_blocks", true);
        String mode = text(parameters, "none", "block_mode", "interaction");

        safe.putString("interaction", switch (mode) {
            case "destroy", "break", "block", "blocks" -> "block";
            case "mob" -> "mob";
            case "tnt" -> "tnt";
            case "trigger" -> "trigger";
            default -> "none";
        });
        LawCataclysmService.EnqueueResult eraseJob = null;
        if (mode.equals("erase")) {
            CompoundTag erase = parameters.copy();
            erase.putString("operation", "destroy");
            erase.putString("shape", "sphere");
            erase.putBoolean("drops", false);
            erase.putBoolean("include_block_entities", true);
            erase.putBoolean("include_unbreakable", true);
            erase.putBoolean("update_neighbors", true);
            erase.putBoolean("_respect_explosion_blocks", true);
            erase.putInt("_law_revision", frame.law.revision());
            erase.putInt("max_blocks", 1000000);
            erase.putInt("blocks_per_tick", 1024);
            if (!erase.contains("radius", 99)) {
                erase.putDouble("radius", Math.max(1.0, number(parameters, 8.0, "strength") * 2.0));
            }

            eraseJob = LawCataclysmService.enqueue(level, frame.owner.getUUID(), frame.law.id(), erase, center);
            if (!eraseJob.accepted()) {
                return false;
            }
        }

        LawCataclysmService.ExplosionResult result = LawCataclysmService.explode(
            level, frame.owner.getUUID(), frame.law.id(), safe, center, entity -> LawEntityMatcherService.isExempt(frame.law, entity, frame.owner)
        );
        if (!result.executed() && eraseJob != null && eraseJob.jobId() != null) {
            LawCataclysmService.cancel(level.getServer(), eraseJob.jobId());
        }

        if (result.executed()) {
            frame.fxOrigin = center;

            for (Entity target : targets) {
                markAffected(frame, target);
            }
        }

        return result.executed() || eraseJob != null && eraseJob.accepted();
    }

    private static boolean catastrophicBlocks(ResourceLocation id, CompoundTag parameters, List<Entity> targets, UniversalLawEngine.Frame frame) {
        ServerLevel level = frame.event.level();
        Vec3 center = catastrophicCenter(parameters, targets, frame, level);
        if (center == null) {
            return false;
        }

        CompoundTag safe = parameters.copy();
        safe.putInt("_law_revision", frame.law.revision());
        safe.putString("operation", id.equals(UniversalLawIds.REALITY_REPLACE_BLOCKS) ? "replace" : "destroy");
        LawCataclysmService.EnqueueResult result = LawCataclysmService.enqueue(level, frame.owner.getUUID(), frame.law.id(), safe, center);
        if (result.accepted()) {
            frame.fxOrigin = center;
        }

        return result.accepted();
    }

    @Nullable
    private static Vec3 catastrophicCenter(CompoundTag parameters, List<Entity> targets, UniversalLawEngine.Frame frame, ServerLevel level) {
        String source = text(parameters, "event", "center");
        if (!source.equals("owner")) {
            if (source.equals("selection")) {
                List<Entity> local = targets.stream().filter(entity -> entity.level() == level).toList();
                return !local.isEmpty() ? local.stream().map(Entity::position).reduce(Vec3.ZERO, Vec3::add).scale(1.0 / local.size()) : null;
            } else {
                return actionCenter(frame, level);
            }
        } else {
            return frame.owner.serverLevel() == level && targets.contains(frame.owner) ? frame.owner.position() : null;
        }
    }

    private static boolean eraseTargets(ResourceLocation id, CompoundTag parameters, List<Entity> targets, UniversalLawEngine.Frame frame) {
        boolean includePlayers = parameters.getBoolean("include_players");
        boolean suppressDrops = parameters.getBoolean("suppress_drops");
        boolean persistent = parameters.getBoolean("persistent");
        String mode = id.equals(UniversalLawIds.TIME_ERASE_TIMELINE)
            ? "timeline"
            : (id.equals(UniversalLawIds.REALITY_ERASE_ENTITY) ? "discard" : text(parameters, "discard", "mode"));
        boolean changed = false;

        for (Entity target : targets) {
            if (target != frame.owner || !LawEntityMatcherService.isExempt(frame.law, target, frame.owner)) {
                if (target instanceof ServerPlayer player) {
                    if (includePlayers && claimMutation(frame)) {
                        emitDirectErasure(player, id, frame);
                        if (mode.equals("timeline") && persistent) {
                            TimelineTombstoneSavedData.get(player.server)
                                .recordErasure(player, frame.owner.getUUID(), frame.law.id(), "Player timeline erased by Universal Law: " + frame.law.name());
                        }

                        absoluteKill(player, suppressDrops);
                        if (mode.equals("timeline")) {
                            frame.runtime.exiledPlayers.computeIfAbsent(frame.law.id(), ignored -> new HashSet<>()).add(player.getUUID());
                            frame.runtime.exiledRevisions.put(frame.law.id(), frame.law.revision());
                            player.connection.disconnect(Component.literal("Your presence was erased by Universal Law: " + frame.law.name()));
                        }

                        markAffected(frame, player);
                        changed = true;
                    }
                } else if (claimMutation(frame)) {
                    if (target instanceof LivingEntity living) {
                        emitDirectErasure(living, id, frame);
                    }

                    if (mode.equals("timeline")) {
                        LawCataclysmService.ErasureResult result = LawCataclysmService.erase(target, frame.owner.getUUID(), frame.law.id(), parameters);
                        changed |= result.erased();
                    } else if (mode.equals("kill") && target instanceof LivingEntity living) {
                        changed |= absoluteKill(living, suppressDrops);
                    } else {
                        DespawnAttackCredit.discard(frame.owner, target);
                        changed = true;
                    }

                    markAffected(frame, target);
                }
            }
        }

        return changed;
    }

    private static void emitDirectErasure(LivingEntity target, ResourceLocation id, UniversalLawEngine.Frame frame) {
        if (claimFx(frame)) {
            EntityErasureNetwork.Style style = id.equals(UniversalLawIds.REALITY_ERASE_ENTITY)
                ? EntityErasureNetwork.Style.REALITY
                : EntityErasureNetwork.Style.TIME;
            long seed = target.getUUID().getMostSignificantBits()
                ^ target.getUUID().getLeastSignificantBits()
                ^ frame.event.level().getServer().overworld().getGameTime()
                ^ frame.law.id().getLeastSignificantBits();
            EntityErasureNetwork.erase(target, style, style == EntityErasureNetwork.Style.TIME ? 44 : 48, seed);
            if (target.level() instanceof ServerLevel level) {
                level.playSound(
                    (Player)null,
                    target.blockPosition(),
                    style == EntityErasureNetwork.Style.TIME ? SoundEvents.BEACON_DEACTIVATE : SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(),
                    SoundSource.PLAYERS,
                    1.25F,
                    style == EntityErasureNetwork.Style.TIME ? 1.55F : 0.72F
                );
            }
        }
    }

    private static boolean absoluteKill(LivingEntity target, boolean suppressDrops) {
        Map<UUID, Integer> suppressed = ERASURE_DROP_SUPPRESSION.get();
        if (suppressDrops) {
            suppressed.merge(target.getUUID(), 1, Integer::sum);
        }

        try {
            target.invulnerableTime = 0;
            return target.hurt(target.level().damageSources().genericKill(), Float.MAX_VALUE);
        } finally {
            if (suppressDrops) {
                suppressed.computeIfPresent(target.getUUID(), (ignored, count) -> count <= 1 ? null : count - 1);
                if (suppressed.isEmpty()) {
                    ERASURE_DROP_SUPPRESSION.remove();
                }
            }
        }
    }

    private static boolean teleport(CompoundTag parameters, List<LivingEntity> targets, UniversalLawEngine.Frame frame) {
        String destination = text(parameters, "anchor", "destination", "Destination");
        ServerLevel level = frame.owner.serverLevel();
        BlockPos origin;
        if (destination.equals("event_position") && frame.event.level() == level) {
            origin = frame.event.blockPos() == null ? BlockPos.containing(frame.event.position()) : frame.event.blockPos();
        } else if (destination.equals("spawn") || destination.equals("world_spawn")) {
            origin = level.getSharedSpawnPos();
        } else if (destination.equals("anchor")) {
            MinefinityGauntletModVariables.PlayerVariables variables = frame.owner.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            origin = variables.ancX == 0.0 && variables.ancY == 0.0 && variables.ancZ == 0.0
                ? frame.owner.blockPosition()
                : BlockPos.containing(variables.ancX, variables.ancY, variables.ancZ);
        } else {
            origin = frame.owner.blockPosition();
        }

        boolean moved = false;

        for (LivingEntity target : targets) {
            if (!(target instanceof Player) || target == frame.owner) {
                BlockPos candidate = findSafeDestination(level, target, origin);
                if (candidate != null && claimMutation(frame)) {
                    frame.fxOrigin = target.position();
                    boolean teleported = target.teleportTo(
                        level, candidate.getX() + 0.5, candidate.getY(), candidate.getZ() + 0.5, Set.of(), target.getYRot(), target.getXRot()
                    );
                    if (teleported) {
                        markAffected(frame, target);
                    }

                    moved |= teleported;
                }
            }
        }

        return moved;
    }

    private static boolean teleportCoordinates(CompoundTag parameters, List<LivingEntity> targets, UniversalLawEngine.Frame frame) {
        boolean relative = text(parameters, "relative", "coordinate_mode").equals("relative");
        double x = Mth.clamp(number(parameters, 0.0, "x"), -3.0E7, 3.0E7);
        double y = Mth.clamp(number(parameters, 0.0, "y"), -4096.0, 4096.0);
        double z = Mth.clamp(number(parameters, 0.0, "z"), -3.0E7, 3.0E7);
        boolean safe = !parameters.contains("safe", 1) || parameters.getBoolean("safe");
        boolean includePlayers = parameters.getBoolean("include_players");
        boolean moved = false;

        for (LivingEntity target : targets) {
            if ((!(target instanceof Player) || target == frame.owner || includePlayers) && target.level() instanceof ServerLevel level) {
                Vec3 requested = relative ? target.position().add(x, y, z) : new Vec3(x, y, z);
                if (finite(requested)) {
                    BlockPos requestedPos = BlockPos.containing(requested);
                    if (level.isInWorldBounds(requestedPos) && level.hasChunkAt(requestedPos) && level.getWorldBorder().isWithinBounds(requestedPos)) {
                        Vec3 destination;
                        if (safe) {
                            BlockPos candidate = findSafeDestination(level, target, requestedPos);
                            if (candidate == null) {
                                continue;
                            }

                            destination = Vec3.atBottomCenterOf(candidate);
                        } else {
                            destination = requested;
                        }

                        if (claimMutation(frame)) {
                            Vec3 origin = target.position();
                            boolean teleported = target.teleportTo(
                                level, destination.x, destination.y, destination.z, Set.of(), target.getYRot(), target.getXRot()
                            );
                            if (teleported) {
                                target.resetFallDistance();
                                markAffected(frame, target);
                                frame.fxOrigin = origin;
                                if (claimFx(frame)) {
                                    AbilityFx.beam(
                                        level,
                                        origin.add(0.0, target.getBbHeight() * 0.5, 0.0),
                                        target.position().add(0.0, target.getBbHeight() * 0.5, 0.0),
                                        0,
                                        1,
                                        1.2F,
                                        2.8F,
                                        48,
                                        target.getUUID().getLeastSignificantBits() ^ frame.law.id().getLeastSignificantBits()
                                    );
                                }

                                moved = true;
                            }
                        }
                    }
                }
            }
        }

        return moved;
    }

    @Nullable
    private static BlockPos findSafeDestination(ServerLevel level, LivingEntity entity, BlockPos origin) {
        int[][] offsets = new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};
        int[] vertical = new int[]{0, 1, -1, 2, -2, 3, -3, 4, -4, 6, -6, 8, -8};

        for (int yOffset : vertical) {
            for (int[] offset : offsets) {
                BlockPos pos = origin.offset(offset[0], yOffset, offset[1]);
                BlockPos floor = pos.below();
                if (level.hasChunkAt(pos)
                    && level.isInWorldBounds(pos)
                    && level.isInWorldBounds(floor)
                    && level.isInWorldBounds(pos.above())
                    && level.getWorldBorder().isWithinBounds(pos)
                    && level.getFluidState(pos).isEmpty()
                    && level.getFluidState(pos.above()).isEmpty()
                    && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) {
                    Vec3 destination = Vec3.atBottomCenterOf(pos);
                    AABB moved = entity.getBoundingBox().move(destination.subtract(entity.position()));
                    if (level.noCollision(entity, moved)) {
                        return pos.immutable();
                    }
                }
            }
        }

        return null;
    }

    private static boolean pull(CompoundTag parameters, List<LivingEntity> targets, UniversalLawEngine.Frame frame) {
        double strength = Mth.clamp(number(parameters, 1.0, "strength", "Strength"), 0.1, 3.0);
        double radius = Mth.clamp(number(parameters, 12.0, "radius", "Radius"), 1.0, 32.0);
        boolean moved = false;

        for (LivingEntity target : targets) {
            if (target.level() instanceof ServerLevel level && !(target instanceof Player)) {
                Vec3 center = actionCenter(frame, level);
                if (!(target.position().distanceToSqr(center) > radius * radius) && claimMutation(frame)) {
                    Vec3 vector = center.add(0.0, 0.5, 0.0).subtract(target.position().add(0.0, target.getBbHeight() * 0.5, 0.0));
                    if (!(vector.lengthSqr() < 0.01)) {
                        target.push(vector.normalize().scale(strength * 0.35));
                        target.hurtMarked = true;
                        markAffected(frame, target);
                        moved = true;
                    }
                }
            }
        }

        return moved;
    }

    private static boolean damage(CompoundTag parameters, List<LivingEntity> targets, UniversalLawEngine.Frame frame) {
        float amount = (float)Mth.clamp(number(parameters, 4.0, "amount", "Amount"), 0.5, 40.0);
        boolean damaged = false;

        for (LivingEntity target : targets) {
            if (target != frame.owner && !(target instanceof Player) && target.isAlive() && claimMutation(frame)) {
                target.invulnerableTime = 0;
                boolean hit = target.hurt(target.level().damageSources().playerAttack(frame.owner), amount);
                if (hit) {
                    markAffected(frame, target);
                }

                damaged |= hit;
            }
        }

        return damaged;
    }

    private static boolean knockback(CompoundTag parameters, List<LivingEntity> targets, UniversalLawEngine.Frame frame) {
        double strength = Mth.clamp(number(parameters, 1.5, "strength", "Strength"), 0.1, 4.0);
        boolean moved = false;

        for (LivingEntity target : targets) {
            if (target.level() instanceof ServerLevel level && !(target instanceof Player) && claimMutation(frame)) {
                Vec3 center = actionCenter(frame, level);
                target.knockback(strength, center.x - target.getX(), center.z - target.getZ());
                target.push(0.0, Math.min(4.0, strength * 0.15), 0.0);
                target.hurtMarked = true;
                markAffected(frame, target);
                moved = true;
            }
        }

        return moved;
    }

    private static boolean empower(CompoundTag parameters, List<LivingEntity> targets, UniversalLawEngine.Frame frame) {
        int duration = duration(parameters, 200);
        int amplifier = Mth.clamp(integer(parameters, 0, "amplifier", "Amplifier"), 0, 4);
        boolean changed = false;

        for (LivingEntity target : targets) {
            if (mayBenefit(target, frame.owner) && claimMutation(frame)) {
                boolean strength = target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, duration, amplifier, false, true, true), frame.owner);
                boolean resistance = target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, duration, amplifier, false, true, true), frame.owner);
                if (strength || resistance) {
                    markAffected(frame, target);
                }

                changed |= strength || resistance;
            }
        }

        return changed;
    }

    private static boolean heal(CompoundTag parameters, List<LivingEntity> targets, UniversalLawEngine.Frame frame) {
        float amount = (float)Mth.clamp(number(parameters, 4.0, "amount", "Amount"), 0.5, 40.0);
        boolean healed = false;

        for (LivingEntity target : targets) {
            if (mayBenefit(target, frame.owner) && claimMutation(frame)) {
                float before = target.getHealth();
                target.heal(amount);
                boolean applied = target.getHealth() > before;
                if (applied) {
                    markAffected(frame, target);
                }

                healed |= applied;
            }
        }

        return healed;
    }

    private static boolean effect(CompoundTag parameters, List<LivingEntity> targets, UniversalLawEngine.Frame frame) {
        Holder<MobEffect> effect = switch (text(parameters, "regeneration", "effect", "Effect")) {
            case "resistance" -> MobEffects.DAMAGE_RESISTANCE;
            case "speed" -> MobEffects.MOVEMENT_SPEED;
            case "absorption" -> MobEffects.ABSORPTION;
            default -> MobEffects.REGENERATION;
        };
        int duration = duration(parameters, 100);
        int amplifier = Mth.clamp(integer(parameters, 0, "amplifier", "Amplifier"), 0, 4);
        boolean changed = false;

        for (LivingEntity target : targets) {
            if (mayBenefit(target, frame.owner) && claimMutation(frame)) {
                boolean applied = target.addEffect(new MobEffectInstance(effect, duration, amplifier, false, true, true), frame.owner);
                if (applied) {
                    markAffected(frame, target);
                }

                changed |= applied;
            }
        }

        return changed;
    }

    private static boolean slow(CompoundTag parameters, List<LivingEntity> targets, UniversalLawEngine.Frame frame) {
        int duration = duration(parameters, 100);
        int amplifier = Mth.clamp(integer(parameters, 1, "amplifier", "Amplifier"), 0, 4);
        boolean changed = false;

        for (LivingEntity target : targets) {
            if (!(target instanceof Player) && claimMutation(frame)) {
                boolean applied = target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, duration, amplifier, false, true, true), frame.owner);
                if (applied) {
                    markAffected(frame, target);
                }

                changed |= applied;
            }
        }

        return changed;
    }

    private static boolean accelerate(CompoundTag parameters, List<LivingEntity> targets, UniversalLawEngine.Frame frame) {
        int duration = duration(parameters, 200);
        int amplifier = Mth.clamp(integer(parameters, 0, "amplifier", "Amplifier"), 0, 4);
        boolean changed = false;

        for (LivingEntity target : targets) {
            if (mayBenefit(target, frame.owner) && claimMutation(frame)) {
                boolean speed = target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, duration, amplifier, false, true, true), frame.owner);
                boolean haste = target.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, duration, amplifier, false, true, true), frame.owner);
                if (speed || haste) {
                    markAffected(frame, target);
                }

                changed |= speed || haste;
            }
        }

        return changed;
    }

    private static boolean barrier(CompoundTag parameters, List<LivingEntity> targets, UniversalLawEngine.Frame frame) {
        int duration = duration(parameters, 100);
        float strength = (float)Mth.clamp(number(parameters, 4.0, "strength", "Strength"), 1.0, 20.0);
        int amplifier = Mth.clamp((int)Math.ceil(strength / 4.0) - 1, 0, 4);
        boolean changed = false;

        for (LivingEntity target : targets) {
            if (mayBenefit(target, frame.owner) && claimMutation(frame)) {
                target.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, duration, amplifier, false, true, true), frame.owner);
                target.setAbsorptionAmount(Math.max(target.getAbsorptionAmount(), strength));
                markAffected(frame, target);
                changed = true;
            }
        }

        return changed;
    }

    private static boolean transferLife(CompoundTag parameters, List<LivingEntity> targets, UniversalLawEngine.Frame frame) {
        float amount = (float)Mth.clamp(number(parameters, 2.0, "amount", "Amount"), 0.5, 20.0);
        float transferred = 0.0F;

        for (LivingEntity target : targets) {
            if (target != frame.owner && !(target instanceof Player) && target.isAlive() && claimMutation(frame)) {
                float before = target.getHealth();
                target.invulnerableTime = 0;
                if (target.hurt(target.level().damageSources().playerAttack(frame.owner), amount)) {
                    transferred += Math.min(amount, before);
                    markAffected(frame, target);
                }
            }
        }

        if (transferred > 0.0F) {
            frame.owner.heal(Math.min(40.0F, transferred));
            markAffected(frame, frame.owner);
        }

        return transferred > 0.0F;
    }

    private static boolean cleanse(CompoundTag parameters, List<LivingEntity> targets, UniversalLawEngine.Frame frame) {
        boolean extinguish = !parameters.contains("extinguish", 1) || parameters.getBoolean("extinguish");
        boolean changed = false;

        for (LivingEntity target : targets) {
            if (mayBenefit(target, frame.owner) && claimMutation(frame)) {
                List<Holder<MobEffect>> harmful = target.getActiveEffects()
                    .stream()
                    .filter(instance -> instance.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
                    .map(MobEffectInstance::getEffect)
                    .distinct()
                    .toList();
                boolean cleansed = false;

                for (Holder<MobEffect> effect : harmful) {
                    cleansed |= target.removeEffect(effect);
                }

                if (extinguish && target.isOnFire()) {
                    target.clearFire();
                    cleansed = true;
                }

                if (cleansed) {
                    markAffected(frame, target);
                }

                changed |= cleansed;
            }
        }

        return changed;
    }

    private static boolean glow(CompoundTag parameters, List<LivingEntity> targets, UniversalLawEngine.Frame frame) {
        int duration = duration(parameters, 100);
        boolean changed = false;

        for (LivingEntity target : targets) {
            if ((!(target instanceof Player) || mayBenefit(target, frame.owner)) && claimMutation(frame)) {
                boolean applied = target.addEffect(new MobEffectInstance(MobEffects.GLOWING, duration, 0, false, false, true), frame.owner);
                if (applied) {
                    markAffected(frame, target);
                }

                changed |= applied;
            }
        }

        return changed;
    }

    private static boolean clearAggro(List<LivingEntity> targets, UniversalLawEngine.Frame frame) {
        boolean changed = false;

        for (LivingEntity target : targets) {
            if (target instanceof Mob mob && !(target instanceof Player) && claimMutation(frame)) {
                mob.setTarget(null);
                mob.setAggressive(false);
                mob.getNavigation().stop();
                markAffected(frame, mob);
                changed = true;
            }
        }

        return changed;
    }

    private static boolean scramble(CompoundTag parameters, List<LivingEntity> targets, UniversalLawEngine.Frame frame) {
        int duration = duration(parameters, 160);
        int amplifier = Mth.clamp(integer(parameters, 0, "amplifier", "Amplifier"), 0, 4);
        boolean changed = false;

        for (LivingEntity target : targets) {
            if (!(target instanceof Player) && !isProtectedTarget(target, frame.owner) && claimMutation(frame)) {
                if (target instanceof Mob mob) {
                    mob.setTarget(null);
                    mob.setAggressive(false);
                    mob.getNavigation().stop();
                }

                boolean confused = target.addEffect(new MobEffectInstance(MobEffects.CONFUSION, duration, amplifier, false, true, true), frame.owner);
                boolean weakened = target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, duration, amplifier, false, true, true), frame.owner);
                if (confused || weakened || target instanceof Mob) {
                    markAffected(frame, target);
                }

                changed |= confused || weakened || target instanceof Mob;
            }
        }

        return changed;
    }

    private static boolean sendMessage(CompoundTag parameters, List<LivingEntity> targets, UniversalLawEngine.Frame frame) {
        String message = rawText(parameters, "Reality obeys your law.", "message", "Message").replace('\n', ' ').replace('\r', ' ');
        if (message.length() > 256) {
            message = message.substring(0, 256);
        }

        List<ServerPlayer> recipients = targets.stream().filter(ServerPlayer.class::isInstance).map(ServerPlayer.class::cast).distinct().toList();
        if (recipients.isEmpty()) {
            return false;
        }

        if (frame.simulated) {
            return true;
        }

        String display = text(parameters, "actionbar", "display", "Display");
        Component component = Component.literal(message);

        for (ServerPlayer recipient : recipients) {
            if (display.equals("chat")) {
                recipient.sendSystemMessage(component);
            } else if (display.equals("title")) {
                recipient.connection.send(new ClientboundSetTitlesAnimationPacket(5, 40, 10));
                recipient.connection.send(new ClientboundSetTitleTextPacket(component));
            } else {
                recipient.displayClientMessage(component, true);
            }

            markAffected(frame, recipient);
        }

        return true;
    }

    private static List<Entity> actionTargets(CompoundTag parameters, UniversalLawEngine.Frame frame) {
        String source = text(parameters, "selection", "target", "Target");

        List<Entity> candidates = switch (source) {
            case "owner", "self" -> List.of(frame.owner);
            case "actor" -> entities(frame.event.actor());
            case "subject" -> entities(frame.event.subject());
            case "attacker" -> entities(frame.event.attacker());
            default -> frame.selectorApplied ? frame.targets : List.of(frame.owner);
        };
        return bounded(candidates, frame);
    }

    private static List<Entity> eligibleActionTargets(ResourceLocation id, List<Entity> candidates, UniversalLawEngine.Frame frame) {
        long now = frame.event.level().getServer().overworld().getGameTime();
        if (id.equals(UniversalLawIds.SPACE_TELEPORT_OWNER)) {
            if (LawEntityMatcherService.isExempt(frame.law, frame.owner, frame.owner)) {
                return List.of();
            } else {
                return !frame.simulated && !targetCooldownReady(frame.runtime, frame.law, frame.owner.getUUID(), now) ? List.of() : List.of(frame.owner);
            }
        } else {
            Predicate<Entity> filter;
            if (id.equals(UniversalLawIds.SPACE_TELEPORT_COORDINATES)) {
                filter = target -> target instanceof LivingEntity;
            } else if (id.equals(UniversalLawIds.SPACE_PULL)
                || id.equals(UniversalLawIds.POWER_DAMAGE)
                || id.equals(UniversalLawIds.POWER_KNOCKBACK)
                || id.equals(UniversalLawIds.TIME_SLOW)
                || id.equals(UniversalLawIds.SOUL_LIFE_TRANSFER)) {
                filter = target -> target instanceof LivingEntity living
                    && !(target instanceof Player)
                    && target != frame.owner
                    && !isProtectedTarget(living, frame.owner);
            } else if (id.equals(UniversalLawIds.REALITY_HEAL)
                || id.equals(UniversalLawIds.REALITY_EFFECT)
                || id.equals(UniversalLawIds.POWER_EMPOWER)
                || id.equals(UniversalLawIds.TIME_ACCELERATE)
                || id.equals(UniversalLawIds.SOUL_BARRIER)
                || id.equals(UniversalLawIds.SOUL_CLEANSE)) {
                filter = target -> target instanceof LivingEntity living && mayBenefit(living, frame.owner);
            } else if (id.equals(UniversalLawIds.MIND_CLEAR_AGGRO) || id.equals(UniversalLawIds.MIND_SCRAMBLE)) {
                filter = target -> target instanceof Mob mob && !(target instanceof Player) && !isProtectedTarget(mob, frame.owner);
            } else if (id.equals(UniversalLawIds.MIND_GLOW)) {
                filter = target -> target instanceof LivingEntity living && (!(target instanceof Player) || mayBenefit(living, frame.owner));
            } else {
                filter = target -> true;
            }

            return candidates.stream()
                .filter(entity -> !entity.isRemoved())
                .filter(filter)
                .filter(target -> !LawEntityMatcherService.isExempt(frame.law, target, frame.owner))
                .filter(target -> frame.simulated || targetCooldownReady(frame.runtime, frame.law, target.getUUID(), now))
                .distinct()
                .limit(Math.min(64, Math.max(1, frame.law.limits().maxEntityResults())))
                .toList();
        }
    }

    private static List<Entity> bounded(List<? extends Entity> candidates, UniversalLawEngine.Frame frame) {
        return candidates.stream()
            .map(Entity.class::cast)
            .filter(entity -> !entity.isRemoved())
            .distinct()
            .limit(Math.min(64, Math.max(1, frame.law.limits().maxEntityResults())))
            .toList();
    }

    private static List<LivingEntity> livingTargets(List<? extends Entity> candidates) {
        return candidates.stream().filter(LivingEntity.class::isInstance).map(LivingEntity.class::cast).filter(Entity::isAlive).toList();
    }

    private static boolean mayBenefit(LivingEntity target, ServerPlayer owner) {
        return target == owner || target.isAlliedTo(owner) || owner.isAlliedTo(target);
    }

    private static ServerLevel selectionLevel(UniversalLawEngine.Frame frame) {
        return frame.event.level();
    }

    private static Vec3 selectionCenter(UniversalLawEngine.Frame frame, ServerLevel level) {
        if (frame.event.level() == level && finite(frame.event.position())) {
            return frame.event.position();
        } else {
            return frame.owner.serverLevel() == level ? frame.owner.position() : Vec3.atCenterOf(level.getSharedSpawnPos());
        }
    }

    private static Vec3 actionCenter(UniversalLawEngine.Frame frame, ServerLevel level) {
        return selectionCenter(frame, level);
    }

    private static void emitActionFx(ResourceLocation id, List<LivingEntity> targets, UniversalLawEngine.Frame frame) {
        if (!frame.simulated) {
            ServerLevel level = frame.event.level();

            for (LivingEntity target : targets) {
                if (target.level() instanceof ServerLevel targetLevel) {
                    level = targetLevel;
                    break;
                }
            }

            ServerLevel fxLevel = level;
            List<LivingEntity> localTargets = targets.stream().filter(target -> target.level() == fxLevel).toList();
            Vec3 center = localTargets.isEmpty()
                ? actionCenter(frame, level)
                : localTargets.stream().map(Entity::position).reduce(Vec3.ZERO, Vec3::add).scale(1.0 / localTargets.size());
            if (finite(center)) {
                int count = Math.max(1, localTargets.size());
                float radius = Mth.clamp(8.0F + (float)Math.sqrt(count) * 2.0F, 8.0F, 40.0F);
                long seed = frame.law.id().getMostSignificantBits()
                    ^ frame.law.id().getLeastSignificantBits()
                    ^ id.hashCode()
                    ^ frame.event.level().getServer().overworld().getGameTime();
                int stone = actionStone(id);
                int profile = actionProfile(id);
                if (id.equals(UniversalLawIds.SPACE_TELEPORT_OWNER) && claimFx(frame)) {
                    AbilityFx.beam(level, frame.fxOrigin.add(0.0, 1.0, 0.0), frame.owner.position().add(0.0, 1.0, 0.0), stone, profile, 1.4F, 3.2F, 54, seed);
                }

                if (claimFx(frame)) {
                    AbilityFx.area(level, center, stone, profile, radius, 2.8F, 64, seed ^ count);
                }

                if (claimFx(frame)) {
                    AbilityFx.burst(level, center.add(0.0, 0.8, 0.0), stone, profile, Math.min(32.0F, radius * 0.72F), 3.4F, 52, seed ^ 5351397L);
                }
            }
        }
    }

    private static int actionStone(ResourceLocation id) {
        if (id.equals(UniversalLawIds.SPACE_TELEPORT_OWNER) || id.equals(UniversalLawIds.SPACE_TELEPORT_COORDINATES) || id.equals(UniversalLawIds.SPACE_PULL)) {
            return 0;
        } else if (id.equals(UniversalLawIds.POWER_DAMAGE)
            || id.equals(UniversalLawIds.POWER_KNOCKBACK)
            || id.equals(UniversalLawIds.POWER_EMPOWER)
            || id.equals(UniversalLawIds.POWER_EXPLOSION)) {
            return 1;
        } else if (id.equals(UniversalLawIds.REALITY_HEAL)
            || id.equals(UniversalLawIds.REALITY_EFFECT)
            || id.equals(UniversalLawIds.REALITY_ERASE_ENTITY)
            || id.equals(UniversalLawIds.REALITY_DESTROY_BLOCKS)
            || id.equals(UniversalLawIds.REALITY_REPLACE_BLOCKS)) {
            return 2;
        } else if (id.equals(UniversalLawIds.TIME_SLOW)
            || id.equals(UniversalLawIds.TIME_DELAY)
            || id.equals(UniversalLawIds.TIME_ACCELERATE)
            || id.equals(UniversalLawIds.TIME_ERASE_ENTITY)
            || id.equals(UniversalLawIds.TIME_ERASE_TIMELINE)) {
            return 3;
        } else {
            return !id.equals(UniversalLawIds.SOUL_BARRIER) && !id.equals(UniversalLawIds.SOUL_LIFE_TRANSFER) && !id.equals(UniversalLawIds.SOUL_CLEANSE)
                ? 5
                : 4;
        }
    }

    private static int actionProfile(ResourceLocation id) {
        if (id.equals(UniversalLawIds.SPACE_TELEPORT_OWNER) || id.equals(UniversalLawIds.SPACE_TELEPORT_COORDINATES) || id.equals(UniversalLawIds.SPACE_PULL)) {
            return 1;
        } else if (id.equals(UniversalLawIds.POWER_DAMAGE) || id.equals(UniversalLawIds.POWER_KNOCKBACK) || id.equals(UniversalLawIds.POWER_EXPLOSION)) {
            return 2;
        } else if (id.equals(UniversalLawIds.POWER_EMPOWER)) {
            return 0;
        } else if (id.equals(UniversalLawIds.REALITY_HEAL) || id.equals(UniversalLawIds.REALITY_EFFECT)) {
            return 12;
        } else if (id.equals(UniversalLawIds.REALITY_ERASE_ENTITY)) {
            return 10;
        } else if (id.equals(UniversalLawIds.REALITY_DESTROY_BLOCKS) || id.equals(UniversalLawIds.REALITY_REPLACE_BLOCKS)) {
            return 8;
        } else if (id.equals(UniversalLawIds.TIME_SLOW) || id.equals(UniversalLawIds.TIME_DELAY) || id.equals(UniversalLawIds.TIME_ACCELERATE)) {
            return 4;
        } else if (id.equals(UniversalLawIds.TIME_ERASE_ENTITY) || id.equals(UniversalLawIds.TIME_ERASE_TIMELINE)) {
            return 10;
        } else if (id.equals(UniversalLawIds.SOUL_BARRIER)) {
            return 11;
        } else if (id.equals(UniversalLawIds.SOUL_LIFE_TRANSFER)) {
            return 5;
        } else if (id.equals(UniversalLawIds.SOUL_CLEANSE)) {
            return 12;
        } else {
            return id.equals(UniversalLawIds.MIND_CLEAR_AGGRO) ? 14 : 6;
        }
    }

    private static boolean schedule(UniversalLawEngine.Frame frame, List<LawNode> nodes, int ticks) {
        if (!nodes.isEmpty() && frame.runtime.delayed.size() < 256) {
            long now = frame.event.level().getServer().overworld().getGameTime();
            List<UUID> ancestry = List.copyOf(EXECUTION_STACK.get());
            frame.runtime
                .delayed
                .addLast(
                    new UniversalLawEngine.DelayedBranch(
                        now + ticks,
                        frame.law.id(),
                        frame.law.revision(),
                        frame.event.level().dimension(),
                        entityId(frame.event.actor()),
                        entityId(frame.event.subject()),
                        entityId(frame.event.attacker()),
                        frame.event.position(),
                        frame.event.blockPos(),
                        frame.event.damage(),
                        frame.targets.stream().map(Entity::getUUID).toList(),
                        List.copyOf(nodes),
                        ancestry
                    )
                );
            return true;
        } else {
            return false;
        }
    }

    private static UniversalLawEngine.DelayedBranch reschedule(UniversalLawEngine.DelayedBranch delayed, long executeAt) {
        return new UniversalLawEngine.DelayedBranch(
            executeAt,
            delayed.lawId(),
            delayed.revision(),
            delayed.dimension(),
            delayed.actor(),
            delayed.subject(),
            delayed.attacker(),
            delayed.position(),
            delayed.blockPos(),
            delayed.damage(),
            delayed.targetIds(),
            delayed.nodes(),
            delayed.ancestry()
        );
    }

    private static void processDelayed(MinecraftServer server, UniversalLawEngine.RuntimeState runtime, long now) {
        int checked = runtime.delayed.size();
        int executed = 0;

        for (int index = 0; index < checked && !runtime.delayed.isEmpty(); index++) {
            UniversalLawEngine.DelayedBranch delayed = runtime.delayed.removeFirst();
            if (delayed.executeAt() > now) {
                runtime.delayed.addLast(delayed);
            } else if (executed++ >= 32) {
                runtime.delayed.addLast(delayed);
            } else {
                UniversalLaw law = UniversalLawSavedData.get(server).get(delayed.lawId()).orElse(null);
                ServerLevel level = server.getLevel(delayed.dimension());
                ServerPlayer owner = law == null ? null : server.getPlayerList().getPlayer(law.ownerUuid());
                if (law != null && level != null && owner != null && law.enabled() && law.revision() == delayed.revision() && owner.serverLevel() == level) {
                    if (!runtimeAuthority(owner, law)) {
                        disableForAuthorityLoss(server, law, owner);
                    } else {
                        ArrayDeque<UUID> stack = EXECUTION_STACK.get();
                        if (stack.isEmpty()
                            && !delayed.ancestry().isEmpty()
                            && delayed.ancestry().size() <= law.limits().maxRecursionDepth()
                            && delayed.ancestry().stream().distinct().count() == delayed.ancestry().size()) {
                            LawEventContext event = LawEventContext.of(
                                level,
                                law.trigger().typeId(),
                                resolve(level, server, delayed.actor()),
                                resolve(level, server, delayed.subject()),
                                resolve(level, server, delayed.attacker()),
                                delayed.position(),
                                delayed.blockPos(),
                                delayed.damage()
                            );
                            if (scopeMatches(law, event)) {
                                if (cooldownReady(runtime, law, now) && withinBudgets(runtime, law, now)) {
                                    runtime.lastExecution.put(law.id(), now);
                                    UniversalLawEngine.Frame frame = new UniversalLawEngine.Frame(law, owner, event, false, runtime);
                                    frame.targets = delayed.targetIds()
                                        .stream()
                                        .map(id -> resolve(level, server, id))
                                        .filter(Objects::nonNull)
                                        .filter(entity -> !entity.isRemoved())
                                        .filter(entity -> entity.level() == level)
                                        .distinct()
                                        .limit(law.limits().maxEntityResults())
                                        .toList();
                                    frame.matchedTargets = frame.targets.size();
                                    stack.addAll(delayed.ancestry());
                                    long started = System.nanoTime();

                                    try {
                                        executeSequence(delayed.nodes(), 0, frame, 1);
                                        recordAffectedTargets(runtime, law, frame.affectedTargets, now);
                                        String message = frame.actions > 0
                                            ? "Delayed branch executed with " + frame.actions + " action(s)."
                                            : "Delayed branch matched no action.";
                                        appendAudit(
                                            runtime,
                                            law.id(),
                                            new UniversalLawEngine.AuditEntry(
                                                now,
                                                event.triggerType(),
                                                frame.matchedTargets,
                                                frame.actions,
                                                System.nanoTime() - started,
                                                false,
                                                message,
                                                List.copyOf(frame.trace)
                                            )
                                        );
                                    } catch (RuntimeException exception) {
                                        MinefinityGauntletMod.LOGGER.error("Delayed Universal Law branch failed for {}", law.id(), exception);
                                    } finally {
                                        stack.clear();
                                        EXECUTION_STACK.remove();
                                    }
                                } else {
                                    runtime.delayed.addLast(reschedule(delayed, now + 1L));
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean withinBudgets(UniversalLawEngine.RuntimeState runtime, UniversalLaw law, long now) {
        runtime.beginTick(now);
        if (runtime.executions >= 64) {
            return false;
        }

        UniversalLawEngine.TickCounter counter = runtime.lawTickCounts.computeIfAbsent(law.id(), ignored -> new UniversalLawEngine.TickCounter());
        if (counter.tick != now) {
            counter.tick = now;
            counter.count = 0;
        }

        int maximum = Math.min(8, Math.max(1, law.limits().maxExecutionsPerTick()));
        if (counter.count >= maximum) {
            return false;
        }

        counter.count++;
        runtime.executions++;
        return true;
    }

    private static boolean cooldownReady(UniversalLawEngine.RuntimeState runtime, UniversalLaw law, long now) {
        int cooldown = Math.max(0, law.cooldownPolicy().globalTicks());
        Long last = runtime.lastExecution.get(law.id());
        return last == null || now - last >= cooldown;
    }

    private static boolean targetCooldownReady(UniversalLawEngine.RuntimeState runtime, UniversalLaw law, UUID targetId, long now) {
        int cooldown = Math.max(0, law.cooldownPolicy().perTargetTicks());
        if (cooldown == 0) {
            return true;
        }

        Long last = runtime.lastTargetExecution.get(new UniversalLawEngine.TargetCooldownKey(law.id(), targetId));
        return last == null || now - last >= cooldown;
    }

    private static void recordAffectedTargets(UniversalLawEngine.RuntimeState runtime, UniversalLaw law, Set<UUID> affected, long now) {
        if (law.cooldownPolicy().perTargetTicks() > 0 && !affected.isEmpty()) {
            for (UUID targetId : affected) {
                UniversalLawEngine.TargetCooldownKey key = new UniversalLawEngine.TargetCooldownKey(law.id(), targetId);
                if (!runtime.lastTargetExecution.containsKey(key) && runtime.lastTargetExecution.size() >= 16384) {
                    Iterator<UniversalLawEngine.TargetCooldownKey> iterator = runtime.lastTargetExecution.keySet().iterator();
                    if (iterator.hasNext()) {
                        iterator.next();
                        iterator.remove();
                    }
                }

                runtime.lastTargetExecution.put(key, now);
            }
        }
    }

    private static void markAffected(UniversalLawEngine.Frame frame, Entity target) {
        frame.affectedTargets.add(target.getUUID());
    }

    private static boolean claimAction(UniversalLawEngine.Frame frame) {
        if (frame.simulated) {
            return true;
        }

        long now = frame.event.level().getServer().overworld().getGameTime();
        frame.runtime.beginTick(now);
        if (frame.runtime.actions >= 256) {
            return false;
        }

        frame.runtime.actions++;
        return true;
    }

    private static boolean claimMutation(UniversalLawEngine.Frame frame) {
        if (frame.simulated) {
            return false;
        }

        long now = frame.event.level().getServer().overworld().getGameTime();
        frame.runtime.beginTick(now);
        if (frame.runtime.entityMutations >= 512) {
            return false;
        }

        frame.runtime.entityMutations++;
        return true;
    }

    private static boolean claimFx(UniversalLawEngine.Frame frame) {
        if (frame.simulated) {
            return false;
        }

        long now = frame.event.level().getServer().overworld().getGameTime();
        frame.runtime.beginTick(now);
        if (frame.runtime.fxBatches >= 96) {
            return false;
        }

        frame.runtime.fxBatches++;
        return true;
    }

    private static boolean matchesEvent(UniversalLaw law, LawEventContext context) {
        ServerPlayer owner = context.level().getServer().getPlayerList().getPlayer(law.ownerUuid());
        if (owner == null) {
            return false;
        }

        if (!runtimeAuthority(owner, law)) {
            disableForAuthorityLoss(context.level().getServer(), law, owner);
            return false;
        }

        if (!scopeMatches(law, context)) {
            return false;
        }

        ResourceLocation trigger = law.trigger().typeId();
        if (trigger.equals(UniversalLawIds.PLAYER_HURT)) {
            return isEntity(context.subject(), owner);
        }

        if (trigger.equals(UniversalLawIds.PLAYER_DEALS_DAMAGE)
            || trigger.equals(UniversalLawIds.ENTITY_KILLED)
            || trigger.equals(UniversalLawIds.BLOCK_BREAK)
            || trigger.equals(UniversalLawIds.BLOCK_PLACE)
            || trigger.equals(UniversalLawIds.DIMENSION_CHANGE)
            || trigger.equals(UniversalLawIds.GAUNTLET_USE)
            || trigger.equals(UniversalLawIds.MANUAL)) {
            return isEntity(context.actor(), owner);
        }

        if (!trigger.equals(UniversalLawIds.ENTITY_SPAWN) && !trigger.equals(UniversalLawIds.ENTITY_DEATH)) {
            return true;
        }

        double radius = Mth.clamp(number(law.trigger().parameters(), 32.0, "radius", "Radius"), 1.0, 32.0);
        return owner.serverLevel() == context.level() && owner.position().distanceToSqr(context.position()) <= radius * radius;
    }

    private static boolean runtimeAuthority(ServerPlayer owner, UniversalLaw law) {
        return law.ownerUuid().equals(owner.getUUID()) && (law.scope() == LawScope.PERSONAL || UniversalLawAccess.isOperator(owner));
    }

    private static boolean scopeMatches(UniversalLaw law, LawEventContext context) {
        return switch (law.scope()) {
            case PERSONAL -> true;
            case DIMENSION -> law.scopeDimension().isPresent() && law.scopeDimension().get().equals(context.level().dimension().location());
            case WORLD -> true;
            case UNKNOWN -> false;
        };
    }

    @Nullable
    private static ServerLevel intervalLevel(MinecraftServer server, ServerPlayer owner, UniversalLaw law) {
        if (law.scope() != LawScope.DIMENSION) {
            return owner.serverLevel();
        }

        if (law.scopeDimension().isEmpty()) {
            return null;
        }

        ResourceLocation expected = law.scopeDimension().get();
        return owner.serverLevel().dimension().location().equals(expected) ? owner.serverLevel() : null;
    }

    private static void disableForAuthorityLoss(MinecraftServer server, UniversalLaw law, ServerPlayer owner) {
        UniversalLawSavedData.get(server).toggle(law.id(), false, law.revision());
        invalidate(server);
        AbilitySupport.actionbar(owner, "Universal Law disabled: scope authority was lost");
    }

    private static UniversalLawEngine.IndexState index(MinecraftServer server) {
        List<UniversalLaw> stored = UniversalLawSavedData.get(server).list();
        long signature = 1L;

        for (UniversalLaw law : stored) {
            signature = signature * 31L + law.id().hashCode() * 17L + law.revision() + (law.enabled() ? 1L : 0L);
        }

        synchronized (INDEXES) {
            UniversalLawEngine.IndexState current = INDEXES.get(server);
            if (current != null && current.signature() == signature) {
                return current;
            }

            Map<ResourceLocation, List<UniversalLaw>> mutable = new LinkedHashMap<>();
            List<UniversalLaw> enabled = stored.stream().filter(UniversalLaw::enabled).filter(law -> UniversalLawValidator.validate(law).valid()).toList();

            for (UniversalLaw law : enabled) {
                mutable.computeIfAbsent(law.trigger().typeId(), ignored -> new ArrayList<>()).add(law);
            }

            Map<ResourceLocation, List<UniversalLaw>> byTrigger = new LinkedHashMap<>();
            mutable.forEach((type, laws) -> byTrigger.put(type, List.copyOf((Collection<? extends UniversalLaw>)laws)));
            UniversalLawEngine.IndexState rebuilt = new UniversalLawEngine.IndexState(signature, Map.copyOf(byTrigger), enabled);
            INDEXES.put(server, rebuilt);
            return rebuilt;
        }
    }

    private static UniversalLawEngine.RuntimeState runtime(MinecraftServer server) {
        synchronized (RUNTIMES) {
            return RUNTIMES.computeIfAbsent(server, ignored -> new UniversalLawEngine.RuntimeState());
        }
    }

    private static void pruneRuntime(UniversalLawEngine.RuntimeState runtime, List<UniversalLaw> laws, long now) {
        Map<UUID, Integer> active = new HashMap<>();

        for (UniversalLaw law : laws) {
            active.put(law.id(), law.revision());
        }

        runtime.nextInterval.keySet().removeIf(id -> !active.containsKey(id));
        runtime.intervalRevisions.keySet().removeIf(id -> !active.containsKey(id));
        runtime.lawTickCounts.keySet().removeIf(id -> !active.containsKey(id));
        runtime.lastExecution.keySet().removeIf(id -> !active.containsKey(id));
        runtime.lastTargetExecution.entrySet().removeIf(entry -> !active.containsKey(entry.getKey().lawId()) || now - entry.getValue() > 144000L);
        runtime.audit.keySet().removeIf(id -> !active.containsKey(id));
        runtime.exiledPlayers.keySet().removeIf(id -> !active.containsKey(id) || !active.get(id).equals(runtime.exiledRevisions.get(id)));
        runtime.exiledRevisions.keySet().retainAll(runtime.exiledPlayers.keySet());
        runtime.delayed.removeIf(branch -> !active.containsKey(branch.lawId()) || active.get(branch.lawId()) != branch.revision());
    }

    private static void appendAudit(UniversalLawEngine.RuntimeState runtime, UUID lawId, UniversalLawEngine.AuditEntry entry) {
        ArrayDeque<UniversalLawEngine.AuditEntry> entries = runtime.audit.computeIfAbsent(lawId, ignored -> new ArrayDeque<>());
        entries.addLast(entry);

        while (entries.size() > 16) {
            entries.removeFirst();
        }
    }

    private static boolean isTarget(ResourceLocation id) {
        return UniversalLawIds.TARGETS.contains(id);
    }

    private static boolean isCondition(ResourceLocation id) {
        return id.equals(UniversalLawIds.CONDITION_HEALTH_BELOW)
            || id.equals(UniversalLawIds.CONDITION_TARGET_HOSTILE)
            || id.equals(UniversalLawIds.CONDITION_CHANCE)
            || id.equals(UniversalLawIds.CONDITION_SNEAKING)
            || id.equals(UniversalLawIds.CONDITION_NIGHT);
    }

    private static boolean isHostile(LivingEntity entity, ServerPlayer owner) {
        return entity instanceof Enemy || entity instanceof Mob mob && mob.getTarget() == owner;
    }

    private static boolean isProtectedTarget(LivingEntity target, ServerPlayer owner) {
        return !(target instanceof EnderDragon) && !(target instanceof WitherBoss)
            ? target instanceof TamableAnimal tame && tame.isTame() && !tame.isOwnedBy(owner)
            : true;
    }

    private static boolean isEntity(@Nullable Entity entity, Entity expected) {
        return entity != null && entity.getUUID().equals(expected.getUUID());
    }

    private static List<LivingEntity> living(@Nullable Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive() ? List.of(living) : List.of();
    }

    private static List<Entity> entities(@Nullable Entity entity) {
        return entity != null && !entity.isRemoved() ? List.of(entity) : List.of();
    }

    @Nullable
    private static UUID entityId(@Nullable Entity entity) {
        return entity == null ? null : entity.getUUID();
    }

    @Nullable
    private static Entity resolve(ServerLevel level, MinecraftServer server, @Nullable UUID id) {
        if (id == null) {
            return null;
        }

        ServerPlayer player = server.getPlayerList().getPlayer(id);
        return player != null ? player : level.getEntity(id);
    }

    private static int duration(CompoundTag parameters, int fallback) {
        return Mth.clamp(integer(parameters, fallback, "duration_ticks", "Duration", "DurationTicks"), 1, 1200);
    }

    private static double number(CompoundTag tag, double fallback, String... keys) {
        for (String key : keys) {
            if (tag.contains(key, 99)) {
                double value = tag.getDouble(key);
                return Double.isFinite(value) ? value : fallback;
            }
        }

        return fallback;
    }

    private static int integer(CompoundTag tag, int fallback, String... keys) {
        for (String key : keys) {
            if (tag.contains(key, 99)) {
                return tag.getInt(key);
            }
        }

        return fallback;
    }

    private static String text(CompoundTag tag, String fallback, String... keys) {
        for (String key : keys) {
            if (tag.contains(key, 8)) {
                String value = tag.getString(key).trim().toLowerCase(Locale.ROOT);
                return value.isEmpty() ? fallback : value;
            }
        }

        return fallback;
    }

    private static String rawText(CompoundTag tag, String fallback, String... keys) {
        for (String key : keys) {
            if (tag.contains(key, 8)) {
                String value = tag.getString(key).trim();
                return value.isEmpty() ? fallback : value;
            }
        }

        return fallback;
    }

    private static boolean finite(Vec3 position) {
        return Double.isFinite(position.x) && Double.isFinite(position.y) && Double.isFinite(position.z);
    }

    private static String readable(ResourceLocation id) {
        return id.getPath().replace('_', ' ');
    }

    private static void trace(UniversalLawEngine.Frame frame, String line) {
        if (frame.trace.size() < 16) {
            frame.trace.add(line);
        }
    }

    private static String safeMessage(RuntimeException exception) {
        String message = exception.getMessage();
        if (message != null && !message.isBlank()) {
            return message.length() > 160 ? message.substring(0, 160) : message;
        } else {
            return exception.getClass().getSimpleName();
        }
    }

    private static UniversalLawEngine.ExecutionResult result(boolean executed, int targets, int actions, String message) {
        return new UniversalLawEngine.ExecutionResult(executed, targets, actions, message);
    }

    public record AuditEntry(
        long gameTime, ResourceLocation trigger, int targets, int actions, long elapsedNanos, boolean simulated, String message, List<String> trace
    ) {
    }

    private record DelayedBranch(
        long executeAt,
        UUID lawId,
        int revision,
        ResourceKey<Level> dimension,
        @Nullable UUID actor,
        @Nullable UUID subject,
        @Nullable UUID attacker,
        Vec3 position,
        @Nullable BlockPos blockPos,
        float damage,
        List<UUID> targetIds,
        List<LawNode> nodes,
        List<UUID> ancestry
    ) {
    }

    public record DryRunResult(boolean wouldExecute, int matchedTargets, int plannedActions, String message) {
    }

    public record ExecutionResult(boolean executed, int targets, int actions, String message) {
    }

    private static final class Frame {
        private final UniversalLaw law;
        private final ServerPlayer owner;
        private final LawEventContext event;
        private final boolean simulated;
        private final UniversalLawEngine.RuntimeState runtime;
        private List<Entity> targets = List.of();
        private boolean selectorApplied;
        private final Set<UUID> affectedTargets = new HashSet<>();
        private int matchedTargets;
        private int actions;
        private Vec3 fxOrigin;
        private final List<String> trace = new ArrayList<>();

        private Frame(UniversalLaw law, ServerPlayer owner, LawEventContext event, boolean simulated, UniversalLawEngine.RuntimeState runtime) {
            this.law = law;
            this.owner = owner;
            this.event = event;
            this.simulated = simulated;
            this.runtime = runtime;
            this.fxOrigin = UniversalLawEngine.finite(event.position()) ? event.position() : owner.position();
        }
    }

    private record IndexState(long signature, Map<ResourceLocation, List<UniversalLaw>> byTrigger, List<UniversalLaw> all) {
    }

    private static final class RuntimeState {
        private final Map<UUID, Long> nextInterval = new HashMap<>();
        private final Map<UUID, Integer> intervalRevisions = new HashMap<>();
        private final Map<UUID, UniversalLawEngine.TickCounter> lawTickCounts = new HashMap<>();
        private final Map<UUID, Long> lastExecution = new HashMap<>();
        private final Map<UniversalLawEngine.TargetCooldownKey, Long> lastTargetExecution = new LinkedHashMap<>();
        private final Map<UUID, ArrayDeque<UniversalLawEngine.AuditEntry>> audit = new HashMap<>();
        private final Map<UUID, Set<UUID>> exiledPlayers = new HashMap<>();
        private final Map<UUID, Integer> exiledRevisions = new HashMap<>();
        private final ArrayDeque<UniversalLawEngine.DelayedBranch> delayed = new ArrayDeque<>();
        private long budgetTick = Long.MIN_VALUE;
        private int executions;
        private int actions;
        private int entityMutations;
        private int fxBatches;

        private void beginTick(long now) {
            if (this.budgetTick != now) {
                this.budgetTick = now;
                this.executions = 0;
                this.actions = 0;
                this.entityMutations = 0;
                this.fxBatches = 0;
            }
        }
    }

    private record TargetCooldownKey(UUID lawId, UUID targetId) {
    }

    private static final class TickCounter {
        private long tick = Long.MIN_VALUE;
        private int count;
    }
}
