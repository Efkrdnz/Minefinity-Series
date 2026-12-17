package net.efkrdnz.minefinitygauntlet.ability.stone;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import net.efkrdnz.minefinitygauntlet.ability.AbilityContext;
import net.efkrdnz.minefinitygauntlet.ability.AbilityHistory;
import net.efkrdnz.minefinitygauntlet.ability.AbilityState;
import net.efkrdnz.minefinitygauntlet.ability.AbilitySupport;
import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.ability.fx.AbilityFx;
import net.efkrdnz.minefinitygauntlet.network.PowerFxNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post;

public final class PowerAbilities {
    private static final int STONE = 1;
    private static final int MAX_VEIN_BLOCKS = 32;
    private static final int MAX_DEMOLITION_BLOCKS = 343;
    private static final float MAX_KINETIC_CHARGE = 100.0F;
    private static final ResourceLocation TITAN_SPEED_ID = ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "titan_strength_speed");
    private static final ResourceLocation TITAN_JUMP_ID = ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "titan_strength_jump");
    private static final AttributeModifier TITAN_SPEED = new AttributeModifier(TITAN_SPEED_ID, 2.5, Operation.ADD_MULTIPLIED_TOTAL);
    private static final AttributeModifier TITAN_JUMP = new AttributeModifier(TITAN_JUMP_ID, 1.5, Operation.ADD_MULTIPLIED_TOTAL);
    private static final float TITAN_LANDING_MINIMUM_DISTANCE = 2.5F;
    private static final Set<Block> SURGE_BLOCKS = Set.of(
        Blocks.FURNACE, Blocks.BLAST_FURNACE, Blocks.SMOKER, Blocks.BREWING_STAND, Blocks.CAMPFIRE, Blocks.SOUL_CAMPFIRE
    );

    private PowerAbilities() {
    }

    public static boolean use(AbilityContext context, int power) {
        switch (power) {
            case 5:
                veinBurst(context);
                break;
            case 6:
                quarryPalm(context);
                break;
            case 7:
                siegeDrill(context);
                break;
            case 8:
                powerForge(context);
                break;
            case 9:
                toolOvercharge(context);
                break;
            case 10:
                kineticBattery(context);
                break;
            case 11:
                impactGuard(context);
                break;
            case 12:
                redstoneInjector(context);
                break;
            case 13:
                machineSurge(context);
                break;
            case 14:
                powerBeacon(context);
                break;
            case 15:
                demolitionPattern(context);
                break;
            case 16:
                shockwave(context);
                break;
            case 17:
                momentumStrike(context);
                break;
            case 18:
                chargeTransfer(context);
                break;
            case 19:
                emergencyDischarge(context);
                break;
            case 20:
                titanStrength(context);
                break;
            default:
                return false;
        }

        return true;
    }

    public static void tick(AbilityContext context, int power) {
        switch (power) {
            case 7:
                tickSiegeDrill(context);
                break;
            case 11:
                tickImpactGuard(context);
        }
    }

    public static void release(ServerPlayer player, int stone, int power) {
        if (stone == 1) {
            CompoundTag root = AbilityState.data(player);
            if (power == 7) {
                root.putBoolean("PowerDrillActive", false);
                root.remove("PowerDrillProgress");
            }

            if (power == 11) {
                root.putBoolean("PowerImpactGuard", false);
            }
        }
    }

    static void tickPersistent(ServerPlayer player) {
        if (!GauntletStones.hasCarriedStone(player, 1)) {
            syncTitanMovement(player, false);
        } else {
            CompoundTag root = AbilityState.data(player);
            syncTitanMovement(player, root.getBoolean("PowerTitanStrengthActive"));
            long now = player.serverLevel().getGameTime();
            tickRedstonePulse(player, root, now);
            tickMachineSurge(player, root, now);
            tickPowerBeacon(player, root, now);
            if (root.getLong("PowerOverchargeUntil") < now) {
                root.remove("PowerOverchargeUntil");
            }
        }
    }

    static void cleanupPersistent(ServerPlayer player) {
        CompoundTag root = AbilityState.data(player);
        root.putBoolean("PowerImpactGuard", false);
        root.putBoolean("PowerDrillActive", false);
        syncTitanMovement(player, false);
        restoreRedstonePulse(player, root);
    }

    static void recordDamage(Post event) {
        float amount = event.getNewDamage();
        if (!(amount <= 0.0F)) {
            if (event.getEntity() instanceof ServerPlayer victim
                && GauntletStones.hasCarriedStone(victim, 1)
                && AbilityState.data(victim).getBoolean("PowerBatteryArmed")) {
                addCharge(victim, amount * 0.65F);
            }

            if (event.getSource().getEntity() instanceof ServerPlayer attacker
                && attacker != event.getEntity()
                && GauntletStones.hasCarriedStone(attacker, 1)
                && AbilityState.data(attacker).getBoolean("PowerBatteryArmed")) {
                addCharge(attacker, amount * 0.85F);
            }
        }
    }

    static void modifyIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer defender && GauntletStones.hasCarriedStone(defender, 1)) {
            applyImpactGuard(defender, event);
        }

        if (event.getSource().getEntity() instanceof ServerPlayer attacker && GauntletStones.hasCarriedStone(attacker, 1)) {
            applyMomentumStrike(attacker, event);
            applyTitanStrength(attacker, event);
        }
    }

    static void modifyKnockback(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && GauntletStones.hasCarriedStone(player, 1)) {
            CompoundTag root = AbilityState.data(player);
            if (root.getBoolean("PowerImpactGuard")) {
                float charge = kineticCharge(player);
                event.setStrength(event.getStrength() * Mth.clamp(0.42F - charge * 0.0025F, 0.12F, 0.42F));
            }
        }
    }

    private static void veinBurst(AbilityContext context) {
        ServerPlayer player = context.player();
        Optional<BlockPos> target = targetBlock(context, 12.0);
        if (target.isEmpty()) {
            AbilitySupport.actionbar(player, "Aim at an ore within 12 blocks");
        } else {
            BlockState originState = context.level().getBlockState(target.get());
            ItemStack tool = player.getOffhandItem();
            if (originState.is(net.neoforged.neoforge.common.Tags.Blocks.ORES) && !tool.isEmpty() && tool.isCorrectToolForDrops(originState)) {
                List<BlockPos> vein = collectVein(context, target.get(), originState.getBlock());
                if (vein.isEmpty()) {
                    AbilitySupport.actionbar(player, "No permitted ore blocks were found");
                } else if (begin(player, 5, 100, Math.max(1, (vein.size() + 7) / 8), 0.75F)) {
                    AbilityHistory.capture(player, "PowerVeinBurstUndo", vein);
                    int mined = mineBlocks(player, vein, tool, true);
                    if (mined > 0) {
                        tool.hurtAndBreak(mined, player, EquipmentSlot.OFFHAND);
                    }

                    Vec3 center = Vec3.atCenterOf(target.get());
                    AbilityFx.burst(context.level(), center, 1, 8, Math.min(6.0F, 2.0F + mined * 0.12F), 1.15F, 34, seed(context, 5));
                    AbilitySupport.actionbar(player, "Vein Burst mined " + mined + " ore block" + (mined == 1 ? "" : "s"));
                }
            } else {
                AbilitySupport.actionbar(player, "Vein Burst needs an ore and a suitable off-hand tool");
            }
        }
    }

    private static void quarryPalm(AbilityContext context) {
        ServerPlayer player = context.player();
        Optional<BlockHitResult> target = targetBlockHit(context, 10.0);
        if (target.isEmpty()) {
            AbilitySupport.actionbar(player, "Aim at the center of the quarry plane");
        } else {
            ItemStack tool = player.getOffhandItem();
            if (tool.isEmpty()) {
                AbilitySupport.actionbar(player, "Hold a suitable mining tool in your off hand");
            } else {
                List<BlockPos> plane = plane(target.get().getBlockPos(), target.get().getDirection())
                    .stream()
                    .filter(
                        pos -> {
                            BlockState state = context.level().getBlockState(pos);
                            return AbilitySupport.safeForBulkEdit(player, pos)
                                && !state.is(net.neoforged.neoforge.common.Tags.Blocks.ORES)
                                && state.getDestroySpeed(context.level(), pos) <= 20.0F
                                && tool.isCorrectToolForDrops(state);
                        }
                    )
                    .toList();
                if (plane.isEmpty()) {
                    AbilitySupport.actionbar(player, "The quarry plane contains no ordinary permitted blocks");
                } else if (begin(player, 6, 70, 2, 0.5F)) {
                    AbilityHistory.capture(player, "PowerQuarryPalmUndo", plane);
                    int mined = mineBlocks(player, plane, tool, true);
                    if (mined > 0) {
                        tool.hurtAndBreak(mined, player, EquipmentSlot.OFFHAND);
                    }

                    AbilityFx.area(context.level(), Vec3.atCenterOf(target.get().getBlockPos()), 1, 8, 2.4F, 1.05F, 30, seed(context, 6));
                    AbilitySupport.actionbar(player, "Quarry Palm mined " + mined + " block" + (mined == 1 ? "" : "s"));
                }
            }
        }
    }

    private static void siegeDrill(AbilityContext context) {
        ServerPlayer player = context.player();
        Optional<BlockPos> target = targetBlock(context, 12.0);
        if (!target.isEmpty() && AbilitySupport.safeForBulkEdit(player, target.get())) {
            BlockState state = context.level().getBlockState(target.get());
            ItemStack tool = player.getOffhandItem();
            if (tool.isEmpty() || !tool.isCorrectToolForDrops(state)) {
                AbilitySupport.actionbar(player, "Siege Drill needs a suitable off-hand tool");
            } else if (begin(player, 7, 120, 2, 0.5F)) {
                CompoundTag root = AbilityState.data(player);
                AbilityState.putPosition(root, "PowerDrill", context.level(), target.get());
                root.putBoolean("PowerDrillActive", true);
                root.putFloat("PowerDrillProgress", 0.0F);
                root.putString("PowerDrillBlock", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
                AbilityFx.beam(context.level(), player.getEyePosition(), Vec3.atCenterOf(target.get()), 1, 2, 0.55F, 1.0F, 24, seed(context, 7));
                AbilitySupport.actionbar(player, "Hold aim to focus the Siege Drill");
            }
        } else {
            AbilitySupport.actionbar(player, "Aim at one permitted breakable block");
        }
    }

    private static void tickSiegeDrill(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        if (root.getBoolean("PowerDrillActive")) {
            Optional<AbilityState.SavedPosition> saved = AbilityState.getPosition(root, "PowerDrill");
            if (!saved.isEmpty() && saved.get().is(context.level().dimension())) {
                BlockPos pos = saved.get().pos();
                BlockState state = context.level().getBlockState(pos);
                BlockHitResult aim = AbilitySupport.rayBlock(player, 12.0, Fluid.NONE);
                if (aim.getType() == Type.BLOCK
                    && aim.getBlockPos().equals(pos)
                    && AbilitySupport.safeForBulkEdit(player, pos)
                    && BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(root.getString("PowerDrillBlock"))) {
                    ItemStack tool = player.getOffhandItem();
                    if (!tool.isEmpty() && tool.isCorrectToolForDrops(state)) {
                        float progress = root.getFloat("PowerDrillProgress") + Mth.clamp(tool.getDestroySpeed(state) / 3.0F, 0.5F, 6.0F);
                        float required = Mth.clamp(state.getDestroySpeed(context.level(), pos) * 12.0F, 35.0F, 180.0F);
                        root.putFloat("PowerDrillProgress", progress);
                        if (player.tickCount % 4 == 0) {
                            float intensity = Mth.clamp(progress / required, 0.35F, 1.4F);
                            AbilityFx.beam(
                                context.level(),
                                player.getEyePosition().add(player.getLookAngle()),
                                Vec3.atCenterOf(pos),
                                1,
                                2,
                                0.4F + intensity * 0.18F,
                                intensity,
                                8,
                                seed(context, 7) + player.tickCount
                            );
                            AbilityFx.ring(context.level(), Vec3.atCenterOf(pos), 1, 8, 1.0F + intensity, intensity, 9, seed(context, 7) - player.tickCount);
                        }

                        if (!(progress < required)) {
                            AbilityHistory.capture(player, "PowerSiegeDrillUndo", List.of(pos));
                            int mined = mineBlocks(player, List.of(pos), tool, true);
                            if (mined > 0) {
                                tool.hurtAndBreak(2, player, EquipmentSlot.OFFHAND);
                            }

                            root.putBoolean("PowerDrillActive", false);
                            AbilityFx.burst(context.level(), Vec3.atCenterOf(pos), 1, 8, 3.5F, 1.4F, 38, seed(context, 7));
                            AbilitySupport.actionbar(player, mined > 0 ? "Siege Drill breached the block" : "Siege Drill was denied at completion");
                        }
                    } else {
                        root.putBoolean("PowerDrillActive", false);
                    }
                } else {
                    root.putBoolean("PowerDrillActive", false);
                    AbilitySupport.actionbar(player, "Siege Drill focus lost");
                }
            } else {
                root.putBoolean("PowerDrillActive", false);
            }
        }
    }

    private static void powerForge(AbilityContext context) {
        ServerPlayer player = context.player();
        if (begin(player, 8, 600, 4, 1.0F)) {
            int affected = 0;

            for (ServerPlayer ally : context.level().players()) {
                if (!(ally.distanceToSqr(player) > 144.0) && AbilitySupport.allied(player, ally)) {
                    ally.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 400, 1, false, true));
                    affected++;
                }
            }

            AbilityFx.area(context.level(), player.position(), 1, 0, 12.0F, 1.05F, 400, seed(context, 8));
            AbilitySupport.actionbar(player, "Power Forge empowered " + affected + " allied miner" + (affected == 1 ? "" : "s"));
        }
    }

    private static void toolOvercharge(AbilityContext context) {
        ServerPlayer player = context.player();
        ItemStack tool = player.getOffhandItem();
        if (tool.isEmpty() || !tool.isDamageableItem()) {
            AbilitySupport.actionbar(player, "Hold a damageable tool in your off hand");
        } else if (begin(player, 9, 500, 3, 0.75F)) {
            AbilityState.data(player).putLong("PowerOverchargeUntil", context.level().getGameTime() + 300L);
            player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 300, 2, false, true));
            tool.hurtAndBreak(3, player, EquipmentSlot.OFFHAND);
            AbilityFx.attached(player, 1, 2, 1.15F, 1.0F, 300, seed(context, 9));
            AbilityFx.trail(player, 1, 0, 0.8F, 0.85F, 80, seed(context, 9) + 1L);
            AbilitySupport.message(player, "Tool overcharged for 15 seconds; durability was consumed up front");
        }
    }

    private static void kineticBattery(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        boolean armed = !root.getBoolean("PowerBatteryArmed");
        root.putBoolean("PowerBatteryArmed", armed);
        AbilityFx.ring(context.level(), player.position().add(0.0, 0.8, 0.0), 1, armed ? 0 : 10, 2.0F, 0.9F, 28, seed(context, 10));
        AbilitySupport.message(player, "Kinetic Battery " + (armed ? "armed" : "disarmed") + " — " + Math.round(kineticCharge(player)) + "% charge");
    }

    private static void impactGuard(AbilityContext context) {
        ServerPlayer player = context.player();
        if (kineticCharge(player) < 1.0F) {
            AbilitySupport.actionbar(player, "Kinetic Battery has no stored charge");
        } else if (AbilityState.beginCooldown(player, 1, 11, 20)) {
            AbilityState.data(player).putBoolean("PowerImpactGuard", true);
            AbilityFx.attached(player, 1, 11, 1.55F, 1.15F, 30, seed(context, 11));
            AbilitySupport.actionbar(player, "Hold Use to maintain Impact Guard");
        }
    }

    private static void tickImpactGuard(AbilityContext context) {
        CompoundTag root = AbilityState.data(context.player());
        if (root.getBoolean("PowerImpactGuard")) {
            if (kineticCharge(context.player()) <= 0.0F) {
                root.putBoolean("PowerImpactGuard", false);
                AbilitySupport.actionbar(context.player(), "Impact Guard exhausted the battery");
            } else {
                if (context.player().tickCount % 10 == 0) {
                    AbilityFx.attached(context.player(), 1, 11, 1.55F, 0.8F, 14, seed(context, 11) + context.player().tickCount);
                }
            }
        }
    }

    private static void redstoneInjector(AbilityContext context) {
        if (context.blockUse() && context.clickedPos() != null) {
            ServerPlayer player = context.player();
            BlockPos pos = context.clickedPos();
            BlockState state = context.level().getBlockState(pos);
            if (AbilitySupport.canEdit(player, pos, context.face()) && !state.hasBlockEntity()) {
                int strength = context.sneaking() ? 8 : 15;
                int duration = context.sneaking() ? 100 : 20;
                BlockState powered;
                if (state.hasProperty(BlockStateProperties.POWERED)) {
                    powered = state.setValue(BlockStateProperties.POWERED, true);
                } else {
                    if (!state.hasProperty(BlockStateProperties.POWER)) {
                        AbilitySupport.actionbar(player, "That block has no injectable redstone state");
                        return;
                    }

                    powered = state.setValue(BlockStateProperties.POWER, strength);
                }

                CompoundTag root = AbilityState.data(player);
                if (!canRestoreRedstonePulse(player, root)) {
                    AbilitySupport.actionbar(player, "The previous injected block is not loaded yet");
                } else if (begin(player, 12, duration + 20, 1, 0.25F)) {
                    if (restoreRedstonePulse(player, root)) {
                        AbilityState.putPosition(root, "PowerPulse", context.level(), pos);
                        root.put("PowerPulseState", NbtUtils.writeBlockState(state));
                        root.put("PowerPulseInjectedState", NbtUtils.writeBlockState(powered));
                        root.putLong("PowerPulseUntil", context.level().getGameTime() + duration);
                        context.level().setBlock(pos, powered, 3);
                        context.level().updateNeighborsAt(pos, powered.getBlock());
                        AbilityFx.marker(context.level(), Vec3.atCenterOf(pos), 1, 0, 1.7F, 1.1F, duration, seed(context, 12));
                        AbilitySupport.actionbar(player, "Injected strength " + strength + " for " + AbilityState.formatTicks(duration));
                    }
                }
            } else {
                AbilitySupport.actionbar(player, "The target is protected or stores block data");
            }
        } else {
            AbilitySupport.actionbar(context.player(), "Use on a redstone-capable block");
        }
    }

    private static void machineSurge(AbilityContext context) {
        if (context.blockUse() && context.clickedPos() != null) {
            ServerPlayer player = context.player();
            BlockPos pos = context.clickedPos();
            BlockState state = context.level().getBlockState(pos);
            if (!SURGE_BLOCKS.contains(state.getBlock())
                || !(state.getBlock() instanceof EntityBlock)
                || context.level().getBlockEntity(pos) == null
                || !AbilitySupport.canEdit(player, pos, context.face())) {
                AbilitySupport.actionbar(player, "Compatible machines: furnaces, smokers, brewing stands, and campfires");
            } else if (begin(player, 13, 500, 4, 1.0F)) {
                CompoundTag root = AbilityState.data(player);
                AbilityState.putPosition(root, "PowerMachineSurge", context.level(), pos);
                root.putLong("PowerMachineSurgeUntil", context.level().getGameTime() + 160L);
                AbilityFx.marker(context.level(), Vec3.atCenterOf(pos), 1, 2, 2.0F, 1.1F, 160, seed(context, 13));
                AbilitySupport.message(player, "Machine surged to double ticking speed for 8 seconds");
            }
        } else {
            AbilitySupport.actionbar(context.player(), "Use on a compatible loaded machine");
        }
    }

    private static void powerBeacon(AbilityContext context) {
        if (context.blockUse() && context.clickedPos() != null) {
            ServerPlayer player = context.player();
            if (AbilitySupport.canEdit(player, context.clickedPos(), context.face()) && begin(player, 14, 800, 5, 1.25F)) {
                CompoundTag root = AbilityState.data(player);
                AbilityState.putPosition(root, "PowerBeacon", context.level(), context.clickedPos());
                root.putLong("PowerBeaconUntil", context.level().getGameTime() + 600L);
                AbilityFx.area(context.level(), Vec3.atCenterOf(context.clickedPos()), 1, 0, 10.0F, 1.05F, 600, seed(context, 14));
                AbilitySupport.message(player, "Power Beacon active for 30 seconds");
            }
        } else {
            AbilitySupport.actionbar(context.player(), "Use on a block to place the Power Beacon aura");
        }
    }

    private static void demolitionPattern(AbilityContext context) {
        if (context.blockUse() && context.clickedPos() != null) {
            ServerPlayer player = context.player();
            BlockPos clicked = context.clickedPos();
            CompoundTag root = AbilityState.data(player);
            if (!AbilitySupport.canEdit(player, clicked, context.face())) {
                AbilitySupport.actionbar(player, "You cannot select that block");
            } else if (context.sneaking() || AbilityState.getPosition(root, "PowerDemolitionA").isEmpty()) {
                AbilityState.putPosition(root, "PowerDemolitionA", context.level(), clicked);
                AbilityState.removePosition(root, "PowerDemolitionB");
                AbilityFx.marker(context.level(), Vec3.atCenterOf(clicked), 1, 13, 1.6F, 0.9F, 32, seed(context, 15));
                AbilitySupport.message(player, "Demolition corner A set at " + format(clicked));
            } else if (AbilityState.getPosition(root, "PowerDemolitionB").isEmpty()) {
                BlockPos first = AbilityState.getPosition(root, "PowerDemolitionA").orElseThrow().pos();
                if (volume(first, clicked) <= 343 && axisLength(first, clicked) <= 7) {
                    AbilityState.putPosition(root, "PowerDemolitionB", context.level(), clicked);
                    AbilityFx.beam(context.level(), Vec3.atCenterOf(first), Vec3.atCenterOf(clicked), 1, 13, 0.45F, 0.9F, 40, seed(context, 15));
                    AbilitySupport.message(player, "Corner B set; Use once more to confirm the visible demolition");
                } else {
                    AbilitySupport.actionbar(player, "Demolition Pattern is limited to 343 blocks and seven per axis");
                }
            } else {
                AbilityState.SavedPosition firstSaved = AbilityState.getPosition(root, "PowerDemolitionA").orElseThrow();
                AbilityState.SavedPosition secondSaved = AbilityState.getPosition(root, "PowerDemolitionB").orElseThrow();
                if (firstSaved.is(context.level().dimension()) && secondSaved.is(context.level().dimension())) {
                    List<BlockPos> selected = positions(firstSaved.pos(), secondSaved.pos());

                    for (BlockPos pos : selected) {
                        BlockState state = context.level().getBlockState(pos);
                        if (!state.isAir() && !AbilitySupport.safeForBulkEdit(player, pos)) {
                            AbilitySupport.actionbar(player, "Demolition blocked by protected block at " + format(pos));
                            return;
                        }

                        if (state.isAir() && !AbilitySupport.canEdit(player, pos, Direction.UP)) {
                            AbilitySupport.actionbar(player, "Demolition volume crosses a protected area");
                            return;
                        }
                    }

                    List<BlockPos> breakable = selected.stream().filter(pos -> !context.level().getBlockState(pos).isAir()).toList();
                    if (breakable.isEmpty()) {
                        AbilitySupport.actionbar(player, "The demolition volume is empty");
                    } else if (begin(player, 15, 500, Math.min(8, 2 + breakable.size() / 24), 1.5F)) {
                        AbilityHistory.capture(player, "PowerDemolitionUndo", selected);
                        ItemStack tool = player.getOffhandItem();
                        int mined = mineBlocks(player, breakable, tool, !tool.isEmpty());
                        if (!tool.isEmpty() && tool.isDamageableItem() && mined > 0) {
                            tool.hurtAndBreak(Math.max(1, mined / 3), player, EquipmentSlot.OFFHAND);
                        }

                        AbilityState.removePosition(root, "PowerDemolitionA");
                        AbilityState.removePosition(root, "PowerDemolitionB");
                        Vec3 center = Vec3.atCenterOf(firstSaved.pos()).add(Vec3.atCenterOf(secondSaved.pos())).scale(0.5);
                        float effectRadius = Math.max(5.0F, axisLength(firstSaved.pos(), secondSaved.pos()) * 1.45F);
                        AbilityFx.area(context.level(), center, 1, 8, effectRadius, 2.0F, 72, seed(context, 15));
                        AbilityFx.ring(context.level(), center, 1, 13, effectRadius * 1.15F, 1.85F, 62, seed(context, 15) + 1L);
                        AbilityFx.burst(context.level(), center, 1, 2, effectRadius * 0.85F, 2.2F, 58, seed(context, 15) + 2L);
                        AbilitySupport.actionbar(player, "Demolished " + mined + " permitted block" + (mined == 1 ? "" : "s"));
                    }
                } else {
                    AbilitySupport.actionbar(player, "Demolition selection belongs to another dimension");
                }
            }
        } else {
            AbilitySupport.actionbar(context.player(), "Use on blocks to mark and confirm the demolition volume");
        }
    }

    private static void shockwave(AbilityContext context) {
        ServerPlayer player = context.player();
        if (begin(player, 16, 100, 2, 0.5F)) {
            Vec3 center = player.position().add(0.0, 0.6, 0.0);
            int pushed = 0;

            for (Entity entity : AbilitySupport.entities(context.level(), center, 10.0, entityx -> entityx != player && !entityx.isSpectator())) {
                Vec3 away = entity.position().subtract(center);
                double distance = Math.max(1.0, away.length());
                Vec3 impulse = away.normalize().scale(1.55 * (1.0 - Math.min(0.75, distance / 14.0))).add(0.0, 0.2, 0.0);
                entity.push(impulse.x, impulse.y, impulse.z);
                entity.hurtMarked = true;
                pushed++;
            }

            AbilityFx.burst(context.level(), center, 1, 0, 10.0F, 1.2F, 30, seed(context, 16));
            AbilitySupport.actionbar(player, "Shockwave displaced " + pushed + " entit" + (pushed == 1 ? "y" : "ies"));
        }
    }

    private static void momentumStrike(AbilityContext context) {
        ServerPlayer player = context.player();
        if (begin(player, 17, 80, 1, 0.25F)) {
            CompoundTag root = AbilityState.data(player);
            root.putLong("PowerMomentumUntil", context.level().getGameTime() + 100L);
            root.putFloat("PowerMomentumBaseSpeed", (float)player.getDeltaMovement().horizontalDistance());
            AbilityFx.trail(player, 1, 2, 0.9F, 1.05F, 100, seed(context, 17));
            AbilitySupport.actionbar(player, "Momentum Strike armed for 5 seconds");
        }
    }

    private static void chargeTransfer(AbilityContext context) {
        ServerPlayer player = context.player();
        ItemStack item = player.getOffhandItem();
        if (item.isEmpty()) {
            AbilitySupport.actionbar(player, "Hold the supported charge item in your off hand");
        } else {
            CompoundTag itemData = item.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            float itemCharge = Mth.clamp(itemData.getFloat("MinefinityPowerCharge"), 0.0F, 100.0F);
            float battery = kineticCharge(player);
            float moved;
            if (context.sneaking()) {
                moved = Math.min(25.0F, Math.min(itemCharge, 100.0F - battery));
                if (moved <= 0.0F) {
                    AbilitySupport.actionbar(player, "The item has no transferable charge or the battery is full");
                    return;
                }
            } else {
                moved = Math.min(25.0F, Math.min(battery, 100.0F - itemCharge));
                if (moved <= 0.0F) {
                    AbilitySupport.actionbar(player, "The battery has no transferable charge or the item is full");
                    return;
                }
            }

            if (AbilityState.beginCooldown(player, 1, 18, 10)) {
                if (context.sneaking()) {
                    itemCharge -= moved;
                    setCharge(player, battery + moved);
                } else {
                    itemCharge += moved;
                    setCharge(player, battery - moved);
                }

                itemData.putFloat("MinefinityPowerCharge", itemCharge);
                CustomData.set(DataComponents.CUSTOM_DATA, item, itemData);
                AbilityFx.attached(player, 1, 0, 0.9F, 0.95F, 26, seed(context, 18));
                AbilityFx.ring(context.level(), player.position().add(0.0, 0.8, 0.0), 1, 0, 1.6F, 0.85F, 22, seed(context, 18) + (context.sneaking() ? 1 : -1));
                AbilitySupport.message(
                    player,
                    "Transferred " + Math.round(moved) + "% charge; battery " + Math.round(kineticCharge(player)) + "%, item " + Math.round(itemCharge) + "%"
                );
            }
        }
    }

    private static void emergencyDischarge(AbilityContext context) {
        ServerPlayer player = context.player();
        float charge = kineticCharge(player);
        if (charge < 10.0F) {
            AbilitySupport.actionbar(player, "Emergency Discharge requires at least 10% charge");
        } else if (begin(player, 19, 600, 0, 0.0F)) {
            setCharge(player, 0.0F);
            player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            player.removeEffect(MobEffects.DIG_SLOWDOWN);
            player.removeEffect(MobEffects.WEAKNESS);
            player.removeEffect(MobEffects.LEVITATION);
            player.removeEffect(MobEffects.DARKNESS);
            player.setDeltaMovement(player.getDeltaMovement().add(0.0, 0.45, 0.0));
            player.hurtMarked = true;
            double radius = Math.min(15.0, 5.0 + charge * 0.1);

            for (Entity entity : AbilitySupport.entities(context.level(), player.position(), radius, entityx -> entityx != player && !entityx.isSpectator())) {
                Vec3 away = entity.position().subtract(player.position());
                if (away.lengthSqr() < 0.01) {
                    away = new Vec3(0.0, 1.0, 0.0);
                }

                double strength = 0.8 + charge / 55.0;
                Vec3 impulse = away.normalize().scale(strength).add(0.0, 0.28, 0.0);
                entity.push(impulse.x, impulse.y, impulse.z);
                entity.hurtMarked = true;
            }

            AbilityFx.burst(context.level(), player.position().add(0.0, 0.7, 0.0), 1, 2, (float)radius, 1.8F, 46, seed(context, 19));
            AbilitySupport.message(player, "Emergency Discharge spent " + Math.round(charge) + "% kinetic charge");
        }
    }

    private static void titanStrength(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        boolean active = !root.getBoolean("PowerTitanStrengthActive");
        root.putBoolean("PowerTitanStrengthActive", active);
        syncTitanMovement(player, active);
        AbilityFx.attached(player, 1, active ? 2 : 12, 1.35F, 1.2F, 34, seed(context, 20));
        AbilityFx.ring(context.level(), player.position().add(0.0, 0.15, 0.0), 1, active ? 8 : 12, 2.6F, 1.15F, 30, seed(context, 20) ^ (active ? 1L : -1L));
        AbilitySupport.actionbar(player, "Titan Strength " + (active ? "enabled — speed, titan jumps, and impact landings active" : "disabled"));
    }

    static void handleTitanLanding(final ServerPlayer player, LivingFallEvent event) {
        if (GauntletStones.hasCarriedStone(player, 1) && AbilityState.data(player).getBoolean("PowerTitanStrengthActive") && !(event.getDistance() < 2.5F)) {
            event.setDamageMultiplier(0.0F);
            ServerLevel level = player.serverLevel();
            float explosionPower = Mth.clamp(4.0F + (event.getDistance() - 2.5F) * 0.18F, 4.0F, 7.0F);
            ExplosionDamageCalculator calculator = new ExplosionDamageCalculator() {
                @Override
                public boolean shouldDamageEntity(Explosion explosion, Entity target) {
                    return target != player && super.shouldDamageEntity(explosion, target);
                }

                @Override
                public float getEntityDamageAmount(Explosion explosion, Entity target) {
                    return Math.min(26.0F, super.getEntityDamageAmount(explosion, target) * 0.55F);
                }

                @Override
                public float getKnockbackMultiplier(Entity target) {
                    return target == player ? 0.0F : 1.65F;
                }
            };
            Vec3 impact = player.position().add(0.0, 0.08, 0.0);
            level.explode(player, level.damageSources().explosion(player, player), calculator, impact, explosionPower, false, ExplosionInteraction.NONE);
            PowerFxNetwork.sendAt(level, PowerFxNetwork.FxType.LANDING_IMPACT, impact, Mth.clamp(explosionPower / 4.0F, 1.0F, 1.75F));
        }
    }

    private static void syncTitanMovement(ServerPlayer player, boolean active) {
        AttributeInstance movement = player.getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
        if (active) {
            if (movement != null) {
                movement.addOrUpdateTransientModifier(TITAN_SPEED);
            }

            if (jump != null) {
                jump.addOrUpdateTransientModifier(TITAN_JUMP);
            }
        } else {
            if (movement != null) {
                movement.removeModifier(TITAN_SPEED_ID);
            }

            if (jump != null) {
                jump.removeModifier(TITAN_JUMP_ID);
            }
        }
    }

    private static void applyImpactGuard(ServerPlayer defender, LivingIncomingDamageEvent event) {
        CompoundTag root = AbilityState.data(defender);
        if (root.getBoolean("PowerImpactGuard")) {
            float charge = kineticCharge(defender);
            if (charge <= 0.0F) {
                root.putBoolean("PowerImpactGuard", false);
            } else {
                float spent = Math.min(charge, Math.max(2.0F, event.getAmount() * 2.0F));
                float reduction = Mth.clamp(0.28F + spent / 100.0F, 0.28F, 0.68F);
                event.setAmount(event.getAmount() * (1.0F - reduction));
                event.setInvulnerabilityTicks(12);
                setCharge(defender, charge - spent);
                AbilityFx.burst(
                    defender.serverLevel(),
                    defender.position().add(0.0, 0.9, 0.0),
                    1,
                    11,
                    2.2F,
                    0.8F + reduction,
                    18,
                    defender.getUUID().getMostSignificantBits() ^ defender.serverLevel().getGameTime()
                );
            }
        }
    }

    private static void applyMomentumStrike(ServerPlayer attacker, LivingIncomingDamageEvent event) {
        CompoundTag root = AbilityState.data(attacker);
        long now = attacker.serverLevel().getGameTime();
        if (root.getLong("PowerMomentumUntil") >= now) {
            root.remove("PowerMomentumUntil");
            float charge = kineticCharge(attacker);
            float chargeSpent = Math.min(20.0F, charge);
            setCharge(attacker, charge - chargeSpent);
            double speed = Math.max(root.getFloat("PowerMomentumBaseSpeed"), attacker.getDeltaMovement().horizontalDistance());
            float bonus = (float)Math.min(10.0, 2.0 + speed * 7.0 + Math.min(4.0, attacker.fallDistance * 0.35) + chargeSpent * 0.08);
            event.setAmount(event.getAmount() + bonus);
            LivingEntity target = event.getEntity();
            Vec3 push = attacker.getLookAngle().normalize().scale(0.75 + bonus * 0.06);
            target.push(push.x, 0.18 + push.y * 0.25, push.z);
            target.hurtMarked = true;
            AbilityFx.tether(attacker, target, 1, 2, 0.75F, 1.35F, 24, attacker.getUUID().getLeastSignificantBits() ^ now);
            AbilityFx.burst(
                attacker.serverLevel(),
                target.position().add(0.0, target.getBbHeight() * 0.5, 0.0),
                1,
                8,
                3.2F,
                1.4F,
                28,
                attacker.getUUID().getMostSignificantBits() ^ now
            );
        }
    }

    private static void applyTitanStrength(final ServerPlayer attacker, LivingIncomingDamageEvent event) {
        if (AbilityState.data(attacker).getBoolean("PowerTitanStrengthActive")
            && event.getSource().is(DamageTypeTags.IS_PLAYER_ATTACK)
            && !event.getSource().is(DamageTypeTags.IS_EXPLOSION)
            && event.getSource().getDirectEntity() == attacker) {
            ItemStack strikingHand = attacker.getMainHandItem();
            if (strikingHand.isEmpty() || GauntletAccess.isGauntlet(strikingHand)) {
                float attackStrength = attacker.getAttackStrengthScale(0.5F);
                if (!(attackStrength < 0.85F)) {
                    final LivingEntity primaryTarget = event.getEntity();
                    float directDamage = 32.0F + 8.0F * attackStrength;
                    event.setAmount(Math.max(event.getAmount(), directDamage));
                    Vec3 impact = primaryTarget.position().add(0.0, primaryTarget.getBbHeight() * 0.5, 0.0);
                    ExplosionDamageCalculator calculator = new ExplosionDamageCalculator() {
                        @Override
                        public boolean shouldDamageEntity(Explosion explosion, Entity target) {
                            return target != attacker && target != primaryTarget && super.shouldDamageEntity(explosion, target);
                        }

                        @Override
                        public float getEntityDamageAmount(Explosion explosion, Entity target) {
                            return Math.min(18.0F, super.getEntityDamageAmount(explosion, target) * 0.42F);
                        }

                        @Override
                        public float getKnockbackMultiplier(Entity target) {
                            if (target == attacker) {
                                return 0.0F;
                            } else {
                                return target == primaryTarget ? 2.2F : 1.4F;
                            }
                        }
                    };
                    attacker.serverLevel()
                        .explode(
                            attacker,
                            attacker.serverLevel().damageSources().explosion(attacker, attacker),
                            calculator,
                            impact,
                            5.0F,
                            false,
                            ExplosionInteraction.NONE
                        );
                    AbilityFx.burst(
                        attacker.serverLevel(),
                        impact,
                        1,
                        2,
                        6.0F,
                        1.75F,
                        38,
                        attacker.getUUID().getMostSignificantBits() ^ attacker.serverLevel().getGameTime()
                    );
                }
            }
        }
    }

    private static void tickRedstonePulse(ServerPlayer player, CompoundTag root, long now) {
        if (root.contains("PowerPulseUntil", 4)) {
            if (root.getLong("PowerPulseUntil") <= now) {
                restoreRedstonePulse(player, root);
            }
        }
    }

    private static boolean canRestoreRedstonePulse(ServerPlayer player, CompoundTag root) {
        if (!root.contains("PowerPulseUntil", 4)) {
            return true;
        }

        Optional<AbilityState.SavedPosition> saved = AbilityState.getPosition(root, "PowerPulse");
        if (saved.isEmpty()) {
            return true;
        }

        ServerLevel level = player.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, saved.get().dimension()));
        return level != null && level.hasChunkAt(saved.get().pos());
    }

    private static boolean restoreRedstonePulse(ServerPlayer player, CompoundTag root) {
        if (!root.contains("PowerPulseUntil", 4)) {
            return true;
        }

        Optional<AbilityState.SavedPosition> saved = AbilityState.getPosition(root, "PowerPulse");
        if (saved.isPresent()) {
            ServerLevel level = player.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, saved.get().dimension()));
            if (level == null || !level.hasChunkAt(saved.get().pos())) {
                return false;
            }

            if (root.contains("PowerPulseState", 10) && root.contains("PowerPulseInjectedState", 10)) {
                BlockState previous = NbtUtils.readBlockState(
                    level.registryAccess().lookupOrThrow(BuiltInRegistries.BLOCK.key()), root.getCompound("PowerPulseState")
                );
                BlockState injected = NbtUtils.readBlockState(
                    level.registryAccess().lookupOrThrow(BuiltInRegistries.BLOCK.key()), root.getCompound("PowerPulseInjectedState")
                );
                if (level.getBlockState(saved.get().pos()).equals(injected)) {
                    level.setBlock(saved.get().pos(), previous, 3);
                    level.updateNeighborsAt(saved.get().pos(), previous.getBlock());
                }
            }
        }

        AbilityState.removePosition(root, "PowerPulse");
        root.remove("PowerPulseState");
        root.remove("PowerPulseInjectedState");
        root.remove("PowerPulseUntil");
        return true;
    }

    private static void tickMachineSurge(ServerPlayer player, CompoundTag root, long now) {
        if (root.contains("PowerMachineSurgeUntil", 4)) {
            if (root.getLong("PowerMachineSurgeUntil") <= now) {
                AbilityState.removePosition(root, "PowerMachineSurge");
                root.remove("PowerMachineSurgeUntil");
            } else {
                Optional<AbilityState.SavedPosition> saved = AbilityState.getPosition(root, "PowerMachineSurge");
                if (!saved.isEmpty() && saved.get().is(player.serverLevel().dimension()) && player.serverLevel().hasChunkAt(saved.get().pos())) {
                    BlockPos pos = saved.get().pos();
                    BlockState state = player.serverLevel().getBlockState(pos);
                    BlockEntity blockEntity = player.serverLevel().getBlockEntity(pos);
                    if (SURGE_BLOCKS.contains(state.getBlock()) && blockEntity != null && state.getBlock() instanceof EntityBlock entityBlock) {
                        tickBlockEntity(entityBlock, player.serverLevel(), pos, state, blockEntity);
                        if (player.tickCount % 20 == 0) {
                            AbilityFx.marker(
                                player.serverLevel(), Vec3.atCenterOf(pos), 1, 2, 1.8F, 0.65F, 24, player.getUUID().getLeastSignificantBits() ^ now
                            );
                        }
                    } else {
                        root.remove("PowerMachineSurgeUntil");
                    }
                }
            }
        }
    }

    private static void tickBlockEntity(EntityBlock block, ServerLevel level, BlockPos pos, BlockState state, BlockEntity blockEntity) {
        BlockEntityTicker ticker = block.getTicker(level, state, blockEntity.getType());
        if (ticker != null) {
            ticker.tick(level, pos, state, blockEntity);
        }
    }

    private static void tickPowerBeacon(ServerPlayer owner, CompoundTag root, long now) {
        if (root.contains("PowerBeaconUntil", 4)) {
            if (root.getLong("PowerBeaconUntil") <= now) {
                AbilityState.removePosition(root, "PowerBeacon");
                root.remove("PowerBeaconUntil");
            } else {
                Optional<AbilityState.SavedPosition> saved = AbilityState.getPosition(root, "PowerBeacon");
                if (!saved.isEmpty() && saved.get().is(owner.serverLevel().dimension())) {
                    Vec3 center = Vec3.atCenterOf(saved.get().pos());
                    if (owner.tickCount % 20 == 0) {
                        for (ServerPlayer ally : owner.serverLevel().players()) {
                            if (ally.distanceToSqr(center) <= 100.0 && AbilitySupport.allied(owner, ally)) {
                                ally.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 45, 0, false, true));
                                ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 45, 0, false, true));
                            }
                        }
                    }

                    if (owner.tickCount % 40 == 0) {
                        AbilityFx.area(owner.serverLevel(), center, 1, 0, 10.0F, 0.55F, 45, owner.getUUID().getMostSignificantBits() ^ now);
                    }
                }
            }
        }
    }

    private static List<BlockPos> collectVein(AbilityContext context, BlockPos origin, Block targetBlock) {
        List<BlockPos> result = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> pending = new ArrayDeque<>();
        pending.add(origin);

        while (!pending.isEmpty() && result.size() < 32 && visited.size() < 192) {
            BlockPos pos = pending.remove();
            if (visited.add(pos) && pos.distManhattan(origin) <= 8) {
                BlockState state = context.level().getBlockState(pos);
                if (state.getBlock() == targetBlock
                    && AbilitySupport.safeForBulkEdit(context.player(), pos)
                    && context.player().getOffhandItem().isCorrectToolForDrops(state)) {
                    result.add(pos.immutable());

                    for (Direction direction : Direction.values()) {
                        pending.add(pos.relative(direction));
                    }
                }
            }
        }

        return result;
    }

    private static int mineBlocks(ServerPlayer player, List<BlockPos> positions, ItemStack tool, boolean drops) {
        int mined = 0;

        for (BlockPos pos : positions) {
            if (AbilitySupport.safeForBulkEdit(player, pos)) {
                BlockState state = player.serverLevel().getBlockState(pos);
                BlockEntity blockEntity = player.serverLevel().getBlockEntity(pos);
                List<ItemStack> loot = drops ? Block.getDrops(state, player.serverLevel(), pos, blockEntity, player, tool) : List.of();
                if (AbilitySupport.destroy(player, pos, false)) {
                    for (ItemStack drop : loot) {
                        AbilitySupport.addToInventoryOrDrop(player, drop);
                    }

                    mined++;
                }
            }
        }

        return mined;
    }

    private static List<BlockPos> plane(BlockPos center, Direction face) {
        List<BlockPos> positions = new ArrayList<>(9);

        for (int first = -1; first <= 1; first++) {
            for (int second = -1; second <= 1; second++) {
                BlockPos pos = switch (face.getAxis()) {
                    case X -> center.offset(0, first, second);
                    case Y -> center.offset(first, 0, second);
                    case Z -> center.offset(first, second, 0);
                };
                positions.add(pos);
            }
        }

        return positions;
    }

    private static Optional<BlockPos> targetBlock(AbilityContext context, double range) {
        return targetBlockHit(context, range).map(BlockHitResult::getBlockPos);
    }

    private static Optional<BlockHitResult> targetBlockHit(AbilityContext context, double range) {
        if (context.blockUse() && context.clickedPos() != null) {
            return Optional.of(new BlockHitResult(Vec3.atCenterOf(context.clickedPos()), context.face(), context.clickedPos(), false));
        }

        BlockHitResult hit = AbilitySupport.rayBlock(context.player(), range, Fluid.NONE);
        return hit.getType() == Type.BLOCK ? Optional.of(hit) : Optional.empty();
    }

    private static List<BlockPos> positions(BlockPos first, BlockPos second) {
        List<BlockPos> positions = new ArrayList<>();

        for (BlockPos pos : BlockPos.betweenClosed(first, second)) {
            positions.add(pos.immutable());
        }

        return positions;
    }

    private static int volume(BlockPos first, BlockPos second) {
        return (Math.abs(first.getX() - second.getX()) + 1) * (Math.abs(first.getY() - second.getY()) + 1) * (Math.abs(first.getZ() - second.getZ()) + 1);
    }

    private static int axisLength(BlockPos first, BlockPos second) {
        return Math.max(
            Math.abs(first.getX() - second.getX()) + 1, Math.max(Math.abs(first.getY() - second.getY()) + 1, Math.abs(first.getZ() - second.getZ()) + 1)
        );
    }

    private static float kineticCharge(ServerPlayer player) {
        return Mth.clamp(AbilityState.data(player).getFloat("PowerKineticCharge"), 0.0F, 100.0F);
    }

    private static void addCharge(ServerPlayer player, float amount) {
        setCharge(player, kineticCharge(player) + Math.max(0.0F, amount));
    }

    private static void setCharge(ServerPlayer player, float amount) {
        AbilityState.data(player).putFloat("PowerKineticCharge", Mth.clamp(amount, 0.0F, 100.0F));
    }

    private static boolean begin(ServerPlayer player, int power, int cooldown, int food, float saturation) {
        if (!AbilityState.beginCooldown(player, 1, power, cooldown)) {
            return false;
        } else if (!AbilitySupport.spendFood(player, food, saturation)) {
            AbilityState.clearCooldown(player, 1, power);
            return false;
        } else {
            return true;
        }
    }

    private static long seed(AbilityContext context, int power) {
        UUID uuid = context.player().getUUID();
        return uuid.getMostSignificantBits() ^ uuid.getLeastSignificantBits() ^ context.level().getGameTime() * 37L ^ power * 2135587861L;
    }

    private static String format(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }
}
