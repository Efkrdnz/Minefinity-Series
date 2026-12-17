package net.efkrdnz.minefinitygauntlet.ability;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Map.Entry;

public final class StoneAbilityCatalog {
    private static final List<StoneAbility> ALL;
    private static final Map<StoneAbilityCatalog.AbilityId, StoneAbility> BY_ID;
    private static final Map<String, StoneAbility> BY_KEY;
    private static final Map<StoneType, List<StoneAbility>> BY_STONE;

    private StoneAbilityCatalog() {
    }

    private static StoneAbility a(StoneType stone, int powerId, String key, String name, String description, AbilityControl control, String controlHint) {
        return new StoneAbility(stone, powerId, key, name, description, control, controlHint);
    }

    private static void validateIncreasingIds(StoneType stone, List<StoneAbility> abilities) {
        int previous = 0;

        for (StoneAbility ability : abilities) {
            if (ability.powerId() <= previous) {
                throw new IllegalStateException("Non-increasing " + stone + " power ID " + ability.powerId());
            }

            previous = ability.powerId();
        }
    }

    public static List<StoneAbility> all() {
        return ALL;
    }

    public static List<StoneAbility> abilitiesFor(StoneType stone) {
        return stone == null ? List.of() : BY_STONE.getOrDefault(stone, List.of());
    }

    public static List<StoneAbility> abilitiesFor(int stoneId) {
        return StoneType.byId(stoneId).map(StoneAbilityCatalog::abilitiesFor).orElseGet(List::of);
    }

    public static Optional<StoneAbility> find(StoneType stone, int powerId) {
        return stone != null && powerId > 0 ? Optional.ofNullable(BY_ID.get(new StoneAbilityCatalog.AbilityId(stone, powerId))) : Optional.empty();
    }

    public static Optional<StoneAbility> find(int stoneId, int powerId) {
        return StoneType.byId(stoneId).flatMap(stone -> find(stone, powerId));
    }

    public static Optional<StoneAbility> find(String catalogKey) {
        return catalogKey == null ? Optional.empty() : Optional.ofNullable(BY_KEY.get(catalogKey.toLowerCase(Locale.ROOT)));
    }

    public static StoneAbility require(StoneType stone, int powerId) {
        return find(stone, powerId).orElseThrow(() -> new IllegalArgumentException("Unknown ability " + stone + "/" + powerId));
    }

    public static StoneAbility require(int stoneId, int powerId) {
        return find(stoneId, powerId).orElseThrow(() -> new IllegalArgumentException("Unknown ability " + stoneId + "/" + powerId));
    }

    public static int maxPowerId(StoneType stone) {
        List<StoneAbility> abilities = abilitiesFor(stone);
        return abilities.isEmpty() ? 0 : abilities.getLast().powerId();
    }

    public static String nameOrUnknown(int stoneId, int powerId) {
        return find(stoneId, powerId).map(StoneAbility::name).orElse("Unknown Power");
    }

    static {
        List<StoneAbility> abilities = List.of(
            a(
                StoneType.SPACE,
                1,
                "warp",
                "Warp",
                "Raytrace up to 50 blocks through your crosshair and relocate to the nearest safe landing point, preserving a short slow-fall grace period.",
                AbilityControl.TAP_USE,
                "Tap while looking at the destination."
            ),
            a(
                StoneType.SPACE,
                2,
                "anchor_set",
                "Anchor Set",
                "Store your exact current position as the gauntlet's active spatial anchor for later portal travel.",
                AbilityControl.TAP_USE,
                "Tap at the position you want to remember."
            ),
            a(
                StoneType.SPACE,
                3,
                "teleport",
                "Teleport",
                "Place a temporary portal on the selected surface; entering it travels to the active spatial anchor.",
                AbilityControl.USE_ON_BLOCK,
                "Use on a solid block to place the anchor portal."
            ),
            a(
                StoneType.SPACE,
                4,
                "detailed_teleport",
                "Detailed Teleport",
                "Open a coordinate interface and create a portal to a validated X, Y, and Z destination.",
                AbilityControl.OPEN_SCREEN,
                "Tap Use, enter coordinates, then confirm the portal."
            ),
            a(
                StoneType.SPACE,
                5,
                "block_telekinesis",
                "Block Telekinesis",
                "Lift a breakable targeted block into a suspended construct, then launch it as a damaging projectile.",
                AbilityControl.CONTEXTUAL,
                "Use on a block to lift it; tap Use again to fire."
            ),
            a(
                StoneType.SPACE,
                6,
                "vacuum_portal",
                "Vacuum Portal",
                "Configure and place a timed portal that pulls matching entities within the chosen radius toward its center.",
                AbilityControl.CONFIGURE,
                "Tap Use, choose an entity filter and radius, then place."
            ),
            a(
                StoneType.SPACE,
                7,
                "singularity",
                "Singularity",
                "Charge an owned gravity well in front of you; released singularities attract, merge, consume eligible matter, and decay over time.",
                AbilityControl.HOLD_USE,
                "Hold to grow the aimed singularity; release to stabilize it."
            ),
            a(
                StoneType.SPACE,
                8,
                "normalize_space_time",
                "Normalize Space/Time",
                "Collapse an owned singularity's mass and unwind nearby spatial or temporal distortion.",
                AbilityControl.HOLD_USE,
                "Hold while aiming at an owned singularity or distortion."
            ),
            a(
                StoneType.SPACE,
                9,
                "waypoint_atlas",
                "Waypoint Atlas",
                "Store eight dimension-aware positions and teleport to the active one only when its chunk and a safe arrival space are loaded.",
                AbilityControl.CONTEXTUAL,
                "Tap Use in air to cycle. Sneak + Use in air saves the next empty slot; Sneak + Use on a block overwrites the active slot; Use on a block teleports. A custom-named offhand item supplies the waypoint name."
            ),
            a(
                StoneType.SPACE,
                10,
                "blink_chain",
                "Blink Chain",
                "Perform up to three six-block blinks at quarter-second intervals, stopping immediately before obstructed or unsafe space.",
                AbilityControl.HOLD_USE,
                "Hold Use in air to blink along your current aim; release to stop the chain."
            ),
            a(
                StoneType.SPACE,
                11,
                "mass_recall",
                "Mass Recall",
                "Immediately recall up to six allied players who are crouching within twenty-four blocks to separate safe spaces near you, costing four hunger.",
                AbilityControl.TAP_USE,
                "Have consenting allies crouch nearby, then tap Use in air."
            ),
            a(
                StoneType.SPACE,
                12,
                "rescue_beacon",
                "Rescue Beacon",
                "Bind one crouching ally within thirty-two blocks, then recall that online, still-consenting ally across dimensions to a safe space near you.",
                AbilityControl.CONTEXTUAL,
                "Sneak + Use while aiming at a crouching ally to bind; tap Use in air later to recall them."
            ),
            a(
                StoneType.SPACE,
                13,
                "spatial_cache",
                "Spatial Cache",
                "Keep up to nine full stacks in private persistent gauntlet storage; withdrawal returns the most recently occupied slot to inventory or drops it safely.",
                AbilityControl.CONTEXTUAL,
                "Hold a stack in your offhand and Sneak + Use to deposit it; tap Use to withdraw one stack."
            ),
            a(
                StoneType.SPACE,
                14,
                "item_vacuum",
                "Item Vacuum",
                "Pull up to sixty-four unreserved or self-owned dropped stacks within twelve blocks into available inventory slots, leaving overflow in place.",
                AbilityControl.TAP_USE,
                "Tap Use to collect nearby drops once."
            ),
            a(
                StoneType.SPACE,
                15,
                "cargo_portal",
                "Cargo Portal",
                "Link a permitted, loaded source container and move its first fitting stack into another permitted loaded container in the same dimension, without chunk loading.",
                AbilityControl.CONFIGURE,
                "Sneak + Use on the source container; Use on a destination container to transfer one stack."
            ),
            a(
                StoneType.SPACE,
                16,
                "remote_hand",
                "Remote Hand",
                "Perform one permission-checked offhand interaction on a visible block face up to twenty-four blocks away.",
                AbilityControl.TAP_USE,
                "Hold the interaction item in your offhand, aim at a distant block, and tap Use."
            ),
            a(
                StoneType.SPACE,
                17,
                "structure_shift",
                "Structure Shift",
                "Move a permission-safe volume of up to 343 blocks and seven per axis exactly one block along the final clicked face; inventories and other block entities are rejected, and the XP cost scales with non-air blocks.",
                AbilityControl.CONFIGURE,
                "Sneak + Use sets corner A, Use sets corner B, then Use a block face to shift once in that face's direction."
            ),
            a(
                StoneType.SPACE,
                18,
                "fall_gate",
                "Fall Gate",
                "Catch yourself or a falling ally after three blocks, move them to safe footing near your aimed exit, cancel fall damage, and launch them along your look direction.",
                AbilityControl.TAP_USE,
                "Use while falling, or aim at a falling allied player who is crouching to consent."
            ),
            a(
                StoneType.SPACE,
                19,
                "spatial_anchor",
                "Spatial Anchor",
                "Create an eight-block-radius ward for thirty seconds that rejects a non-owner teleport when either endpoint lies inside, costing three hunger.",
                AbilityControl.USE_ON_BLOCK,
                "Use on a permitted block to deploy; Sneak + Use on a block to dismiss your active anchor."
            ),
            a(
                StoneType.SPACE,
                20,
                "boundary_ward",
                "Boundary Ward",
                "Watch a twelve-block-radius sphere for sixty seconds and report counts whenever living entities enter or leave, costing two hunger.",
                AbilityControl.USE_ON_BLOCK,
                "Use on a permitted block to center and arm the ward."
            ),
            a(
                StoneType.SPACE,
                21,
                "mob_corral",
                "Mob Corral",
                "Maintain a ten-block-radius corral for forty-five seconds that gently pushes nearby animals back inside without damage, costing three hunger.",
                AbilityControl.USE_ON_BLOCK,
                "Use on a permitted block to center or replace the corral."
            ),
            a(
                StoneType.SPACE,
                22,
                "coordinate_probe",
                "Coordinate Probe",
                "Inspect an aimed point up to sixty-four blocks away for dimension, coordinates, block, light, fluid, and safe footing without loading chunks.",
                AbilityControl.TAP_USE,
                "Aim and tap Use, or Use on a block to probe the adjacent position."
            ),
            a(
                StoneType.SPACE,
                23,
                "void_disposal",
                "Void Disposal",
                "Permanently erase the exact offhand stack only after a matching second activation within five seconds.",
                AbilityControl.CONFIRM,
                "Hold the stack in your offhand, tap Use to arm disposal, then tap again within five seconds."
            ),
            a(
                StoneType.SPACE,
                24,
                "anti_gravity",
                "Anti-Gravity",
                "Toggle a low-gravity drift field that arrests falls and allows look-directed ascent or controlled descent. Soul Creative Flight suppresses this movement without clearing its toggle.",
                AbilityControl.TOGGLE,
                "Tap Use to arm or disarm. Move while looking up or down to change altitude; sneak to descend."
            ),
            a(
                StoneType.POWER,
                1,
                "power_punch",
                "Power Punch",
                "Charge a close-range strike that releases a dense kinetic impact and knocks surviving targets away.",
                AbilityControl.HOLD_USE,
                "Hold to charge, aim at close range, then release."
            ),
            a(
                StoneType.POWER,
                2,
                "power_launch",
                "Power Launch",
                "Propel yourself along the look direction with a controlled burst and a forceful landing shockwave.",
                AbilityControl.TAP_USE,
                "Tap while looking in the launch direction."
            ),
            a(
                StoneType.POWER,
                3,
                "power_beam",
                "Power Beam",
                "Charge a 48-block piercing lance that damages and drives targets back, then detonates against terrain.",
                AbilityControl.HOLD_USE,
                "Hold for at least seven ticks to charge and sustain the beam."
            ),
            a(
                StoneType.POWER,
                4,
                "world_sunder",
                "World Sunder",
                "Irreversibly erase without drops up to 20,000 editable loaded terrain or liquid cells across 150 blocks while obliterating caught entities; repeated casts create concurrent destruction waves.",
                AbilityControl.USE_ON_BLOCK,
                "Use on the intended epicenter."
            ),
            a(
                StoneType.POWER,
                5,
                "vein_burst",
                "Vein Burst",
                "Mine up to thirty-two connected blocks of the same ore within eight blocks, collecting normal drops and spending matching offhand-tool durability plus scaled hunger.",
                AbilityControl.USE_ON_BLOCK,
                "Aim at an ore with a suitable mining tool in your offhand and tap Use."
            ),
            a(
                StoneType.POWER,
                6,
                "quarry_palm",
                "Quarry Palm",
                "Mine a permission-safe three-by-three plane perpendicular to the aimed face, skipping ores, data blocks, very hard blocks, and blocks unsuitable for the offhand tool.",
                AbilityControl.USE_ON_BLOCK,
                "Aim at the plane's center with a suitable tool in your offhand and tap Use."
            ),
            a(
                StoneType.POWER,
                7,
                "siege_drill",
                "Siege Drill",
                "Focus the offhand tool on one permitted block until its hardness-scaled drill meter completes; losing aim, range, block identity, or tool cancels the drill.",
                AbilityControl.HOLD_USE,
                "Hold on one block until the drill ring completes."
            ),
            a(
                StoneType.POWER,
                8,
                "power_forge",
                "Power Forge",
                "Grant Haste II for twenty seconds to yourself and allied players currently within twelve blocks, costing four hunger.",
                AbilityControl.TAP_USE,
                "Tap Use to empower nearby allied miners once."
            ),
            a(
                StoneType.POWER,
                9,
                "tool_overcharge",
                "Tool Overcharge",
                "Grant yourself Haste III for fifteen seconds by consuming three durability from a damageable offhand tool and three hunger.",
                AbilityControl.TAP_USE,
                "Hold a damageable tool in your offhand and tap Use."
            ),
            a(
                StoneType.POWER,
                10,
                "kinetic_battery",
                "Kinetic Battery",
                "While armed, store 65% of damage received and 85% of damage dealt, up to 100% kinetic charge, for compatible Power abilities.",
                AbilityControl.TOGGLE,
                "Tap Use to arm or disarm charge collection."
            ),
            a(
                StoneType.POWER,
                11,
                "impact_guard",
                "Impact Guard",
                "While held, spend kinetic charge when struck to reduce incoming damage by 28-68% and sharply reduce knockback.",
                AbilityControl.HOLD_USE,
                "Hold Use before a hit; release to lower the guard."
            ),
            a(
                StoneType.POWER,
                12,
                "redstone_injector",
                "Redstone Injector",
                "Temporarily inject a data-free block's POWERED or POWER property, then restore its prior state if nobody changed it: strength 15 for one second, or strength 8 for five seconds while sneaking.",
                AbilityControl.CONTEXTUAL,
                "Use on a supported block for the short pulse; Sneak + Use for the longer weaker pulse."
            ),
            a(
                StoneType.POWER,
                13,
                "machine_surge",
                "Machine Surge",
                "Give one loaded furnace, blast furnace, smoker, brewing stand, campfire, or soul campfire one extra server tick per tick for eight seconds, costing four hunger.",
                AbilityControl.USE_ON_BLOCK,
                "Use on a compatible machine to surge it."
            ),
            a(
                StoneType.POWER,
                14,
                "power_beacon",
                "Power Beacon",
                "Create a ten-block-radius beacon for thirty seconds that repeatedly grants Haste I and Strength I to allied players inside, costing five hunger.",
                AbilityControl.USE_ON_BLOCK,
                "Use on a permitted block to deploy or replace your beacon."
            ),
            a(
                StoneType.POWER,
                15,
                "demolition_pattern",
                "Demolition Pattern",
                "Break a fully permission-checked volume of up to 343 blocks and seven per axis, reject unsafe data-bearing blocks, record undo state, and charge scaled hunger.",
                AbilityControl.CONFIGURE,
                "Sneak + Use sets corner A, Use sets corner B, then Use once more on a block to confirm."
            ),
            a(
                StoneType.POWER,
                16,
                "shockwave",
                "Shockwave",
                "Push every non-spectator entity away from you within ten blocks without dealing damage, costing two hunger.",
                AbilityControl.TAP_USE,
                "Tap Use to discharge around yourself."
            ),
            a(
                StoneType.POWER,
                17,
                "momentum_strike",
                "Momentum Strike",
                "Arm your next hit for five seconds; bonus damage and knockback scale with movement speed, fall distance, and up to 20% kinetic charge.",
                AbilityControl.ATTACK,
                "Tap Use to arm, then sprint or descend and strike a living target before the charge expires."
            ),
            a(
                StoneType.POWER,
                18,
                "charge_transfer",
                "Charge Transfer",
                "Move up to 25% kinetic charge per activation between the battery and the offhand item's persistent 100% charge reserve.",
                AbilityControl.CONTEXTUAL,
                "Hold an item in your offhand and tap Use to charge it from the battery; Sneak + Use to drain it into the battery."
            ),
            a(
                StoneType.POWER,
                19,
                "emergency_discharge",
                "Emergency Discharge",
                "Consume at least 10% and all remaining kinetic charge to clear Slowness, Mining Fatigue, Weakness, Levitation, and Darkness, lift yourself, and push nearby entities; radius scales from six to fifteen blocks.",
                AbilityControl.TAP_USE,
                "Tap Use while restrained or surrounded."
            ),
            a(
                StoneType.POWER,
                20,
                "titan_strength",
                "Titan Strength",
                "Toggle immense strength, roughly three-and-a-half-times movement speed, and titan-scale jump height. Fully charged punches erupt in entity-only explosions, while meaningful landings suppress fall damage and cause scalable player-sourced explosions that never break blocks or harm the wielder.",
                AbilityControl.TOGGLE,
                "Tap Use to toggle. Sprint and jump with the active power; land after a high jump to detonate, or strike with an empty main hand or the gauntlet after the attack meter recharges."
            ),
            a(
                StoneType.REALITY,
                1,
                "projectile_negation",
                "Projectile Negation",
                "Continuously rewrite nearby eligible projectiles out of existence while the gauntlet is held active.",
                AbilityControl.HOLD_USE,
                "Hold Use to maintain the negation field."
            ),
            a(
                StoneType.REALITY,
                2,
                "atmosphere_shift",
                "Atmosphere Shift",
                "Toggle the Reality Stone's world colour and atmosphere transformation.",
                AbilityControl.TOGGLE,
                "Tap Use to switch the atmosphere effect."
            ),
            a(
                StoneType.REALITY,
                3,
                "heal",
                "Heal",
                "Restore the aimed living target over time, or redirect the rewrite to yourself while sneaking.",
                AbilityControl.HOLD_USE,
                "Hold while aiming at a target; sneak to heal yourself."
            ),
            a(
                StoneType.REALITY,
                4,
                "block_shift",
                "Block Shift",
                "Replace the selected breakable block with a random material from the configured transformation tag.",
                AbilityControl.USE_ON_BLOCK,
                "Use directly on the block to rewrite."
            ),
            a(
                StoneType.REALITY,
                5,
                "palette_shift",
                "Palette Shift",
                "Replace up to 128 connected copies of the selected block with an offhand block, preserve shared shape properties, and return the original material.",
                AbilityControl.USE_ON_BLOCK,
                "Hold replacement blocks in your offhand, then Use on the connected source palette."
            ),
            a(
                StoneType.REALITY,
                6,
                "state_tuner",
                "State Tuner",
                "Rotate a supported block state without changing its material; non-directional logs cycle axis and openable blocks toggle as a fallback.",
                AbilityControl.USE_ON_BLOCK,
                "Use on a block to rotate clockwise; sneak while using to rotate counter-clockwise."
            ),
            a(
                StoneType.REALITY,
                7,
                "builders_wand",
                "Builder's Wand",
                "Extend the selected face into a permission-checked five-by-five plane using matching blocks from your offhand.",
                AbilityControl.USE_ON_BLOCK,
                "Hold blocks matching the selected surface in your offhand, then Use its outward face."
            ),
            a(
                StoneType.REALITY,
                8,
                "clone_stamp",
                "Clone Stamp",
                "Capture the safe non-container blocks in a five-by-five-by-five cube, then stamp that pattern three blocks beyond a selected face for hunger.",
                AbilityControl.CONFIGURE,
                "Sneak + Use on the pattern center to copy; Use on another surface to stamp."
            ),
            a(
                StoneType.REALITY,
                9,
                "material_exchange",
                "Material Exchange",
                "Swap up to 384 copies of two non-container block materials inside an eleven-block cube, preserving compatible state properties.",
                AbilityControl.CONFIGURE,
                "Sneak + Use to sample the first material; Use on the second material to exchange the area."
            ),
            a(
                StoneType.REALITY,
                10,
                "terrain_sculpt",
                "Terrain Sculpt",
                "Apply a permission-checked nine-by-nine brush that raises, lowers, smooths, or flattens ordinary natural terrain and records an undo snapshot.",
                AbilityControl.CONFIGURE,
                "Sneak + Use to cycle brush mode; Use on natural ground to sculpt for three hunger."
            ),
            a(
                StoneType.REALITY,
                11,
                "reality_undo",
                "Reality Undo",
                "Restore up to 512 permission-safe blocks from your most recent supported Reality edit; block entities are never overwritten.",
                AbilityControl.TAP_USE,
                "Tap Use to consume and restore the latest Reality edit snapshot."
            ),
            a(
                StoneType.REALITY,
                12,
                "temporary_scaffolding",
                "Temporary Scaffolding",
                "Create a permission-safe five-by-five light-blue glass platform for thirty seconds. Restoration survives restarts, waits for unloaded chunks, and preserves cells players changed.",
                AbilityControl.TAP_USE,
                "Aim at the desired platform height and tap Use."
            ),
            a(
                StoneType.REALITY,
                13,
                "growth_rewrite",
                "Growth Rewrite",
                "Advance up to 128 nearby bonemeal-compatible plants once, or reset supported age properties while sneaking, for four experience points.",
                AbilityControl.USE_ON_BLOCK,
                "Use near crops to advance them; sneak while using to rewind their age."
            ),
            a(
                StoneType.REALITY,
                14,
                "weather_rewrite",
                "Weather Rewrite",
                "Rewrite the current dimension into a ninety-second storm, or clear its weather while sneaking, for twelve experience points.",
                AbilityControl.SNEAK_USE,
                "Tap Use for a timed storm; Sneak + Use to clear the sky."
            ),
            a(
                StoneType.REALITY,
                15,
                "matter_repair",
                "Matter Repair",
                "Repair up to one quarter of a damaged offhand item's maximum durability at an experience cost scaled to the repair.",
                AbilityControl.TAP_USE,
                "Hold the damaged tool or armor in your offhand and tap Use."
            ),
            a(
                StoneType.REALITY,
                16,
                "mob_polymorph",
                "Mob Polymorph",
                "Wrap an ordinary, unmounted non-boss mob in a related moving disguise for twenty seconds while retaining its original identity and AI.",
                AbilityControl.USE_ON_ENTITY,
                "Aim at a valid mob within 24 blocks and tap Use."
            ),
            a(
                StoneType.REALITY,
                17,
                "camouflage",
                "Camouflage",
                "Blur your silhouette with twenty seconds of invisibility; the rewrite also slows movement slightly while active.",
                AbilityControl.TAP_USE,
                "Tap Use to camouflage for twenty seconds."
            ),
            a(
                StoneType.REALITY,
                18,
                "illusion_projector",
                "Illusion Projector",
                "Project a shader-lit, non-solid seven-by-seven construction grid at the aimed location for eight seconds without changing blocks.",
                AbilityControl.TAP_USE,
                "Aim at the guide center and tap Use."
            ),
            a(
                StoneType.REALITY,
                19,
                "fluid_sculptor",
                "Fluid Sculptor",
                "Place a small circular water or lava source pattern from an offhand bucket, or drain nearby source blocks when used on fluid or while sneaking.",
                AbilityControl.USE_ON_BLOCK,
                "Use on fluid to drain; use an empty surface with a water/lava bucket to place; sneak forces drain mode."
            ),
            a(
                StoneType.REALITY,
                20,
                "environmental_adaptation",
                "Environmental Adaptation",
                "Grant a short context-sensitive defense such as water breathing, fire resistance, slow falling, or powder-snow footing.",
                AbilityControl.TAP_USE,
                "Tap Use; the current environment selects the adaptation."
            ),
            a(
                StoneType.REALITY,
                21,
                "pocket_banish",
                "Pocket Banish",
                "Send an aimed non-boss, non-mounted entity into your live pocket dimension while recording a safe return anchor.",
                AbilityControl.USE_ON_ENTITY,
                "Aim at a non-player, non-boss, unmounted entity within 32 blocks and tap Use."
            ),
            a(
                StoneType.REALITY,
                22,
                "pocket_entry",
                "Pocket Entry",
                "Enter your personal pocket dimension and later return to the exact validated point from which you entered.",
                AbilityControl.TOGGLE,
                "Tap Use to enter; tap again inside the pocket to return."
            ),
            a(
                StoneType.REALITY,
                23,
                "pocket_collapse",
                "Pocket Collapse",
                "Irreversibly destroy your pocket and everything still inside, permanently disabling future Pocket Entry and Pocket Banish; collapsing from within also kills you.",
                AbilityControl.CONFIRM,
                "Tap Use once for the warning, then again within five seconds to confirm."
            ),
            a(
                StoneType.REALITY,
                24,
                "existence_erasure",
                "Existence Erasure",
                "Launch a dense red Reality projectile that instantly removes the first non-player living entity it touches, leaving its frozen model to disintegrate into red energy without drops or a death animation.",
                AbilityControl.USE_ON_ENTITY,
                "Aim and tap Use to launch the red erasure bolt for six experience points."
            ),
            a(
                StoneType.REALITY,
                25,
                "reality_phase",
                "Reality Phase",
                "Hold yourself outside normal collision so you can fly through solid blocks. Jump rises, sneak descends, and releasing the gauntlet returns you to the nearest safe space.",
                AbilityControl.HOLD_USE,
                "Hold Use to phase. Use normal movement controls; jump rises and sneak descends."
            ),
            a(
                StoneType.REALITY,
                26,
                "intangible_matter",
                "Intangible Matter",
                "Rewrite one ordinary clicked block into a visible but non-solid projection for fifteen seconds so every entity can pass through it, then restore it unless somebody filled the space.",
                AbilityControl.USE_ON_BLOCK,
                "Use on a permitted non-container block to make it intangible for fifteen seconds."
            ),
            a(
                StoneType.REALITY,
                27,
                "illusion_blocks",
                "Illusion Blocks",
                "Create a stack of sixty-four half-transparent projections that visually and physically mimic an ordinary offhand block. Players carrying a Reality Stone or a gauntlet containing one can pass through them; everyone else collides normally.",
                AbilityControl.TAP_USE,
                "Hold an ordinary non-container block in your offhand and tap Use. The sampled block is not consumed."
            ),
            a(
                StoneType.REALITY,
                28,
                "reversed_illusion_blocks",
                "Reversed Illusion Blocks",
                "Create a stack of sixty-four half-transparent projections that visually mimic an ordinary offhand block but have no collision for any entity.",
                AbilityControl.TAP_USE,
                "Hold an ordinary non-container block in your offhand and tap Use. The sampled block is not consumed."
            ),
            a(
                StoneType.REALITY,
                29,
                "illusion_purge",
                "Illusion Purge",
                "Erase every loaded normal or reversed illusion block in a sixty-four-block radius without drops.",
                AbilityControl.TAP_USE,
                "Tap Use to clear all loaded illusion blocks within sixty-four blocks."
            ),
            a(
                StoneType.REALITY,
                30,
                "size_shift",
                "Size Shift",
                "Continuously rewrite your native size from one-eighth to eight times its original value. Growth increases reach, step height, speed, jump height, and safe falling distance; shrinking keeps normal traversal speed.",
                AbilityControl.HOLD_USE,
                "Hold Use and scroll up to grow or down to shrink. Sneak + Use removes the Reality modifier and restores your original size."
            ),
            a(
                StoneType.TIME,
                1,
                "time_slow",
                "Time Slow",
                "Toggle a temporal field that slows nearby living entities and moving objects while sparing its user.",
                AbilityControl.TOGGLE,
                "Tap Use to start or stop the slow field."
            ),
            a(
                StoneType.TIME,
                2,
                "time_stop",
                "Time Stop",
                "Toggle a stronger field that suspends nearby entities and projectiles, then restores their preserved motion.",
                AbilityControl.TOGGLE,
                "Tap Use to stop time; tap again to resume it."
            ),
            a(
                StoneType.TIME,
                3,
                "personal_rewind",
                "Personal Rewind",
                "Spend hunger to return to your position, rotation, health, air, fire state, and velocity from five seconds ago without restoring inventory.",
                AbilityControl.SNEAK_USE,
                "Sneak + Use after at least five seconds of timeline history."
            ),
            a(
                StoneType.TIME,
                4,
                "temporal_anchor",
                "Temporal Anchor",
                "Save your position, rotation, health, air, fire state, and velocity for fifteen seconds, then snap back before it expires.",
                AbilityControl.TOGGLE,
                "Tap Use to set the anchor; tap again within fifteen seconds to return."
            ),
            a(
                StoneType.TIME,
                5,
                "projectile_rack",
                "Projectile Rack",
                "Freeze up to sixteen projectiles within twelve blocks in a visible orbit, preserving owners and motion for aimed release.",
                AbilityControl.TOGGLE,
                "Tap Use to rack nearby projectiles; aim and tap again to release them."
            ),
            a(
                StoneType.TIME,
                6,
                "growth_pulse",
                "Growth Pulse",
                "Bonemeal or safely random-tick up to 128 growth targets in a bounded area around the selected block.",
                AbilityControl.USE_ON_BLOCK,
                "Use on a block to center the growth pulse there; using in air centers it on you."
            ),
            a(
                StoneType.TIME,
                7,
                "machine_accelerator",
                "Machine Accelerator",
                "Run one selected furnace, brewing stand, campfire, hopper, or crafter at three times normal ticking for ten seconds.",
                AbilityControl.USE_ON_BLOCK,
                "Use on a supported machine to accelerate it; the effect never loads chunks."
            ),
            a(
                StoneType.TIME,
                8,
                "machine_pause",
                "Machine Pause",
                "Freeze one supported furnace, brewing stand, campfire, hopper, or crafter while preserving its state, for at most five minutes.",
                AbilityControl.TOGGLE,
                "Use on a supported machine to pause it; use that machine again to resume early."
            ),
            a(
                StoneType.TIME,
                9,
                "day_dial",
                "Day Dial",
                "Move world time smoothly over five seconds toward dawn, noon, dusk, or midnight, with XP cost based on distance.",
                AbilityControl.CONFIGURE,
                "Sneak + Use to cycle the target phase; Use normally to start the selected shift."
            ),
            a(
                StoneType.TIME,
                10,
                "block_rollback",
                "Block Rollback",
                "Capture up to 512 blocks around a selected center, then restore later differences without restoring block-entity contents.",
                AbilityControl.CONFIGURE,
                "First Use saves the area; Use again restores it. Sneak + Use replaces the saved snapshot."
            ),
            a(
                StoneType.TIME,
                11,
                "entity_rewind",
                "Entity Rewind",
                "Return any loaded living entity, bosses included, to its location, rotation, and velocity from up to five seconds ago.",
                AbilityControl.USE_ON_ENTITY,
                "Aim at a valid entity and tap Use."
            ),
            a(
                StoneType.TIME,
                12,
                "cooldown_borrow",
                "Temporal Overclock",
                "Purge harmful effects and stale recovery state, clear current inventory-item recovery timers, then gain ninety seconds of extreme speed, haste, strength, regeneration, resistance, leaping, and night vision.",
                AbilityControl.TAP_USE,
                "Tap Use to force your body ninety seconds ahead of the world."
            ),
            a(
                StoneType.TIME,
                13,
                "delayed_trigger",
                "Delayed Trigger",
                "Schedule a temporary redstone block on an editable empty cell after a configurable one-to-fifteen-second delay.",
                AbilityControl.CONFIGURE,
                "Sneak + Use in air to cycle the delay; Use on a block face to schedule a half-second pulse."
            ),
            a(
                StoneType.TIME,
                14,
                "copper_aging",
                "Copper Aging",
                "Advance up to 128 connected unwaxed copper blocks by one oxidation stage, or reverse them by one stage while sneaking.",
                AbilityControl.USE_ON_BLOCK,
                "Use on connected copper to age it; Sneak + Use to de-age it."
            ),
            a(
                StoneType.TIME,
                15,
                "temporal_trail",
                "Temporal Trail",
                "Display a fading shader trail sampled from your last ten seconds of recorded movement.",
                AbilityControl.TOGGLE,
                "Tap Use to show your recent trail; tap again to hide it."
            ),
            a(
                StoneType.TIME,
                16,
                "construction_snapshot",
                "Construction Snapshot",
                "Save up to 512 blocks around a selected build center and later highlight up to 96 additions, removals, or changed states.",
                AbilityControl.CONFIGURE,
                "First block Use saves; later block Use compares. Sneak + Use replaces the saved snapshot."
            ),
            a(
                StoneType.TIME,
                17,
                "timeline_erasure",
                "Timeline Erasure",
                "Launch a dense green Time projectile that instantly removes the first non-player living entity it touches, leaving its frozen model to disintegrate into chronal energy without drops or a death animation.",
                AbilityControl.USE_ON_ENTITY,
                "Aim and tap Use to launch the green erasure bolt for four experience points."
            ),
            a(
                StoneType.SOUL,
                1,
                "soul_barrier",
                "Soul Barrier",
                "Raise a personal soul-energy barrier that cancels incoming damage while the gauntlet remains held active.",
                AbilityControl.HOLD_USE,
                "Hold Use to maintain the barrier; release to lower it."
            ),
            a(
                StoneType.SOUL,
                2,
                "vampiric_beam",
                "Vampiric Beam",
                "Bind one visible soul within 32 blocks, pull it closer, deal periodic vampiric damage, and heal yourself.",
                AbilityControl.HOLD_USE,
                "Hold on a living target after a short charge."
            ),
            a(
                StoneType.SOUL,
                3,
                "soul_swap",
                "Soul Swap",
                "Exchange positions with the first visible living entity along your crosshair, preserving both rotations and safety.",
                AbilityControl.TAP_USE,
                "Aim at a living entity and tap Use."
            ),
            a(
                StoneType.SOUL,
                4,
                "soul_capture",
                "Soul Capture",
                "Capture an eligible aimed entity into gauntlet soul storage, retaining its serialized identity for later release.",
                AbilityControl.HOLD_USE,
                "Aim at an eligible target and hold until capture completes."
            ),
            a(
                StoneType.SOUL,
                5,
                "soul_storage",
                "Soul Storage",
                "Open the authoritative stored-soul list to inspect, summon, or permanently release captured entities.",
                AbilityControl.OPEN_SCREEN,
                "Tap Use to open soul storage."
            ),
            a(
                StoneType.SOUL,
                6,
                "soul_bank",
                "Soul Bank",
                "Deposit or withdraw up to 100 experience points at a time from a persistent gauntlet-bound reserve capped at 10,000 XP.",
                AbilityControl.CONTEXTUAL,
                "Sneak + tap Use to deposit; tap Use to withdraw."
            ),
            a(
                StoneType.SOUL,
                7,
                "soulbound_slot",
                "Soulbound Slot",
                "Bind your offhand, or the selected hotbar slot when the offhand is empty, so its stack survives death for 50 reserve XP.",
                AbilityControl.TOGGLE,
                "Tap Use to bind the held slot; tap again on that slot to unbind."
            ),
            a(
                StoneType.SOUL,
                8,
                "death_recall",
                "Death Recall",
                "Record your latest death dimension and coordinates, then show its distance, compass direction, and world marker.",
                AbilityControl.TOGGLE,
                "Tap Use to show or hide the latest death marker."
            ),
            a(
                StoneType.SOUL,
                9,
                "gravekeeper",
                "Gravekeeper",
                "When armed, collect your next death drops into a private grave for retrieval within five blocks; unretrieved stacks return after fifteen minutes.",
                AbilityControl.CONTEXTUAL,
                "Tap Use to arm or disarm; tap near the recorded grave to retrieve it."
            ),
            a(
                StoneType.SOUL,
                10,
                "spirit_lantern",
                "Spirit Lantern",
                "Make loaded undead within thirty-two blocks glow through terrain for sixty seconds and report whether a protected grave exists.",
                AbilityControl.TAP_USE,
                "Tap Use to light the spectral scan."
            ),
            a(
                StoneType.SOUL,
                11,
                "spectral_scout",
                "Spectral Scout",
                "Rapidly pilot a sixty-second spirit camera within ninety-six blocks while your exposed body remains stationary; damage ends the projection.",
                AbilityControl.HOLD_USE,
                "Hold to pilot the scout; release or take damage to return."
            ),
            a(
                StoneType.SOUL,
                12,
                "pacify",
                "Pacify",
                "Overwhelm ordinary hostiles within twenty blocks with peace, extreme weakness, and slowness for forty-five seconds; damage breaks their peace.",
                AbilityControl.TAP_USE,
                "Tap Use to release the pacifying wave."
            ),
            a(
                StoneType.SOUL,
                13,
                "companion_bind",
                "Companion Bind",
                "Bind one owned tame animal and recall it only when loaded, alive, unmounted, and a safe arrival space exists.",
                AbilityControl.USE_ON_ENTITY,
                "Use on your companion to bind; tap Use later to recall."
            ),
            a(
                StoneType.SOUL,
                14,
                "sanctuary",
                "Sanctuary",
                "Create a sixty-second, sixteen-block greater ward that heavily damages and repels undead while granting allies regeneration and resistance.",
                AbilityControl.USE_ON_BLOCK,
                "Use on the sanctuary center to deploy it."
            ),
            a(
                StoneType.SOUL,
                15,
                "life_transfer",
                "Life Transfer",
                "Channel up to four health per pulse into an aimed ally without reducing yourself below one heart; transfer stops at their maximum health.",
                AbilityControl.HOLD_USE,
                "Hold on an allied living target to transfer life."
            ),
            a(
                StoneType.SOUL,
                16,
                "cleanse",
                "Cleanse",
                "Spend 10 banked XP per harmful effect removed, cleansing shortest-duration effects first from yourself or an aimed ally.",
                AbilityControl.CONTEXTUAL,
                "Tap to cleanse yourself; sneak while aiming at an ally to cleanse them."
            ),
            a(
                StoneType.SOUL,
                17,
                "curse_vessel",
                "Curse Vessel",
                "Remove one curse from offhand equipment by consuming a glass bottle and 40 Soul Bank XP.",
                AbilityControl.TAP_USE,
                "Hold cursed equipment in your offhand, carry a glass bottle, then tap Use."
            ),
            a(
                StoneType.SOUL,
                18,
                "soul_mend",
                "Soul Mend",
                "Spend Soul Bank XP to repair up to twelve durability at a time on damaged offhand equipment, never beyond normal durability.",
                AbilityControl.HOLD_USE,
                "Hold damaged equipment in your offhand and hold Use to mend it."
            ),
            a(
                StoneType.SOUL,
                19,
                "spirit_beacon",
                "Spirit Beacon",
                "Broadcast your name, direction, dimension, and distance for sixty seconds to allied teammates who also enable their beacon.",
                AbilityControl.TOGGLE,
                "Tap Use to start or stop your mutually consenting team beacon."
            ),
            a(
                StoneType.SOUL,
                20,
                "last_stand",
                "Last Stand",
                "While armed, repeatedly deny fatal hits for 50 reserve XP each, restore sixty percent health, extinguish fire, and grant major resistance, regeneration, absorption, and invulnerability.",
                AbilityControl.TOGGLE,
                "Tap Use to arm or disarm; it remains armed and repeats while reserve XP lasts."
            ),
            a(
                StoneType.SOUL,
                21,
                "possession",
                "Possession",
                "Dominate a visible ordinary mob for forty-five seconds, greatly empowering and steering it while your aim commands attacks against nearby non-player enemies within an eighty-block soul tether.",
                AbilityControl.HOLD_USE,
                "Aim within thirty-two blocks and hold Use to possess; release, take damage, or exceed the tether to exit."
            ),
            a(
                StoneType.SOUL,
                22,
                "resurrection_token",
                "Resurrection Token",
                "Spend 250 Soul Bank XP—no vanilla totem required—to arm a one-use fatal rebirth at full health that cleanses harm, restores food and air, and grants overwhelming protection.",
                AbilityControl.TOGGLE,
                "Tap Use to forge the token from reserve XP; tap again to disarm it."
            ),
            a(
                StoneType.SOUL,
                23,
                "soul_census",
                "Soul Census",
                "Count nearby players, passive creatures, hostiles, undead, bosses, and stored souls without revealing exact identities.",
                AbilityControl.TAP_USE,
                "Tap Use to scan the loaded sixteen-block radius."
            ),
            a(
                StoneType.SOUL,
                24,
                "creative_flight",
                "Creative Flight",
                "Toggle full creative-style flight in survival, entering flight immediately and overriding Space Anti-Gravity while both abilities are armed.",
                AbilityControl.TOGGLE,
                "Tap Use to enable or disable; use normal creative-flight controls and double-tap Jump to toggle flight."
            ),
            a(
                StoneType.MIND,
                1,
                "know_all",
                "Know All",
                "Open the player tracker with names, dimension, coordinates, distance, health, armor, and sortable status.",
                AbilityControl.OPEN_SCREEN,
                "Tap Use to open the tracker."
            ),
            a(
                StoneType.MIND,
                2,
                "mind_annihilation",
                "Mind Annihilation",
                "Toggle persistent mind annihilation on any visible non-player mob, bosses included, without reducing its health. Releasing the effect restores AI only when the mob had functioning AI before this ability disabled it.",
                AbilityControl.USE_ON_ENTITY,
                "Aim within thirty-two blocks and tap Use to annihilate; use it on the same mob again to release and conditionally restore its original AI state."
            ),
            a(
                StoneType.MIND,
                3,
                "tactical_scan",
                "Tactical Scan",
                "Report one visible target's health, armor, effects, aggression, and tame-owner ID, then mark it for ten seconds.",
                AbilityControl.USE_ON_ENTITY,
                "Aim at a living entity and tap Use to pin its scan readout."
            ),
            a(
                StoneType.MIND,
                4,
                "threat_radar",
                "Threat Radar",
                "Privately outline up to 128 loaded hostile mobs through terrain within thirty-two blocks. Yellow means idle danger, orange means engaged, red means targeting you, and purple means boss-level threat; no other player sees the outlines.",
                AbilityControl.TOGGLE,
                "Tap Use to enable or disable the silent client-side radar; it never occupies the action bar."
            ),
            a(
                StoneType.MIND,
                5,
                "ore_sense",
                "Ore Sense",
                "Count loaded ore-tagged blocks in a 17×17×17 volume and mark up to twenty-four nearest results for eight seconds.",
                AbilityControl.TAP_USE,
                "Tap Use to perform one local ore scan."
            ),
            a(
                StoneType.MIND,
                6,
                "spawn_safety_overlay",
                "Spawn Safety Overlay",
                "Mark local dark cells with empty headroom, no fluid, and a sturdy floor that satisfy the overlay's bounded hostile-spawn warning rules.",
                AbilityControl.TOGGLE,
                "Tap Use to show or hide the local overlay."
            ),
            a(
                StoneType.MIND,
                7,
                "redstone_inspector",
                "Redstone Inspector",
                "Display direct and best-neighbor signal strength, powered state, and recent changes around selected redstone components.",
                AbilityControl.USE_ON_BLOCK,
                "Use on a component to pin it; tap Use to clear pins."
            ),
            a(
                StoneType.MIND,
                8,
                "recipe_consultant",
                "Recipe Consultant",
                "Report loaded recipes that create or consume the offhand item, their recipe types, and up to five recipe IDs.",
                AbilityControl.TAP_USE,
                "Hold an item in your offhand and tap Use to print its recipe index."
            ),
            a(
                StoneType.MIND,
                9,
                "structure_locator",
                "Structure Locator",
                "Record one loaded, explicitly permitted landmark and later report its dimension, compass direction, distance, and marker.",
                AbilityControl.CONTEXTUAL,
                "Use on a landmark to record it; tap Use later to locate it."
            ),
            a(
                StoneType.MIND,
                10,
                "route_planner",
                "Route Planner",
                "Lay temporary navigation markers toward a permitted block, or your latest same-dimension death when no route is saved, while avoiding obvious headroom and floor hazards.",
                AbilityControl.CONTEXTUAL,
                "Use on a block to set the destination; tap Use to create or show/hide its route."
            ),
            a(
                StoneType.MIND,
                11,
                "mob_command",
                "Mob Command",
                "Bind an owned tame companion, toggle stay or follow, dismiss its link, or issue a permitted loaded-block move order.",
                AbilityControl.CONTEXTUAL,
                "Aim and tap to bind or toggle; sneak + tap to dismiss; Use on a block to move."
            ),
            a(
                StoneType.MIND,
                12,
                "aggro_redirect",
                "Aggro Redirect",
                "Dominate ordinary hostiles within twenty-four blocks that can see and attack one visible non-player decoy, enforcing that target for thirty seconds.",
                AbilityControl.USE_ON_ENTITY,
                "Aim at a non-player target within thirty-two blocks and tap Use."
            ),
            a(
                StoneType.MIND,
                13,
                "team_link",
                "Team Link",
                "Share your nearest threat or active route status with allied teammates who have independently enabled their own link.",
                AbilityControl.TOGGLE,
                "Tap Use to opt into or leave the mutually consenting team link."
            ),
            a(
                StoneType.MIND,
                14,
                "blueprint_analyzer",
                "Blueprint Analyzer",
                "Capture a 5×5×5 block-state snapshot and later count changed, missing, or differently oriented states at those saved coordinates.",
                AbilityControl.CONTEXTUAL,
                "Use on a center or sneak + tap to capture; tap Use afterward to compare."
            ),
            a(
                StoneType.MIND,
                15,
                "container_auditor",
                "Container Auditor",
                "Summarize item counts in visible, loaded, permission-accessible containers without transferring items or exposing hidden inventories.",
                AbilityControl.TAP_USE,
                "Tap Use to scan permitted containers within twelve blocks."
            ),
            a(
                StoneType.MIND,
                16,
                "villager_advisor",
                "Villager Advisor",
                "Report a visible villager's profession, level, offer count, stock and restock state, plus up to four exact trades.",
                AbilityControl.USE_ON_ENTITY,
                "Aim at a villager and tap Use to print its trade analysis."
            ),
            a(
                StoneType.MIND,
                17,
                "farming_overlay",
                "Farming Overlay",
                "Mark crops in a loaded local field and report maturity, low-light crops, and dry farmland.",
                AbilityControl.TOGGLE,
                "Tap Use while near farmland to show or hide the overlay."
            ),
            a(
                StoneType.MIND,
                18,
                "enchantment_planner",
                "Enchantment Planner",
                "List existing enchantments and up to twenty-four enchantments compatible with offhand equipment, including their maximum levels.",
                AbilityControl.TAP_USE,
                "Hold equipment in your offhand and tap Use to print the plan."
            ),
            a(
                StoneType.MIND,
                19,
                "memory_journal",
                "Memory Journal",
                "Keep up to forty-eight persistent coordinate entries from marked locations plus automatic death and landmark records; show the latest eight.",
                AbilityControl.CONTEXTUAL,
                "Sneak + tap Use to add your location; tap Use to print recent entries."
            ),
            a(
                StoneType.MIND,
                20,
                "remote_view",
                "Remote View",
                "Observe a loaded bound living entity for up to sixty seconds while your stationary body remains vulnerable; damage ends the view.",
                AbilityControl.HOLD_USE,
                "Sneak + tap within forty-eight blocks to bind; aim or hold Use to view; release to return."
            ),
            a(
                StoneType.MIND,
                21,
                "mind_ward",
                "Mind Ward",
                "Purge blindness, nausea, and darkness, break nearby hostile focus, and reject ordinary hostile target acquisition for sixty seconds.",
                AbilityControl.TAP_USE,
                "Tap Use to raise the ward."
            ),
            a(
                StoneType.MIND,
                22,
                "confusion_pulse",
                "Confusion Pulse",
                "Cataclysmically disable ordinary hostiles within twenty blocks for thirty seconds, clearing targets and inflicting blindness, extreme weakness, slowness, nausea, recoil, and scrambled paths.",
                AbilityControl.TAP_USE,
                "Tap Use to pulse the loaded twenty-block radius; bosses and players are excluded."
            ),
            a(
                StoneType.INFINITY,
                1,
                "snap",
                "Snap",
                "Erase half of up to 512 loaded non-player living entities within 128 blocks—including named mobs and bosses—without producing drops.",
                AbilityControl.TAP_USE,
                "Sneak + tap Use to execute the Snap instantly for thirty experience points; no charge or player-centered effect is created."
            ),
            a(
                StoneType.INFINITY,
                2,
                "absolute_erasure",
                "Absolute Erasure",
                "Instantly erase the visible non-player living entity under your crosshair from up to 128 blocks away, retaining its exact final model as it dissolves into Snap dust without drops or a death animation.",
                AbilityControl.USE_ON_ENTITY,
                "Aim at the target and tap Use to erase it directly for twelve experience points; no projectile is created."
            ),
            a(
                StoneType.INFINITY,
                3,
                "infinity_beam",
                "Infinity Beam",
                "Channel a movable six-stone beam in Normal mode, or cycle to FULL POWER for a 224-block terrain-annihilating beam with catastrophic damage.",
                AbilityControl.HOLD_USE,
                "Sneak + tap Use to cycle Normal and FULL POWER. Hold Use without sneaking to fire and steer the selected mode."
            ),
            a(
                StoneType.INFINITY,
                4,
                "universal_law",
                "Universal Law",
                "Open an authoritative five-slot law forge and program persistent event-driven rules from bounded Space, Power, Reality, Time, Soul, and Mind actions.",
                AbilityControl.OPEN_SCREEN,
                "Tap Use to open the manager; create, validate, dry-run, save, enable, disable, or manually unleash server-owned laws."
            ),
            a(
                StoneType.INFINITY,
                5,
                "convergence",
                "Convergence",
                "Cross up to 32 blocks, erase ordinary hostiles without drops, crush bosses for 512 damage, delete projectiles, fully heal and cleanse yourself, then assume a six-stone combat ascendance.",
                AbilityControl.HOLD_USE,
                "Hold until all six stone arcs align, then release."
            ),
            a(
                StoneType.INFINITY,
                6,
                "builders_snap",
                "Builder's Snap",
                "Place up to 256 missing non-container blocks from your Time Construction Snapshot, consuming matching inventory materials.",
                AbilityControl.CONFIRM,
                "Save a Time Construction Snapshot first, then tap Use twice within five seconds to confirm."
            ),
            a(
                StoneType.INFINITY,
                7,
                "harvest_snap",
                "Harvest Snap",
                "Harvest and replant up to 384 mature crops in a loaded twelve-block area, routing their drops into your inventory.",
                AbilityControl.CONFIRM,
                "Use on the field center, then tap Use again within five seconds to confirm."
            ),
            a(
                StoneType.INFINITY,
                8,
                "sanctuary_snap",
                "Sanctuary Snap",
                "Displace ordinary hostile mobs from a loaded 24-block sanctuary to loaded surface positions outside it, sparing bosses and named mobs.",
                AbilityControl.CONFIRM,
                "Use at the sanctuary center, then tap Use again within five seconds to confirm."
            ),
            a(
                StoneType.INFINITY,
                9,
                "cleanup_snap",
                "Cleanup Snap",
                "Collect eligible unowned drops within 24 blocks and optionally erase only a fixed disposable-clutter allow-list.",
                AbilityControl.CONFIRM,
                "Sneak + Use toggles collect-only or clutter deletion; tap Use twice within five seconds to execute."
            ),
            a(
                StoneType.INFINITY,
                10,
                "undo_snap",
                "Undo Snap",
                "Rewrite the latest non-block-entity state snapshot recorded before Builder's Snap or World Repair; the restoration point remains reusable.",
                AbilityControl.CONFIRM,
                "Tap Use twice within five seconds to confirm the restore."
            ),
            a(
                StoneType.INFINITY,
                11,
                "emergency_recall",
                "Emergency Recall",
                "Recall yourself and currently sneaking online allies to a validated loaded safe point, skipping mounted players and stale anchors.",
                AbilityControl.CONFIRM,
                "Sneak + Use on a block face to set the safe point; tap Use twice within five seconds while allies sneak to recall."
            ),
            a(
                StoneType.INFINITY,
                12,
                "law_console",
                "Law Console",
                "Open the server-authoritative Universal Law forge from a second Infinity slot.",
                AbilityControl.OPEN_SCREEN,
                "Tap Use to open the five-slot manager and edit, validate, clone, enable, or manually run a law."
            ),
            a(
                StoneType.INFINITY,
                14,
                "world_repair",
                "World Repair",
                "Capture up to 512 nearby terrain cells, then restore changed terrain while preserving block entities and newer non-terrain conflicts.",
                AbilityControl.CONFIRM,
                "First Use saves a radius-seven snapshot; later tap Use twice within five seconds to repair. Sneak + Use resaves."
            )
        );
        Map<StoneAbilityCatalog.AbilityId, StoneAbility> byId = new HashMap<>();
        Map<String, StoneAbility> byKey = new HashMap<>();
        EnumMap<StoneType, List<StoneAbility>> byStone = new EnumMap<>(StoneType.class);

        for (StoneType stone : StoneType.values()) {
            byStone.put(stone, new ArrayList<>());
        }

        for (StoneAbility ability : abilities) {
            StoneAbilityCatalog.AbilityId id = new StoneAbilityCatalog.AbilityId(ability.stone(), ability.powerId());
            StoneAbility duplicateId = byId.put(id, ability);
            if (duplicateId != null) {
                throw new IllegalStateException("Duplicate ability ID " + id + ": " + duplicateId.name() + " / " + ability.name());
            }

            StoneAbility duplicateKey = byKey.put(ability.catalogKey(), ability);
            if (duplicateKey != null) {
                throw new IllegalStateException("Duplicate ability key " + ability.catalogKey());
            }

            byStone.get(ability.stone()).add(ability);
        }

        EnumMap<StoneType, List<StoneAbility>> immutableByStone = new EnumMap<>(StoneType.class);

        for (Entry<StoneType, List<StoneAbility>> entry : byStone.entrySet()) {
            List<StoneAbility> sorted = entry.getValue().stream().sorted(Comparator.comparingInt(StoneAbility::powerId)).toList();
            validateIncreasingIds(entry.getKey(), sorted);
            immutableByStone.put(entry.getKey(), sorted);
        }

        ALL = abilities.stream()
            .sorted(Comparator.<StoneAbility>comparingInt(ability -> ability.stone().id()).thenComparingInt(StoneAbility::powerId))
            .toList();
        BY_ID = Collections.unmodifiableMap(byId);
        BY_KEY = Collections.unmodifiableMap(byKey);
        BY_STONE = Collections.unmodifiableMap(immutableByStone);
    }

    private record AbilityId(StoneType stone, int powerId) {
    }
}
