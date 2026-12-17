package net.efkrdnz.minefinitygauntlet.ability.stone;

import net.efkrdnz.minefinitygauntlet.ability.AbilityState;
import net.efkrdnz.minefinitygauntlet.ability.AbilitySupport;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.ability.fx.AbilityFx;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;

@EventBusSubscriber(modid = "minefinity_gauntlet")
public final class SoulAbilityEvents {
    private static final String CAPTURE_DROPS = "GravekeeperCaptureDrops";
    public static final String UNPREVENTABLE_POCKET_COLLAPSE = "MinefinityUnpreventablePocketCollapse";

    private SoulAbilityEvents() {
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getAmount() <= 0.0F)) {
            if (event.getEntity() instanceof Mob mob && mob.getPersistentData().contains("MinefinityPacifiedUntil", 4)) {
                mob.getPersistentData().remove("MinefinityPacifiedUntil");
            }
        }
    }

    @SubscribeEvent
    public static void onReducedDamage(Pre event) {
        if (!(event.getNewDamage() <= 0.0F) && event.getEntity() instanceof ServerPlayer player) {
            if (GauntletStones.hasCarriedStone(player, 4)) {
                if (!player.getPersistentData().getBoolean("MinefinityUnpreventablePocketCollapse")) {
                    SoulAbilities.endScout(player);
                    SoulAbilities.endPossession(player);
                    float survivable = player.getHealth() + player.getAbsorptionAmount();
                    if (!(event.getNewDamage() < survivable)) {
                        CompoundTag root = AbilityState.data(player);
                        long seed = player.serverLevel().getGameTime() ^ player.getUUID().getLeastSignificantBits();
                        if (root.getBoolean("LastStandArmed") && SoulAbilities.spendReserve(player, 50)) {
                            event.setNewDamage(0.0F);
                            event.getContainer().setPostAttackInvulnerabilityTicks(100);
                            player.setHealth(Math.max(12.0F, player.getMaxHealth() * 0.6F));
                            player.setRemainingFireTicks(0);
                            player.fallDistance = 0.0F;
                            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 4, false, true));
                            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 240, 3, false, true));
                            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 400, 2, false, true));
                            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 400, 0, false, true));
                            AbilitySupport.actionbar(
                                player, "LAST STAND • fatal blow denied for 50 reserve XP • still armed (" + SoulAbilities.reserve(player) + " XP)"
                            );
                            player.serverLevel().playSound((Player)null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.8F, 0.65F);
                            AbilityFx.burst(player.serverLevel(), player.position().add(0.0, 0.8, 0.0), 4, 11, 9.0F, 1.9F, 90, seed);
                            AbilityFx.ring(player.serverLevel(), player.position(), 4, 5, 7.0F, 1.6F, 85, seed ^ 1369799245L);
                            AbilityFx.attached(player, 4, 12, 2.6F, 1.5F, 200, seed ^ 1369799245L);
                        } else if (root.getBoolean("ResurrectionToken")) {
                            root.remove("ResurrectionToken");
                            event.setNewDamage(0.0F);
                            event.getContainer().setPostAttackInvulnerabilityTicks(120);
                            player.getActiveEffects()
                                .stream()
                                .filter(effect -> effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
                                .map(MobEffectInstance::getEffect)
                                .toList()
                                .forEach(player::removeEffect);
                            player.setHealth(player.getMaxHealth());
                            player.setAirSupply(player.getMaxAirSupply());
                            player.setRemainingFireTicks(0);
                            player.fallDistance = 0.0F;
                            player.getFoodData().setFoodLevel(Math.max(18, player.getFoodData().getFoodLevel()));
                            player.getFoodData().setSaturation(Math.max(10.0F, player.getFoodData().getSaturationLevel()));
                            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 300, 4, false, true));
                            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 240, 4, false, true));
                            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 4, false, true));
                            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600, 0, false, true));
                            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 300, 2, false, true));
                            AbilitySupport.actionbar(player, "RESURRECTED • full health, cleansed, fed, and overwhelmingly protected");
                            player.serverLevel().playSound((Player)null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 2.5F, 0.45F);
                            AbilityFx.burst(player.serverLevel(), player.position().add(0.0, 1.0, 0.0), 4, 12, 12.0F, 2.0F, 120, seed);
                            AbilityFx.ring(player.serverLevel(), player.position(), 4, 5, 10.0F, 1.9F, 110, seed ^ 24301L);
                            AbilityFx.attached(player, 4, 12, 3.2F, 1.7F, 300, seed ^ 48879L);
                        }
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (!GauntletStones.hasCarriedStone(player, 4)) {
                SoulAbilities.endScout(player);
                SoulAbilities.endPossession(player);
            } else {
                CompoundTag root = AbilityState.data(player);
                AbilityState.putPosition(root, "SoulDeath", player.serverLevel(), player.blockPosition());
                root.putLong("SoulDeathTime", player.serverLevel().getGameTime());
                MindAbilities.addJournalEntry(player, "death", "Death", player.blockPosition());
                int encodedSlot = root.getInt("SoulboundSlot");
                if (encodedSlot > 0) {
                    int slot = encodedSlot - 1;
                    if (slot >= 0 && slot < player.getInventory().getContainerSize()) {
                        ItemStack bound = player.getInventory().getItem(slot);
                        if (!bound.isEmpty() && SoulAbilities.spendReserve(player, 50)) {
                            root.put("ProtectedSoulboundStack", bound.saveOptional(player.registryAccess()));
                            root.putInt("ProtectedSoulboundSlot", slot);
                            player.getInventory().setItem(slot, ItemStack.EMPTY);
                        }
                    }
                }

                if (root.getBoolean("GravekeeperArmed")) {
                    root.putBoolean("GravekeeperCaptureDrops", true);
                    AbilityState.putPosition(root, "SoulGrave", player.serverLevel(), player.blockPosition());
                    root.putLong("SoulGraveExpires", player.serverLevel().getGameTime() + 18000L);
                }

                SoulAbilities.endScout(player);
                SoulAbilities.endPossession(player);
            }
        }
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CompoundTag root = AbilityState.data(player);
            if (root.getBoolean("GravekeeperCaptureDrops")) {
                root.remove("GravekeeperCaptureDrops");
                root.remove("GravekeeperArmed");
                ListTag stored = new ListTag();

                for (ItemEntity drop : event.getDrops()) {
                    ItemStack stack = drop.getItem();
                    if (!stack.isEmpty()) {
                        stored.add(stack.saveOptional(player.registryAccess()));
                    }
                }

                if (stored.isEmpty()) {
                    AbilityState.removePosition(root, "SoulGrave");
                    root.remove("SoulGraveExpires");
                } else {
                    root.put("SoulGraveItems", stored);
                    event.getDrops().clear();
                    Vec3 grave = Vec3.atCenterOf(player.blockPosition());
                    AbilityFx.marker(player.serverLevel(), grave, 4, 5, 3.5F, 1.2F, 300, player.serverLevel().getGameTime() ^ player.getId());
                }
            }
        }
    }

    @SubscribeEvent
    public static void onTargetChange(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Mob mob) {
            long var6 = mob.getPersistentData().getLong("MinefinityPacifiedUntil");
            long possessedUntil = mob.getPersistentData().getLong("MinefinityPossessedUntil");
            if (var6 > mob.level().getGameTime() || possessedUntil > mob.level().getGameTime()) {
                event.setNewAboutToBeSetTarget(null);
            } else if (var6 != 0L) {
                mob.getPersistentData().remove("MinefinityPacifiedUntil");
            }

            if (possessedUntil != 0L && possessedUntil <= mob.level().getGameTime()) {
                mob.getPersistentData().remove("MinefinityPossessedUntil");
                mob.getPersistentData().remove("MinefinityPossessedOwner");
            }
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CompoundTag root = AbilityState.data(player);
            root.remove("GravekeeperCaptureDrops");
            if (root.contains("ProtectedSoulboundStack", 10)) {
                ItemStack protectedStack = ItemStack.parseOptional(player.registryAccess(), root.getCompound("ProtectedSoulboundStack"));
                int slot = root.getInt("ProtectedSoulboundSlot");
                if (!protectedStack.isEmpty() && slot >= 0 && slot < player.getInventory().getContainerSize() && player.getInventory().getItem(slot).isEmpty()) {
                    player.getInventory().setItem(slot, protectedStack);
                } else if (!protectedStack.isEmpty()) {
                    AbilitySupport.addToInventoryOrDrop(player, protectedStack);
                }

                root.remove("ProtectedSoulboundStack");
                root.remove("ProtectedSoulboundSlot");
                AbilitySupport.actionbar(player, slot == 40 ? "Your soulbound offhand stack returned" : "Your soulbound stack returned");
                AbilityFx.attached(player, 4, 12, 1.7F, 1.0F, 45, player.serverLevel().getGameTime() ^ player.getId());
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SoulAbilities.tickPersistent(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SoulAbilities.endScout(player);
            SoulAbilities.endPossession(player);
        }
    }
}
