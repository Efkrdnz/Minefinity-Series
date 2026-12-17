package net.efkrdnz.minefinitygauntlet.ability.stone;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.efkrdnz.minefinitygauntlet.ability.AbilityState;
import net.efkrdnz.minefinitygauntlet.ability.AbilitySupport;
import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.ability.fx.AbilityFx;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;

@EventBusSubscriber(modid = "minefinity_gauntlet")
public final class RealitySizeController {
    public static final int STONE_ID = 2;
    public static final int POWER_ID = 30;
    private static final ResourceLocation SCALE_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "reality_size_shift");
    private static final ResourceLocation BLOCK_REACH_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "reality_size_block_reach");
    private static final ResourceLocation ENTITY_REACH_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "reality_size_entity_reach");
    private static final ResourceLocation STEP_HEIGHT_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "reality_size_step_height");
    private static final ResourceLocation MOVEMENT_SPEED_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath(
        "minefinity_gauntlet", "reality_size_movement_speed"
    );
    private static final ResourceLocation JUMP_STRENGTH_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "reality_size_jump_strength");
    private static final ResourceLocation SAFE_FALL_DISTANCE_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath(
        "minefinity_gauntlet", "reality_size_safe_fall_distance"
    );
    private static final String FACTOR_KEY = "RealitySizeFactor";
    private static final double MIN_FACTOR = 0.125;
    private static final double MAX_FACTOR = 8.0;
    private static final double STEP_FACTOR = 1.2;
    private static final double EPSILON = 1.0E-5;
    private static final int MAX_STEPS_PER_PACKET = 4;
    private static final int MAX_STEPS_PER_TICK = 4;
    private static final Map<UUID, RealitySizeController.AdjustmentBudget> ADJUSTMENT_BUDGETS = new HashMap<>();

    private RealitySizeController() {
    }

    public static boolean canAdjust(ServerPlayer player) {
        if (player != null
            && player.isUsingItem()
            && GauntletAccess.isGauntlet(player.getUseItem())
            && GauntletStones.canUseStone(player, player.getUseItem(), 2)) {
            MinefinityGauntletModVariables.PlayerVariables variables = player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            return Math.round(variables.SelectedStone) == 2L && Math.round(variables.SelectedPower) == 30L;
        } else {
            return false;
        }
    }

    public static void adjust(ServerPlayer player, int requestedSteps) {
        if (canAdjust(player) && requestedSteps != 0) {
            int steps = consumeBudget(player, Math.clamp(requestedSteps, -4, 4));
            if (steps != 0) {
                AttributeInstance scale = player.getAttribute(Attributes.SCALE);
                if (scale != null) {
                    double previousFactor = modifierFactor(scale);
                    double nextFactor = Mth.clamp(previousFactor * Math.pow(1.2, steps), 0.125, 8.0);
                    if (Math.abs(nextFactor - previousFactor) < 1.0E-5) {
                        AbilitySupport.actionbar(player, steps > 0 ? "Maximum Reality size reached" : "Minimum Reality size reached");
                    } else {
                        boolean growing = nextFactor > previousFactor;
                        if (!applyFactor(player, nextFactor, growing)) {
                            AbilitySupport.actionbar(player, "Not enough open space to grow");
                        } else {
                            AbilityState.data(player).putDouble("RealitySizeFactor", nextFactor);
                            showAcceptedChange(player);
                        }
                    }
                }
            }
        }
    }

    public static void reset(ServerPlayer player) {
        AttributeInstance scale = player.getAttribute(Attributes.SCALE);
        if (scale != null) {
            double previousFactor = modifierFactor(scale);
            CompoundTag root = AbilityState.data(player);
            if (Math.abs(previousFactor - 1.0) < 1.0E-5 && !root.contains("RealitySizeFactor")) {
                AbilitySupport.actionbar(player, "Size is already at its original value");
            } else if (!applyFactor(player, 1.0, previousFactor < 1.0)) {
                AbilitySupport.actionbar(player, "Not enough open space to restore your original size");
            } else {
                root.remove("RealitySizeFactor");
                AbilitySupport.actionbar(player, String.format(Locale.ROOT, "Original size restored (%.2fx effective scale)", player.getScale()));
                AbilityFx.attached(player, 2, 12, 1.5F, 1.0F, 22, player.serverLevel().getGameTime() ^ player.getUUID().getMostSignificantBits());
            }
        }
    }

    public static void restore(ServerPlayer player) {
        CompoundTag root = AbilityState.data(player);
        if (root.contains("RealitySizeFactor")) {
            AttributeInstance scale = player.getAttribute(Attributes.SCALE);
            if (scale != null) {
                double factor = Mth.clamp(root.getDouble("RealitySizeFactor"), 0.125, 8.0);
                if (Math.abs(factor - 1.0) < 1.0E-5) {
                    root.remove("RealitySizeFactor");
                    clearModifiers(player);
                    player.refreshDimensions();
                } else if (applyFactor(player, factor, factor > modifierFactor(scale))) {
                    root.putDouble("RealitySizeFactor", factor);
                } else {
                    root.remove("RealitySizeFactor");
                    clearModifiers(player);
                    player.refreshDimensions();
                    AbilitySupport.actionbar(player, "Size Shift reset because there was not enough room to restore it");
                }
            }
        }
    }

    private static boolean applyFactor(ServerPlayer player, double factor, boolean validateGrowth) {
        RealitySizeController.ModifierSnapshot previous = snapshotModifiers(player);
        writeModifiers(player, factor);
        player.refreshDimensions();
        if (validateGrowth && !player.serverLevel().noCollision(player)) {
            restoreModifiers(player, previous);
            player.refreshDimensions();
            return false;
        } else {
            return true;
        }
    }

    private static void writeModifiers(ServerPlayer player, double factor) {
        double largeTraversalFactor = Math.max(1.0, factor);
        replaceModifier(player.getAttribute(Attributes.SCALE), SCALE_MODIFIER_ID, factor);
        replaceModifier(player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE), BLOCK_REACH_MODIFIER_ID, factor);
        replaceModifier(player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE), ENTITY_REACH_MODIFIER_ID, factor);
        replaceModifier(player.getAttribute(Attributes.STEP_HEIGHT), STEP_HEIGHT_MODIFIER_ID, factor);
        replaceModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), MOVEMENT_SPEED_MODIFIER_ID, largeTraversalFactor);
        replaceModifier(player.getAttribute(Attributes.JUMP_STRENGTH), JUMP_STRENGTH_MODIFIER_ID, Math.sqrt(largeTraversalFactor));
        replaceModifier(player.getAttribute(Attributes.SAFE_FALL_DISTANCE), SAFE_FALL_DISTANCE_MODIFIER_ID, largeTraversalFactor);
    }

    private static void replaceModifier(AttributeInstance attribute, ResourceLocation modifierId, double factor) {
        if (attribute != null) {
            if (Math.abs(factor - 1.0) < 1.0E-5) {
                attribute.removeModifier(modifierId);
            } else {
                attribute.addOrReplacePermanentModifier(new AttributeModifier(modifierId, factor - 1.0, Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    private static RealitySizeController.ModifierSnapshot snapshotModifiers(ServerPlayer player) {
        return new RealitySizeController.ModifierSnapshot(
            getModifier(player.getAttribute(Attributes.SCALE), SCALE_MODIFIER_ID),
            getModifier(player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE), BLOCK_REACH_MODIFIER_ID),
            getModifier(player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE), ENTITY_REACH_MODIFIER_ID),
            getModifier(player.getAttribute(Attributes.STEP_HEIGHT), STEP_HEIGHT_MODIFIER_ID),
            getModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), MOVEMENT_SPEED_MODIFIER_ID),
            getModifier(player.getAttribute(Attributes.JUMP_STRENGTH), JUMP_STRENGTH_MODIFIER_ID),
            getModifier(player.getAttribute(Attributes.SAFE_FALL_DISTANCE), SAFE_FALL_DISTANCE_MODIFIER_ID)
        );
    }

    private static AttributeModifier getModifier(AttributeInstance attribute, ResourceLocation modifierId) {
        return attribute == null ? null : attribute.getModifier(modifierId);
    }

    private static void restoreModifiers(ServerPlayer player, RealitySizeController.ModifierSnapshot snapshot) {
        restoreModifier(player.getAttribute(Attributes.SCALE), SCALE_MODIFIER_ID, snapshot.scale());
        restoreModifier(player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE), BLOCK_REACH_MODIFIER_ID, snapshot.blockReach());
        restoreModifier(player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE), ENTITY_REACH_MODIFIER_ID, snapshot.entityReach());
        restoreModifier(player.getAttribute(Attributes.STEP_HEIGHT), STEP_HEIGHT_MODIFIER_ID, snapshot.stepHeight());
        restoreModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), MOVEMENT_SPEED_MODIFIER_ID, snapshot.movementSpeed());
        restoreModifier(player.getAttribute(Attributes.JUMP_STRENGTH), JUMP_STRENGTH_MODIFIER_ID, snapshot.jumpStrength());
        restoreModifier(player.getAttribute(Attributes.SAFE_FALL_DISTANCE), SAFE_FALL_DISTANCE_MODIFIER_ID, snapshot.safeFallDistance());
    }

    private static void restoreModifier(AttributeInstance attribute, ResourceLocation modifierId, AttributeModifier previous) {
        if (attribute != null) {
            attribute.removeModifier(modifierId);
            if (previous != null) {
                attribute.addOrReplacePermanentModifier(previous);
            }
        }
    }

    private static void clearModifiers(ServerPlayer player) {
        removeModifier(player.getAttribute(Attributes.SCALE), SCALE_MODIFIER_ID);
        removeModifier(player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE), BLOCK_REACH_MODIFIER_ID);
        removeModifier(player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE), ENTITY_REACH_MODIFIER_ID);
        removeModifier(player.getAttribute(Attributes.STEP_HEIGHT), STEP_HEIGHT_MODIFIER_ID);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), MOVEMENT_SPEED_MODIFIER_ID);
        removeModifier(player.getAttribute(Attributes.JUMP_STRENGTH), JUMP_STRENGTH_MODIFIER_ID);
        removeModifier(player.getAttribute(Attributes.SAFE_FALL_DISTANCE), SAFE_FALL_DISTANCE_MODIFIER_ID);
    }

    private static void removeModifier(AttributeInstance attribute, ResourceLocation modifierId) {
        if (attribute != null) {
            attribute.removeModifier(modifierId);
        }
    }

    private static double modifierFactor(AttributeInstance scale) {
        AttributeModifier modifier = scale.getModifier(SCALE_MODIFIER_ID);
        return modifier == null ? 1.0 : Mth.clamp(1.0 + modifier.amount(), 0.125, 8.0);
    }

    private static int consumeBudget(ServerPlayer player, int requestedSteps) {
        long tick = player.serverLevel().getGameTime();
        RealitySizeController.AdjustmentBudget budget = ADJUSTMENT_BUDGETS.computeIfAbsent(
            player.getUUID(), ignored -> new RealitySizeController.AdjustmentBudget()
        );
        if (budget.tick != tick) {
            budget.tick = tick;
            budget.usedSteps = 0;
        }

        int count = Math.min(Math.abs(requestedSteps), 4 - budget.usedSteps);
        if (count <= 0) {
            return 0;
        }

        budget.usedSteps += count;
        return requestedSteps < 0 ? -count : count;
    }

    private static void showAcceptedChange(ServerPlayer player) {
        float effectiveScale = player.getScale();
        AbilitySupport.actionbar(player, String.format(Locale.ROOT, "Reality size: %.2fx", effectiveScale));
        AbilityFx.attached(
            player,
            2,
            3,
            Mth.clamp(effectiveScale * 0.7F, 0.8F, 5.0F),
            0.9F,
            12,
            player.serverLevel().getGameTime() ^ player.getUUID().getLeastSignificantBits()
        );
    }

    @SubscribeEvent
    public static void onLogin(PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            restore(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            restore(player);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            restore(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent event) {
        ADJUSTMENT_BUDGETS.remove(event.getEntity().getUUID());
    }

    private static final class AdjustmentBudget {
        private long tick = Long.MIN_VALUE;
        private int usedSteps;
    }

    private record ModifierSnapshot(
        AttributeModifier scale,
        AttributeModifier blockReach,
        AttributeModifier entityReach,
        AttributeModifier stepHeight,
        AttributeModifier movementSpeed,
        AttributeModifier jumpStrength,
        AttributeModifier safeFallDistance
    ) {
    }
}
