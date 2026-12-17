package net.efkrdnz.minefinitygauntlet.ability.stone;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.efkrdnz.minefinitygauntlet.ability.AbilityContext;
import net.efkrdnz.minefinitygauntlet.ability.AbilityHistory;
import net.efkrdnz.minefinitygauntlet.ability.AbilityState;
import net.efkrdnz.minefinitygauntlet.ability.AbilitySupport;
import net.efkrdnz.minefinitygauntlet.ability.fx.AbilityFx;
import net.efkrdnz.minefinitygauntlet.ability.runtime.TimeInfinityRuntime;
import net.efkrdnz.minefinitygauntlet.entity.ErasureProjectileEntity;
import net.efkrdnz.minefinitygauntlet.network.EntityErasureNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class TimeAbilities {
    private static final String BLOCK_ROLLBACK = "TimeBlockRollback";
    private static final String CONSTRUCTION_SNAPSHOT = "ConstructionSnapshot";

    private TimeAbilities() {
    }

    public static boolean use(AbilityContext context, int power) {
        return switch (power) {
            case 3 -> personalRewind(context);
            case 4 -> temporalAnchor(context);
            case 5 -> projectileRack(context);
            case 6 -> growthPulse(context);
            case 7 -> machineAccelerator(context);
            case 8 -> machinePause(context);
            case 9 -> dayDial(context);
            case 10 -> blockRollback(context);
            case 11 -> entityRewind(context);
            case 12 -> temporalOverclock(context);
            case 13 -> delayedTrigger(context);
            case 14 -> copperAging(context);
            case 15 -> temporalTrail(context);
            case 16 -> constructionSnapshot(context);
            case 17 -> timelineErasure(context);
            default -> false;
        };
    }

    public static void tick(AbilityContext context, int power) {
        if (power == 5 && TimeInfinityRuntime.hasProjectileRack(context.player()) && context.player().tickCount % 8 == 0) {
            AbilityFx.area(context.level(), context.player().position(), 3, 5, 2.8F, 0.62F, 12, context.player().getUUID().getLeastSignificantBits());
        }

        if (power == 4 && context.player().tickCount % 12 == 0) {
            TimeInfinityRuntime.anchor(context.player()).ifPresent(anchor -> {
                TimeInfinityRuntime.TemporalSnapshot snapshot = anchor.snapshot();
                ServerLevel level = context.player().getServer().getLevel(snapshot.dimension());
                if (level != null) {
                    AbilityFx.marker(level, snapshot.position(), 3, 4, 1.35F, 0.58F, 16, context.player().getUUID().getMostSignificantBits());
                }
            });
        }
    }

    private static boolean personalRewind(AbilityContext context) {
        if (!context.sneaking()) {
            AbilitySupport.actionbar(context.player(), "Sneak + Use to rewind five seconds");
            return true;
        } else {
            Optional<TimeInfinityRuntime.TemporalSnapshot> snapshot = TimeInfinityRuntime.playerSnapshot(context.player(), 100);
            if (snapshot.isEmpty()) {
                AbilitySupport.actionbar(context.player(), "Your personal timeline is not old enough yet");
                return true;
            } else if (!AbilitySupport.spendFood(context.player(), 3, 1.5F)) {
                return true;
            } else {
                Vec3 departure = context.player().position();
                if (!TimeInfinityRuntime.restorePlayer(context.player(), snapshot.get(), true)) {
                    AbilitySupport.actionbar(context.player(), "The old position is no longer loaded or safe to restore");
                    return true;
                } else {
                    AbilityFx.burst(context.level(), departure.add(0.0, 1.0, 0.0), 3, 3, 2.8F, 1.0F, 32, context.level().getGameTime());
                    ServerLevel destination = context.player().serverLevel();
                    AbilityFx.ring(destination, context.player().position().add(0.0, 1.0, 0.0), 3, 3, 2.2F, 1.1F, 34, context.player().getId());
                    AbilitySupport.actionbar(context.player(), "Rewound five seconds without changing inventory");
                    return true;
                }
            }
        }
    }

    private static boolean temporalAnchor(AbilityContext context) {
        Optional<TimeInfinityRuntime.TemporalAnchor> anchor = TimeInfinityRuntime.anchor(context.player());
        if (anchor.isEmpty()) {
            TimeInfinityRuntime.setAnchor(context.player(), 300);
            AbilityFx.marker(context.level(), context.player().position(), 3, 4, 1.8F, 0.9F, 300, context.player().getId());
            AbilitySupport.actionbar(context.player(), "Temporal anchor set for fifteen seconds");
            return true;
        }

        Vec3 departure = context.player().position();
        boolean restored = TimeInfinityRuntime.restorePlayer(context.player(), anchor.get().snapshot(), true);
        TimeInfinityRuntime.clearAnchor(context.player());
        if (restored) {
            AbilityFx.burst(context.level(), departure, 3, 4, 3.0F, 1.0F, 32, context.level().getGameTime());
            AbilityFx.ring(context.player().serverLevel(), context.player().position(), 3, 4, 2.4F, 1.2F, 36, context.player().getId());
            AbilitySupport.actionbar(context.player(), "Returned to your temporal anchor");
        } else {
            AbilitySupport.actionbar(context.player(), "The temporal anchor could not be restored");
        }

        return true;
    }

    private static boolean projectileRack(AbilityContext context) {
        if (TimeInfinityRuntime.hasProjectileRack(context.player())) {
            int released = TimeInfinityRuntime.releaseProjectiles(context.player());
            AbilityFx.burst(
                context.level(),
                context.player().getEyePosition().add(context.player().getLookAngle().scale(2.0)),
                3,
                5,
                2.5F,
                1.0F,
                26,
                context.player().getId()
            );
            AbilitySupport.actionbar(context.player(), "Released " + released + " preserved projectiles");
            return true;
        }

        int racked = TimeInfinityRuntime.rackProjectiles(context.player(), 12.0);
        AbilitySupport.actionbar(
            context.player(), racked == 0 ? "No eligible projectiles within twelve blocks" : "Racked " + racked + " projectiles; tap again to release"
        );
        if (racked > 0) {
            AbilityFx.area(context.level(), context.player().position(), 3, 5, 3.2F, 1.0F, 32, context.player().getId());
        }

        return true;
    }

    private static boolean growthPulse(AbilityContext context) {
        BlockPos center = context.clickedPos() == null ? context.player().blockPosition() : context.clickedPos();
        if (!AbilitySupport.spendExperience(context.player(), 5)) {
            return true;
        }

        int advanced = 0;

        for (BlockPos mutable : BlockPos.betweenClosed(center.offset(-5, -2, -5), center.offset(5, 3, 5))) {
            BlockPos pos = mutable.immutable();
            BlockState state = context.level().getBlockState(pos);
            if (AbilitySupport.canEdit(context.player(), pos, Direction.UP)) {
                if (state.getBlock() instanceof BonemealableBlock growable && growable.isValidBonemealTarget(context.level(), pos, state)) {
                    growable.performBonemeal(context.level(), context.level().random, pos, state);
                    advanced++;
                } else if (state.isRandomlyTicking()) {
                    for (int attempt = 0; attempt < 3; attempt++) {
                        state.randomTick(context.level(), pos, context.level().random);
                    }

                    advanced++;
                }

                if (advanced >= 128) {
                    break;
                }
            }
        }

        AbilityFx.area(context.level(), Vec3.atCenterOf(center), 3, 6, 6.5F, 0.92F, 42, center.asLong());
        AbilitySupport.actionbar(context.player(), "Advanced " + advanced + " safe growth targets");
        return true;
    }

    private static boolean machineAccelerator(AbilityContext context) {
        BlockPos pos = context.clickedPos();
        if (pos == null) {
            AbilitySupport.actionbar(context.player(), "Use Machine Accelerator on a furnace, brewer, campfire, hopper, or crafter");
            return true;
        }

        BlockEntity blockEntity = context.level().getBlockEntity(pos);
        if (!TimeInfinityRuntime.supportsAcceleration(blockEntity) || !AbilitySupport.canEdit(context.player(), pos, context.face())) {
            AbilitySupport.actionbar(context.player(), "That machine is not on the safe acceleration list");
            return true;
        }

        if (!AbilitySupport.spendExperience(context.player(), 8)) {
            return true;
        }

        TimeInfinityRuntime.accelerateMachine(context.level(), pos, context.player().getUUID(), 200);
        AbilityFx.marker(context.level(), Vec3.atCenterOf(pos), 3, 7, 1.5F, 1.0F, 200, pos.asLong());
        AbilitySupport.actionbar(context.player(), "Accelerating the selected machine at 3x speed for ten seconds");
        return true;
    }

    private static boolean machinePause(AbilityContext context) {
        BlockPos pos = context.clickedPos();
        if (pos == null) {
            AbilitySupport.actionbar(context.player(), "Use Machine Pause on a supported ticking machine");
            return true;
        } else {
            BlockEntity blockEntity = context.level().getBlockEntity(pos);
            if (TimeInfinityRuntime.supportsAcceleration(blockEntity) && AbilitySupport.canEdit(context.player(), pos, context.face())) {
                boolean paused = TimeInfinityRuntime.toggleMachinePause(context.level(), pos, 6000);
                AbilityFx.marker(context.level(), Vec3.atCenterOf(pos), 3, 8, 1.35F, paused ? 0.95F : 0.65F, paused ? 1200 : 28, pos.asLong());
                AbilitySupport.actionbar(context.player(), paused ? "Machine paused; use it again to resume" : "Machine timeline resumed");
                return true;
            } else {
                AbilitySupport.actionbar(context.player(), "That machine cannot be paused safely");
                return true;
            }
        }
    }

    private static boolean dayDial(AbilityContext context) {
        CompoundTag root = AbilityState.data(context.player());
        if (context.sneaking()) {
            int phase = Math.floorMod(root.getInt("DayDialPhase") + 1, 4);
            root.putInt("DayDialPhase", phase);
            AbilitySupport.actionbar(context.player(), "Day Dial target: " + List.of("dawn", "noon", "dusk", "midnight").get(phase));
            return true;
        }

        int phase = Math.floorMod(root.getInt("DayDialPhase"), 4);
        long target = new long[]{0L, 6000L, 12000L, 18000L}[phase];
        long current = Math.floorMod(context.level().getDayTime(), 24000L);
        long distance = Math.floorMod(target - current, 24000L);
        int cost = Math.max(2, (int)Math.ceil(distance / 1800.0));
        if (!AbilitySupport.spendExperience(context.player(), cost)) {
            return true;
        }

        TimeInfinityRuntime.startDayShift(context.level(), target, 100);
        AbilityFx.marker(context.level(), context.player().position().add(0.0, 10.0, 0.0), 3, 9, 12.0F, 1.1F, 110, target);
        AbilitySupport.actionbar(context.player(), "Turning the sky toward " + List.of("dawn", "noon", "dusk", "midnight").get(phase) + " for " + cost + " XP");
        return true;
    }

    private static boolean blockRollback(AbilityContext context) {
        BlockPos center = context.clickedPos() == null ? context.player().blockPosition() : context.clickedPos();
        CompoundTag root = AbilityState.data(context.player());
        if (!context.sneaking() && root.contains("TimeBlockRollback", 10)) {
            if (!AbilitySupport.spendExperience(context.player(), 8)) {
                return true;
            }

            int restored = AbilityHistory.restore(context.player(), "TimeBlockRollback", false);
            AbilityFx.area(context.level(), Vec3.atCenterOf(center), 3, 10, 6.0F, 1.15F, 48, center.asLong() ^ context.level().getGameTime());
            AbilitySupport.actionbar(context.player(), restored == 0 ? "No supported block differences were restored" : "Rolled back " + restored + " blocks");
            return true;
        } else {
            List<BlockPos> positions = boundedVolume(center, 4, 2, 512);
            int captured = AbilityHistory.capture(context.player(), "TimeBlockRollback", positions);
            AbilityFx.area(context.level(), Vec3.atCenterOf(center), 3, 10, 5.5F, 0.72F, 34, center.asLong());
            AbilitySupport.actionbar(context.player(), "Captured " + captured + " blocks for rollback; use again to restore changes");
            return true;
        }
    }

    private static boolean entityRewind(AbilityContext context) {
        Optional<LivingEntity> target = AbilitySupport.targetLiving(context.player(), 28.0, Entity::isAlive);
        if (target.isEmpty()) {
            AbilitySupport.actionbar(context.player(), "Aim at a loaded living entity within 28 blocks");
            return true;
        }

        LivingEntity living = target.get();
        Optional<TimeInfinityRuntime.TemporalSnapshot> snapshot = living instanceof ServerPlayer player
            ? TimeInfinityRuntime.playerSnapshot(player, 100)
            : TimeInfinityRuntime.entitySnapshot(living, 100);
        if (snapshot.isEmpty()) {
            AbilitySupport.actionbar(context.player(), "That entity has no five-second timeline yet");
            return true;
        }

        Vec3 departure = living.position();
        boolean restored = living instanceof ServerPlayer player
            ? TimeInfinityRuntime.restorePlayer(player, snapshot.get(), false)
            : TimeInfinityRuntime.restoreEntity(living, snapshot.get(), false);
        if (restored) {
            AbilityFx.tether(context.player(), living, 3, 11, 0.7F, 1.0F, 28, living.getId());
            AbilityFx.burst(context.level(), departure, 3, 11, 2.4F, 0.85F, 28, living.getId());
            AbilitySupport.actionbar(context.player(), "Rewound " + living.getName().getString() + " by five seconds");
        }

        return true;
    }

    private static boolean temporalOverclock(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        root.remove("Cooldowns");
        root.remove("CooldownDebt");
        Set<Item> items = new HashSet<>();

        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (!player.getInventory().getItem(slot).isEmpty()) {
                items.add(player.getInventory().getItem(slot).getItem());
            }
        }

        items.forEach(player.getCooldowns()::removeCooldown);
        List<Holder<MobEffect>> harmful = player.getActiveEffects()
            .stream()
            .filter(instance -> !instance.getEffect().value().isBeneficial())
            .map(MobEffectInstance::getEffect)
            .toList();
        harmful.forEach(player::removeEffect);
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 1800, 4));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1800, 3));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 1800, 3));
        player.addEffect(new MobEffectInstance(MobEffects.JUMP, 1800, 2));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 1800, 1));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1800, 1));
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 1800, 0));
        AbilityFx.attached(player, 3, 4, 3.4F, 2.4F, 1200, player.getUUID().getMostSignificantBits());
        AbilityFx.area(context.level(), player.position(), 3, 4, 12.0F, 2.2F, 70, context.level().getGameTime());
        AbilityFx.ring(context.level(), player.position().add(0.0, 1.0, 0.0), 3, 7, 5.0F, 2.8F, 60, player.getId());
        AbilitySupport.actionbar(player, "Temporal Overclock: your body is racing ninety seconds ahead of the world");
        return true;
    }

    private static boolean delayedTrigger(AbilityContext context) {
        CompoundTag root = AbilityState.data(context.player());
        if (context.sneaking() && context.clickedPos() == null) {
            int delay = root.getInt("TriggerDelaySeconds");
            delay = delay <= 0 ? 1 : delay % 15 + 1;
            root.putInt("TriggerDelaySeconds", delay);
            AbilitySupport.actionbar(context.player(), "Delayed Trigger: " + delay + " seconds");
            return true;
        }

        if (context.clickedPos() == null) {
            AbilitySupport.actionbar(context.player(), "Use Delayed Trigger on a block face; sneak in air to change delay");
            return true;
        }

        int delay = root.getInt("TriggerDelaySeconds");
        if (delay <= 0) {
            delay = 5;
        }

        BlockPos output = context.clickedPos().relative(context.face());
        BlockState previous = context.level().getBlockState(output);
        if (previous.canBeReplaced() && AbilitySupport.canEdit(context.player(), output, context.face())) {
            ServerLevel level = context.level();
            ServerPlayer player = context.player();
            int delayTicks = delay * 20;
            MinefinityGauntletMod.queueServerWork(delayTicks, () -> {
                if (level.hasChunkAt(output) && level.getBlockState(output).canBeReplaced() && AbilitySupport.canEdit(player, output, context.face())) {
                    level.setBlock(output, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                    AbilityFx.burst(level, Vec3.atCenterOf(output), 3, 13, 1.8F, 1.0F, 16, output.asLong());
                    MinefinityGauntletMod.queueServerWork(10, () -> {
                        if (level.hasChunkAt(output) && level.getBlockState(output).is(Blocks.REDSTONE_BLOCK)) {
                            level.setBlock(output, previous, 3);
                        }
                    });
                }
            });
            AbilityFx.marker(level, Vec3.atCenterOf(output), 3, 13, 1.2F, 0.8F, delayTicks, output.asLong());
            AbilitySupport.actionbar(player, "Pulse scheduled in " + delay + " seconds");
            return true;
        } else {
            AbilitySupport.actionbar(context.player(), "The selected face needs an editable empty pulse cell");
            return true;
        }
    }

    private static boolean copperAging(AbilityContext context) {
        BlockPos origin = context.clickedPos();
        if (origin == null) {
            AbilitySupport.actionbar(context.player(), "Use Copper Aging on connected unwaxed copper");
            return true;
        }

        BlockState first = context.level().getBlockState(origin);
        if ((context.sneaking() ? WeatheringCopper.getPrevious(first) : nextCopper(first)).isEmpty()) {
            AbilitySupport.actionbar(context.player(), context.sneaking() ? "This copper cannot be de-aged" : "This copper cannot age further");
            return true;
        }

        if (!AbilitySupport.spendExperience(context.player(), 4)) {
            return true;
        }

        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        queue.add(origin);
        seen.add(origin);
        int changed = 0;

        while (!queue.isEmpty() && changed < 128) {
            BlockPos pos = queue.removeFirst();
            BlockState state = context.level().getBlockState(pos);
            Optional<BlockState> replacement = context.sneaking() ? WeatheringCopper.getPrevious(state) : nextCopper(state);
            if (!replacement.isEmpty() && AbilitySupport.canEdit(context.player(), pos, Direction.UP)) {
                context.level().setBlock(pos, replacement.get(), 3);
                changed++;

                for (Direction direction : Direction.values()) {
                    BlockPos next = pos.relative(direction);
                    if (Math.abs(next.getX() - origin.getX()) <= 8
                        && Math.abs(next.getY() - origin.getY()) <= 8
                        && Math.abs(next.getZ() - origin.getZ()) <= 8
                        && seen.add(next)) {
                        queue.addLast(next);
                    }
                }
            }
        }

        AbilityFx.area(context.level(), Vec3.atCenterOf(origin), 3, 14, 5.0F, 0.95F, 38, origin.asLong());
        AbilitySupport.actionbar(context.player(), (context.sneaking() ? "Reversed " : "Advanced ") + changed + " copper blocks");
        return true;
    }

    private static boolean temporalTrail(AbilityContext context) {
        boolean enabled = !TimeInfinityRuntime.trailEnabled(context.player());
        TimeInfinityRuntime.setTrail(context.player(), enabled);
        if (enabled) {
            List<TimeInfinityRuntime.TemporalSnapshot> trail = TimeInfinityRuntime.playerTrail(context.player(), 200, 5);
            int index = 0;

            for (TimeInfinityRuntime.TemporalSnapshot snapshot : trail) {
                if (snapshot.dimension().equals(context.level().dimension())) {
                    AbilityFx.ring(
                        context.level(),
                        snapshot.position().add(0.0, 0.1, 0.0),
                        3,
                        15,
                        0.55F,
                        0.28F + 0.42F * index / Math.max(1, trail.size()),
                        200,
                        snapshot.gameTime()
                    );
                }

                index++;
            }
        }

        AbilitySupport.actionbar(context.player(), enabled ? "Displaying your ten-second temporal trail" : "Temporal trail hidden");
        return true;
    }

    private static boolean constructionSnapshot(AbilityContext context) {
        BlockPos center = context.clickedPos();
        if (center == null) {
            AbilitySupport.actionbar(context.player(), "Use Construction Snapshot on the center of the build");
            return true;
        }

        CompoundTag root = AbilityState.data(context.player());
        if (!context.sneaking() && root.contains("ConstructionSnapshot", 10)) {
            CompoundTag snapshot = root.getCompound("ConstructionSnapshot");
            if (!context.level().dimension().location().toString().equals(snapshot.getString("Dimension"))) {
                AbilitySupport.actionbar(context.player(), "The construction snapshot belongs to another dimension");
                return true;
            }

            int differences = AbilityHistory.differences(context.player(), "ConstructionSnapshot");
            ListTag blocks = snapshot.getList("Blocks", 10);
            int shown = 0;

            for (Tag raw : blocks) {
                CompoundTag entry = (CompoundTag)raw;
                BlockPos pos = BlockPos.of(entry.getLong("Pos"));
                if (!context.level()
                    .getBlockState(pos)
                    .equals(NbtUtils.readBlockState(context.player().registryAccess().lookupOrThrow(BuiltInRegistries.BLOCK.key()), entry.getCompound("State")))
                    )
                 {
                    AbilityFx.marker(context.level(), Vec3.atCenterOf(pos), 3, 16, 0.55F, 0.58F, 240, pos.asLong());
                    if (++shown >= 96) {
                        break;
                    }
                }
            }

            AbilitySupport.actionbar(context.player(), differences + " construction differences highlighted");
            return true;
        } else {
            int captured = AbilityHistory.capture(context.player(), "ConstructionSnapshot", boundedVolume(center, 4, 3, 512));
            AbilityFx.area(context.level(), Vec3.atCenterOf(center), 3, 16, 5.5F, 0.75F, 38, center.asLong());
            AbilitySupport.actionbar(context.player(), "Saved a " + captured + "-block construction snapshot");
            return true;
        }
    }

    private static boolean timelineErasure(AbilityContext context) {
        if (!AbilitySupport.spendExperience(context.player(), 4)) {
            return true;
        }

        ErasureProjectileEntity.shoot(context.level(), context.player(), EntityErasureNetwork.Style.TIME);
        context.level().playSound((Player)null, context.player().blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.85F, 1.65F);
        AbilitySupport.actionbar(context.player(), "Timeline Erasure launched");
        return true;
    }

    private static List<BlockPos> boundedVolume(BlockPos center, int horizontalRadius, int verticalRadius, int limit) {
        List<BlockPos> positions = new ArrayList<>();

        for (BlockPos mutable : BlockPos.betweenClosed(
            center.offset(-horizontalRadius, -verticalRadius, -horizontalRadius), center.offset(horizontalRadius, verticalRadius, horizontalRadius)
        )) {
            positions.add(mutable.immutable());
            if (positions.size() >= limit) {
                break;
            }
        }

        return positions;
    }

    private static Optional<BlockState> nextCopper(BlockState state) {
        return WeatheringCopper.getNext(state.getBlock()).map(block -> block.withPropertiesOf(state));
    }
}
