package net.efkrdnz.minefinitygauntlet.law.model;

import java.util.Set;
import net.minecraft.resources.ResourceLocation;

public final class UniversalLawIds {
    public static final String NAMESPACE = "minefinity_gauntlet";
    public static final ResourceLocation MANUAL = id("manual");
    public static final ResourceLocation INTERVAL = id("interval");
    public static final ResourceLocation PLAYER_HURT = id("player_hurt");
    public static final ResourceLocation PLAYER_DEALS_DAMAGE = id("player_deals_damage");
    public static final ResourceLocation ENTITY_KILLED = id("entity_killed");
    public static final ResourceLocation BLOCK_BREAK = id("block_break");
    public static final ResourceLocation BLOCK_PLACE = id("block_place");
    public static final ResourceLocation DIMENSION_CHANGE = id("dimension_change");
    public static final ResourceLocation ENTITY_SPAWN = id("entity_spawn");
    public static final ResourceLocation ENTITY_DEATH = id("entity_death");
    public static final ResourceLocation GAUNTLET_USE = id("gauntlet_use");
    public static final ResourceLocation WHILE_ENABLED = id("while_enabled");
    public static final ResourceLocation TARGET_SELF = id("target_self");
    public static final ResourceLocation TARGET_ACTOR = id("target_actor");
    public static final ResourceLocation TARGET_SUBJECT = id("target_subject");
    public static final ResourceLocation TARGET_ATTACKER = id("target_attacker");
    public static final ResourceLocation TARGET_NEAREST_HOSTILE = id("target_nearest_hostile");
    public static final ResourceLocation TARGET_ALL_HOSTILES = id("target_all_hostiles");
    public static final ResourceLocation TARGET_ENTITY_TYPE = id("target_entity_type");
    public static final ResourceLocation TARGET_ENTITY_UUID = id("target_entity_uuid");
    public static final ResourceLocation TARGET_PLAYER_NAME = id("target_player_name");
    public static final ResourceLocation TARGET_PLAYER_UUID = id("target_player_uuid");
    public static final ResourceLocation TARGET_MATCHER = id("target_matcher");
    public static final ResourceLocation TARGET_ADD = id("target_add");
    public static final ResourceLocation TARGET_EXCEPT = id("target_except");
    public static final ResourceLocation FILTER_MATCHER = id("filter_matcher");
    public static final ResourceLocation CONDITION_HEALTH_BELOW = id("condition_health_below");
    public static final ResourceLocation CONDITION_TARGET_HOSTILE = id("condition_target_hostile");
    public static final ResourceLocation CONDITION_CHANCE = id("condition_chance");
    public static final ResourceLocation CONDITION_SNEAKING = id("condition_sneaking");
    public static final ResourceLocation CONDITION_NIGHT = id("condition_night");
    public static final ResourceLocation FLOW_WAIT = id("flow_wait");
    public static final ResourceLocation SPACE_TELEPORT_OWNER = id("space_teleport_owner");
    public static final ResourceLocation SPACE_TELEPORT_COORDINATES = id("space_teleport_coordinates");
    public static final ResourceLocation SPACE_PULL = id("space_pull");
    public static final ResourceLocation POWER_DAMAGE = id("power_damage");
    public static final ResourceLocation POWER_KNOCKBACK = id("power_knockback");
    public static final ResourceLocation POWER_EMPOWER = id("power_empower");
    public static final ResourceLocation REALITY_HEAL = id("reality_heal");
    public static final ResourceLocation REALITY_EFFECT = id("reality_effect");
    public static final ResourceLocation REALITY_ERASE_ENTITY = id("reality_erase_entity");
    public static final ResourceLocation TIME_SLOW = id("time_slow");
    public static final ResourceLocation TIME_DELAY = id("time_delay");
    public static final ResourceLocation TIME_ACCELERATE = id("time_accelerate");
    public static final ResourceLocation SOUL_BARRIER = id("soul_barrier");
    public static final ResourceLocation SOUL_LIFE_TRANSFER = id("soul_life_transfer");
    public static final ResourceLocation SOUL_CLEANSE = id("soul_cleanse");
    public static final ResourceLocation MIND_MESSAGE = id("mind_message");
    public static final ResourceLocation MIND_GLOW = id("mind_glow");
    public static final ResourceLocation MIND_CLEAR_AGGRO = id("mind_clear_aggro");
    public static final ResourceLocation MIND_SCRAMBLE = id("mind_scramble");
    public static final ResourceLocation POWER_EXPLOSION = id("power_explosion");
    public static final ResourceLocation REALITY_DESTROY_BLOCKS = id("reality_destroy_blocks");
    public static final ResourceLocation REALITY_REPLACE_BLOCKS = id("reality_replace_blocks");
    public static final ResourceLocation TIME_ERASE_ENTITY = id("time_erase_entity");
    public static final ResourceLocation TIME_ERASE_TIMELINE = id("time_erase_timeline");
    public static final ResourceLocation LAW_RULE_GRAVITY = id("law_rule_gravity");
    public static final ResourceLocation LAW_RULE_COLLISION = id("law_rule_collision");
    public static final ResourceLocation LAW_RULE_FALL_DAMAGE = id("law_rule_fall_damage");
    public static final ResourceLocation LAW_RULE_FLUID_FLOW = id("law_rule_fluid_flow");
    public static final ResourceLocation LAW_RULE_FIRE_SPREAD = id("law_rule_fire_spread");
    public static final ResourceLocation LAW_RULE_REDSTONE = id("law_rule_redstone");
    public static final ResourceLocation LAW_RULE_ENTITY_AI = id("law_rule_entity_ai");
    public static final ResourceLocation LAW_RULE_MOB_GRIEFING = id("law_rule_mob_griefing");
    public static final ResourceLocation LAW_RULE_EXPLOSION_BLOCKS = id("law_rule_explosion_blocks");
    public static final ResourceLocation LAW_RULE_EXPLOSION_ENTITIES = id("law_rule_explosion_entities");
    public static final ResourceLocation INVALID_TRIGGER = id("invalid_trigger");
    public static final ResourceLocation INVALID_NODE = id("invalid_node");
    public static final Set<ResourceLocation> TRIGGERS = Set.of(
        MANUAL,
        INTERVAL,
        PLAYER_HURT,
        PLAYER_DEALS_DAMAGE,
        ENTITY_KILLED,
        BLOCK_BREAK,
        BLOCK_PLACE,
        DIMENSION_CHANGE,
        ENTITY_SPAWN,
        ENTITY_DEATH,
        GAUNTLET_USE,
        WHILE_ENABLED
    );
    public static final Set<ResourceLocation> TARGETS = Set.of(
        TARGET_SELF,
        TARGET_ACTOR,
        TARGET_SUBJECT,
        TARGET_ATTACKER,
        TARGET_NEAREST_HOSTILE,
        TARGET_ALL_HOSTILES,
        TARGET_ENTITY_TYPE,
        TARGET_ENTITY_UUID,
        TARGET_PLAYER_NAME,
        TARGET_PLAYER_UUID,
        TARGET_MATCHER
    );
    public static final Set<ResourceLocation> TARGET_MODIFIERS = Set.of(TARGET_ADD, TARGET_EXCEPT, FILTER_MATCHER);
    public static final Set<ResourceLocation> DESTRUCTIVE_ACTIONS = Set.of(
        POWER_EXPLOSION, REALITY_DESTROY_BLOCKS, REALITY_REPLACE_BLOCKS, REALITY_ERASE_ENTITY, TIME_ERASE_ENTITY, TIME_ERASE_TIMELINE
    );
    public static final Set<ResourceLocation> WORLD_RULES = Set.of(
        LAW_RULE_GRAVITY,
        LAW_RULE_COLLISION,
        LAW_RULE_FALL_DAMAGE,
        LAW_RULE_FLUID_FLOW,
        LAW_RULE_FIRE_SPREAD,
        LAW_RULE_REDSTONE,
        LAW_RULE_ENTITY_AI,
        LAW_RULE_MOB_GRIEFING,
        LAW_RULE_EXPLOSION_BLOCKS,
        LAW_RULE_EXPLOSION_ENTITIES
    );
    public static final Set<ResourceLocation> NODES = Set.of(
        TARGET_SELF,
        TARGET_ACTOR,
        TARGET_SUBJECT,
        TARGET_ATTACKER,
        TARGET_NEAREST_HOSTILE,
        TARGET_ALL_HOSTILES,
        CONDITION_HEALTH_BELOW,
        CONDITION_TARGET_HOSTILE,
        CONDITION_CHANCE,
        CONDITION_SNEAKING,
        CONDITION_NIGHT,
        FLOW_WAIT,
        SPACE_TELEPORT_OWNER,
        SPACE_PULL,
        SPACE_TELEPORT_COORDINATES,
        POWER_DAMAGE,
        POWER_KNOCKBACK,
        POWER_EMPOWER,
        REALITY_HEAL,
        REALITY_EFFECT,
        REALITY_ERASE_ENTITY,
        TIME_SLOW,
        TIME_DELAY,
        TIME_ACCELERATE,
        SOUL_BARRIER,
        SOUL_LIFE_TRANSFER,
        SOUL_CLEANSE,
        MIND_MESSAGE,
        MIND_GLOW,
        MIND_CLEAR_AGGRO,
        MIND_SCRAMBLE,
        TARGET_ENTITY_TYPE,
        TARGET_ENTITY_UUID,
        TARGET_PLAYER_NAME,
        TARGET_PLAYER_UUID,
        TARGET_MATCHER,
        TARGET_ADD,
        TARGET_EXCEPT,
        FILTER_MATCHER,
        POWER_EXPLOSION,
        REALITY_DESTROY_BLOCKS,
        REALITY_REPLACE_BLOCKS,
        TIME_ERASE_ENTITY,
        TIME_ERASE_TIMELINE,
        LAW_RULE_GRAVITY,
        LAW_RULE_COLLISION,
        LAW_RULE_FALL_DAMAGE,
        LAW_RULE_FLUID_FLOW,
        LAW_RULE_FIRE_SPREAD,
        LAW_RULE_REDSTONE,
        LAW_RULE_ENTITY_AI,
        LAW_RULE_MOB_GRIEFING,
        LAW_RULE_EXPLOSION_BLOCKS,
        LAW_RULE_EXPLOSION_ENTITIES
    );
    public static final Set<ResourceLocation> ACTIONS = Set.of(
        SPACE_TELEPORT_OWNER,
        SPACE_TELEPORT_COORDINATES,
        SPACE_PULL,
        POWER_DAMAGE,
        POWER_KNOCKBACK,
        POWER_EMPOWER,
        REALITY_HEAL,
        REALITY_EFFECT,
        REALITY_ERASE_ENTITY,
        TIME_SLOW,
        TIME_DELAY,
        TIME_ACCELERATE,
        SOUL_BARRIER,
        SOUL_LIFE_TRANSFER,
        SOUL_CLEANSE,
        MIND_MESSAGE,
        MIND_GLOW,
        MIND_CLEAR_AGGRO,
        MIND_SCRAMBLE,
        POWER_EXPLOSION,
        REALITY_DESTROY_BLOCKS,
        REALITY_REPLACE_BLOCKS,
        TIME_ERASE_ENTITY,
        TIME_ERASE_TIMELINE,
        LAW_RULE_GRAVITY,
        LAW_RULE_COLLISION,
        LAW_RULE_FALL_DAMAGE,
        LAW_RULE_FLUID_FLOW,
        LAW_RULE_FIRE_SPREAD,
        LAW_RULE_REDSTONE,
        LAW_RULE_ENTITY_AI,
        LAW_RULE_MOB_GRIEFING,
        LAW_RULE_EXPLOSION_BLOCKS,
        LAW_RULE_EXPLOSION_ENTITIES
    );

    private UniversalLawIds() {
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", path);
    }

    public static boolean isKnownTrigger(ResourceLocation id) {
        return TRIGGERS.contains(id);
    }

    public static boolean isKnownNode(ResourceLocation id) {
        return NODES.contains(id);
    }

    public static boolean isAction(ResourceLocation id) {
        return ACTIONS.contains(id);
    }

    public static boolean isTarget(ResourceLocation id) {
        return TARGETS.contains(id);
    }

    public static boolean isTargetModifier(ResourceLocation id) {
        return TARGET_MODIFIERS.contains(id);
    }

    public static boolean isDestructiveAction(ResourceLocation id) {
        return DESTRUCTIVE_ACTIONS.contains(id);
    }

    public static boolean isWorldRule(ResourceLocation id) {
        return WORLD_RULES.contains(id);
    }
}
