package net.efkrdnz.minefinitygauntlet.ability.stone;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.efkrdnz.minefinitygauntlet.ability.AbilityContext;
import net.efkrdnz.minefinitygauntlet.ability.AbilityState;
import net.efkrdnz.minefinitygauntlet.ability.AbilitySupport;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.ability.fx.AbilityFx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class SoulAbilities {
    static final String RESERVE = "SoulReserve";
    static final String SOULBOUND_SLOT = "SoulboundSlot";
    static final String PROTECTED_STACK = "ProtectedSoulboundStack";
    static final String DEATH_MARKER = "SoulDeath";
    static final String GRAVE_ITEMS = "SoulGraveItems";
    static final String GRAVE_MARKER = "SoulGrave";
    static final String GRAVE_ARMED = "GravekeeperArmed";
    static final String LAST_STAND_ARMED = "LastStandArmed";
    static final String RESURRECTION_TOKEN = "ResurrectionToken";
    private static final int MAX_RESERVE = 10000;

    private SoulAbilities() {
    }

    public static boolean use(AbilityContext context, int power) {
        return switch (power) {
            case 6 -> soulBank(context);
            case 7 -> soulboundSlot(context);
            case 8 -> deathRecall(context);
            case 9 -> gravekeeper(context);
            case 10 -> spiritLantern(context);
            case 11 -> spectralScout(context);
            case 12 -> pacify(context);
            case 13 -> companionBind(context);
            case 14 -> sanctuary(context);
            case 15 -> lifeTransfer(context, false);
            case 16 -> cleanse(context);
            case 17 -> curseVessel(context);
            case 18 -> soulMend(context, false);
            case 19 -> spiritBeacon(context);
            case 20 -> lastStand(context);
            case 21 -> possession(context);
            case 22 -> resurrectionToken(context);
            case 23 -> soulCensus(context);
            case 24 -> creativeFlight(context);
            default -> false;
        };
    }

    public static void tick(AbilityContext context, int power) {
        switch (power) {
            case 11:
                tickScout(context.player());
                break;
            case 15:
                if (context.player().isUsingItem() && context.level().getGameTime() % 8L == 0L) {
                    lifeTransfer(context, true);
                }
                break;
            case 18:
                if (context.player().isUsingItem() && context.level().getGameTime() % 10L == 0L) {
                    soulMend(context, true);
                }
                break;
            case 21:
                tickPossession(context.player());
        }
    }

    static void tickPersistent(ServerPlayer player) {
        if (GauntletStones.hasCarriedStone(player, 4)) {
            CompoundTag root = AbilityState.data(player);
            long now = player.serverLevel().getGameTime();
            if (root.contains("ScoutEntity", 8) && (!player.isUsingItem() || now >= root.getLong("ScoutUntil"))) {
                endScout(player);
            }

            if (root.contains("PossessedEntity", 8) && (!player.isUsingItem() || now >= root.getLong("PossessionUntil"))) {
                endPossession(player);
            }

            if (now % 10L == 0L) {
                tickSanctuary(player, root, now);
            }

            if (now % 40L == 0L) {
                tickBeacon(player, root, now);
            }

            if (now % 80L == 0L && root.getBoolean("DeathRecallVisible")) {
                Optional<AbilityState.SavedPosition> death = AbilityState.getPosition(root, "SoulDeath");
                if (death.isPresent() && death.get().is(player.serverLevel().dimension())) {
                    AbilityFx.marker(player.serverLevel(), Vec3.atCenterOf(death.get().pos()), 4, 5, 2.2F, 0.8F, 100, now ^ death.get().pos().asLong());
                }
            }

            if (root.contains("SoulGraveExpires", 4) && now > root.getLong("SoulGraveExpires") && root.contains("SoulGraveItems", 9)) {
                int returned = restoreStacks(player, root.getList("SoulGraveItems", 10));
                root.remove("SoulGraveItems");
                AbilityState.removePosition(root, "SoulGrave");
                root.remove("SoulGraveExpires");
                AbilitySupport.actionbar(player, "Protected grave expired; returned " + returned + " stacks");
                AbilityFx.burst(player.serverLevel(), player.position().add(0.0, 0.8, 0.0), 4, 12, 4.0F, 1.0F, 40, now ^ player.getId());
            }
        }
    }

    private static boolean soulBank(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        int reserve = reserve(player);
        if (context.sneaking()) {
            int room = 10000 - reserve;
            int amount = Math.min(100, Math.min(room, player.totalExperience));
            if (amount <= 0) {
                AbilitySupport.actionbar(player, room <= 0 ? "Soul Bank is full" : "No experience available to deposit");
                return true;
            }

            player.giveExperiencePoints(-amount);
            root.putInt("SoulReserve", reserve + amount);
            AbilitySupport.actionbar(player, "Deposited " + amount + " XP • reserve " + (reserve + amount));
        } else {
            int amount = Math.min(100, reserve);
            if (amount <= 0) {
                AbilitySupport.actionbar(player, "Soul Bank is empty • Sneak + Use to deposit XP");
                return true;
            }

            root.putInt("SoulReserve", reserve - amount);
            player.giveExperiencePoints(amount);
            AbilitySupport.actionbar(player, "Withdrew " + amount + " XP • reserve " + (reserve - amount));
        }

        AbilityFx.ring(context.level(), player.position().add(0.0, 0.9, 0.0), 4, 5, 2.4F, 0.85F, 26, seed(context, 6));
        return true;
    }

    private static boolean soulboundSlot(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        int slot = player.getOffhandItem().isEmpty() ? player.getInventory().selected : 40;
        if (root.getInt("SoulboundSlot") == slot + 1) {
            root.remove("SoulboundSlot");
            AbilitySupport.actionbar(player, "Soulbound protection removed");
        } else {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.isEmpty()) {
                AbilitySupport.actionbar(player, "Hold the stack to bind in your offhand");
                return true;
            }

            root.putInt("SoulboundSlot", slot + 1);
            AbilitySupport.actionbar(player, "Bound " + stack.getHoverName().getString() + " • costs 50 reserve XP on death");
        }

        AbilityFx.attached(player, 4, 11, 1.5F, 0.8F, 30, seed(context, 7));
        return true;
    }

    private static boolean deathRecall(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        Optional<AbilityState.SavedPosition> marker = AbilityState.getPosition(root, "SoulDeath");
        if (marker.isEmpty()) {
            AbilitySupport.actionbar(player, "No death has been recorded yet");
            return true;
        }

        boolean visible = !root.getBoolean("DeathRecallVisible");
        root.putBoolean("DeathRecallVisible", visible);
        AbilityState.SavedPosition saved = marker.get();
        if (saved.is(player.serverLevel().dimension())) {
            double distance = Math.sqrt(saved.pos().distSqr(player.blockPosition()));
            AbilitySupport.actionbar(
                player,
                visible
                    ? String.format(Locale.ROOT, "Death marker enabled • %.0fm %s", distance, direction(player.position(), Vec3.atCenterOf(saved.pos())))
                    : "Death marker hidden"
            );
            if (visible) {
                AbilityFx.marker(context.level(), Vec3.atCenterOf(saved.pos()), 4, 5, 2.2F, 1.0F, 120, seed(context, 8));
            }
        } else {
            AbilitySupport.actionbar(player, visible ? "Death marker is in " + saved.dimension() : "Death marker hidden");
        }

        AbilityFx.ring(context.level(), player.position(), 4, 15, 3.0F, 0.7F, 24, seed(context, 8));
        return true;
    }

    private static boolean gravekeeper(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        if (root.contains("SoulGraveItems", 9)) {
            Optional<AbilityState.SavedPosition> marker = AbilityState.getPosition(root, "SoulGrave");
            if (!marker.isEmpty() && marker.get().is(context.level().dimension())) {
                BlockPos grave = marker.get().pos();
                if (grave.distSqr(player.blockPosition()) > 25.0) {
                    AbilitySupport.actionbar(
                        player,
                        String.format(
                            Locale.ROOT,
                            "Protected grave • %.0fm %s",
                            Math.sqrt(grave.distSqr(player.blockPosition())),
                            direction(player.position(), Vec3.atCenterOf(grave))
                        )
                    );
                    AbilityFx.marker(context.level(), Vec3.atCenterOf(grave), 4, 5, 2.5F, 1.0F, 100, seed(context, 9));
                    return true;
                } else {
                    int restored = restoreStacks(player, root.getList("SoulGraveItems", 10));
                    root.remove("SoulGraveItems");
                    AbilityState.removePosition(root, "SoulGrave");
                    root.remove("SoulGraveExpires");
                    AbilitySupport.actionbar(player, "Recovered " + restored + " grave stacks");
                    AbilityFx.burst(context.level(), Vec3.atCenterOf(grave), 4, 12, 4.0F, 1.1F, 32, seed(context, 9));
                    return true;
                }
            } else {
                AbilitySupport.actionbar(player, "Your grave is in another dimension");
                return true;
            }
        } else {
            boolean armed = !root.getBoolean("GravekeeperArmed");
            root.putBoolean("GravekeeperArmed", armed);
            AbilitySupport.actionbar(player, armed ? "Gravekeeper armed for your next death" : "Gravekeeper disarmed");
            AbilityFx.area(context.level(), player.position(), 4, 11, 2.5F, 0.7F, 28, seed(context, 9));
            return true;
        }
    }

    private static boolean spiritLantern(AbilityContext context) {
        int undead = 0;

        for (LivingEntity living : context.level()
            .getEntitiesOfClass(
                LivingEntity.class, context.player().getBoundingBox().inflate(32.0), candidate -> candidate != context.player() && candidate.isAlive()
            )) {
            if (living.getType().is(EntityTypeTags.UNDEAD)) {
                undead++;
                living.addEffect(new MobEffectInstance(MobEffects.GLOWING, 1200, 0, false, false));
                AbilityFx.attached(living, 4, 5, 1.5F, 1.0F, 1200, seed(context, 10) ^ living.getId());
            }
        }

        AbilitySupport.actionbar(context.player(), "Spirit Lantern revealed " + undead + " undead" + markerSuffix(context.player()));
        AbilityFx.area(context.level(), context.player().position(), 4, 15, 32.0F, 1.2F, 100, seed(context, 10));
        return true;
    }

    private static boolean spectralScout(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        if (root.contains("ScoutEntity", 8)) {
            Entity scout = entityByStoredUuid(context.level(), root, "ScoutEntity");
            Vec3 returnPoint = scout == null ? player.position() : scout.position();
            endScout(player);
            AbilityFx.burst(context.level(), returnPoint.add(0.0, 0.7, 0.0), 4, 10, 3.0F, 0.8F, 24, seed(context, 11));
            return true;
        } else {
            endPossession(player);
            ArmorStand scout = new ArmorStand(context.level(), player.getX(), player.getEyeY(), player.getZ());
            scout.setInvisible(true);
            scout.setNoGravity(true);
            scout.setInvulnerable(true);
            scout.getPersistentData().putUUID("MinefinityScoutOwner", player.getUUID());
            context.level().addFreshEntity(scout);
            storeBody(root, player);
            root.putString("ScoutEntity", scout.getUUID().toString());
            root.putLong("ScoutUntil", context.level().getGameTime() + 1200L);
            player.setCamera(scout);
            AbilitySupport.actionbar(player, "Spectral Scout projected • release Use to return");
            AbilityFx.tether(player, scout, 4, 5, 0.75F, 1.3F, 120, seed(context, 11));
            return true;
        }
    }

    private static boolean pacify(AbilityContext context) {
        long until = context.level().getGameTime() + 900L;
        int count = 0;

        for (Monster monster : context.level().getEntitiesOfClass(Monster.class, context.player().getBoundingBox().inflate(20.0), SoulAbilities::ordinaryMob)) {
            monster.getPersistentData().putLong("MinefinityPacifiedUntil", until);
            monster.setTarget(null);
            monster.setAggressive(false);
            monster.getNavigation().stop();
            monster.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 900, 4, false, true));
            monster.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 900, 2, false, true));
            count++;
        }

        AbilitySupport.actionbar(context.player(), "Pacified " + count + " hostile souls across 20 blocks for 45 seconds");
        AbilityFx.burst(context.level(), context.player().position().add(0.0, 0.8, 0.0), 4, 5, 20.0F, 1.6F, 75, seed(context, 12));
        AbilityFx.ring(context.level(), context.player().position(), 4, 11, 20.0F, 1.3F, 70, seed(context, 12) ^ 20641L);
        return true;
    }

    private static boolean companionBind(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        Optional<LivingEntity> aimed = AbilitySupport.targetLiving(
            player, 20.0, candidate -> candidate instanceof TamableAnimal tamex && tamex.isOwnedBy(player)
        );
        if (aimed.isPresent()) {
            TamableAnimal tame = (TamableAnimal)aimed.get();
            root.putUUID("BoundCompanion", tame.getUUID());
            AbilitySupport.actionbar(player, "Bound companion: " + tame.getName().getString());
            AbilityFx.tether(player, tame, 4, 5, 0.45F, 0.9F, 45, seed(context, 13));
            return true;
        }

        if (!root.hasUUID("BoundCompanion")) {
            AbilitySupport.actionbar(player, "Aim at one of your tamed companions to bind it");
            return true;
        }

        if (context.level().getEntity(root.getUUID("BoundCompanion")) instanceof TamableAnimal tame
            && tame.isAlive()
            && tame.isOwnedBy(player)
            && !tame.isPassenger()) {
            BlockPos arrival = safeArrival(context.level(), player.blockPosition().relative(player.getDirection().getOpposite(), 2), tame);
            if (arrival == null) {
                return true;
            }

            Vec3 start = tame.position();
            tame.teleportTo(arrival.getX() + 0.5, arrival.getY(), arrival.getZ() + 0.5);
            AbilitySupport.actionbar(player, "Recalled " + tame.getName().getString());
            AbilityFx.beam(
                context.level(),
                start.add(0.0, tame.getBbHeight() * 0.5, 0.0),
                tame.position().add(0.0, tame.getBbHeight() * 0.5, 0.0),
                4,
                5,
                0.7F,
                1.1F,
                32,
                seed(context, 13)
            );
            return true;
        } else {
            AbilitySupport.actionbar(player, "The bound companion is not loaded or cannot be recalled safely");
            return true;
        }
    }

    private static boolean sanctuary(AbilityContext context) {
        BlockPos center = context.origin();
        if (!AbilitySupport.canEdit(context.player(), center, context.face())) {
            AbilitySupport.actionbar(context.player(), "Sanctuary needs a permitted loaded center");
            return true;
        } else {
            CompoundTag root = AbilityState.data(context.player());
            AbilityState.putPosition(root, "Sanctuary", context.level(), center);
            root.putLong("SanctuaryUntil", context.level().getGameTime() + 1200L);
            AbilitySupport.actionbar(context.player(), "Greater Sanctuary raised across 16 blocks for 60 seconds");
            AbilityFx.area(context.level(), Vec3.atCenterOf(center), 4, 11, 16.0F, 1.55F, 1200, seed(context, 14));
            return true;
        }
    }

    private static boolean lifeTransfer(AbilityContext context, boolean sustained) {
        ServerPlayer player = context.player();
        Optional<LivingEntity> target = AbilitySupport.targetLiving(
            player, 20.0, candidate -> isFriendly(player, candidate) && candidate.getHealth() < candidate.getMaxHealth()
        );
        if (target.isEmpty()) {
            if (!sustained) {
                AbilitySupport.actionbar(player, "Aim at an injured ally or owned companion");
            }

            return true;
        } else {
            float transferable = Math.min(4.0F, player.getHealth() - 2.0F);
            float missing = target.get().getMaxHealth() - target.get().getHealth();
            float amount = Math.min(transferable, missing);
            if (amount <= 0.0F) {
                return true;
            }

            player.setHealth(player.getHealth() - amount);
            target.get().heal(amount);
            AbilitySupport.actionbar(player, String.format(Locale.ROOT, "Transferred %.1f health to %s", amount, target.get().getName().getString()));
            AbilityFx.tether(player, target.get(), 4, 12, 0.5F, 1.0F, 18, seed(context, 15) ^ target.get().getId());
            return true;
        }
    }

    private static boolean cleanse(AbilityContext context) {
        ServerPlayer player = context.player();
        LivingEntity target = player;
        if (context.sneaking()) {
            target = AbilitySupport.targetLiving(player, 16.0, candidate -> isFriendly(player, candidate)).orElse(player);
        }

        List<MobEffectInstance> harmful = target.getActiveEffects()
            .stream()
            .filter(effect -> effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
            .sorted(Comparator.comparingInt(MobEffectInstance::getDuration))
            .toList();
        if (harmful.isEmpty()) {
            AbilitySupport.actionbar(player, target == player ? "You have no harmful effects" : target.getName().getString() + " has no harmful effects");
            return true;
        }

        int affordable = player.getAbilities().instabuild ? harmful.size() : Math.min(harmful.size(), reserve(player) / 10);
        if (affordable <= 0) {
            AbilitySupport.actionbar(player, "Cleanse requires 10 Soul Bank XP per effect");
            return true;
        }

        for (int index = 0; index < affordable; index++) {
            target.removeEffect(harmful.get(index).getEffect());
        }

        spendReserve(player, affordable * 10);
        AbilitySupport.actionbar(player, "Cleansed " + affordable + " harmful effect" + (affordable == 1 ? "" : "s"));
        AbilityFx.burst(context.level(), target.position().add(0.0, target.getBbHeight() * 0.5, 0.0), 4, 12, 3.5F, 1.0F, 30, seed(context, 16));
        return true;
    }

    private static boolean curseVessel(AbilityContext context) {
        ServerPlayer player = context.player();
        ItemStack equipment = player.getOffhandItem();
        Optional<Holder<Enchantment>> curse = equipment.getEnchantments().keySet().stream().filter(holder -> holder.is(EnchantmentTags.CURSE)).findFirst();
        if (equipment.isEmpty() || curse.isEmpty()) {
            AbilitySupport.actionbar(player, "Hold cursed equipment in your offhand");
            return true;
        }

        if (!player.getAbilities().instabuild && !hasItem(player, Items.GLASS_BOTTLE, 1)) {
            AbilitySupport.actionbar(player, "A glass bottle is required as the sacrificial vessel");
            return true;
        }

        if (!spendReserve(player, 40)) {
            AbilitySupport.actionbar(player, "Curse Vessel requires 40 Soul Bank XP");
            return true;
        }

        if (!player.getAbilities().instabuild) {
            consumeItem(player, Items.GLASS_BOTTLE, 1);
        }

        Holder<Enchantment> removed = curse.get();
        EnchantmentHelper.updateEnchantments(equipment, mutable -> mutable.set(removed, 0));
        AbilitySupport.actionbar(player, "Sealed " + removed.value().description().getString() + " and consumed the vessel");
        AbilityFx.attached(player, 4, 10, 2.0F, 1.0F, 36, seed(context, 17));
        return true;
    }

    private static boolean soulMend(AbilityContext context, boolean sustained) {
        ServerPlayer player = context.player();
        ItemStack stack = player.getOffhandItem();
        if (!stack.isEmpty() && stack.isDamageableItem() && stack.getDamageValue() > 0) {
            int repair = Math.min(12, stack.getDamageValue());
            int cost = Math.max(1, (repair + 2) / 3);
            if (!spendReserve(player, cost)) {
                if (!sustained) {
                    AbilitySupport.actionbar(player, "Soul Mend needs banked XP");
                }

                return true;
            } else {
                stack.setDamageValue(stack.getDamageValue() - repair);
                AbilitySupport.actionbar(player, "Repaired " + repair + " durability • reserve " + reserve(player));
                AbilityFx.attached(player, 4, 12, 1.4F, 0.8F, 18, seed(context, 18));
                return true;
            }
        } else {
            if (!sustained) {
                AbilitySupport.actionbar(player, "Hold damaged equipment in your offhand");
            }

            return true;
        }
    }

    private static boolean spiritBeacon(AbilityContext context) {
        CompoundTag root = AbilityState.data(context.player());
        long now = context.level().getGameTime();
        boolean active = root.getLong("SpiritBeaconUntil") > now;
        if (active) {
            root.remove("SpiritBeaconUntil");
            AbilitySupport.actionbar(context.player(), "Spirit Beacon disabled");
        } else {
            root.putLong("SpiritBeaconUntil", now + 1200L);
            AbilitySupport.actionbar(context.player(), "Spirit Beacon broadcasting to consenting teammates for 60 seconds");
        }

        AbilityFx.attached(context.player(), 4, 5, 2.2F, 0.9F, active ? 12 : 1200, seed(context, 19));
        return true;
    }

    private static boolean lastStand(AbilityContext context) {
        CompoundTag root = AbilityState.data(context.player());
        boolean armed = !root.getBoolean("LastStandArmed");
        if (armed && !context.player().getAbilities().instabuild && reserve(context.player()) < 50) {
            AbilitySupport.actionbar(context.player(), "Last Stand needs at least 50 Soul Bank XP");
            return true;
        } else {
            root.putBoolean("LastStandArmed", armed);
            AbilitySupport.actionbar(context.player(), armed ? "Last Stand armed • repeatedly consumes 50 reserve XP per fatal hit" : "Last Stand disarmed");
            AbilityFx.attached(context.player(), 4, 11, 1.8F, 1.0F, 50, seed(context, 20));
            return true;
        }
    }

    private static boolean possession(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        if (root.contains("PossessedEntity", 8)) {
            Vec3 returnPoint = player.position();
            endPossession(player);
            AbilityFx.burst(context.level(), returnPoint.add(0.0, 0.8, 0.0), 4, 10, 3.0F, 0.8F, 24, seed(context, 21));
            return true;
        } else {
            Optional<LivingEntity> aimed = AbilitySupport.targetLiving(player, 32.0, candidate -> candidate instanceof Mob mobx && ordinaryMob(mobx));
            if (aimed.isEmpty()) {
                AbilitySupport.actionbar(player, "Aim at an ordinary non-boss mob to possess it");
                return true;
            } else {
                endScout(player);
                Mob mob = (Mob)aimed.get();
                storeBody(root, player);
                root.putString("PossessedEntity", mob.getUUID().toString());
                root.putLong("PossessionUntil", context.level().getGameTime() + 900L);
                mob.getPersistentData().putLong("MinefinityPossessedUntil", root.getLong("PossessionUntil"));
                mob.getPersistentData().putUUID("MinefinityPossessedOwner", player.getUUID());
                player.setCamera(mob);
                mob.setTarget(null);
                mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 3, false, false));
                mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 2, false, false));
                mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 40, 2, false, false));
                AbilitySupport.actionbar(player, "Dominating " + mob.getName().getString() + " • steer and aim it at non-player targets • release Use to exit");
                AbilityFx.tether(player, mob, 4, 5, 0.9F, 1.55F, 120, seed(context, 21));
                return true;
            }
        }
    }

    private static boolean resurrectionToken(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        if (root.getBoolean("ResurrectionToken")) {
            root.putBoolean("ResurrectionToken", false);
            AbilitySupport.actionbar(player, "Resurrection Token disarmed; its stored charge remains spent");
            AbilityFx.ring(context.level(), player.position(), 4, 10, 2.6F, 0.75F, 24, seed(context, 22));
            return true;
        } else if (!player.getAbilities().instabuild && reserve(player) < 250) {
            AbilitySupport.actionbar(player, "Resurrection Token requires 250 Soul Bank XP");
            return true;
        } else {
            spendReserve(player, 250);
            root.putBoolean("ResurrectionToken", true);
            AbilitySupport.actionbar(player, "Resurrection Token armed • full rebirth prepared without a vanilla totem");
            AbilityFx.ring(context.level(), player.position().add(0.0, 0.8, 0.0), 4, 12, 4.0F, 1.25F, 52, seed(context, 22));
            return true;
        }
    }

    private static boolean soulCensus(AbilityContext context) {
        AABB bounds = context.player().getBoundingBox().inflate(16.0);
        int players = 0;
        int passive = 0;
        int hostile = 0;
        int undead = 0;
        int bosses = 0;

        for (LivingEntity living : context.level().getEntitiesOfClass(LivingEntity.class, bounds, LivingEntity::isAlive)) {
            if (living instanceof Player) {
                players++;
            }

            if (living instanceof Animal) {
                passive++;
            }

            if (living.getType().getCategory() == MobCategory.MONSTER) {
                hostile++;
            }

            if (living.getType().is(EntityTypeTags.UNDEAD)) {
                undead++;
            }

            if (living instanceof EnderDragon || living instanceof WitherBoss) {
                bosses++;
            }
        }

        int stored = context.player().getPersistentData().getList("SoulStoneCaptured", 10).size();
        AbilitySupport.message(
            context.player(),
            "Soul Census • players "
                + players
                + " • passive "
                + passive
                + " • hostile "
                + hostile
                + " • undead "
                + undead
                + " • bosses "
                + bosses
                + " • stored "
                + stored
        );
        AbilitySupport.actionbar(context.player(), "Census complete • " + (players + passive + hostile) + " living signatures");
        AbilityFx.area(context.level(), context.player().position(), 4, 15, 16.0F, 1.0F, 42, seed(context, 23));
        return true;
    }

    private static boolean creativeFlight(AbilityContext context) {
        ServerPlayer player = context.player();
        boolean antiGravityArmed = StoneFlightController.antiGravityActive(player);
        boolean active = StoneFlightController.toggleCreativeFlight(player);
        Vec3 center = player.position().add(0.0, player.getBbHeight() * 0.5, 0.0);
        if (!active) {
            AbilitySupport.actionbar(player, antiGravityArmed ? "Creative Flight disabled • Anti-Gravity resumed" : "Creative Flight disabled");
            AbilityFx.ring(context.level(), center, 4, 10, 3.4F, 0.85F, 30, seed(context, 24));
            return true;
        } else {
            AbilitySupport.actionbar(
                player, antiGravityArmed ? "Creative Flight enabled • overriding Anti-Gravity" : "Creative Flight enabled • double-tap Jump to toggle flight"
            );
            AbilityFx.ring(context.level(), center, 4, 5, 5.2F, 1.35F, 56, seed(context, 24));
            AbilityFx.burst(context.level(), center, 4, 12, 3.6F, 1.1F, 44, seed(context, 24) + 1L);
            AbilityFx.attached(player, 4, 5, 2.1F, 1.1F, 56, seed(context, 24) + 2L);
            return true;
        }
    }

    private static void tickScout(ServerPlayer player) {
        CompoundTag root = AbilityState.data(player);
        if (entityByStoredUuid(player.serverLevel(), root, "ScoutEntity") instanceof ArmorStand scout
            && player.isUsingItem()
            && player.serverLevel().getGameTime() < root.getLong("ScoutUntil")) {
            freezeBody(player, root);
            Vec3 body = new Vec3(root.getDouble("ProjectionBodyX"), root.getDouble("ProjectionBodyY"), root.getDouble("ProjectionBodyZ"));
            if (scout.position().distanceToSqr(body) >= 9216.0) {
                AbilitySupport.actionbar(player, "Spectral tether limit reached");
            } else {
                Vec3 step = player.getLookAngle().normalize().scale(0.9);
                AABB moved = scout.getBoundingBox().move(step);
                if (player.serverLevel().noCollision(scout, moved)) {
                    scout.setPos(scout.position().add(step));
                }

                scout.setYRot(player.getYRot());
                scout.setXRot(player.getXRot());
                if (player.serverLevel().getGameTime() % 10L == 0L) {
                    AbilitySupport.actionbar(
                        player,
                        String.format(
                            Locale.ROOT, "Scout %.0fm • X %.0f Y %.0f Z %.0f", scout.position().distanceTo(body), scout.getX(), scout.getY(), scout.getZ()
                        )
                    );
                    AbilityFx.trail(scout, 4, 5, 0.8F, 0.8F, 18, player.serverLevel().getGameTime() ^ scout.getId());
                }
            }
        } else {
            endScout(player);
        }
    }

    private static void tickPossession(ServerPlayer player) {
        CompoundTag root = AbilityState.data(player);
        if (entityByStoredUuid(player.serverLevel(), root, "PossessedEntity") instanceof Mob mob
            && mob.isAlive()
            && player.isUsingItem()
            && player.serverLevel().getGameTime() < root.getLong("PossessionUntil")) {
            freezeBody(player, root);
            Vec3 body = new Vec3(root.getDouble("ProjectionBodyX"), root.getDouble("ProjectionBodyY"), root.getDouble("ProjectionBodyZ"));
            if (mob.position().distanceToSqr(body) >= 6400.0) {
                AbilitySupport.actionbar(player, "Possession severed at the 80-block soul tether limit");
                endPossession(player);
            } else {
                Vec3 destination = mob.position().add(player.getLookAngle().normalize().scale(8.0));
                mob.getNavigation().moveTo(destination.x, destination.y, destination.z, 1.65);
                mob.setYRot(player.getYRot());
                if (player.serverLevel().getGameTime() % 10L == 0L) {
                    mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 3, false, false));
                    mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 2, false, false));
                    mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 40, 2, false, false));
                    possessionAttackTarget(player, mob)
                        .ifPresent(
                            target -> {
                                if (mob.doHurtTarget(target)) {
                                    AbilityFx.tether(mob, target, 4, 13, 0.65F, 1.3F, 24, player.serverLevel().getGameTime() ^ target.getId());
                                    AbilityFx.burst(
                                        player.serverLevel(),
                                        target.position().add(0.0, target.getBbHeight() * 0.5, 0.0),
                                        4,
                                        5,
                                        2.5F,
                                        1.15F,
                                        24,
                                        player.serverLevel().getGameTime() ^ mob.getId()
                                    );
                                }
                            }
                        );
                    AbilityFx.tether(player, mob, 4, 5, 0.55F, 0.9F, 18, player.serverLevel().getGameTime() ^ mob.getId());
                }
            }
        } else {
            endPossession(player);
        }
    }

    static void endScout(ServerPlayer player) {
        CompoundTag root = AbilityState.data(player);
        Entity scout = entityByStoredUuid(player.serverLevel(), root, "ScoutEntity");
        if (scout != null) {
            scout.discard();
        }

        root.remove("ScoutEntity");
        root.remove("ScoutUntil");
        if (player.getCamera() != player) {
            player.setCamera(player);
        }

        clearBody(root);
    }

    static void endPossession(ServerPlayer player) {
        CompoundTag root = AbilityState.data(player);
        if (entityByStoredUuid(player.serverLevel(), root, "PossessedEntity") instanceof Mob mob) {
            mob.getPersistentData().remove("MinefinityPossessedUntil");
            mob.getPersistentData().remove("MinefinityPossessedOwner");
        }

        root.remove("PossessedEntity");
        root.remove("PossessionUntil");
        if (player.getCamera() != player) {
            player.setCamera(player);
        }

        clearBody(root);
    }

    private static void tickSanctuary(ServerPlayer owner, CompoundTag root, long now) {
        if (root.getLong("SanctuaryUntil") > now) {
            Optional<AbilityState.SavedPosition> saved = AbilityState.getPosition(root, "Sanctuary");
            if (!saved.isEmpty() && saved.get().is(owner.serverLevel().dimension())) {
                Vec3 center = Vec3.atCenterOf(saved.get().pos());

                for (LivingEntity living : owner.serverLevel()
                    .getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(16.0), LivingEntity::isAlive)) {
                    if (living.getType().is(EntityTypeTags.UNDEAD)) {
                        living.hurt(owner.damageSources().magic(), 4.0F);
                        Vec3 push = living.position().subtract(center).normalize().scale(0.6);
                        living.push(push.x, 0.16, push.z);
                    } else if (isFriendly(owner, living)) {
                        living.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 35, 1, false, false));
                        living.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 35, 1, false, false));
                    }
                }

                AbilityFx.area(owner.serverLevel(), center, 4, 11, 16.0F, 1.0F, 24, now ^ owner.getId());
            }
        }
    }

    private static void tickBeacon(ServerPlayer owner, CompoundTag root, long now) {
        if (root.getLong("SpiritBeaconUntil") > now) {
            AbilityFx.attached(owner, 4, 5, 2.0F, 0.7F, 55, now ^ owner.getId());

            for (ServerPlayer teammate : owner.getServer().getPlayerList().getPlayers()) {
                if (teammate != owner
                    && GauntletStones.hasCarriedStone(teammate, 4)
                    && AbilitySupport.allied(owner, teammate)
                    && AbilityState.data(teammate).getLong("SpiritBeaconUntil") > now) {
                    String detail = teammate.serverLevel() == owner.serverLevel()
                        ? String.format(
                            Locale.ROOT,
                            "%s • %.0fm %s",
                            owner.getName().getString(),
                            owner.distanceTo(teammate),
                            direction(teammate.position(), owner.position())
                        )
                        : owner.getName().getString() + " • " + owner.serverLevel().dimension().location();
                    AbilitySupport.actionbar(teammate, "Spirit Beacon: " + detail);
                    if (teammate.serverLevel() == owner.serverLevel()) {
                        AbilityFx.tether(teammate, owner, 4, 5, 0.35F, 0.65F, 48, now ^ owner.getId() ^ teammate.getId());
                    }
                }
            }
        }
    }

    static int reserve(ServerPlayer player) {
        return Math.max(0, AbilityState.data(player).getInt("SoulReserve"));
    }

    static boolean spendReserve(ServerPlayer player, int amount) {
        if (player.getAbilities().instabuild) {
            return true;
        } else {
            int available = reserve(player);
            if (amount >= 0 && available >= amount) {
                AbilityState.data(player).putInt("SoulReserve", available - amount);
                return true;
            } else {
                return false;
            }
        }
    }

    static int restoreStacks(ServerPlayer player, ListTag stacks) {
        int restored = 0;

        for (Tag raw : stacks) {
            if (raw instanceof CompoundTag stackTag) {
                ItemStack stack = ItemStack.parseOptional(player.registryAccess(), stackTag);
                if (!stack.isEmpty()) {
                    AbilitySupport.addToInventoryOrDrop(player, stack);
                    restored++;
                }
            }
        }

        return restored;
    }

    private static boolean ordinaryMob(Mob mob) {
        return mob.isAlive() && !mob.isNoAi() && !(mob instanceof EnderDragon) && !(mob instanceof WitherBoss) && !mob.isPassenger();
    }

    private static Optional<LivingEntity> possessionAttackTarget(ServerPlayer controller, Mob vessel) {
        Vec3 eye = vessel.getEyePosition();
        Vec3 look = controller.getLookAngle().normalize();
        AABB search = vessel.getBoundingBox().expandTowards(look.scale(9.0)).inflate(2.0);
        return vessel.level()
            .getEntitiesOfClass(
                LivingEntity.class,
                search,
                candidate -> candidate != vessel
                    && candidate != controller
                    && !(candidate instanceof Player)
                    && candidate.isAlive()
                    && candidate.isPickable()
                    && !isFriendly(controller, candidate)
                    && vessel.getSensing().hasLineOfSight(candidate)
            )
            .stream()
            .filter(candidate -> candidate.getEyePosition().subtract(eye).normalize().dot(look) > 0.82)
            .min(Comparator.comparingDouble(vessel::distanceToSqr));
    }

    private static boolean isFriendly(ServerPlayer player, LivingEntity candidate) {
        if (candidate == player) {
            return true;
        } else {
            return candidate instanceof Player other
                ? AbilitySupport.allied(player, other)
                : candidate instanceof TamableAnimal tame && tame.isOwnedBy(player) || candidate instanceof Animal && !(candidate instanceof Monster);
        }
    }

    private static BlockPos safeArrival(ServerLevel level, BlockPos preferred, Entity entity) {
        for (int radius = 0; radius <= 3; radius++) {
            for (BlockPos pos : BlockPos.betweenClosed(preferred.offset(-radius, -1, -radius), preferred.offset(radius, 2, radius))) {
                BlockPos immutable = pos.immutable();
                AABB moved = entity.getBoundingBox()
                    .move(immutable.getX() + 0.5 - entity.getX(), immutable.getY() - entity.getY(), immutable.getZ() + 0.5 - entity.getZ());
                if (level.noCollision(entity, moved) && !level.getBlockState(immutable.below()).isAir()) {
                    return immutable;
                }
            }
        }

        return null;
    }

    private static boolean consumeItem(ServerPlayer player, Item item, int count) {
        if (!hasItem(player, item, count)) {
            return false;
        }

        int remaining = count;

        for (int slot = 0; slot < player.getInventory().getContainerSize() && remaining > 0; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(item)) {
                int taken = Math.min(remaining, stack.getCount());
                stack.shrink(taken);
                remaining -= taken;
            }
        }

        return remaining == 0;
    }

    private static boolean hasItem(ServerPlayer player, Item item, int count) {
        int found = 0;

        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(item) && (found += stack.getCount()) >= count) {
                return true;
            }
        }

        return false;
    }

    private static void storeBody(CompoundTag root, ServerPlayer player) {
        root.putDouble("ProjectionBodyX", player.getX());
        root.putDouble("ProjectionBodyY", player.getY());
        root.putDouble("ProjectionBodyZ", player.getZ());
    }

    private static void freezeBody(ServerPlayer player, CompoundTag root) {
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        player.teleportTo(root.getDouble("ProjectionBodyX"), root.getDouble("ProjectionBodyY"), root.getDouble("ProjectionBodyZ"));
    }

    private static void clearBody(CompoundTag root) {
        root.remove("ProjectionBodyX");
        root.remove("ProjectionBodyY");
        root.remove("ProjectionBodyZ");
    }

    private static Entity entityByStoredUuid(ServerLevel level, CompoundTag root, String key) {
        if (!root.contains(key, 8)) {
            return null;
        }

        try {
            return level.getEntity(UUID.fromString(root.getString(key)));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static String markerSuffix(ServerPlayer player) {
        CompoundTag root = AbilityState.data(player);
        return root.contains("SoulGraveItems", 9) ? " • protected grave recorded" : "";
    }

    private static String direction(Vec3 from, Vec3 to) {
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        if (Math.abs(dx) < 1.0 && Math.abs(dz) < 1.0) {
            return "here";
        }

        double angle = Math.toDegrees(Math.atan2(-dx, dz));
        int index = Math.floorMod((int)Math.round(angle / 45.0), 8);
        return List.of("south", "southwest", "west", "northwest", "north", "northeast", "east", "southeast").get(index);
    }

    private static long seed(AbilityContext context, int power) {
        return context.level().getGameTime() ^ context.player().getUUID().getMostSignificantBits() ^ power * -7046029254386353131L;
    }
}
