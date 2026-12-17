package net.efkrdnz.minefinitygauntlet.law.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

public final class UniversalLawNodeCatalog {
    private static final Map<ResourceLocation, LawNodeDescriptor> DESCRIPTORS = create();

    private UniversalLawNodeCatalog() {
    }

    public static Optional<LawNodeDescriptor> descriptor(ResourceLocation id) {
        return Optional.ofNullable(DESCRIPTORS.get(id));
    }

    public static Map<ResourceLocation, LawNodeDescriptor> all() {
        return DESCRIPTORS;
    }

    public static boolean isCondition(ResourceLocation id) {
        return descriptor(id).map(value -> value.role() == LawNodeRole.CONDITION).orElse(false);
    }

    private static Map<ResourceLocation, LawNodeDescriptor> create() {
        LinkedHashMap<ResourceLocation, LawNodeDescriptor> descriptors = new LinkedHashMap<>();

        for (ResourceLocation id : UniversalLawIds.TRIGGERS) {
            put(descriptors, id, LawNodeRole.TRIGGER, LawBranchPolicy.NONE);
        }

        for (ResourceLocation id : UniversalLawIds.TARGETS) {
            put(descriptors, id, LawNodeRole.TARGET_SELECTOR, LawBranchPolicy.SEQUENCE);
        }

        for (ResourceLocation id : UniversalLawIds.TARGET_MODIFIERS) {
            put(descriptors, id, LawNodeRole.TARGET_MODIFIER, LawBranchPolicy.SEQUENCE);
        }

        put(descriptors, UniversalLawIds.CONDITION_HEALTH_BELOW, LawNodeRole.CONDITION, LawBranchPolicy.CONDITIONAL);
        put(descriptors, UniversalLawIds.CONDITION_TARGET_HOSTILE, LawNodeRole.CONDITION, LawBranchPolicy.CONDITIONAL);
        put(descriptors, UniversalLawIds.CONDITION_CHANCE, LawNodeRole.CONDITION, LawBranchPolicy.CONDITIONAL);
        put(descriptors, UniversalLawIds.CONDITION_SNEAKING, LawNodeRole.CONDITION, LawBranchPolicy.CONDITIONAL);
        put(descriptors, UniversalLawIds.CONDITION_NIGHT, LawNodeRole.CONDITION, LawBranchPolicy.CONDITIONAL);
        put(descriptors, UniversalLawIds.FLOW_WAIT, LawNodeRole.FLOW, LawBranchPolicy.DELAYED);

        for (ResourceLocation id : UniversalLawIds.ACTIONS) {
            LawNodeRole role = UniversalLawIds.isWorldRule(id) ? LawNodeRole.WORLD_RULE : LawNodeRole.ACTION;
            LawBranchPolicy policy = id.equals(UniversalLawIds.TIME_DELAY) ? LawBranchPolicy.DELAYED : LawBranchPolicy.SEQUENCE;
            put(descriptors, id, role, policy);
        }

        override(descriptors, UniversalLawIds.TARGET_ENTITY_TYPE, List.of(LawParameterSpec.resource("entity_type", true)));
        override(descriptors, UniversalLawIds.TARGET_ENTITY_UUID, List.of(LawParameterSpec.uuid("entity_uuid", true)));
        override(descriptors, UniversalLawIds.TARGET_PLAYER_NAME, List.of(LawParameterSpec.text("player_name", true, 16)));
        override(descriptors, UniversalLawIds.TARGET_PLAYER_UUID, List.of(LawParameterSpec.uuid("player_uuid", true)));
        override(descriptors, UniversalLawIds.TARGET_MATCHER, List.of(LawParameterSpec.matcher("matcher", true)));
        override(descriptors, UniversalLawIds.TARGET_ADD, List.of(LawParameterSpec.matcher("matcher", true)));
        override(descriptors, UniversalLawIds.TARGET_EXCEPT, List.of(LawParameterSpec.matcher("matcher", true)));
        override(descriptors, UniversalLawIds.FILTER_MATCHER, List.of(LawParameterSpec.matcher("matcher", true)));
        override(
            descriptors,
            UniversalLawIds.SPACE_TELEPORT_COORDINATES,
            List.of(
                LawParameterSpec.choice("target", false, "selection", "owner", "actor", "subject", "attacker"),
                LawParameterSpec.choice("coordinate_mode", true, "relative", "absolute"),
                LawParameterSpec.decimal("x", true, -3.0E7, 3.0E7),
                LawParameterSpec.decimal("y", true, -4096.0, 4096.0),
                LawParameterSpec.decimal("z", true, -3.0E7, 3.0E7),
                LawParameterSpec.bool("safe", false),
                LawParameterSpec.bool("include_players", false)
            )
        );
        override(
            descriptors,
            UniversalLawIds.POWER_EMPOWER,
            List.of(
                LawParameterSpec.choice("target", false, "selection", "owner", "actor", "subject"),
                LawParameterSpec.integer("duration_ticks", false, 20, 1200),
                LawParameterSpec.integer("amplifier", false, 0, 4)
            )
        );
        override(
            descriptors,
            UniversalLawIds.REALITY_ERASE_ENTITY,
            List.of(
                LawParameterSpec.choice("target", false, "selection", "owner", "actor", "subject", "attacker"), LawParameterSpec.bool("include_players", false)
            )
        );
        override(
            descriptors,
            UniversalLawIds.TIME_ACCELERATE,
            List.of(
                LawParameterSpec.choice("target", false, "selection", "owner", "actor", "subject"),
                LawParameterSpec.integer("duration_ticks", false, 20, 1200),
                LawParameterSpec.integer("amplifier", false, 0, 4)
            )
        );
        override(
            descriptors,
            UniversalLawIds.SOUL_CLEANSE,
            List.of(LawParameterSpec.choice("target", false, "selection", "owner", "actor", "subject"), LawParameterSpec.bool("extinguish", false))
        );
        override(
            descriptors,
            UniversalLawIds.MIND_SCRAMBLE,
            List.of(
                LawParameterSpec.choice("target", false, "selection", "actor", "subject", "attacker"),
                LawParameterSpec.integer("duration_ticks", false, 20, 1200),
                LawParameterSpec.integer("amplifier", false, 0, 4)
            )
        );
        override(
            descriptors,
            UniversalLawIds.POWER_EXPLOSION,
            List.of(
                LawParameterSpec.choice("target", false, "selection", "owner", "actor", "subject", "attacker"),
                LawParameterSpec.decimal("strength", false, 0.0, 256.0),
                LawParameterSpec.bool("fire", false),
                LawParameterSpec.choice("block_mode", false, "none", "break", "destroy", "erase", "mob", "tnt", "trigger"),
                LawParameterSpec.decimal("entity_damage_scale", false, 0.0, 1024.0),
                LawParameterSpec.decimal("knockback_scale", false, 0.0, 1024.0),
                LawParameterSpec.bool("include_players", false)
            )
        );
        List<LawParameterSpec> destroy = List.of(
            LawParameterSpec.choice("center", false, "event", "owner", "selection"),
            LawParameterSpec.choice("shape", false, "sphere", "box", "cylinder", "line", "connected"),
            LawParameterSpec.decimal("radius", false, 0.0, 512.0),
            LawParameterSpec.integer("size_x", false, 1, 1024),
            LawParameterSpec.integer("size_y", false, 1, 1024),
            LawParameterSpec.integer("size_z", false, 1, 1024),
            LawParameterSpec.integer("max_blocks", false, 1, 1000000),
            LawParameterSpec.text("block_filter", false, 256),
            LawParameterSpec.bool("drops", false),
            LawParameterSpec.bool("include_block_entities", false)
        );
        override(descriptors, UniversalLawIds.REALITY_DESTROY_BLOCKS, destroy);
        ArrayList<LawParameterSpec> replace = new ArrayList<>(destroy);
        replace.add(LawParameterSpec.resource("replacement", true));
        replace.add(LawParameterSpec.bool("update_neighbors", false));
        override(descriptors, UniversalLawIds.REALITY_REPLACE_BLOCKS, List.copyOf(replace));
        List<LawParameterSpec> erase = List.of(
            LawParameterSpec.choice("target", false, "selection", "owner", "actor", "subject", "attacker"),
            LawParameterSpec.choice("mode", false, "discard", "kill", "timeline"),
            LawParameterSpec.bool("include_players", false),
            LawParameterSpec.bool("suppress_drops", false),
            LawParameterSpec.bool("persistent", false)
        );
        override(descriptors, UniversalLawIds.TIME_ERASE_ENTITY, erase);
        override(descriptors, UniversalLawIds.TIME_ERASE_TIMELINE, erase);
        override(
            descriptors,
            UniversalLawIds.LAW_RULE_GRAVITY,
            List.of(LawParameterSpec.decimal("multiplier", true, -64.0, 64.0), LawParameterSpec.matcher("matcher", false))
        );

        for (ResourceLocation id : UniversalLawIds.WORLD_RULES) {
            if (!id.equals(UniversalLawIds.LAW_RULE_GRAVITY)) {
                List<LawParameterSpec> parameters = !id.equals(UniversalLawIds.LAW_RULE_COLLISION)
                        && !id.equals(UniversalLawIds.LAW_RULE_FALL_DAMAGE)
                        && !id.equals(UniversalLawIds.LAW_RULE_ENTITY_AI)
                        && !id.equals(UniversalLawIds.LAW_RULE_MOB_GRIEFING)
                        && !id.equals(UniversalLawIds.LAW_RULE_EXPLOSION_ENTITIES)
                    ? List.of(LawParameterSpec.bool("enabled", true))
                    : List.of(LawParameterSpec.bool("enabled", true), LawParameterSpec.matcher("matcher", false));
                override(descriptors, id, parameters);
            }
        }

        return Collections.unmodifiableMap(descriptors);
    }

    private static void put(Map<ResourceLocation, LawNodeDescriptor> descriptors, ResourceLocation id, LawNodeRole role, LawBranchPolicy branchPolicy) {
        descriptors.put(id, new LawNodeDescriptor(id, role, branchPolicy, List.of()));
    }

    private static void override(Map<ResourceLocation, LawNodeDescriptor> descriptors, ResourceLocation id, List<LawParameterSpec> parameters) {
        LawNodeDescriptor current = descriptors.get(id);
        if (current == null) {
            throw new IllegalStateException("No base descriptor for " + id);
        }

        descriptors.put(id, new LawNodeDescriptor(id, current.role(), current.branchPolicy(), parameters));
    }
}
