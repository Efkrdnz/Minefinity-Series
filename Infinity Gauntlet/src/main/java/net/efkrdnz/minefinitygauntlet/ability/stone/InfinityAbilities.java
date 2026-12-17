package net.efkrdnz.minefinitygauntlet.ability.stone;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.efkrdnz.minefinitygauntlet.ability.AbilityContext;
import net.efkrdnz.minefinitygauntlet.ability.AbilityHistory;
import net.efkrdnz.minefinitygauntlet.ability.AbilityState;
import net.efkrdnz.minefinitygauntlet.ability.AbilitySupport;
import net.efkrdnz.minefinitygauntlet.ability.DespawnAttackCredit;
import net.efkrdnz.minefinitygauntlet.ability.fx.AbilityFx;
import net.efkrdnz.minefinitygauntlet.beam.BeamOrigin;
import net.efkrdnz.minefinitygauntlet.network.EntityErasureNetwork;
import net.efkrdnz.minefinitygauntlet.network.InfinityBeamNetwork;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.efkrdnz.minefinitygauntlet.network.UniversalLawNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class InfinityAbilities {
    private static final String LAST_INFINITY_EDIT = "LastInfinityEdit";
    private static final String CONSTRUCTION_SNAPSHOT = "ConstructionSnapshot";
    private static final String WORLD_REPAIR_SNAPSHOT = "WorldRepairSnapshot";
    private static final String INFINITY_BEAM_FULL_POWER = "InfinityBeamFullPower";
    private static final Map<UUID, InfinityAbilities.Charge> CHARGES = new HashMap<>();
    private static final double NORMAL_BEAM_RANGE = 128.0;
    private static final double FULL_POWER_RANGE = 224.0;
    private static final double NORMAL_BEAM_RADIUS = 2.6;
    private static final double FULL_POWER_RADIUS = 8.0;

    private InfinityAbilities() {
    }

    public static boolean use(AbilityContext context, int power) {
        return switch (power) {
            case 1 -> executeSnap(context);
            case 2 -> absoluteErasure(context);
            case 3 -> useInfinityBeam(context);
            case 4 -> openUniversalLawManager(context);
            case 5 -> startCharge(context, power, 50);
            case 6 -> buildersSnap(context);
            case 7 -> harvestSnap(context);
            case 8 -> sanctuarySnap(context);
            case 9 -> cleanupSnap(context);
            case 10 -> undoSnap(context);
            case 11 -> emergencyRecall(context);
            case 12 -> openUniversalLawManager(context);
            case 13 -> migrateRetiredFullPower(context);
            case 14 -> worldRepair(context);
            default -> false;
        };
    }

    public static void tick(AbilityContext context, int power) {
        if (power == 13) {
            migrateRetiredFullPower(context);
        } else {
            InfinityAbilities.Charge charge = CHARGES.get(context.player().getUUID());
            if (charge != null && charge.power == power && context.player().isUsingItem()) {
                if (power == 3) {
                    tickInfinityBeam(context);
                } else {
                    long elapsed = context.level().getGameTime() - charge.startedAt;
                    if (context.player().tickCount % 5 == 0) {
                        renderCharge(context, charge, elapsed);
                    }
                }
            }
        }
    }

    public static void release(ServerPlayer player, int stone, int power) {
        InfinityAbilities.Charge charge = CHARGES.remove(player.getUUID());
        if (charge != null) {
            if (charge.power == 3) {
                InfinityBeamNetwork.stop(player);
                player.level().playSound((Player)null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.72F, 0.72F);
            } else {
                long elapsed = player.serverLevel().getGameTime() - charge.startedAt;
                if (elapsed < charge.minimumTicks) {
                    AbilitySupport.actionbar(player, "Infinity charge collapsed before alignment");
                } else {
                    AbilityContext context = new AbilityContext(player, player.serverLevel(), charge.clickedPos, charge.face, charge.blockUse);
                    switch (charge.power) {
                        case 5:
                            executeConvergence(context);
                    }
                }
            }
        }
    }

    public static void clearRuntime(ServerPlayer player) {
        InfinityAbilities.Charge removed = CHARGES.remove(player.getUUID());
        if (removed != null && removed.power == 3) {
            InfinityBeamNetwork.stop(player);
        }
    }

    private static boolean startCharge(AbilityContext context, int power, int minimumTicks) {
        InfinityAbilities.Charge existing = CHARGES.get(context.player().getUUID());
        if (existing != null) {
            return true;
        }

        CHARGES.put(
            context.player().getUUID(),
            new InfinityAbilities.Charge(power, context.level().getGameTime(), minimumTicks, context.clickedPos(), context.face(), context.blockUse())
        );
        AbilityFx.attached(context.player(), 6, power, 2.4F, 2.2F, minimumTicks + 30, context.player().getUUID().getLeastSignificantBits());
        AbilitySupport.actionbar(context.player(), "Hold until the six stone arcs align, then release");
        return true;
    }

    private static void renderCharge(AbilityContext context, InfinityAbilities.Charge charge, long elapsed) {
        Vec3 center = context.player().position().add(0.0, context.player().getBbHeight() * 0.58, 0.0);
        float progress = Math.min(1.0F, (float)elapsed / charge.minimumTicks);

        for (int stone = 0; stone < 6; stone++) {
            double angle = context.level().getGameTime() * 0.08 + stone * Math.PI / 3.0;
            Vec3 orbit = center.add(Math.cos(angle) * (1.25 + progress * 0.45), 0.2 * Math.sin(angle * 2.0), Math.sin(angle) * (1.25 + progress * 0.45));
            AbilityFx.beam(
                context.level(),
                orbit,
                center,
                stone,
                charge.power,
                0.28F + progress * 0.18F,
                0.9F + progress * 1.5F,
                8,
                context.player().getId() * 31L + stone
            );
        }

        AbilityFx.ring(context.level(), center, 6, 7, 2.0F + progress * 3.5F, 1.2F + progress * 2.0F, 9, context.player().getId());
    }

    private static boolean executeSnap(AbilityContext context) {
        if (!context.sneaking()) {
            AbilitySupport.actionbar(context.player(), "Sneak and tap Use to unleash the Snap instantly");
            return true;
        }

        if (!AbilitySupport.spendExperience(context.player(), 30)) {
            return true;
        }

        List<LivingEntity> eligible = context.level()
            .getEntitiesOfClass(
                LivingEntity.class, context.player().getBoundingBox().inflate(128.0), livingx -> livingx.isAlive() && !(livingx instanceof ServerPlayer)
            )
            .stream()
            .sorted(Comparator.comparing(Entity::getUUID))
            .limit(512L)
            .toList();
        int parity = (int)(context.level().getGameTime() & 1L);
        int erased = 0;

        for (int index = 0; index < eligible.size(); index++) {
            if ((index & 1) == parity) {
                LivingEntity living = eligible.get(index);
                long hash = living.getUUID().getLeastSignificantBits() ^ context.level().getGameTime();
                EntityErasureNetwork.erase(living, EntityErasureNetwork.Style.DUST, 52, hash);
                DespawnAttackCredit.discard(context.player(), living);
                erased++;
            }
        }

        context.level().playSound((Player)null, context.player().blockPosition(), SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 1.8F, 0.48F);
        AbilitySupport.actionbar(context.player(), "The Snap erased " + erased + " of " + eligible.size() + " loaded non-player souls without a trace");
        return true;
    }

    private static boolean absoluteErasure(AbilityContext context) {
        Optional<LivingEntity> target = AbilitySupport.targetLiving(context.player(), 128.0, livingx -> !(livingx instanceof ServerPlayer));
        if (target.isEmpty()) {
            AbilitySupport.actionbar(context.player(), "Aim at a visible non-player living entity within 128 blocks");
            return true;
        }

        if (!AbilitySupport.spendExperience(context.player(), 12)) {
            return true;
        }

        LivingEntity living = target.get();
        long seed = living.getUUID().getMostSignificantBits() ^ living.getUUID().getLeastSignificantBits() ^ context.level().getGameTime();
        EntityErasureNetwork.erase(living, EntityErasureNetwork.Style.DUST, 52, seed);
        context.level().playSound((Player)null, living.blockPosition(), SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 1.6F, 0.46F);
        String name = living.getName().getString();
        DespawnAttackCredit.discard(context.player(), living);
        AbilitySupport.actionbar(context.player(), "Absolute Erasure removed " + name);
        return true;
    }

    private static boolean useInfinityBeam(AbilityContext context) {
        CompoundTag root = AbilityState.data(context.player());
        root.remove("InfinityBeamMode");
        if (context.sneaking()) {
            InfinityAbilities.Charge removed = CHARGES.remove(context.player().getUUID());
            if (removed != null && removed.power == 3) {
                InfinityBeamNetwork.stop(context.player());
            }

            boolean fullPower = !root.getBoolean("InfinityBeamFullPower");
            root.putBoolean("InfinityBeamFullPower", fullPower);
            context.player().stopUsingItem();
            context.level()
                .playSound(
                    (Player)null, context.player().blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.9F, fullPower ? 0.48F : 1.05F
                );
            AbilitySupport.actionbar(context.player(), "Infinity Beam mode: " + (fullPower ? "FULL POWER" : "Normal"));
            return true;
        } else {
            if (CHARGES.containsKey(context.player().getUUID())) {
                return true;
            }

            CHARGES.put(
                context.player().getUUID(),
                new InfinityAbilities.Charge(3, context.level().getGameTime(), 0, context.clickedPos(), context.face(), context.blockUse())
            );
            boolean fullPower = root.getBoolean("InfinityBeamFullPower");
            context.level()
                .playSound(
                    (Player)null,
                    context.player().blockPosition(),
                    SoundEvents.BEACON_ACTIVATE,
                    SoundSource.PLAYERS,
                    fullPower ? 2.1F : 1.15F,
                    fullPower ? 0.42F : 0.74F
                );
            AbilitySupport.actionbar(context.player(), "Infinity Beam firing: " + (fullPower ? "FULL POWER" : "Normal"));
            return true;
        }
    }

    private static void tickInfinityBeam(AbilityContext context) {
        boolean fullPower = AbilityState.data(context.player()).getBoolean("InfinityBeamFullPower");
        Vec3 direction = context.player().getLookAngle().normalize();
        HumanoidArm arm = BeamOrigin.usedArm(context.player());
        Vec3 start = BeamOrigin.worldPalm(context.player(), direction, 1.0F);
        boolean hitBlock = false;
        Vec3 end;
        if (fullPower) {
            end = loadedBeamEnd(context.level(), start, direction, 224.0);
        } else {
            Vec3 eye = context.player().getEyePosition();
            Vec3 maximumAim = eye.add(direction.scale(128.0));
            BlockHitResult aimHit = context.level().clip(new ClipContext(eye, maximumAim, Block.COLLIDER, Fluid.NONE, context.player()));
            Vec3 aimedEnd = aimHit.getType() == Type.MISS ? maximumAim : aimHit.getLocation();
            BlockHitResult palmHit = context.level().clip(new ClipContext(start, aimedEnd, Block.COLLIDER, Fluid.NONE, context.player()));
            hitBlock = palmHit.getType() != Type.MISS || aimHit.getType() != Type.MISS;
            end = palmHit.getType() == Type.MISS ? aimedEnd : palmHit.getLocation();
        }

        long seed = context.player().getUUID().getLeastSignificantBits() ^ (fullPower ? 5700357409661599745L : 2850178704830799621L);
        InfinityBeamNetwork.update(context.player(), start, end, fullPower, arm, seed);
        int interval = fullPower ? 4 : 3;
        if (context.player().tickCount % interval == 0) {
            damageBeamTargets(context, start, end, direction, fullPower);
        }

        if (fullPower) {
            if (context.player().tickCount % 2 == 0) {
                destroyBeamProjectiles(context, start, end, 8.0);
            }

            if (context.player().tickCount % 8 == 0) {
                destroyBeamCorridor(context, start, end, 4.65, 24000);
                context.level().playSound(null, end.x, end.y, end.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 3.6F, 0.42F);
            }
        } else if (hitBlock && context.player().tickCount % 5 == 0) {
            destroyBeamImpact(context, end.subtract(direction.scale(0.08)), 2);
            context.level().playSound(null, end.x, end.y, end.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.55F, 1.22F);
        }

        if (context.player().tickCount % 10 == 0) {
            context.level()
                .playSound(
                    (Player)null,
                    context.player().blockPosition(),
                    SoundEvents.BEACON_AMBIENT,
                    SoundSource.PLAYERS,
                    fullPower ? 1.45F : 0.68F,
                    fullPower ? 0.48F : 0.78F
                );
        }
    }

    private static boolean migrateRetiredFullPower(AbilityContext context) {
        MinefinityGauntletModVariables.PlayerVariables variables = context.player().getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
        variables.SelectedPower = 3.0;
        variables.syncPlayerVariables(context.player());
        AbilityState.data(context.player()).putBoolean("InfinityBeamFullPower", true);
        context.player().stopUsingItem();
        AbilitySupport.actionbar(context.player(), "FULL POWER moved into Infinity Beam mode; hold Use to fire");
        return true;
    }

    private static Vec3 loadedBeamEnd(ServerLevel level, Vec3 start, Vec3 direction, double range) {
        Vec3 lastLoaded = start;

        for (double distance = 1.0; distance <= range; distance++) {
            Vec3 candidate = start.add(direction.scale(distance));
            if (!level.isInWorldBounds(BlockPos.containing(candidate)) || !level.hasChunkAt(BlockPos.containing(candidate))) {
                break;
            }

            lastLoaded = candidate;
        }

        return lastLoaded;
    }

    private static int destroyBeamImpact(AbilityContext context, Vec3 center, int radius) {
        int destroyed = 0;
        BlockPos origin = BlockPos.containing(center);

        for (BlockPos mutable : BlockPos.betweenClosed(origin.offset(-radius, -radius, -radius), origin.offset(radius, radius, radius))) {
            BlockPos pos = mutable.immutable();
            if (!(pos.distSqr(origin) > radius * radius) && context.level().hasChunkAt(pos) && AbilitySupport.destroy(context.player(), pos, false)) {
                destroyed++;
            }
        }

        return destroyed;
    }

    private static int destroyBeamCorridor(AbilityContext context, Vec3 start, Vec3 end, double radius, int limit) {
        Vec3 axis = end.subtract(start);
        double length = axis.length();
        if (length < 0.1) {
            return 0;
        }

        Vec3 direction = axis.scale(1.0 / length);
        int extent = Mth.ceil(radius);
        Set<BlockPos> visited = new HashSet<>();
        int destroyed = 0;

        for (double distance = 0.0; distance <= length; distance += 0.82) {
            BlockPos center = BlockPos.containing(start.add(direction.scale(distance)));

            for (int x = -extent; x <= extent; x++) {
                for (int y = -extent; y <= extent; y++) {
                    for (int z = -extent; z <= extent; z++) {
                        if (!(x * x + y * y + z * z > radius * radius)) {
                            BlockPos pos = center.offset(x, y, z);
                            if (visited.add(pos) && context.level().hasChunkAt(pos) && AbilitySupport.destroy(context.player(), pos, false)) {
                                if (++destroyed >= limit) {
                                    return destroyed;
                                }
                            }
                        }
                    }
                }
            }
        }

        return destroyed;
    }

    private static int damageBeamTargets(AbilityContext context, Vec3 start, Vec3 end, Vec3 direction, boolean fullPower) {
        double radius = fullPower ? 8.0 : 2.6;
        AABB bounds = new AABB(start, end).inflate(radius + 3.0);
        int struck = 0;

        for (LivingEntity target : context.level()
            .getEntitiesOfClass(
                LivingEntity.class,
                bounds,
                entity -> entity.isAlive()
                    && entity != context.player()
                    && distanceToSegment(entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0), start, end) <= radius + entity.getBbWidth() * 0.5
            )
            .stream()
            .limit(256L)
            .toList()) {
            if (!target.isAlliedTo(context.player())
                && !context.player().isAlliedTo(target)
                && !(target instanceof ServerPlayer other && (!context.player().canHarmPlayer(other) || AbilitySupport.allied(context.player(), other)))) {
                boolean boss = target instanceof EnderDragon || target instanceof WitherBoss;
                float damage = fullPower
                    ? (boss ? 2048.0F : (target instanceof ServerPlayer ? 512.0F : 4096.0F))
                    : (boss ? 48.0F : (target instanceof ServerPlayer ? 32.0F : 96.0F));
                target.invulnerableTime = 0;
                if (target.hurt(context.player().damageSources().playerAttack(context.player()), damage)) {
                    double push = fullPower ? 9.0 : 2.4;
                    target.setDeltaMovement(target.getDeltaMovement().add(direction.scale(push)).add(0.0, fullPower ? 1.8 : 0.35, 0.0));
                    target.hurtMarked = true;
                    struck++;
                }
            }
        }

        return struck;
    }

    private static void destroyBeamProjectiles(AbilityContext context, Vec3 start, Vec3 end, double radius) {
        AABB bounds = new AABB(start, end).inflate(radius);

        for (Projectile projectile : context.level()
            .getEntitiesOfClass(Projectile.class, bounds, entity -> entity.isAlive() && distanceToSegment(entity.position(), start, end) <= radius)
            .stream()
            .limit(512L)
            .toList()) {
            projectile.discard();
        }
    }

    private static boolean openUniversalLawManager(AbilityContext context) {
        UniversalLawNetwork.openManager(context.player());
        return true;
    }

    private static void executeConvergence(AbilityContext context) {
        if (AbilitySupport.spendExperience(context.player(), 15)) {
            Vec3 origin = context.player().position();
            Vec3 look = context.player().getLookAngle().normalize();
            Vec3 destination = origin;

            for (int step = 32; step >= 2; step--) {
                Vec3 candidate = origin.add(look.scale(step));
                if (context.level().hasChunkAt(BlockPos.containing(candidate))
                    && context.level().noCollision(context.player(), context.player().getBoundingBox().move(candidate.subtract(origin)))) {
                    destination = candidate;
                    break;
                }
            }

            context.player().teleportTo(destination.x, destination.y, destination.z);
            int erased = 0;
            int bossesBroken = 0;

            for (Mob mob : context.level()
                .getEntitiesOfClass(Mob.class, context.player().getBoundingBox().inflate(32.0), entity -> entity.isAlive() && entity instanceof Enemy)
                .stream()
                .limit(256L)
                .toList()) {
                boolean boss = mob instanceof EnderDragon || mob instanceof WitherBoss;
                AbilityFx.burst(
                    context.level(),
                    mob.position().add(0.0, mob.getBbHeight() * 0.5, 0.0),
                    6,
                    10,
                    boss ? 7.0F : 3.5F,
                    boss ? 3.6F : 2.0F,
                    70,
                    mob.getUUID().getLeastSignificantBits()
                );
                if (!boss) {
                    DespawnAttackCredit.discard(context.player(), mob);
                    erased++;
                } else {
                    Vec3 away = mob.position().subtract(context.player().position());
                    if (away.lengthSqr() > 0.01) {
                        mob.setDeltaMovement(away.normalize().scale(6.0).add(0.0, 2.5, 0.0));
                    }

                    mob.invulnerableTime = 0;
                    mob.hurt(context.player().damageSources().playerAttack(context.player()), 512.0F);
                    mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 1200, 9));
                    mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1200, 9));
                    mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 1200, 0));
                    mob.hurtMarked = true;
                    bossesBroken++;
                }
            }

            int projectiles = 0;

            for (Projectile projectile : context.level()
                .getEntitiesOfClass(Projectile.class, context.player().getBoundingBox().inflate(32.0), Entity::isAlive)
                .stream()
                .limit(256L)
                .toList()) {
                projectile.discard();
                projectiles++;
            }

            List<Holder<MobEffect>> harmful = context.player()
                .getActiveEffects()
                .stream()
                .filter(instance -> !instance.getEffect().value().isBeneficial())
                .map(MobEffectInstance::getEffect)
                .toList();
            harmful.forEach(context.player()::removeEffect);
            context.player().setHealth(context.player().getMaxHealth());
            context.player().addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 1200, 4));
            context.player().addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 900, 2));
            context.player().addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, 3));
            context.player().addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 900, 2));
            context.player().addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 900, 2));

            for (int stone = 0; stone < 6; stone++) {
                AbilityFx.burst(
                    context.level(),
                    context.player().position().add(0.0, 1.0, 0.0),
                    stone,
                    7,
                    9.0F + stone,
                    3.2F,
                    90 + stone * 4,
                    context.player().getId() * 41L + stone
                );
            }

            AbilityFx.area(context.level(), context.player().position(), 6, 7, 36.0F, 4.0F, 130, context.level().getGameTime());
            AbilityFx.ring(context.level(), context.player().position().add(0.0, 1.0, 0.0), 6, 11, 24.0F, 3.8F, 120, erased + bossesBroken);
            AbilitySupport.actionbar(
                context.player(),
                "Convergence crossed 32 blocks, erased "
                    + erased
                    + " hostiles, shattered "
                    + bossesBroken
                    + " bosses, deleted "
                    + projectiles
                    + " projectiles, and crowned you in six-stone power"
            );
        }
    }

    private static boolean buildersSnap(AbilityContext context) {
        CompoundTag root = AbilityState.data(context.player());
        if (!root.contains("ConstructionSnapshot", 10)) {
            AbilitySupport.actionbar(context.player(), "Save a Time Stone Construction Snapshot before using Builder's Snap");
            return true;
        }

        CompoundTag snapshot = root.getCompound("ConstructionSnapshot");
        if (!context.level().dimension().location().toString().equals(snapshot.getString("Dimension"))) {
            AbilitySupport.actionbar(context.player(), "Builder's Snap cannot apply a blueprint from another dimension");
            return true;
        }

        if (!confirm(context, "ConfirmBuildersSnap", "Builder's Snap", 6.0F)) {
            return true;
        }

        ListTag entries = snapshot.getList("Blocks", 10);
        List<BlockPos> candidates = new ArrayList<>();

        for (Tag raw : entries) {
            candidates.add(BlockPos.of(((CompoundTag)raw).getLong("Pos")));
        }

        AbilityHistory.capture(context.player(), "LastInfinityEdit", candidates);
        int placed = 0;
        int missing = 0;

        for (Tag raw : entries) {
            CompoundTag entry = (CompoundTag)raw;
            BlockPos pos = BlockPos.of(entry.getLong("Pos"));
            BlockState expected = NbtUtils.readBlockState(
                context.player().registryAccess().lookupOrThrow(BuiltInRegistries.BLOCK.key()), entry.getCompound("State")
            );
            BlockState current = context.level().getBlockState(pos);
            if (!expected.isAir()
                && !expected.hasBlockEntity()
                && !current.equals(expected)
                && current.canBeReplaced()
                && AbilitySupport.canEdit(context.player(), pos, Direction.UP)) {
                int slot = findSupply(context.player(), expected.getBlock().asItem());
                if (slot < 0 && !context.player().getAbilities().instabuild) {
                    missing++;
                } else if (context.level().setBlock(pos, expected, 3)) {
                    if (!context.player().getAbilities().instabuild) {
                        context.player().getInventory().getItem(slot).shrink(1);
                    }

                    if (++placed >= 256) {
                        break;
                    }
                }
            }
        }

        AbilityFx.area(context.level(), context.player().position(), 6, 6, 12.0F, 1.4F, 60, context.level().getGameTime());
        AbilitySupport.actionbar(context.player(), "Builder's Snap placed " + placed + " blocks" + (missing > 0 ? "; " + missing + " lacked materials" : ""));
        return true;
    }

    private static boolean harvestSnap(AbilityContext context) {
        if (!confirm(context, "ConfirmHarvestSnap", "Harvest Snap", 12.0F)) {
            return true;
        }

        BlockPos center = context.clickedPos() == null ? context.player().blockPosition() : context.clickedPos();
        int harvested = 0;

        for (BlockPos mutable : BlockPos.betweenClosed(center.offset(-12, -3, -12), center.offset(12, 4, 12))) {
            BlockPos pos = mutable.immutable();
            BlockState state = context.level().getBlockState(pos);
            if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state) && AbilitySupport.canEdit(context.player(), pos, Direction.UP)) {
                List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(
                    state, context.level(), pos, context.level().getBlockEntity(pos), context.player(), context.player().getMainHandItem()
                );
                consumeOne(drops, crop.asItem());
                drops.forEach(stack -> AbilitySupport.addToInventoryOrDrop(context.player(), stack));
                context.level().setBlock(pos, crop.getStateForAge(0), 3);
                if (++harvested >= 384) {
                    break;
                }
            }
        }

        AbilityFx.area(context.level(), Vec3.atCenterOf(center), 6, 7, 13.0F, 1.25F, 58, center.asLong());
        AbilitySupport.actionbar(context.player(), "Harvested and replanted " + harvested + " mature crops");
        return true;
    }

    private static boolean sanctuarySnap(AbilityContext context) {
        if (!confirm(context, "ConfirmSanctuarySnap", "Sanctuary Snap", 18.0F)) {
            return true;
        }

        Vec3 center = context.clickedPos() == null ? context.player().position() : Vec3.atCenterOf(context.clickedPos());
        int moved = 0;

        for (Mob mob : context.level()
            .getEntitiesOfClass(
                Mob.class,
                new AABB(center, center).inflate(24.0),
                entity -> entity.isAlive()
                    && entity instanceof Enemy
                    && !entity.hasCustomName()
                    && !(entity instanceof EnderDragon)
                    && !(entity instanceof WitherBoss)
            )) {
            double angle = (mob.getUUID().getLeastSignificantBits() & 65535L) / 65535.0 * Math.PI * 2.0;
            int x = (int)Math.floor(center.x + Math.cos(angle) * 34.0);
            int z = (int)Math.floor(center.z + Math.sin(angle) * 34.0);
            BlockPos column = new BlockPos(x, BlockPos.containing(center).getY(), z);
            if (context.level().hasChunkAt(column)) {
                int y = context.level().getHeight(Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                mob.teleportTo(x + 0.5, y, z + 0.5);
                AbilityFx.burst(context.level(), mob.position(), 6, 8, 2.0F, 0.85F, 28, mob.getId());
                moved++;
            }
        }

        AbilityFx.area(context.level(), center, 6, 8, 24.0F, 1.35F, 70, context.level().getGameTime());
        AbilitySupport.actionbar(context.player(), "Displaced " + moved + " ordinary hostiles; bosses and named mobs were spared");
        return true;
    }

    private static boolean cleanupSnap(AbilityContext context) {
        CompoundTag root = AbilityState.data(context.player());
        if (context.sneaking()) {
            boolean delete = !root.getBoolean("CleanupDeleteClutter");
            root.putBoolean("CleanupDeleteClutter", delete);
            AbilitySupport.actionbar(context.player(), "Cleanup disposable-clutter filter: " + (delete ? "delete" : "collect only"));
            return true;
        }

        if (!confirm(context, "ConfirmCleanupSnap", "Cleanup Snap", 18.0F)) {
            return true;
        }

        Set<Item> clutter = Set.of(Items.ROTTEN_FLESH, Items.POISONOUS_POTATO, Items.COBBLESTONE, Items.DIRT, Items.NETHERRACK, Items.GRAVEL, Items.WHEAT_SEEDS);
        boolean delete = root.getBoolean("CleanupDeleteClutter");
        int collected = 0;
        int deleted = 0;

        for (ItemEntity itemEntity : context.level()
            .getEntitiesOfClass(
                ItemEntity.class,
                context.player().getBoundingBox().inflate(24.0),
                entity -> entity.isAlive() && !entity.hasPickUpDelay() && (entity.getOwner() == null || entity.getOwner() == context.player())
            )) {
            ItemStack stack = itemEntity.getItem();
            if (delete && clutter.contains(stack.getItem())) {
                deleted += stack.getCount();
                itemEntity.discard();
            } else {
                int before = stack.getCount();
                context.player().getInventory().add(stack);
                collected += before - stack.getCount();
                if (stack.isEmpty()) {
                    itemEntity.discard();
                } else {
                    itemEntity.setItem(stack);
                }
            }
        }

        AbilityFx.area(context.level(), context.player().position(), 6, 9, 24.0F, 1.2F, 54, context.level().getGameTime());
        AbilitySupport.actionbar(context.player(), "Collected " + collected + " items" + (delete ? " and erased " + deleted + " configured clutter" : ""));
        return true;
    }

    private static boolean undoSnap(AbilityContext context) {
        if (!confirm(context, "ConfirmUndoSnap", "Undo Snap", 18.0F)) {
            return true;
        }

        int restored = AbilityHistory.restore(context.player(), "LastInfinityEdit", false);
        AbilityFx.area(context.level(), context.player().position(), 6, 12, 28.0F, 3.8F, 120, context.level().getGameTime());
        AbilityFx.ring(context.level(), context.player().position().add(0.0, 1.0, 0.0), 6, 4, 18.0F, 3.4F, 110, restored);
        AbilitySupport.actionbar(
            context.player(),
            restored == 0 ? "No supported Infinity edit is available" : "Undo Snap rewrote " + restored + " blocks; the restoration point remains reusable"
        );
        return true;
    }

    private static boolean emergencyRecall(AbilityContext context) {
        CompoundTag root = AbilityState.data(context.player());
        if (context.sneaking() && context.clickedPos() != null) {
            BlockPos requested = context.clickedPos().relative(context.face());
            Optional<Vec3> safe = safeRecallTarget(context.level(), requested, context.player());
            if (safe.isEmpty()) {
                AbilitySupport.actionbar(context.player(), "That location has no safe, loaded recall landing");
                return true;
            } else {
                BlockPos configured = BlockPos.containing(safe.get());
                AbilityState.putPosition(root, "InfinitySafe", context.level(), configured);
                AbilityFx.marker(context.level(), safe.get(), 6, 11, 2.0F, 0.9F, 80, configured.asLong());
                AbilitySupport.actionbar(context.player(), "Emergency safe point configured");
                return true;
            }
        } else {
            Optional<AbilityState.SavedPosition> saved = AbilityState.getPosition(root, "InfinitySafe");
            ServerLevel destination = saved.<ServerLevel>map(
                    position -> context.player().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, position.dimension()))
                )
                .orElse(context.player().getServer().overworld());
            if (destination == null) {
                destination = context.player().getServer().overworld();
            }

            BlockPos target = saved.map(AbilityState.SavedPosition::pos).orElse(destination.getSharedSpawnPos());
            Optional<Vec3> ownerLanding = safeRecallTarget(destination, target, context.player());
            if (ownerLanding.isEmpty() && saved.isPresent()) {
                destination = context.player().getServer().overworld();
                target = destination.getSharedSpawnPos();
                ownerLanding = safeRecallTarget(destination, target, context.player());
            }

            if (ownerLanding.isEmpty()) {
                AbilitySupport.actionbar(context.player(), "No safe, loaded recall landing is currently available");
                return true;
            }

            if (!confirm(context, "ConfirmEmergencyRecall", "Emergency Recall (teammates must sneak to consent)", 12.0F)) {
                return true;
            }

            Vec3 sharedLanding = ownerLanding.get();
            int recalled = 0;

            for (ServerPlayer teammate : context.player().getServer().getPlayerList().getPlayers()) {
                if ((teammate == context.player() || AbilitySupport.allied(context.player(), teammate) && teammate.isShiftKeyDown())
                    && !teammate.isPassenger()
                    && !teammate.isVehicle()) {
                    Optional<Vec3> teammateLanding = safeRecallTarget(destination, BlockPos.containing(sharedLanding), teammate);
                    if (!teammateLanding.isEmpty()) {
                        AbilityFx.burst(teammate.serverLevel(), teammate.position(), 6, 11, 2.8F, 1.0F, 34, teammate.getId());
                        Vec3 landing = teammateLanding.get();
                        if (teammate.serverLevel() == destination) {
                            teammate.teleportTo(landing.x, landing.y, landing.z);
                        } else {
                            teammate.changeDimension(
                                new DimensionTransition(
                                    destination, landing, Vec3.ZERO, teammate.getYRot(), teammate.getXRot(), DimensionTransition.PLAY_PORTAL_SOUND
                                )
                            );
                        }

                        recalled++;
                    }
                }
            }

            AbilityFx.area(destination, sharedLanding, 6, 11, 7.0F, 1.4F, 60, BlockPos.containing(sharedLanding).asLong());
            AbilitySupport.actionbar(context.player(), "Recalled " + recalled + " consenting team members");
            return true;
        }
    }

    private static boolean worldRepair(AbilityContext context) {
        BlockPos center = context.clickedPos() == null ? context.player().blockPosition() : context.clickedPos();
        CompoundTag root = AbilityState.data(context.player());
        if (!context.sneaking() && root.contains("WorldRepairSnapshot", 10)) {
            CompoundTag snapshot = root.getCompound("WorldRepairSnapshot");
            if (!context.level().dimension().location().toString().equals(snapshot.getString("Dimension"))) {
                AbilitySupport.actionbar(context.player(), "World Repair cannot rewrite a snapshot from another dimension");
                return true;
            }

            if (!confirm(context, "ConfirmWorldRepair", "World Repair", 18.0F)) {
                return true;
            }

            ListTag entries = snapshot.getList("Blocks", 10);
            List<BlockPos> positions = new ArrayList<>();

            for (Tag raw : entries) {
                positions.add(BlockPos.of(((CompoundTag)raw).getLong("Pos")));
            }

            AbilityHistory.capture(context.player(), "LastInfinityEdit", positions);
            int repaired = 0;
            int conflicts = 0;

            for (Tag raw : entries) {
                CompoundTag entry = (CompoundTag)raw;
                BlockPos pos = BlockPos.of(entry.getLong("Pos"));
                BlockState expected = NbtUtils.readBlockState(
                    context.player().registryAccess().lookupOrThrow(BuiltInRegistries.BLOCK.key()), entry.getCompound("State")
                );
                BlockState current = context.level().getBlockState(pos);
                if (AbilitySupport.canEdit(context.player(), pos, Direction.UP) && !current.hasBlockEntity() && !expected.hasBlockEntity()) {
                    if (!current.isAir() && !isTerrain(current) && !current.equals(expected)) {
                        conflicts++;
                    } else if (!current.equals(expected) && context.level().setBlock(pos, expected, 3)) {
                        repaired++;
                    }
                }
            }

            AbilityFx.area(context.level(), Vec3.atCenterOf(center), 6, 12, 28.0F, 4.0F, 130, center.asLong() ^ context.level().getGameTime());
            AbilityFx.ring(context.level(), Vec3.atCenterOf(center), 6, 9, 18.0F, 3.5F, 120, repaired);
            AbilityFx.burst(context.level(), Vec3.atCenterOf(center), 6, 7, 10.0F, 3.2F, 100, conflicts);
            AbilitySupport.actionbar(context.player(), "World Repair restored " + repaired + " cells and preserved " + conflicts + " newer protected edits");
            return true;
        } else {
            List<BlockPos> positions = sphere(center, 7, 512);
            int captured = AbilityHistory.capture(context.player(), "WorldRepairSnapshot", positions);
            AbilityFx.area(context.level(), Vec3.atCenterOf(center), 6, 14, 7.0F, 0.82F, 44, center.asLong());
            AbilitySupport.actionbar(context.player(), "Trusted terrain snapshot saved with " + captured + " cells");
            return true;
        }
    }

    private static boolean confirm(AbilityContext context, String key, String label, float radius) {
        CompoundTag root = AbilityState.data(context.player());
        long now = context.level().getGameTime();
        if (root.getLong(key) <= now) {
            root.putLong(key, now + 100L);
            AbilityFx.area(
                context.level(),
                context.clickedPos() == null ? context.player().position() : Vec3.atCenterOf(context.clickedPos()),
                6,
                13,
                radius,
                0.68F,
                100,
                now
            );
            AbilitySupport.actionbar(context.player(), label + " armed; use again within five seconds to confirm");
            return false;
        } else {
            root.remove(key);
            return true;
        }
    }

    private static Optional<Vec3> safeRecallTarget(ServerLevel level, BlockPos requested, ServerPlayer player) {
        for (int vertical : new int[]{0, 1, -1, 2}) {
            for (int radius = 0; radius <= 1; radius++) {
                for (int x = -radius; x <= radius; x++) {
                    for (int z = -radius; z <= radius; z++) {
                        if (radius <= 0 || Math.abs(x) == radius || Math.abs(z) == radius) {
                            BlockPos candidate = requested.offset(x, vertical, z);
                            if (level.isInWorldBounds(candidate)
                                && level.hasChunkAt(candidate)
                                && level.hasChunkAt(candidate.below())
                                && !level.getBlockState(candidate.below()).getCollisionShape(level, candidate.below()).isEmpty()
                                && level.getFluidState(candidate).isEmpty()
                                && level.getFluidState(candidate.above()).isEmpty()) {
                                Vec3 landing = Vec3.atBottomCenterOf(candidate);
                                AABB moved = player.getBoundingBox().move(landing.subtract(player.position()));
                                if (level.noCollision(player, moved)) {
                                    return Optional.of(landing);
                                }
                            }
                        }
                    }
                }
            }
        }

        return Optional.empty();
    }

    private static int findSupply(ServerPlayer player, Item item) {
        if (item == Items.AIR) {
            return -1;
        }

        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty() && stack.is(item)) {
                return slot;
            }
        }

        return -1;
    }

    private static void consumeOne(List<ItemStack> stacks, Item item) {
        for (ItemStack stack : stacks) {
            if (stack.is(item) && !stack.isEmpty()) {
                stack.shrink(1);
                return;
            }
        }
    }

    private static double distanceToSegment(Vec3 point, Vec3 start, Vec3 end) {
        Vec3 axis = end.subtract(start);
        double lengthSquared = axis.lengthSqr();
        if (lengthSquared < 1.0E-7) {
            return point.distanceTo(start);
        }

        double progress = Math.max(0.0, Math.min(1.0, point.subtract(start).dot(axis) / lengthSquared));
        return point.distanceTo(start.add(axis.scale(progress)));
    }

    private static List<BlockPos> sphere(BlockPos center, int radius, int limit) {
        List<BlockPos> positions = new ArrayList<>();

        for (BlockPos mutable : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
            if (mutable.distSqr(center) <= radius * radius) {
                positions.add(mutable.immutable());
            }
        }

        positions.sort(Comparator.comparingDouble(center::distSqr));
        return positions.size() > limit ? new ArrayList<>(positions.subList(0, limit)) : positions;
    }

    private static boolean isTerrain(BlockState state) {
        return state.isAir()
            || state.is(Blocks.STONE)
            || state.is(Blocks.DEEPSLATE)
            || state.is(Blocks.DIRT)
            || state.is(Blocks.GRASS_BLOCK)
            || state.is(Blocks.SAND)
            || state.is(Blocks.RED_SAND)
            || state.is(Blocks.GRAVEL)
            || state.is(Blocks.NETHERRACK)
            || state.is(Blocks.END_STONE)
            || state.is(Blocks.WATER)
            || state.is(Blocks.LAVA);
    }

    private record Charge(int power, long startedAt, int minimumTicks, BlockPos clickedPos, Direction face, boolean blockUse) {
    }
}
