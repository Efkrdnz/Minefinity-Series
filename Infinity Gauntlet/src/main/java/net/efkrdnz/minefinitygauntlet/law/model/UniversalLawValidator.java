package net.efkrdnz.minefinitygauntlet.law.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

public final class UniversalLawValidator {
    public static final int MAX_LAWS = 5;
    public static final int MIN_SLOT = 1;
    public static final int MAX_SLOT = 5;
    public static final int MAX_NAME_LENGTH = 48;
    public static final int MAX_NODES = 128;
    public static final int MAX_ACTIONS = 64;
    public static final int MAX_NESTING_DEPTH = 12;
    public static final int MAX_PARAMETER_KEYS = 24;
    public static final int MAX_PARAMETER_TEXT_LENGTH = 8192;
    public static final int MAX_ELSE_IF_BRANCHES = 16;
    public static final int MAX_EXCEPTION_MATCHERS = 64;
    public static final int MAX_MATCHER_VALUE_LENGTH = 256;
    public static final int MAX_DESTRUCTIVE_RADIUS = 512;
    public static final int MAX_DESTRUCTIVE_BLOCKS = 1000000;
    public static final double MAX_EXPLOSION_STRENGTH = 256.0;
    public static final int MAX_RADIUS = 32;
    public static final int MAX_ENTITY_RESULTS = 64;
    public static final int MAX_BLOCK_RESULTS = 256;
    public static final int MIN_INTERVAL_TICKS = 20;
    public static final int MAX_INTERVAL_TICKS = 72000;
    public static final int MIN_AUTOMATIC_COOLDOWN_TICKS = 5;
    public static final int MAX_COOLDOWN_TICKS = 72000;
    public static final int MAX_DELAY_TICKS = 1200;
    public static final int MAX_EXECUTIONS_PER_TICK = 8;
    public static final int MAX_RECURSION_DEPTH = 12;
    public static final int MAX_EFFECT_AMPLIFIER = 4;
    public static final double MAX_PULL_STRENGTH = 3.0;
    public static final double MAX_KNOCKBACK_STRENGTH = 4.0;
    public static final double MAX_DAMAGE_AMOUNT = 40.0;
    public static final double MAX_HEAL_AMOUNT = 40.0;
    public static final double MAX_BARRIER_STRENGTH = 20.0;
    public static final double MAX_LIFE_TRANSFER_AMOUNT = 20.0;

    private UniversalLawValidator() {
    }

    public static LawValidationResult validate(UniversalLaw law) {
        ArrayList<LawValidationIssue> issues = new ArrayList<>();
        if (law == null) {
            error(issues, "law.missing", "law", "Law definition is missing");
            return new LawValidationResult(issues, 0, 0, 0);
        }

        if (law.schemaVersion() != 2) {
            error(issues, "schema.unsupported", "schemaVersion", "Unsupported law schema " + law.schemaVersion());
        }

        if (law.id().equals(UniversalLaw.NIL_UUID)) {
            error(issues, "id.invalid", "id", "Law ID cannot be the nil UUID");
        }

        if (law.revision() < 0) {
            error(issues, "revision.invalid", "revision", "Revision cannot be negative");
        }

        if (law.slot() < 1 || law.slot() > 5) {
            error(issues, "slot.out_of_range", "slot", "Law slot must be between 1 and 5");
        }

        String trimmedName = law.name().trim();
        if (trimmedName.isEmpty()) {
            error(issues, "name.empty", "name", "Law name is required");
        } else if (trimmedName.length() > 48) {
            error(issues, "name.too_long", "name", "Law name exceeds 48 characters");
        }

        if (!trimmedName.equals(law.name())) {
            warning(issues, "name.whitespace", "name", "Leading or trailing whitespace will be removed");
        }

        if (law.ownerUuid().equals(UniversalLaw.NIL_UUID)) {
            error(issues, "owner.invalid", "owner", "Law owner is missing");
        }

        if (law.scope() == LawScope.UNKNOWN) {
            error(issues, "scope.unknown", "scope", "Law scope is unknown");
        }

        if (law.scope() == LawScope.DIMENSION && law.scopeDimension().isEmpty()) {
            error(issues, "scope.dimension_missing", "scopeDimension", "Dimension-scoped laws require a dimension ID");
        }

        if (law.trigger().typeId().equals(UniversalLawIds.WHILE_ENABLED) && law.scope() == LawScope.PERSONAL) {
            error(issues, "scope.world_rule_personal", "scope", "Persistent world rules require Dimension or World scope");
        }

        validateTrigger(law.trigger(), issues);
        validateCooldown(law.trigger(), law.cooldownPolicy(), issues);
        validateLimits(law.limits(), issues);
        UniversalLawValidator.Counters counters = new UniversalLawValidator.Counters();
        validateExceptionPolicy(law.exceptionPolicy(), issues, counters.matcherIds);
        validateWorldRuleLayout(law, issues);
        if (law.body().isEmpty()) {
            error(issues, "body.empty", "body", "Add at least one action to the law");
        }

        for (int index = 0; index < law.body().size(); index++) {
            validateNode(law.body().get(index), "body[" + index + "]", 1, issues, counters);
        }

        if (counters.nodes > 128) {
            error(issues, "nodes.limit", "body", "Law contains " + counters.nodes + " nodes; the maximum is 128");
        }

        if (counters.actions == 0 && !law.body().isEmpty()) {
            error(issues, "actions.missing", "body", "Law must contain at least one stone action");
        }

        if (counters.actions > 64) {
            error(issues, "actions.limit", "body", "Law contains " + counters.actions + " actions; the maximum is 64");
        }

        return new LawValidationResult(issues, counters.nodes, counters.actions, counters.cost);
    }

    private static void validateCooldown(LawTrigger trigger, LawCooldownPolicy cooldown, List<LawValidationIssue> issues) {
        if (!trigger.typeId().equals(UniversalLawIds.MANUAL)) {
            bounded(issues, "cooldown.global", "cooldown.globalTicks", cooldown.globalTicks(), 5, 72000, "Automatic cooldown");
            bounded(issues, "cooldown.target", "cooldown.perTargetTicks", cooldown.perTargetTicks(), 0, 72000, "Per-target cooldown");
        } else {
            if (cooldown.globalTicks() != 0 || cooldown.perTargetTicks() != 0) {
                error(issues, "cooldown.manual", "cooldown", "Manual laws must use a zero cooldown");
            }
        }
    }

    public static LawValidationResult validateAll(Collection<UniversalLaw> laws) {
        ArrayList<LawValidationIssue> issues = new ArrayList<>();
        int nodes = 0;
        int actions = 0;
        int cost = 0;
        if (laws.size() > 5) {
            error(issues, "laws.limit", "laws", "Only five Universal Laws may be saved");
        }

        Set<UUID> ids = new HashSet<>();
        Set<Integer> slots = new HashSet<>();
        int index = 0;

        for (UniversalLaw law : laws) {
            String base = "laws[" + index++ + "]";
            LawValidationResult result = validate(law);

            for (LawValidationIssue issue : result.issues()) {
                issues.add(new LawValidationIssue(issue.severity(), issue.code(), base + "." + issue.path(), issue.message()));
            }

            nodes += result.nodeCount();
            actions += result.actionCount();
            cost += result.estimatedCost();
            if (!ids.add(law.id())) {
                error(issues, "id.duplicate", base + ".id", "Duplicate law ID");
            }

            if (!slots.add(law.slot())) {
                error(issues, "slot.duplicate", base + ".slot", "Two laws occupy slot " + law.slot());
            }
        }

        return new LawValidationResult(issues, nodes, actions, cost);
    }

    private static void validateTrigger(LawTrigger trigger, List<LawValidationIssue> issues) {
        if (!UniversalLawIds.isKnownTrigger(trigger.typeId())) {
            error(issues, "trigger.unknown", "trigger.type", "Unknown trigger type: " + trigger.typeId());
        }

        validateParameterEnvelope(trigger.parameters(), "trigger.parameters", issues);
        validateRangeIfPresent(trigger.parameters(), List.of("Radius", "radius"), 1.0, 32.0, "trigger.parameters", issues);
        if (trigger.typeId().equals(UniversalLawIds.INTERVAL)) {
            CompoundTag parameters = trigger.parameters();
            String key = firstPresent(parameters, "IntervalTicks", "interval_ticks");
            if (key != null && parameters.contains(key, 99)) {
                if (parameters.getInt(key) < 20 || parameters.getInt(key) > 72000) {
                    error(issues, "trigger.interval.range", "trigger.parameters." + key, "Interval must be between 20 and 72000 ticks");
                }
            } else {
                error(issues, "trigger.interval.missing", "trigger.parameters.IntervalTicks", "Interval trigger requires IntervalTicks");
            }
        }
    }

    private static void validateLimits(LawLimits limits, List<LawValidationIssue> issues) {
        bounded(issues, "limits.entities", "limits.maxEntityResults", limits.maxEntityResults(), 1, 64, "Entity result limit");
        bounded(issues, "limits.blocks", "limits.maxBlockResults", limits.maxBlockResults(), 1, 256, "Block result limit");
        bounded(issues, "limits.executions", "limits.maxExecutionsPerTick", limits.maxExecutionsPerTick(), 1, 8, "Execution limit");
        bounded(issues, "limits.recursion", "limits.maxRecursionDepth", limits.maxRecursionDepth(), 1, 12, "Recursion depth");
    }

    private static void validateWorldRuleLayout(UniversalLaw law, List<LawValidationIssue> issues) {
        boolean persistent = law.trigger().typeId().equals(UniversalLawIds.WHILE_ENABLED);

        for (int index = 0; index < law.body().size(); index++) {
            LawNode node = law.body().get(index);
            String path = "body[" + index + "]";
            if (persistent) {
                if (!UniversalLawIds.isWorldRule(node.typeId())) {
                    error(issues, "while_enabled.world_rule_only", path + ".type", "While-enabled laws may contain only root-level world-rule declarations");
                }

                if (!node.children().isEmpty() || !node.elseIfBranches().isEmpty() || !node.otherwise().isEmpty()) {
                    error(issues, "while_enabled.flat_only", path, "While-enabled world-rule declarations cannot contain nested nodes or branches");
                }
            } else {
                validateNoWorldRules(node, path, issues);
            }
        }
    }

    private static void validateNoWorldRules(LawNode node, String path, List<LawValidationIssue> issues) {
        if (UniversalLawIds.isWorldRule(node.typeId())) {
            error(issues, "world_rule.trigger", path + ".type", "Persistent world rules require the while_enabled trigger");
        }

        for (int index = 0; index < node.children().size(); index++) {
            validateNoWorldRules(node.children().get(index), path + ".children[" + index + "]", issues);
        }

        for (int index = 0; index < node.elseIfBranches().size(); index++) {
            LawElseIfBranch branch = node.elseIfBranches().get(index);
            String branchPath = path + ".elseIfBranches[" + index + "]";
            validateNoWorldRules(branch.condition(), branchPath + ".condition", issues);

            for (int bodyIndex = 0; bodyIndex < branch.body().size(); bodyIndex++) {
                validateNoWorldRules(branch.body().get(bodyIndex), branchPath + ".body[" + bodyIndex + "]", issues);
            }
        }

        for (int index = 0; index < node.otherwise().size(); index++) {
            validateNoWorldRules(node.otherwise().get(index), path + ".otherwise[" + index + "]", issues);
        }
    }

    private static void validateNode(LawNode node, String path, int depth, List<LawValidationIssue> issues, UniversalLawValidator.Counters counters) {
        counters.nodes++;
        validateStableId(node.nodeId(), counters.nodeIds, "node.id", path + ".nodeId", "Node", issues);
        if (depth > 12) {
            error(issues, "nodes.depth", path, "Node nesting exceeds the maximum depth of 12");
        }

        ResourceLocation id = node.typeId();
        if (!UniversalLawIds.isKnownNode(id)) {
            error(issues, "node.unknown", path + ".type", "Unknown node type: " + id);
        }

        if (UniversalLawIds.isAction(id)) {
            counters.actions++;
            counters.cost += 4;
        } else {
            counters.cost = counters.cost + (id.equals(UniversalLawIds.TARGET_ALL_HOSTILES) ? 5 : 1);
        }

        validateParameterEnvelope(node.parameters(), path + ".parameters", issues);
        validateKnownParameters(id, node.parameters(), path + ".parameters", issues);
        UniversalLawNodeCatalog.descriptor(id)
            .ifPresent(descriptor -> validateDescriptorParameters(descriptor, node.parameters(), path + ".parameters", issues, counters.matcherIds));
        boolean conditional = UniversalLawNodeCatalog.isCondition(id);
        if ((!node.otherwise().isEmpty() || !node.elseIfBranches().isEmpty()) && !conditional) {
            error(issues, "node.else_not_allowed", path + ".otherwise", "Only condition nodes may contain an else branch");
        }

        if (node.elseIfBranches().size() > 16) {
            error(issues, "node.else_if_limit", path + ".elseIfBranches", "A condition may contain at most 16 Else-If branches");
        }

        if (conditional) {
            validateStableId(node.thenBranchId(), counters.branchIds, "branch.id", path + ".thenBranchId", "Then branch", issues);
            validateStableId(node.elseBranchId(), counters.branchIds, "branch.id", path + ".elseBranchId", "Else branch", issues);
        }

        for (int index = 0; index < node.children().size(); index++) {
            validateNode(node.children().get(index), path + ".children[" + index + "]", depth + 1, issues, counters);
        }

        for (int index = 0; index < node.elseIfBranches().size(); index++) {
            LawElseIfBranch branch = node.elseIfBranches().get(index);
            String branchPath = path + ".elseIfBranches[" + index + "]";
            validateStableId(branch.branchId(), counters.branchIds, "branch.id", branchPath + ".branchId", "Else-If branch", issues);
            if (!UniversalLawNodeCatalog.isCondition(branch.condition().typeId())) {
                error(issues, "branch.condition_required", branchPath + ".condition.type", "Else-If requires a condition node");
            }

            if (!branch.condition().children().isEmpty() || !branch.condition().elseIfBranches().isEmpty() || !branch.condition().otherwise().isEmpty()) {
                error(issues, "branch.condition_nested", branchPath + ".condition", "An Else-If condition cannot own nested branch bodies");
            }

            validateNode(branch.condition(), branchPath + ".condition", depth, issues, counters);

            for (int bodyIndex = 0; bodyIndex < branch.body().size(); bodyIndex++) {
                validateNode(branch.body().get(bodyIndex), branchPath + ".body[" + bodyIndex + "]", depth + 1, issues, counters);
            }
        }

        for (int index = 0; index < node.otherwise().size(); index++) {
            validateNode(node.otherwise().get(index), path + ".otherwise[" + index + "]", depth + 1, issues, counters);
        }
    }

    private static void validateKnownParameters(ResourceLocation type, CompoundTag parameters, String path, List<LawValidationIssue> issues) {
        double radiusMaximum = UniversalLawIds.isDestructiveAction(type) ? 512.0 : 32.0;
        validateRangeIfPresent(parameters, List.of("Radius", "radius"), UniversalLawIds.isDestructiveAction(type) ? 0.0 : 1.0, radiusMaximum, path, issues);
        validateRangeIfPresent(parameters, List.of("Limit", "limit"), 1.0, 64.0, path, issues);
        validateRangeIfPresent(parameters, List.of("Chance", "chance"), 0.0, 1.0, path, issues);
        validateRangeIfPresent(parameters, List.of("Ticks", "ticks"), 1.0, 1200.0, path, issues);
        validateRangeIfPresent(parameters, List.of("Duration", "duration_ticks"), 20.0, 1200.0, path, issues);
        validateRangeIfPresent(parameters, List.of("Amplifier", "amplifier"), 0.0, 4.0, path, issues);
        if (type.equals(UniversalLawIds.POWER_DAMAGE)) {
            validateRangeIfPresent(parameters, List.of("Amount", "amount"), 0.5, 40.0, path, issues);
        }

        if (type.equals(UniversalLawIds.REALITY_HEAL)) {
            validateRangeIfPresent(parameters, List.of("Amount", "amount"), 0.5, 40.0, path, issues);
        }

        if (type.equals(UniversalLawIds.SOUL_LIFE_TRANSFER)) {
            validateRangeIfPresent(parameters, List.of("Amount", "amount"), 0.5, 20.0, path, issues);
        }

        if (type.equals(UniversalLawIds.SPACE_PULL)) {
            validateRangeIfPresent(parameters, List.of("Strength", "strength"), 0.1, 3.0, path, issues);
        }

        if (type.equals(UniversalLawIds.POWER_KNOCKBACK)) {
            validateRangeIfPresent(parameters, List.of("Strength", "strength"), 0.1, 4.0, path, issues);
        }

        if (type.equals(UniversalLawIds.SOUL_BARRIER)) {
            validateRangeIfPresent(parameters, List.of("Strength", "strength"), 1.0, 20.0, path, issues);
        }

        if (type.equals(UniversalLawIds.CONDITION_HEALTH_BELOW)) {
            validateRangeIfPresent(parameters, List.of("Health", "health"), 0.5, 2048.0, path, issues);
        }

        if (type.equals(UniversalLawIds.TARGET_PLAYER_NAME)) {
            String playerNameKey = firstPresent(parameters, "player_name");
            if (playerNameKey != null && parameters.contains(playerNameKey, 8)) {
                String playerName = parameters.getString(playerNameKey).trim();
                if (!playerName.isEmpty() && !playerName.matches("[A-Za-z0-9_]{1,16}")) {
                    error(issues, "parameter.player_name", path + "." + playerNameKey, "Player names must contain 1-16 letters, digits, or underscores");
                }
            }
        }

        validateStringChoiceIfPresent(parameters, List.of("Target", "target"), Set.of("owner", "selection", "actor", "subject", "attacker"), path, issues);
        if (type.equals(UniversalLawIds.SPACE_TELEPORT_OWNER)) {
            validateStringChoiceIfPresent(
                parameters, List.of("Destination", "destination"), Set.of("anchor", "spawn", "world_spawn", "event_position"), path, issues
            );
            String safeKey = firstPresent(parameters, "Safe", "safe");
            if (safeKey != null && !parameters.contains(safeKey, 1)) {
                error(issues, "parameter.type", path + "." + safeKey, safeKey + " must be a boolean");
            }
        }

        if (type.equals(UniversalLawIds.REALITY_EFFECT)) {
            validateStringChoiceIfPresent(parameters, List.of("Effect", "effect"), Set.of("regeneration", "resistance", "speed", "absorption"), path, issues);
        }

        if (type.equals(UniversalLawIds.MIND_MESSAGE)) {
            validateStringChoiceIfPresent(parameters, List.of("Display", "display"), Set.of("actionbar", "chat", "title"), path, issues);
        }

        String messageKey = firstPresent(parameters, "Message", "message");
        if (type.equals(UniversalLawIds.MIND_MESSAGE) && messageKey != null) {
            if (!parameters.contains(messageKey, 8)) {
                error(issues, "parameter.type", path + "." + messageKey, messageKey + " must be text");
            } else if (parameters.getString(messageKey).length() > 256) {
                error(issues, "parameter.message_length", path + "." + messageKey, "Messages are limited to 256 characters");
            }
        }
    }

    private static void validateExceptionPolicy(LawExceptionPolicy policy, List<LawValidationIssue> issues, Set<UUID> matcherIds) {
        if (policy == null) {
            error(issues, "exceptions.missing", "exceptions", "Exception policy is missing");
        } else {
            if (policy.exactMatchers().size() > 64) {
                error(issues, "exceptions.limit", "exceptions.exactMatchers", "A law may contain at most 64 exact matchers");
            }

            Set<String> clauses = new HashSet<>();

            for (int index = 0; index < policy.exactMatchers().size(); index++) {
                LawEntityMatcher matcher = policy.exactMatchers().get(index);
                String path = "exceptions.exactMatchers[" + index + "]";
                validateMatcher(matcher, path, matcherIds, issues);
                String clause = matcher.type().serializedName() + "\u0000" + matcher.value();
                if (!clauses.add(clause)) {
                    error(issues, "matcher.duplicate", path, "The same exact matcher appears more than once");
                }
            }
        }
    }

    private static void validateMatcher(LawEntityMatcher matcher, String path, Set<UUID> ids, List<LawValidationIssue> issues) {
        if (matcher == null) {
            error(issues, "matcher.missing", path, "Matcher is missing");
        } else {
            validateStableId(matcher.matcherId(), ids, "matcher.id", path + ".matcherId", "Matcher", issues);
            if (matcher.type() == LawEntityMatcherType.UNKNOWN) {
                error(issues, "matcher.type", path + ".type", "Matcher type is unknown");
            } else {
                String value = matcher.value();
                if (matcher.type() == LawEntityMatcherType.OWNER) {
                    if (!value.isEmpty()) {
                        error(issues, "matcher.owner_value", path + ".value", "Owner matcher does not accept a value");
                    }
                } else if (value.isEmpty()) {
                    error(issues, "matcher.value", path + ".value", "Matcher value is required");
                } else {
                    if (value.length() > 256) {
                        error(issues, "matcher.value_length", path + ".value", "Matcher value exceeds 256 characters");
                    }

                    if (matcher.type() == LawEntityMatcherType.PLAYER_UUID || matcher.type() == LawEntityMatcherType.ENTITY_UUID) {
                        try {
                            UUID.fromString(value);
                        } catch (IllegalArgumentException ignored) {
                            error(issues, "matcher.uuid", path + ".value", "Matcher requires a valid UUID");
                        }
                    }

                    if (matcher.type() == LawEntityMatcherType.ENTITY_TYPE && ResourceLocation.tryParse(value) == null) {
                        error(issues, "matcher.resource", path + ".value", "Matcher requires a valid namespaced resource ID");
                    }

                    if (matcher.type() == LawEntityMatcherType.PLAYER_NAME && !value.matches("[A-Za-z0-9_]{1,16}")) {
                        error(issues, "matcher.player_name", path + ".value", "Player names must contain 1-16 letters, digits, or underscores");
                    }
                }
            }
        }
    }

    private static void validateDescriptorParameters(
        LawNodeDescriptor descriptor, CompoundTag parameters, String path, List<LawValidationIssue> issues, Set<UUID> matcherIds
    ) {
        for (LawParameterSpec spec : descriptor.parameters()) {
            if (!parameters.contains(spec.key())) {
                if (spec.required()) {
                    error(issues, "parameter.required", path + "." + spec.key(), spec.key() + " is required for " + descriptor.id());
                }
            } else {
                switch (spec.type()) {
                    case BOOLEAN:
                        if (!parameters.contains(spec.key(), 1)) {
                            error(issues, "parameter.type", path + "." + spec.key(), spec.key() + " must be a boolean");
                        }
                        break;
                    case INTEGER:
                    case DECIMAL:
                        if (!parameters.contains(spec.key(), 99)) {
                            error(issues, "parameter.type", path + "." + spec.key(), spec.key() + " must be numeric");
                        } else {
                            double value = parameters.getDouble(spec.key());
                            if (!Double.isFinite(value) || value < spec.minimum() || value > spec.maximum()) {
                                error(
                                    issues,
                                    "parameter.range",
                                    path + "." + spec.key(),
                                    spec.key() + " must be between " + spec.minimum() + " and " + spec.maximum()
                                );
                            }
                        }
                        break;
                    case TEXT:
                    case UUID:
                    case RESOURCE_LOCATION:
                    case CHOICE:
                        validateDescriptorText(spec, parameters, path, issues);
                        break;
                    case MATCHER:
                        if (!parameters.contains(spec.key(), 10)) {
                            error(issues, "parameter.type", path + "." + spec.key(), spec.key() + " must be an exact matcher compound");
                        } else {
                            CompoundTag matcherTag = parameters.getCompound(spec.key());
                            if (!matcherTag.hasUUID("MatcherId")) {
                                error(issues, "matcher.id", path + "." + spec.key() + ".matcherId", "Matcher ID is required");
                            }

                            LawEntityMatcher matcher = LawEntityMatcher.fromTag(matcherTag);
                            validateMatcher(matcher, path + "." + spec.key(), matcherIds, issues);
                        }
                }
            }
        }
    }

    private static void validateDescriptorText(LawParameterSpec spec, CompoundTag parameters, String path, List<LawValidationIssue> issues) {
        if (!parameters.contains(spec.key(), 8)) {
            error(issues, "parameter.type", path + "." + spec.key(), spec.key() + " must be text");
        } else {
            String value = parameters.getString(spec.key()).trim();
            if (spec.required() && value.isEmpty()) {
                error(issues, "parameter.empty", path + "." + spec.key(), spec.key() + " cannot be empty");
            }

            if (spec.maxLength() > 0 && value.length() > spec.maxLength()) {
                error(issues, "parameter.length", path + "." + spec.key(), spec.key() + " exceeds " + spec.maxLength() + " characters");
            }

            if (spec.type() == LawParameterType.UUID && !value.isEmpty()) {
                try {
                    UUID.fromString(value);
                } catch (IllegalArgumentException ignored) {
                    error(issues, "parameter.uuid", path + "." + spec.key(), spec.key() + " must be a valid UUID");
                }
            }

            if (spec.type() == LawParameterType.RESOURCE_LOCATION && !value.isEmpty() && ResourceLocation.tryParse(value) == null) {
                error(issues, "parameter.resource", path + "." + spec.key(), spec.key() + " must be a namespaced resource ID");
            }

            if (spec.type() == LawParameterType.CHOICE && !value.isEmpty() && !spec.choices().contains(value)) {
                error(issues, "parameter.choice", path + "." + spec.key(), spec.key() + " has unsupported value: " + value);
            }
        }
    }

    private static void validateStableId(UUID id, Set<UUID> seen, String code, String path, String label, List<LawValidationIssue> issues) {
        if (id != null && !id.equals(UniversalLaw.NIL_UUID)) {
            if (!seen.add(id)) {
                error(issues, code + ".duplicate", path, "Duplicate " + label.toLowerCase() + " ID: " + id);
            }
        } else {
            error(issues, code, path, label + " ID cannot be the nil UUID");
        }
    }

    private static void validateStringChoiceIfPresent(
        CompoundTag parameters, List<String> keys, Set<String> allowed, String path, List<LawValidationIssue> issues
    ) {
        String key = firstPresent(parameters, keys.toArray(String[]::new));
        if (key != null) {
            if (!parameters.contains(key, 8)) {
                error(issues, "parameter.type", path + "." + key, key + " must be text");
            } else {
                String value = parameters.getString(key);
                if (!allowed.contains(value)) {
                    error(issues, "parameter.choice", path + "." + key, key + " has unsupported value: " + value);
                }
            }
        }
    }

    private static void validateParameterEnvelope(CompoundTag parameters, String path, List<LawValidationIssue> issues) {
        if (parameters.getAllKeys().size() > 24) {
            error(issues, "parameters.keys", path, "Parameter block contains more than 24 fields");
        }

        if (parameters.toString().length() > 8192) {
            error(issues, "parameters.size", path, "Parameter data exceeds the 8 KiB safety limit");
        }
    }

    private static void validateRangeIfPresent(
        CompoundTag parameters, List<String> keys, double minimum, double maximum, String path, List<LawValidationIssue> issues
    ) {
        String key = firstPresent(parameters, keys.toArray(String[]::new));
        if (key != null) {
            if (!parameters.contains(key, 99)) {
                error(issues, "parameter.type", path + "." + key, key + " must be numeric");
            } else {
                double value = parameters.getDouble(key);
                if (!Double.isFinite(value) || value < minimum || value > maximum) {
                    error(issues, "parameter.range", path + "." + key, key + " must be between " + minimum + " and " + maximum);
                }
            }
        }
    }

    private static String firstPresent(CompoundTag parameters, String... keys) {
        for (String key : keys) {
            if (parameters.contains(key)) {
                return key;
            }
        }

        return null;
    }

    private static void bounded(List<LawValidationIssue> issues, String code, String path, int value, int minimum, int maximum, String label) {
        if (value < minimum || value > maximum) {
            error(issues, code, path, label + " must be between " + minimum + " and " + maximum);
        }
    }

    private static void error(List<LawValidationIssue> issues, String code, String path, String message) {
        issues.add(new LawValidationIssue(LawValidationIssue.Severity.ERROR, code, path, message));
    }

    private static void warning(List<LawValidationIssue> issues, String code, String path, String message) {
        issues.add(new LawValidationIssue(LawValidationIssue.Severity.WARNING, code, path, message));
    }

    private static final class Counters {
        private int nodes;
        private int actions;
        private int cost;
        private final Set<UUID> nodeIds = new HashSet<>();
        private final Set<UUID> branchIds = new HashSet<>();
        private final Set<UUID> matcherIds = new HashSet<>();
    }
}
