package net.efkrdnz.minefinitygauntlet.ability.stone;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.efkrdnz.minefinitygauntlet.ability.AbilityContext;
import net.efkrdnz.minefinitygauntlet.ability.AbilityHistory;
import net.efkrdnz.minefinitygauntlet.ability.AbilityState;
import net.efkrdnz.minefinitygauntlet.ability.AbilitySupport;
import net.efkrdnz.minefinitygauntlet.ability.DespawnAttackCredit;
import net.efkrdnz.minefinitygauntlet.ability.fx.AbilityFx;
import net.efkrdnz.minefinitygauntlet.entity.ErasureProjectileEntity;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModBlocks;
import net.efkrdnz.minefinitygauntlet.item.IllusionBlockItem;
import net.efkrdnz.minefinitygauntlet.network.EntityErasureNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class RealityAbilities {
    private static final ResourceKey<Level> POCKET_DIMENSION = ResourceKey.create(
        Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "pocket_dimension")
    );
    private static final String LAST_EDIT = "LastRealityEdit";

    private RealityAbilities() {
    }

    public static boolean use(AbilityContext context, int power) {
        return switch (power) {
            case 5 -> paletteShift(context);
            case 6 -> stateTuner(context);
            case 7 -> buildersWand(context);
            case 8 -> cloneStamp(context);
            case 9 -> materialExchange(context);
            case 10 -> terrainSculpt(context);
            case 11 -> realityUndo(context);
            case 12 -> temporaryScaffolding(context);
            case 13 -> growthRewrite(context);
            case 14 -> weatherRewrite(context);
            case 15 -> matterRepair(context);
            case 16 -> mobPolymorph(context);
            case 17 -> camouflage(context);
            case 18 -> illusionProjector(context);
            case 19 -> fluidSculptor(context);
            case 20 -> environmentalAdaptation(context);
            case 21 -> pocketBanish(context);
            case 22 -> pocketEntry(context);
            case 23 -> pocketCollapse(context);
            case 24 -> existenceErasure(context);
            case 25 -> realityPhase(context);
            case 26 -> intangibleMatter(context);
            case 27 -> createIllusionBlocks(context, false);
            case 28 -> createIllusionBlocks(context, true);
            case 29 -> purgeIllusions(context);
            case 30 -> sizeShift(context);
            default -> false;
        };
    }

    public static void tick(AbilityContext context, int power) {
        if (power == 25) {
            RealityPhaseController.tickServer(context.player());
        }
    }

    public static void release(ServerPlayer player, int stone, int power) {
        if (stone == 2 && power == 25) {
            RealityPhaseController.release(player);
        }
    }

    private static boolean realityPhase(AbilityContext context) {
        RealityPhaseController.start(context.player());
        AbilitySupport.actionbar(context.player(), "Reality Phase active — jump to rise, sneak to descend");
        AbilityFx.attached(context.player(), 2, 1, 1.15F, 1.05F, 34, context.level().getGameTime() ^ context.player().getUUID().getLeastSignificantBits());
        return true;
    }

    private static boolean sizeShift(AbilityContext context) {
        if (context.sneaking()) {
            RealitySizeController.reset(context.player());
            return true;
        } else {
            AbilitySupport.actionbar(context.player(), "Size Shift active — scroll up to grow, down to shrink");
            AbilityFx.attached(context.player(), 2, 3, 1.2F, 0.85F, 18, context.level().getGameTime() ^ context.player().getUUID().getLeastSignificantBits());
            return true;
        }
    }

    private static boolean intangibleMatter(AbilityContext context) {
        BlockPos pos = requireBlock(context, "Use Intangible Matter directly on a block");
        if (pos == null) {
            return true;
        } else if (!AbilitySupport.safeForBulkEdit(context.player(), pos)) {
            AbilitySupport.actionbar(context.player(), "That block cannot be made intangible");
            return true;
        } else if (!RealityAbilityEvents.makeIntangible(context.level(), context.player(), pos, context.level().getGameTime() + 300L)) {
            AbilitySupport.actionbar(context.player(), "The block resisted the Reality rewrite");
            return true;
        } else {
            AbilityFx.area(context.level(), Vec3.atCenterOf(pos), 2, 3, 2.8F, 1.2F, 36, pos.asLong());
            AbilitySupport.actionbar(context.player(), "Block intangible for 15 seconds");
            return true;
        }
    }

    private static boolean createIllusionBlocks(AbilityContext context, boolean reversed) {
        ItemStack sample = context.player().getOffhandItem();
        if (sample.getItem() instanceof BlockItem blockItem) {
            BlockState mimicked = sample.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY)
                .apply(blockItem.getBlock().defaultBlockState());
            if (!mimicked.is(MinefinityGauntletModBlocks.ILLUSION_BLOCK.get()) && !mimicked.hasBlockEntity() && mimicked.getRenderShape() == RenderShape.MODEL) {
                int power = reversed ? 28 : 27;
                if (!AbilityState.beginCooldown(context.player(), 2, power, 20)) {
                    return true;
                }

                AbilitySupport.addToInventoryOrDrop(context.player(), IllusionBlockItem.createStack(mimicked, reversed, 64));
                context.level()
                    .playSound(
                        (Player)null, context.player().blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85F, reversed ? 0.72F : 1.15F
                    );
                AbilityFx.attached(context.player(), 2, 3, 1.4F, 0.85F, 28, context.level().getGameTime());
                AbilitySupport.actionbar(
                    context.player(),
                    reversed ? "Created 64 reversed illusion blocks — intangible to everyone" : "Created 64 illusion blocks — Reality holders can pass through"
                );
                return true;
            } else {
                AbilitySupport.actionbar(context.player(), "That block cannot be copied as a stable illusion");
                return true;
            }
        } else {
            AbilitySupport.actionbar(context.player(), "Hold the block to copy in your offhand");
            return true;
        }
    }

    private static boolean purgeIllusions(AbilityContext context) {
        if (!AbilityState.beginCooldown(context.player(), 2, 29, 40)) {
            return true;
        }

        int removed = IllusionBlockRegistry.clear(context.level(), context.player().position(), 64.0);
        AbilityFx.area(context.level(), context.player().position(), 2, 7, 16.0F, 1.25F, 54, context.level().getGameTime());
        context.level().playSound((Player)null, context.player().blockPosition(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 0.9F, 1.25F);
        AbilitySupport.actionbar(
            context.player(), removed == 0 ? "No loaded illusions within 64 blocks" : "Cleared " + removed + " illusion blocks within 64 blocks"
        );
        return true;
    }

    private static boolean existenceErasure(AbilityContext context) {
        if (!AbilitySupport.spendExperience(context.player(), 6)) {
            return true;
        }

        ErasureProjectileEntity.shoot(context.level(), context.player(), EntityErasureNetwork.Style.REALITY);
        context.level().playSound((Player)null, context.player().blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.9F, 0.72F);
        AbilitySupport.actionbar(context.player(), "Existence Erasure launched");
        return true;
    }

    private static boolean paletteShift(AbilityContext context) {
        BlockPos origin = requireBlock(context, "Use Palette Shift on the palette you want to replace");
        if (origin == null) {
            return true;
        }

        ItemStack payment = context.player().getOffhandItem();
        if (payment.getItem() instanceof BlockItem replacementItem) {
            BlockState var11 = context.level().getBlockState(origin);
            BlockState replacement = replacementItem.getBlock().defaultBlockState();
            if (!var11.isAir() && !var11.hasBlockEntity() && !var11.is(replacement.getBlock())) {
                int budget = context.player().getAbilities().instabuild ? 128 : Math.min(128, payment.getCount());
                if (budget > 0 && AbilityState.beginCooldown(context.player(), 2, 5, 20)) {
                    List<BlockPos> connected = connectedMatching(context, origin, var11, budget, 9);
                    AbilityHistory.capture(context.player(), "LastRealityEdit", connected);
                    int changed = 0;

                    for (BlockPos pos : connected) {
                        if (AbilitySupport.canEdit(context.player(), pos, context.face()) && context.level().setBlock(pos, replacement, 3)) {
                            changed++;
                        }
                    }

                    if (!context.player().getAbilities().instabuild) {
                        payment.shrink(changed);
                    }

                    if (var11.getBlock().asItem() != Items.AIR) {
                        AbilitySupport.addToInventoryOrDrop(context.player(), new ItemStack(var11.getBlock(), changed));
                    }

                    AbilitySupport.actionbar(context.player(), "Shifted " + changed + " connected blocks");
                    fx(context, origin, 3, 5.0F, 1.0F, 28);
                    return true;
                } else {
                    return true;
                }
            } else {
                AbilitySupport.actionbar(context.player(), "That palette cannot be shifted");
                return true;
            }
        } else {
            AbilitySupport.actionbar(context.player(), "Hold the replacement block in your offhand");
            return true;
        }
    }

    private static boolean stateTuner(AbilityContext context) {
        BlockPos pos = requireBlock(context, "Use State Tuner on stairs, logs, doors, or other directional blocks");
        if (pos == null) {
            return true;
        }

        BlockState state = context.level().getBlockState(pos);
        if (!state.hasBlockEntity() && AbilitySupport.canEdit(context.player(), pos, context.face())) {
            BlockState tuned = state.rotate(context.sneaking() ? Rotation.COUNTERCLOCKWISE_90 : Rotation.CLOCKWISE_90);
            if (tuned.equals(state) && state.hasProperty(BlockStateProperties.AXIS)) {
                Axis axis = state.getValue(BlockStateProperties.AXIS);

                tuned = state.setValue(BlockStateProperties.AXIS, switch (axis) {
                    case X -> Axis.Y;
                    case Y -> Axis.Z;
                    case Z -> Axis.X;
                });
            }

            if (tuned.equals(state) && state.hasProperty(BlockStateProperties.OPEN)) {
                tuned = state.setValue(BlockStateProperties.OPEN, !state.getValue(BlockStateProperties.OPEN));
            }

            if (tuned.equals(state)) {
                AbilitySupport.actionbar(context.player(), "This block has no supported tunable state");
                return true;
            } else {
                AbilityHistory.capture(context.player(), "LastRealityEdit", List.of(pos));
                context.level().setBlock(pos, tuned, 3);
                fx(context, pos, 9, 2.5F, 0.8F, 22);
                return true;
            }
        } else {
            return true;
        }
    }

    private static boolean buildersWand(AbilityContext context) {
        BlockPos clicked = requireBlock(context, "Use Builder's Wand on a block face");
        if (clicked == null) {
            return true;
        }

        ItemStack supply = context.player().getOffhandItem();
        BlockState anchor = context.level().getBlockState(clicked);
        if (supply.getItem() instanceof BlockItem blockItem && anchor.is(blockItem.getBlock())) {
            List<BlockPos> targets = facePlane(clicked.relative(context.face()), context.face(), 2);
            targets.removeIf(pos -> !context.level().getBlockState(pos).canBeReplaced() || !AbilitySupport.canEdit(context.player(), pos, context.face()));
            int count = context.player().getAbilities().instabuild ? targets.size() : Math.min(targets.size(), supply.getCount());
            if (count != 0 && AbilityState.beginCooldown(context.player(), 2, 7, 10)) {
                AbilityHistory.capture(context.player(), "LastRealityEdit", targets.subList(0, count));

                for (int i = 0; i < count; i++) {
                    context.level().setBlock(targets.get(i), anchor, 3);
                }

                if (!context.player().getAbilities().instabuild) {
                    supply.shrink(count);
                }

                AbilitySupport.actionbar(context.player(), "Extended the face by " + count + " blocks");
                AbilityFx.area(context.level(), Vec3.atCenterOf(clicked.relative(context.face())), 2, 9, 4.0F, 0.8F, 24, clicked.asLong());
                return true;
            } else {
                return true;
            }
        } else {
            AbilitySupport.actionbar(context.player(), "Hold matching blocks in your offhand");
            return true;
        }
    }

    private static boolean cloneStamp(AbilityContext context) {
        BlockPos pos = requireBlock(context, "Use Clone Stamp on the center of a 3x3x3 pattern");
        if (pos == null) {
            return true;
        }

        CompoundTag root = AbilityState.data(context.player());
        if (!context.sneaking() && root.contains("CloneStamp", 10)) {
            if (AbilitySupport.spendFood(context.player(), 2, 1.0F) && AbilityState.beginCooldown(context.player(), 2, 8, 50)) {
                BlockPos targetCenter = pos.relative(context.face(), 3);
                ListTag blocks = root.getCompound("CloneStamp").getList("Blocks", 10);
                List<BlockPos> targets = new ArrayList<>();

                for (Tag raw : blocks) {
                    CompoundTag entry = (CompoundTag)raw;
                    targets.add(targetCenter.offset(entry.getInt("X"), entry.getInt("Y"), entry.getInt("Z")));
                }

                AbilityHistory.capture(context.player(), "LastRealityEdit", targets);
                int placed = 0;

                for (int i = 0; i < blocks.size(); i++) {
                    BlockPos target = targets.get(i);
                    if (AbilitySupport.canEdit(context.player(), target, context.face()) && !context.level().getBlockState(target).hasBlockEntity()) {
                        BlockState state = NbtUtils.readBlockState(
                            context.player().registryAccess().lookupOrThrow(BuiltInRegistries.BLOCK.key()), blocks.getCompound(i).getCompound("State")
                        );
                        if (context.level().setBlock(target, state, 3)) {
                            placed++;
                        }
                    }
                }

                AbilitySupport.actionbar(context.player(), "Stamped " + placed + " blocks (2 hunger)");
                AbilityFx.area(context.level(), Vec3.atCenterOf(targetCenter), 2, 3, 5.0F, 1.0F, 34, targetCenter.asLong());
                return true;
            } else {
                return true;
            }
        } else {
            CompoundTag stamp = new CompoundTag();
            ListTag blocks = new ListTag();

            for (BlockPos source : BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 2, 2))) {
                BlockState state = context.level().getBlockState(source);
                if (!state.isAir() && !state.hasBlockEntity()) {
                    CompoundTag entry = new CompoundTag();
                    entry.putInt("X", source.getX() - pos.getX());
                    entry.putInt("Y", source.getY() - pos.getY());
                    entry.putInt("Z", source.getZ() - pos.getZ());
                    entry.put("State", NbtUtils.writeBlockState(state));
                    blocks.add(entry);
                }
            }

            stamp.put("Blocks", blocks);
            root.put("CloneStamp", stamp);
            AbilitySupport.actionbar(context.player(), "Copied " + blocks.size() + " safe blocks; use again to stamp");
            fx(context, pos, 15, 3.0F, 0.65F, 26);
            return true;
        }
    }

    private static boolean materialExchange(AbilityContext context) {
        BlockPos pos = requireBlock(context, "Use Material Exchange on the first material while sneaking");
        if (pos == null) {
            return true;
        }

        CompoundTag root = AbilityState.data(context.player());
        BlockState selected = context.level().getBlockState(pos);
        if (selected.isAir() || selected.hasBlockEntity()) {
            return true;
        }

        if (!context.sneaking() && root.contains("ExchangeMaterial", 8)) {
            ResourceLocation firstId = ResourceLocation.tryParse(root.getString("ExchangeMaterial"));
            Block first = firstId == null ? Blocks.AIR : BuiltInRegistries.BLOCK.get(firstId);
            Block second = selected.getBlock();
            if (first != Blocks.AIR && first != second) {
                List<BlockPos> positions = new ArrayList<>();

                for (BlockPos scan : BlockPos.betweenClosed(pos.offset(-5, -5, -5), pos.offset(5, 5, 5))) {
                    BlockState state = context.level().getBlockState(scan);
                    if ((state.is(first) || state.is(second)) && !state.hasBlockEntity() && AbilitySupport.canEdit(context.player(), scan, Direction.UP)) {
                        positions.add(scan.immutable());
                    }

                    if (positions.size() >= 384) {
                        break;
                    }
                }

                if (AbilitySupport.spendFood(context.player(), 2, 1.0F) && AbilityState.beginCooldown(context.player(), 2, 9, 80)) {
                    AbilityHistory.capture(context.player(), "LastRealityEdit", positions);

                    for (BlockPos scan : positions) {
                        BlockState state = context.level().getBlockState(scan);
                        context.level()
                            .setBlock(scan, copySharedProperties(state, state.is(first) ? second.defaultBlockState() : first.defaultBlockState()), 3);
                    }

                    AbilitySupport.actionbar(context.player(), "Exchanged " + positions.size() + " blocks");
                    AbilityFx.area(context.level(), Vec3.atCenterOf(pos), 2, 7, 7.0F, 1.15F, 40, pos.asLong());
                    return true;
                } else {
                    return true;
                }
            } else {
                AbilitySupport.actionbar(context.player(), "Choose a different second material");
                return true;
            }
        } else {
            root.putString("ExchangeMaterial", BuiltInRegistries.BLOCK.getKey(selected.getBlock()).toString());
            AbilitySupport.actionbar(context.player(), "First material set to " + selected.getBlock().getName().getString());
            AbilityFx.marker(context.level(), Vec3.atCenterOf(pos), 2, 15, 1.5F, 0.65F, 80, pos.asLong());
            return true;
        }
    }

    private static boolean terrainSculpt(AbilityContext context) {
        CompoundTag root = AbilityState.data(context.player());
        if (context.sneaking()) {
            int mode = (root.getInt("TerrainMode") + 1) % 4;
            root.putInt("TerrainMode", mode);
            AbilitySupport.actionbar(context.player(), "Terrain mode: " + List.of("Raise", "Lower", "Smooth", "Flatten").get(mode));
            AbilityFx.ring(context.level(), context.player().position(), 2, 9, 2.0F + mode, 0.55F, 24, context.level().getGameTime());
            return true;
        }

        BlockPos center = requireBlock(context, "Use Terrain Sculpt on natural ground; sneak to change mode");
        if (center != null && AbilitySupport.spendFood(context.player(), 3, 1.0F) && AbilityState.beginCooldown(context.player(), 2, 10, 100)) {
            int mode = root.getInt("TerrainMode") % 4;
            List<BlockPos> affected = new ArrayList<>();

            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    int x = center.getX() + dx;
                    int z = center.getZ() + dz;
                    int topY = context.level().getHeight(Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                    BlockPos top = new BlockPos(x, topY, z);
                    if (Math.abs(topY - center.getY()) <= 6 && naturalTerrain(context.level().getBlockState(top))) {
                        affected.add(top);
                        affected.add(top.above());
                    }
                }
            }

            AbilityHistory.capture(context.player(), "LastRealityEdit", affected);
            int changed = 0;

            for (int i = 0; i < affected.size(); i += 2) {
                BlockPos top = affected.get(i);
                BlockState state = context.level().getBlockState(top);
                if (AbilitySupport.canEdit(context.player(), top, Direction.UP)) {
                    if (mode == 0 && context.level().getBlockState(top.above()).canBeReplaced()) {
                        context.level().setBlock(top.above(), state, 3);
                        context.level().setBlock(top, Blocks.DIRT.defaultBlockState(), 3);
                        changed++;
                    } else if (mode == 1) {
                        context.level().removeBlock(top, false);
                        changed++;
                    } else {
                        int targetY = mode == 3 ? center.getY() : localAverageHeight(context.level(), top);
                        if (top.getY() > targetY) {
                            context.level().removeBlock(top, false);
                            changed++;
                        } else if (top.getY() < targetY && context.level().getBlockState(top.above()).canBeReplaced()) {
                            context.level().setBlock(top.above(), state, 3);
                            changed++;
                        }
                    }
                }
            }

            AbilitySupport.actionbar(context.player(), "Sculpted " + changed + " terrain columns");
            AbilityFx.area(context.level(), Vec3.atCenterOf(center), 2, mode == 2 ? 12 : 8, 8.0F, 1.1F, 44, center.asLong());
            return true;
        } else {
            return true;
        }
    }

    private static boolean realityUndo(AbilityContext context) {
        if (!AbilityState.beginCooldown(context.player(), 2, 11, 60)) {
            return true;
        }

        int restored = AbilityHistory.restore(context.player(), "LastRealityEdit", true);
        AbilitySupport.actionbar(context.player(), restored == 0 ? "No supported Reality edit to undo" : "Restored " + restored + " blocks");
        fx(context, context.player().blockPosition(), 12, 8.0F, 0.9F, 42);
        return true;
    }

    private static boolean temporaryScaffolding(AbilityContext context) {
        BlockPos center = context.clickedPos();
        if (center == null) {
            BlockHitResult hit = AbilitySupport.rayBlock(context.player(), 24.0, Fluid.NONE);
            center = hit.getType() == Type.MISS ? BlockPos.containing(hit.getLocation()) : hit.getBlockPos().relative(hit.getDirection());
        }

        if (!AbilityState.beginCooldown(context.player(), 2, 12, 100)) {
            return true;
        }

        List<BlockPos> positions = new ArrayList<>();

        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos place = center.offset(dx, 0, dz);
                if (context.level().getBlockState(place).canBeReplaced() && AbilitySupport.canEdit(context.player(), place, Direction.UP)) {
                    positions.add(place);
                }
            }
        }

        int placed = RealityAbilityEvents.createTemporaryScaffold(context.level(), positions, context.level().getGameTime() + 600L);
        if (placed < 0) {
            AbilitySupport.actionbar(context.player(), "Scaffolding safety ledger is full; load an older platform so it can restore");
            return true;
        }

        AbilitySupport.actionbar(context.player(), "Created " + placed + " scaffold blocks for 30 seconds");
        if (placed > 0) {
            AbilityFx.area(context.level(), Vec3.atCenterOf(center), 2, 9, 6.0F, 0.9F, 34, center.asLong());
        }

        return true;
    }

    private static boolean growthRewrite(AbilityContext context) {
        BlockPos center = context.clickedPos() == null ? context.player().blockPosition() : context.clickedPos();
        if (AbilitySupport.spendExperience(context.player(), 4) && AbilityState.beginCooldown(context.player(), 2, 13, 80)) {
            List<BlockPos> candidates = new ArrayList<>();

            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-5, -2, -5), center.offset(5, 2, 5))) {
                BlockState state = context.level().getBlockState(pos);
                if (AbilitySupport.canEdit(context.player(), pos, Direction.UP)) {
                    if (context.sneaking()) {
                        for (Property<?> property : state.getProperties()) {
                            if (property instanceof IntegerProperty age && age.getName().equals("age")) {
                                candidates.add(pos.immutable());
                                break;
                            }
                        }
                    } else if (state.getBlock() instanceof BonemealableBlock growable && growable.isValidBonemealTarget(context.level(), pos, state)) {
                        candidates.add(pos.immutable());
                    }

                    if (candidates.size() >= 128) {
                        break;
                    }
                }
            }

            AbilityHistory.capture(context.player(), "LastRealityEdit", candidates);
            int changed = 0;

            for (BlockPos pos : candidates) {
                BlockState state = context.level().getBlockState(pos);
                if (context.sneaking()) {
                    for (Property<?> property : state.getProperties()) {
                        if (property instanceof IntegerProperty age && age.getName().equals("age")) {
                            context.level().setBlock(pos, state.setValue(age, Collections.min(age.getPossibleValues())), 3);
                            changed++;
                            break;
                        }
                    }
                } else if (state.getBlock() instanceof BonemealableBlock growable) {
                    growable.performBonemeal(context.level(), context.level().random, pos, state);
                    changed++;
                }
            }

            AbilitySupport.actionbar(context.player(), (context.sneaking() ? "Rewound " : "Advanced ") + changed + " plants");
            AbilityFx.area(context.level(), Vec3.atCenterOf(center), 2, 12, 7.0F, 0.9F, 38, center.asLong());
            return true;
        } else {
            return true;
        }
    }

    private static boolean weatherRewrite(AbilityContext context) {
        if (AbilitySupport.spendExperience(context.player(), 12) && AbilityState.beginCooldown(context.player(), 2, 14, 600)) {
            boolean clear = context.sneaking();
            context.level().setWeatherParameters(clear ? 6000 : 0, clear ? 0 : 1800, !clear, !clear);
            if (!clear) {
                ServerLevel level = context.level();
                MinefinityGauntletMod.queueServerWork(1800, () -> level.setWeatherParameters(6000, 0, false, false));
            }

            AbilitySupport.actionbar(context.player(), clear ? "Rewrote the sky to clear" : "Summoned a 90-second storm");
            AbilityFx.area(context.level(), context.player().position(), 2, 1, 18.0F, 1.25F, 60, context.level().getGameTime());
            return true;
        } else {
            return true;
        }
    }

    private static boolean matterRepair(AbilityContext context) {
        ItemStack stack = context.player().getOffhandItem();
        if (stack.isDamageableItem() && stack.getDamageValue() > 0) {
            int repaired = Math.min(stack.getDamageValue(), Math.max(1, stack.getMaxDamage() / 4));
            int cost = Math.max(2, repaired / 20);
            if (AbilitySupport.spendExperience(context.player(), cost) && AbilityState.beginCooldown(context.player(), 2, 15, 40)) {
                stack.setDamageValue(stack.getDamageValue() - repaired);
                AbilitySupport.actionbar(context.player(), "Repaired " + repaired + " durability for " + cost + " XP");
                AbilityFx.burst(context.level(), context.player().position().add(0.0, 1.0, 0.0), 2, 12, 2.0F, 0.8F, 28, context.player().getId());
                return true;
            } else {
                return true;
            }
        } else {
            AbilitySupport.actionbar(context.player(), "Hold a damaged tool or armor piece in your offhand");
            return true;
        }
    }

    private static boolean mobPolymorph(AbilityContext context) {
        Optional<LivingEntity> aimed = AbilitySupport.targetLiving(
            context.player(),
            24.0,
            target -> target instanceof Mob && !(target instanceof EnderDragon) && !(target instanceof WitherBoss) && !(target instanceof ServerPlayer)
        );
        if (aimed.isEmpty()) {
            AbilitySupport.actionbar(context.player(), "Aim at an ordinary mob within 24 blocks");
            return true;
        }

        Mob original = (Mob)aimed.get();
        if (!original.isPassenger() && !original.isVehicle() && AbilityState.beginCooldown(context.player(), 2, 16, 240)) {
            EntityType<?> proxyType = relatedProxy(original);
            if (proxyType.create(context.level()) instanceof Mob proxy) {
                proxy.moveTo(original.getX(), original.getY(), original.getZ(), original.getYRot(), original.getXRot());
                proxy.setNoAi(true);
                proxy.setInvulnerable(true);
                proxy.setSilent(true);
                proxy.setPersistenceRequired();
                proxy.getPersistentData().putBoolean("MinefinityPolymorphProxy", true);
                proxy.getPersistentData().putUUID("MinefinityPolymorphOwner", original.getUUID());
                proxy.getPersistentData().putLong("MinefinityPolymorphExpires", context.level().getGameTime() + 400L);
                if (!context.level().addFreshEntity(proxy)) {
                    return true;
                }

                RealityAbilityEvents.registerProxy(proxy);
                original.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 400, 0, false, false, false));
                AbilitySupport.actionbar(context.player(), "Polymorph disguise lasts 20 seconds");
                AbilityFx.burst(context.level(), original.position().add(0.0, original.getBbHeight() * 0.5, 0.0), 2, 3, 4.0F, 1.2F, 36, original.getId());
                return true;
            } else {
                return true;
            }
        } else {
            AbilitySupport.actionbar(context.player(), "Mounted or carrying mobs cannot be polymorphed");
            return true;
        }
    }

    private static boolean camouflage(AbilityContext context) {
        if (!AbilityState.beginCooldown(context.player(), 2, 17, 400)) {
            return true;
        }

        context.player().addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 400, 0, false, false, true));
        context.player().addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 400, 0, false, false, true));
        AbilitySupport.actionbar(context.player(), "Blended with the local palette for 20 seconds");
        AbilityFx.attached(context.player(), 2, 10, 3.0F, 0.8F, 400, context.player().getId());
        return true;
    }

    private static boolean illusionProjector(AbilityContext context) {
        BlockPos center = context.clickedPos();
        if (center == null) {
            BlockHitResult hit = AbilitySupport.rayBlock(context.player(), 32.0, Fluid.NONE);
            center = hit.getBlockPos().relative(hit.getDirection());
        }

        if (!AbilityState.beginCooldown(context.player(), 2, 18, 30)) {
            return true;
        }

        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                if (Math.abs(x) == 3 || Math.abs(z) == 3 || x == 0 || z == 0) {
                    AbilityFx.burst(context.level(), Vec3.atCenterOf(center.offset(x, 0, z)), 2, 9, 0.8F, 0.45F, 160, center.asLong() + x * 31L + z);
                }
            }
        }

        AbilitySupport.actionbar(context.player(), "Projected a client-visible 7x7 guide for 8 seconds");
        return true;
    }

    private static boolean fluidSculptor(AbilityContext context) {
        BlockPos center = context.clickedPos();
        if (center == null) {
            AbilitySupport.actionbar(context.player(), "Use Fluid Sculptor on a fluid source or empty surface");
            return true;
        }

        List<BlockPos> targets = new ArrayList<>();
        boolean drain = context.sneaking() || !context.level().getFluidState(center).isEmpty();

        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos pos = center.offset(dx, drain ? 0 : 1, dz);
                if (dx * dx + dz * dz <= 5 && AbilitySupport.canEdit(context.player(), pos, Direction.UP)) {
                    targets.add(pos);
                }
            }
        }

        ItemStack heldFluid = context.player().getOffhandItem();
        Block fluidBlock = heldFluid.is(Items.LAVA_BUCKET) ? Blocks.LAVA : Blocks.WATER;
        if (!drain && !heldFluid.is(Items.WATER_BUCKET) && !heldFluid.is(Items.LAVA_BUCKET) && !context.player().getAbilities().instabuild) {
            AbilitySupport.actionbar(context.player(), "Hold a water or lava bucket in your offhand to place a pool");
            return true;
        }

        if (!AbilityState.beginCooldown(context.player(), 2, 19, 80)) {
            return true;
        }

        AbilityHistory.capture(context.player(), "LastRealityEdit", targets);
        int changed = 0;

        for (BlockPos pos : targets) {
            if (drain && context.level().getFluidState(pos).isSource()) {
                context.level().setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                changed++;
            } else if (!drain && context.level().getBlockState(pos).canBeReplaced()) {
                context.level().setBlock(pos, fluidBlock.defaultBlockState(), 3);
                changed++;
            }
        }

        AbilitySupport.actionbar(context.player(), (drain ? "Drained " : "Placed ") + changed + " fluid sources");
        AbilityFx.area(context.level(), Vec3.atCenterOf(center), 2, 1, 6.0F, 0.9F, 38, center.asLong());
        return true;
    }

    private static boolean environmentalAdaptation(AbilityContext context) {
        if (!AbilityState.beginCooldown(context.player(), 2, 20, 300)) {
            return true;
        }

        String adaptation;
        if (context.player().isInWaterOrRain()) {
            context.player().addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 900, 0));
            context.player().addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 400, 0));
            adaptation = "aquatic respiration";
        } else if (context.player().isOnFire() || context.level().dimensionType().ultraWarm()) {
            context.player().clearFire();
            context.player().addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 900, 0));
            adaptation = "thermal shielding";
        } else if (!context.player().onGround()) {
            context.player().addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 600, 0));
            adaptation = "aerial stabilization";
        } else {
            context.player().addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 900, 0));
            context.player().addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 400, 0));
            adaptation = "surface survival";
        }

        AbilitySupport.actionbar(context.player(), "Reality adapted: " + adaptation);
        AbilityFx.attached(context.player(), 2, 11, 3.0F, 1.0F, 45, context.player().getId());
        return true;
    }

    private static boolean pocketBanish(AbilityContext context) {
        if (AbilityState.data(context.player()).getBoolean("PocketCollapsed")) {
            AbilitySupport.actionbar(context.player(), "Your pocket dimension was permanently collapsed");
            return true;
        }

        Optional<LivingEntity> aimed = AbilitySupport.targetLiving(
            context.player(), 32.0, targetx -> !(targetx instanceof ServerPlayer) && !(targetx instanceof EnderDragon) && !(targetx instanceof WitherBoss)
        );
        if (aimed.isEmpty()) {
            AbilitySupport.actionbar(context.player(), "Aim at a non-player, non-boss entity within 32 blocks");
            return true;
        }

        LivingEntity target = aimed.get();
        if (!target.isPassenger() && !target.isVehicle()) {
            ServerLevel pocket = context.player().getServer().getLevel(POCKET_DIMENSION);
            if (pocket == null) {
                AbilitySupport.message(context.player(), "Pocket dimension data failed to load; check the datapack resources.");
                return true;
            }

            if (!AbilityState.beginCooldown(context.player(), 2, 21, 160)) {
                return true;
            }

            BlockPos cell = pocketCell(context.player());
            ensurePocket(pocket, cell);
            CompoundTag targetState = AbilityState.data(target);
            AbilityState.putPosition(targetState, "PocketReturn", target.level(), target.blockPosition());
            targetState.putUUID("PocketOwner", context.player().getUUID());
            Vec3 departure = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
            AbilityFx.burst(context.level(), departure, 2, 1, 4.0F, 1.35F, 42, target.getId());
            Entity arrived = target.changeDimension(
                new DimensionTransition(
                    pocket, Vec3.atBottomCenterOf(cell.above()), Vec3.ZERO, target.getYRot(), target.getXRot(), DimensionTransition.PLAY_PORTAL_SOUND
                )
            );
            if (arrived != null) {
                AbilityFx.burst(pocket, arrived.position().add(0.0, arrived.getBbHeight() * 0.5, 0.0), 2, 1, 4.0F, 1.2F, 38, arrived.getId());
            }

            AbilitySupport.actionbar(context.player(), "Banished " + target.getName().getString() + " into your pocket");
            return true;
        } else {
            AbilitySupport.actionbar(context.player(), "Dismount the target before banishment");
            return true;
        }
    }

    private static boolean pocketEntry(AbilityContext context) {
        CompoundTag root = AbilityState.data(context.player());
        if (root.getBoolean("PocketCollapsed")) {
            if (context.level().dimension().equals(POCKET_DIMENSION)) {
                context.player().hurt(context.level().damageSources().fellOutOfWorld(), Float.MAX_VALUE);
            }

            AbilitySupport.actionbar(context.player(), "Your pocket dimension was permanently collapsed");
            return true;
        } else if (!context.level().dimension().equals(POCKET_DIMENSION)) {
            ServerLevel pocket = context.player().getServer().getLevel(POCKET_DIMENSION);
            if (pocket == null) {
                AbilitySupport.message(context.player(), "Pocket dimension data failed to load; check the datapack resources.");
                return true;
            }

            if (!AbilityState.beginCooldown(context.player(), 2, 22, 60)) {
                return true;
            }

            AbilityState.putPosition(root, "PocketEntryReturn", context.level(), context.player().blockPosition());
            BlockPos cell = pocketCell(context.player());
            ensurePocket(pocket, cell);
            AbilityFx.burst(context.level(), context.player().position(), 2, 1, 4.0F, 1.0F, 34, context.player().getId());
            Entity arrived = context.player()
                .changeDimension(
                    new DimensionTransition(
                        pocket,
                        Vec3.atBottomCenterOf(cell.above()),
                        Vec3.ZERO,
                        context.player().getYRot(),
                        context.player().getXRot(),
                        DimensionTransition.PLAY_PORTAL_SOUND
                    )
                );
            if (arrived != null) {
                AbilityFx.burst(pocket, arrived.position(), 2, 1, 4.0F, 1.0F, 34, arrived.getId());
            }

            return true;
        } else {
            Optional<AbilityState.SavedPosition> saved = AbilityState.getPosition(root, "PocketEntryReturn");
            ServerLevel destination = saved.<ServerLevel>map(
                    position -> context.player().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, position.dimension()))
                )
                .orElse(null);
            BlockPos preferred = saved.map(AbilityState.SavedPosition::pos).orElse(null);
            Optional<Vec3> landing = destination != null && preferred != null ? safeLanding(destination, preferred, context.player(), 3) : Optional.empty();
            if (landing.isEmpty()) {
                destination = context.player().getServer().overworld();
                preferred = destination.getSharedSpawnPos();
                landing = safeLanding(destination, preferred, context.player(), 4);
                AbilitySupport.actionbar(context.player(), "Return anchor was unavailable; using a safe Overworld spawn landing");
            }

            if (landing.isEmpty()) {
                AbilitySupport.actionbar(context.player(), "No loaded safe return landing is available");
                return true;
            }

            if (!AbilityState.beginCooldown(context.player(), 2, 22, 60)) {
                return true;
            }

            Vec3 departure = context.player().position();
            AbilityFx.burst(context.level(), departure, 2, 1, 4.0F, 1.0F, 34, context.player().getId());
            Entity arrived = context.player()
                .changeDimension(
                    new DimensionTransition(
                        destination, landing.get(), Vec3.ZERO, context.player().getYRot(), context.player().getXRot(), DimensionTransition.PLAY_PORTAL_SOUND
                    )
                );
            if (arrived != null) {
                AbilityFx.burst(destination, arrived.position(), 2, 1, 4.0F, 1.0F, 34, arrived.getId());
                AbilityState.removePosition(AbilityState.data(arrived), "PocketEntryReturn");
            }

            return true;
        }
    }

    private static boolean pocketCollapse(AbilityContext context) {
        ServerLevel pocket = context.player().getServer().getLevel(POCKET_DIMENSION);
        if (pocket == null) {
            return true;
        }

        CompoundTag root = AbilityState.data(context.player());
        if (root.getBoolean("PocketCollapsed")) {
            AbilitySupport.actionbar(context.player(), "Your pocket dimension has already collapsed and cannot be recreated");
            return true;
        }

        long now = context.level().getGameTime();
        long confirmUntil = root.getLong("PocketCollapseConfirm");
        boolean inside = context.level().dimension().equals(POCKET_DIMENSION);
        if (confirmUntil <= now) {
            root.putLong("PocketCollapseConfirm", now + 100L);
            AbilitySupport.message(
                context.player(), "Pocket Collapse is irreversible. Use again within 5 seconds to confirm." + (inside ? " You are inside and will die." : "")
            );
            AbilityFx.burst(context.level(), context.player().position(), 2, 13, 4.0F, 0.8F, 100, context.player().getId());
            return true;
        }

        root.remove("PocketCollapseConfirm");
        if (!AbilityState.beginCooldown(context.player(), 2, 23, 600)) {
            return true;
        }

        root.putBoolean("PocketCollapsed", true);
        AbilityState.removePosition(root, "PocketEntryReturn");
        BlockPos cell = pocketCell(context.player());
        Vec3 witness = context.player().position().add(0.0, context.player().getBbHeight() * 0.5, 0.0);
        AbilityFx.attached(context.player(), 2, 14, 3.5F, 2.0F, 90, cell.asLong());
        AbilityFx.ring(context.level(), witness, 2, 13, 12.0F, 2.2F, 80, cell.asLong() + 1L);
        AbilityFx.burst(context.level(), witness, 2, 14, 10.0F, 2.4F, 72, cell.asLong() + 2L);

        for (int chunkX = cell.getX() - 12 >> 4; chunkX <= cell.getX() + 12 >> 4; chunkX++) {
            for (int chunkZ = cell.getZ() - 12 >> 4; chunkZ <= cell.getZ() + 12 >> 4; chunkZ++) {
                pocket.getChunk(chunkX, chunkZ);
            }
        }

        for (Entity entity : pocket.getEntities(
            (Entity)null, new AABB(Vec3.atLowerCornerOf(cell.offset(-14, -20, -14)), Vec3.atLowerCornerOf(cell.offset(15, 29, 15))), Entity::isAlive
        )) {
            if (entity != context.player()) {
                if (entity instanceof ServerPlayer player) {
                    player.hurt(pocket.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
                } else {
                    DespawnAttackCredit.discard(context.player(), entity);
                }
            }
        }

        for (BlockPos pos : BlockPos.betweenClosed(cell.offset(-12, -10, -12), cell.offset(12, 16, 12))) {
            if (pocket.hasChunkAt(pos) && !pocket.getBlockState(pos).isAir()) {
                pocket.removeBlock(pos, false);
            }
        }

        Vec3 collapseCenter = Vec3.atCenterOf(cell);
        AbilityFx.area(pocket, collapseCenter, 2, 14, 24.0F, 2.5F, 120, cell.asLong() + 3L);
        AbilityFx.ring(pocket, collapseCenter, 2, 13, 28.0F, 2.4F, 100, cell.asLong() + 4L);
        AbilityFx.burst(pocket, collapseCenter, 2, 14, 22.0F, 3.0F, 100, cell.asLong() + 5L);
        if (inside && context.player().isAlive()) {
            context.player().getPersistentData().putBoolean("MinefinityUnpreventablePocketCollapse", true);

            try {
                context.player().hurt(pocket.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
            } finally {
                context.player().getPersistentData().remove("MinefinityUnpreventablePocketCollapse");
            }
        }

        if (!inside) {
            AbilitySupport.actionbar(context.player(), "Your pocket dimension collapsed");
        }

        return true;
    }

    private static Optional<Vec3> safeLanding(ServerLevel level, BlockPos preferred, Entity entity, int radius) {
        for (int distance = 0; distance <= radius; distance++) {
            for (BlockPos cursor : BlockPos.betweenClosed(preferred.offset(-distance, -2, -distance), preferred.offset(distance, 3, distance))) {
                BlockPos pos = cursor.immutable();
                if (level.isInWorldBounds(pos)
                    && level.hasChunkAt(pos)
                    && level.hasChunkAt(pos.below())
                    && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()
                    && level.getFluidState(pos).isEmpty()
                    && level.getFluidState(pos.above()).isEmpty()) {
                    Vec3 landing = Vec3.atBottomCenterOf(pos);
                    if (level.noCollision(entity, entity.getBoundingBox().move(landing.subtract(entity.position())))) {
                        return Optional.of(landing);
                    }
                }
            }
        }

        return Optional.empty();
    }

    private static BlockPos requireBlock(AbilityContext context, String hint) {
        if (context.clickedPos() == null) {
            AbilitySupport.actionbar(context.player(), hint);
            return null;
        } else {
            return context.clickedPos();
        }
    }

    private static List<BlockPos> connectedMatching(AbilityContext context, BlockPos origin, BlockState state, int limit, int radius) {
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        List<BlockPos> result = new ArrayList<>();
        queue.add(origin);
        seen.add(origin);

        while (!queue.isEmpty() && result.size() < limit) {
            BlockPos pos = queue.removeFirst();
            if (context.level().getBlockState(pos).is(state.getBlock()) && !context.level().getBlockState(pos).hasBlockEntity()) {
                result.add(pos.immutable());

                for (Direction direction : Direction.values()) {
                    BlockPos next = pos.relative(direction);
                    if (Math.abs(next.getX() - origin.getX()) <= radius
                        && Math.abs(next.getY() - origin.getY()) <= radius
                        && Math.abs(next.getZ() - origin.getZ()) <= radius
                        && seen.add(next)) {
                        queue.addLast(next);
                    }
                }
            }
        }

        return result;
    }

    private static List<BlockPos> facePlane(BlockPos center, Direction face, int radius) {
        List<BlockPos> result = new ArrayList<>();

        for (int a = -radius; a <= radius; a++) {
            for (int b = -radius; b <= radius; b++) {
                result.add(switch (face.getAxis()) {
                    case X -> center.offset(0, a, b);
                    case Y -> center.offset(a, 0, b);
                    case Z -> center.offset(a, b, 0);
                });
            }
        }

        return result;
    }

    private static boolean naturalTerrain(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK)
            || state.is(Blocks.DIRT)
            || state.is(Blocks.COARSE_DIRT)
            || state.is(Blocks.PODZOL)
            || state.is(Blocks.STONE)
            || state.is(Blocks.SAND)
            || state.is(Blocks.RED_SAND)
            || state.is(Blocks.GRAVEL)
            || state.is(Blocks.DEEPSLATE)
            || state.is(Blocks.NETHERRACK)
            || state.is(Blocks.END_STONE);
    }

    private static BlockState copySharedProperties(BlockState source, BlockState target) {
        BlockState result = target;

        for (Property sourceProperty : source.getProperties()) {
            for (Property targetProperty : target.getProperties()) {
                if (sourceProperty.getName().equals(targetProperty.getName()) && sourceProperty.getValueClass() == targetProperty.getValueClass()) {
                    Comparable value = source.getValue(sourceProperty);
                    if (targetProperty.getPossibleValues().contains(value)) {
                        result = result.setValue(targetProperty, value);
                    }
                }
            }
        }

        return result;
    }

    private static int localAverageHeight(ServerLevel level, BlockPos center) {
        int total = 0;
        int count = 0;

        for (Direction direction : Plane.HORIZONTAL) {
            BlockPos offset = center.relative(direction);
            total += level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, offset.getX(), offset.getZ()) - 1;
            count++;
        }

        return count == 0 ? center.getY() : Math.round((float)total / count);
    }

    private static EntityType<?> relatedProxy(Mob mob) {
        MobCategory category = mob.getType().getCategory();
        if (category == MobCategory.MONSTER) {
            return EntityType.SKELETON;
        } else if (category == MobCategory.WATER_CREATURE || category == MobCategory.WATER_AMBIENT || category == MobCategory.AXOLOTLS) {
            return EntityType.SALMON;
        } else {
            return mob instanceof Animal ? EntityType.SHEEP : EntityType.VILLAGER;
        }
    }

    private static BlockPos pocketCell(ServerPlayer player) {
        long bits = player.getUUID().getMostSignificantBits() ^ player.getUUID().getLeastSignificantBits();
        int cellX = (int)(bits & 262143L) - 131072;
        int cellZ = (int)(bits >>> 18 & 262143L) - 131072;
        return new BlockPos(cellX * 64, 64, cellZ * 64);
    }

    private static void ensurePocket(ServerLevel level, BlockPos center) {
        if (!level.getBlockState(center).is(Blocks.CRYING_OBSIDIAN)) {
            for (int x = -9; x <= 9; x++) {
                for (int z = -9; z <= 9; z++) {
                    BlockPos floor = center.offset(x, 0, z);
                    level.setBlock(
                        floor, Math.abs(x) != 9 && Math.abs(z) != 9 ? Blocks.SMOOTH_QUARTZ.defaultBlockState() : Blocks.OBSIDIAN.defaultBlockState(), 3
                    );
                    if (Math.abs(x) == 9 || Math.abs(z) == 9) {
                        for (int y = 1; y <= 5; y++) {
                            level.setBlock(floor.above(y), Blocks.TINTED_GLASS.defaultBlockState(), 3);
                        }
                    }
                }
            }

            level.setBlock(center, Blocks.CRYING_OBSIDIAN.defaultBlockState(), 3);
        }
    }

    private static void fx(AbilityContext context, BlockPos pos, int profile, float radius, float intensity, int duration) {
        AbilityFx.burst(context.level(), Vec3.atCenterOf(pos), 2, profile, radius, intensity, duration, pos.asLong() ^ context.level().getGameTime());
    }
}
