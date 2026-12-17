package net.efkrdnz.minefinitygauntlet.ability.stone;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.efkrdnz.minefinitygauntlet.ability.AbilityContext;
import net.efkrdnz.minefinitygauntlet.ability.AbilityHistory;
import net.efkrdnz.minefinitygauntlet.ability.AbilityState;
import net.efkrdnz.minefinitygauntlet.ability.AbilitySupport;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.ability.fx.AbilityFx;
import net.efkrdnz.minefinitygauntlet.network.ThreatRadarNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.neoforge.common.Tags.Blocks;

public final class MindAbilities {
    static final String WARD_UNTIL = "MindWardUntil";
    static final String ANNIHILATED = "MinefinityMindAnnihilated";
    static final String AI_ENABLED_BEFORE_ANNIHILATION = "MinefinityMindAiEnabledBeforeAnnihilation";
    private static final String JOURNAL = "MindJournal";
    private static final String BLUEPRINT = "MindBlueprint";
    private static final int MAX_JOURNAL_ENTRIES = 48;

    private MindAbilities() {
    }

    public static boolean use(AbilityContext context, int power) {
        return switch (power) {
            case 2 -> mindAnnihilation(context);
            case 3 -> tacticalScan(context);
            case 4 -> threatRadarToggle(context);
            case 5 -> oreSense(context);
            case 6 -> toggle(context, "SpawnOverlay", "Spawn Safety Overlay", 9, 6);
            case 7 -> redstoneInspector(context);
            case 8 -> recipeConsultant(context);
            case 9 -> structureLocator(context);
            case 10 -> routePlanner(context);
            case 11 -> mobCommand(context);
            case 12 -> aggroRedirect(context);
            case 13 -> toggle(context, "TeamLink", "Team Link", 6, 13);
            case 14 -> blueprintAnalyzer(context);
            case 15 -> containerAuditor(context);
            case 16 -> villagerAdvisor(context);
            case 17 -> toggle(context, "FarmingOverlay", "Farming Overlay", 9, 17);
            case 18 -> enchantmentPlanner(context);
            case 19 -> memoryJournal(context);
            case 20 -> remoteView(context);
            case 21 -> mindWard(context);
            case 22 -> confusionPulse(context);
            default -> false;
        };
    }

    public static void tick(AbilityContext context, int power) {
    }

    static void tickPersistent(ServerPlayer player) {
        if (GauntletStones.hasCarriedStone(player, 5)) {
            CompoundTag root = AbilityState.data(player);
            long now = player.serverLevel().getGameTime();
            if (root.contains("RemoteViewEntity", 8)) {
                tickRemoteView(player);
            }

            if (root.getLong("MindWardUntil") > now) {
                player.removeEffect(MobEffects.BLINDNESS);
                player.removeEffect(MobEffects.CONFUSION);
                player.removeEffect(MobEffects.DARKNESS);
                if (now % 20L == 0L) {
                    AbilityFx.attached(player, 5, 11, 1.8F, 0.75F, 28, now ^ player.getId());
                }
            }

            if (player.tickCount % 10 == 0 && root.getBoolean("ThreatRadar")) {
                tickThreatRadar(player);
            }

            if (now % 10L == 0L && root.contains("RedstonePinPos", 4)) {
                tickRedstone(player);
            }

            if (now % 20L == 0L) {
                if (root.getBoolean("SpawnOverlay")) {
                    tickSpawnOverlay(player);
                }

                if (root.getBoolean("RouteActive")) {
                    tickRoute(player);
                }

                if (root.getBoolean("FarmingOverlay")) {
                    tickFarming(player);
                }
            }

            if (now % 40L == 0L && root.getBoolean("TeamLink")) {
                tickTeamLink(player);
            }
        }
    }

    static void suspendPersistent(ServerPlayer player) {
        endRemoteView(player);
        ThreatRadarNetwork.clear(player);
    }

    private static boolean mindAnnihilation(AbilityContext context) {
        ServerPlayer player = context.player();
        Optional<LivingEntity> aimed = AbilitySupport.targetLiving(player, 32.0, candidate -> candidate instanceof Mob mobx && mobx.isAlive());
        if (aimed.isEmpty()) {
            AbilitySupport.actionbar(player, "Aim at any living non-player mob, bosses included");
            AbilityFx.ring(context.level(), player.position(), 5, 15, 3.0F, 0.5F, 18, seed(context, 2));
            return true;
        }

        Mob mob = (Mob)aimed.get();
        CompoundTag state = mob.getPersistentData();
        if (state.getBoolean("MinefinityMindAnnihilated")) {
            return restoreAnnihilatedMind(context, mob, state);
        }

        mob.setTarget(null);
        mob.setAggressive(false);
        mob.getNavigation().stop();
        mob.setDeltaMovement(Vec3.ZERO);
        state.putBoolean("MinefinityMindAiEnabledBeforeAnnihilation", !mob.isNoAi());
        state.putBoolean("MinefinityMindAnnihilated", true);
        state.putUUID("MinefinityMindAnnihilatedBy", player.getUUID());
        state.putLong("MinefinityMindAnnihilatedAt", context.level().getGameTime());
        state.remove("MinefinityMindBrokenUntil");
        mob.setNoAi(true);
        Vec3 mind = mob.position().add(0.0, mob.getBbHeight() * 0.72, 0.0);
        AbilitySupport.message(player, "Mind Annihilation • " + mob.getName().getString() + " is mindless. Use the ability on it again to release the effect.");
        AbilitySupport.actionbar(player, "MIND ANNIHILATED • original AI state recorded");
        context.level().playSound((Player)null, mob.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 2.0F, 0.55F);
        context.level().playSound((Player)null, mob.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.6F, 0.35F);
        AbilityFx.beam(context.level(), player.getEyePosition(), mind, 5, 6, 1.2F, 1.9F, 64, seed(context, 2));
        AbilityFx.burst(context.level(), mind, 5, 8, 9.0F, 1.9F, 90, seed(context, 2) ^ mob.getId());
        AbilityFx.ring(context.level(), mind, 5, 14, 6.5F, 1.6F, 75, seed(context, 2) ^ 10557969L);
        AbilityFx.attached(mob, 5, 14, 2.5F, 1.4F, 300, seed(context, 2) ^ mob.getId());
        return true;
    }

    private static boolean restoreAnnihilatedMind(AbilityContext context, Mob mob, CompoundTag state) {
        ServerPlayer player = context.player();
        boolean restoreAi = state.contains("MinefinityMindAiEnabledBeforeAnnihilation", 1) && state.getBoolean("MinefinityMindAiEnabledBeforeAnnihilation");
        state.remove("MinefinityMindAnnihilated");
        state.remove("MinefinityMindAiEnabledBeforeAnnihilation");
        state.remove("MinefinityMindAnnihilatedBy");
        state.remove("MinefinityMindAnnihilatedAt");
        mob.setNoAi(!restoreAi);
        Vec3 mind = mob.position().add(0.0, mob.getBbHeight() * 0.72, 0.0);
        if (restoreAi) {
            AbilitySupport.message(
                player, "Mind Restoration • " + mob.getName().getString() + " had functioning AI before annihilation, so its mind has been restored."
            );
            AbilitySupport.actionbar(player, "MIND RESTORED • original AI re-enabled");
        } else {
            AbilitySupport.message(
                player, "Mind Restoration • " + mob.getName().getString() + " had no recorded AI before annihilation, so NoAI was preserved."
            );
            AbilitySupport.actionbar(player, "ANNIHILATION RELEASED • original NoAI preserved");
        }

        context.level().playSound((Player)null, mob.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.4F, restoreAi ? 1.25F : 0.7F);
        AbilityFx.beam(context.level(), player.getEyePosition(), mind, 5, 12, 0.9F, 1.25F, 42, seed(context, 2));
        AbilityFx.burst(context.level(), mind, 5, 12, 5.5F, 1.2F, 48, seed(context, 2) ^ mob.getId());
        return true;
    }

    private static boolean tacticalScan(AbilityContext context) {
        ServerPlayer player = context.player();
        Optional<LivingEntity> aimed = AbilitySupport.targetLiving(player, 32.0);
        if (aimed.isEmpty()) {
            AbilitySupport.actionbar(player, "Tactical Scan needs one visible living target");
            AbilityFx.ring(context.level(), player.position(), 5, 15, 5.0F, 0.65F, 24, seed(context, 3));
            return true;
        } else {
            LivingEntity target = aimed.get();
            CompoundTag root = AbilityState.data(player);
            root.putUUID("TacticalScanTarget", target.getUUID());
            root.putLong("TacticalScanUntil", context.level().getGameTime() + 200L);
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0, false, false));
            String aggression = target instanceof Mob mob
                ? (
                    mob.getPersistentData().getBoolean("MinefinityMindAnnihilated")
                        ? "mind-annihilated (NoAI)"
                        : (mob.getTarget() == player ? "targeting you" : (mob.isAggressive() ? "aggressive" : "calm"))
                )
                : (target instanceof Player ? "player" : "neutral");
            String owner = target instanceof TamableAnimal tame && tame.getOwnerUUID() != null ? " • owner " + shortUuid(tame.getOwnerUUID()) : "";
            String effects = target.getActiveEffects().isEmpty()
                ? "none"
                : target.getActiveEffects()
                    .stream()
                    .limit(4L)
                    .map(effect -> effect.getEffect().value().getDisplayName().getString() + " " + (effect.getAmplifier() + 1))
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("none");
            AbilitySupport.message(
                player,
                String.format(
                    Locale.ROOT,
                    "Tactical Scan • %s • %.1f/%.1f health • armor %d • %s%s • effects: %s",
                    target.getName().getString(),
                    target.getHealth(),
                    target.getMaxHealth(),
                    target.getArmorValue(),
                    aggression,
                    owner,
                    effects
                )
            );
            AbilitySupport.actionbar(player, "Pinned scan card for " + target.getName().getString() + " for 10 seconds");
            AbilityFx.tether(player, target, 5, 15, 0.5F, 1.0F, 200, seed(context, 3));
            AbilityFx.attached(target, 5, 9, 1.5F, 0.85F, 200, seed(context, 3) ^ target.getId());
            return true;
        }
    }

    private static boolean toggle(AbilityContext context, String key, String label, int profile, int power) {
        CompoundTag root = AbilityState.data(context.player());
        boolean enabled = !root.getBoolean(key);
        root.putBoolean(key, enabled);
        AbilitySupport.actionbar(context.player(), label + (enabled ? " enabled" : " disabled"));
        AbilityFx.attached(context.player(), 5, profile, 1.8F, enabled ? 0.9F : 0.55F, enabled ? 55 : 18, seed(context, power));
        return true;
    }

    private static boolean threatRadarToggle(AbilityContext context) {
        CompoundTag root = AbilityState.data(context.player());
        boolean enabled = !root.getBoolean("ThreatRadar");
        root.putBoolean("ThreatRadar", enabled);
        if (enabled) {
            tickThreatRadar(context.player());
        } else {
            ThreatRadarNetwork.clear(context.player());
        }

        return true;
    }

    private static boolean oreSense(AbilityContext context) {
        ServerPlayer player = context.player();
        BlockPos center = player.blockPosition();
        List<BlockPos> ores = new ArrayList<>();

        for (BlockPos cursor : BlockPos.betweenClosed(center.offset(-8, -8, -8), center.offset(8, 8, 8))) {
            BlockPos pos = cursor.immutable();
            if (context.level().hasChunkAt(pos) && context.level().getBlockState(pos).is(Blocks.ORES)) {
                ores.add(pos);
            }
        }

        ores.sort(Comparator.comparingDouble(center::distSqr));

        for (BlockPos ore : ores.stream().limit(24L).toList()) {
            AbilityFx.marker(context.level(), Vec3.atCenterOf(ore), 5, 15, 0.9F, 0.9F, 160, seed(context, 5) ^ ore.asLong());
        }

        if (ores.isEmpty()) {
            AbilitySupport.actionbar(player, "Ore Sense found no ores in the loaded 17×17×17 volume");
        } else {
            AbilitySupport.actionbar(
                player,
                String.format(
                    Locale.ROOT,
                    "Ore Sense found %d blocks • nearest %.1fm %s",
                    ores.size(),
                    Math.sqrt(center.distSqr(ores.getFirst())),
                    direction(player.position(), Vec3.atCenterOf(ores.getFirst()))
                )
            );
        }

        AbilityFx.area(context.level(), player.position(), 5, 15, 8.0F, 0.8F, 160, seed(context, 5));
        return true;
    }

    private static boolean redstoneInspector(AbilityContext context) {
        CompoundTag root = AbilityState.data(context.player());
        if (context.blockUse() && context.clickedPos() != null) {
            BlockPos pos = context.clickedPos();
            if (context.level().hasChunkAt(pos) && context.level().mayInteract(context.player(), pos)) {
                root.putLong("RedstonePinPos", pos.asLong());
                root.putString("RedstonePinDimension", context.level().dimension().location().toString());
                int signal = context.level().getBestNeighborSignal(pos);
                root.putInt("RedstoneSignal", signal);
                BlockState state = context.level().getBlockState(pos);
                AbilitySupport.message(
                    context.player(),
                    "Redstone Inspector • "
                        + state.getBlock().getName().getString()
                        + " • best neighbor "
                        + signal
                        + " • direct "
                        + context.level().getDirectSignalTo(pos)
                        + " • powered "
                        + context.level().hasNeighborSignal(pos)
                );
                AbilitySupport.actionbar(context.player(), "Pinned component at " + compact(pos));
                AbilityFx.marker(context.level(), Vec3.atCenterOf(pos), 5, 9, 1.4F, 1.0F, 1200, seed(context, 7));
                return true;
            } else {
                AbilitySupport.actionbar(context.player(), "That component cannot be inspected here");
                return true;
            }
        } else {
            root.remove("RedstonePinPos");
            root.remove("RedstonePinDimension");
            root.remove("RedstoneSignal");
            AbilitySupport.actionbar(context.player(), "Redstone Inspector pins cleared");
            AbilityFx.ring(context.level(), context.player().position(), 5, 10, 2.5F, 0.6F, 18, seed(context, 7));
            return true;
        }
    }

    private static boolean recipeConsultant(AbilityContext context) {
        ServerPlayer player = context.player();
        ItemStack held = player.getOffhandItem();
        if (held.isEmpty()) {
            AbilitySupport.actionbar(player, "Hold the item to research in your offhand");
            return true;
        }

        int produces = 0;
        int consumes = 0;
        Set<String> types = new HashSet<>();
        List<String> examples = new ArrayList<>();

        for (RecipeHolder<?> holder : context.level().getRecipeManager().getRecipes()) {
            ItemStack result = holder.value().getResultItem(player.registryAccess());
            boolean output = !result.isEmpty() && ItemStack.isSameItem(result, held);
            boolean input = false;

            for (Ingredient ingredient : holder.value().getIngredients()) {
                if (ingredient.test(held)) {
                    input = true;
                    break;
                }
            }

            if (output || input) {
                if (output) {
                    produces++;
                }

                if (input) {
                    consumes++;
                }

                types.add(String.valueOf(BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType())));
                if (examples.size() < 5) {
                    examples.add(holder.id().toString() + (output ? " [creates]" : " [uses]"));
                }
            }
        }

        AbilitySupport.message(
            player,
            "Recipe Consultant • "
                + held.getHoverName().getString()
                + " • creates "
                + produces
                + " • uses "
                + consumes
                + " • types "
                + String.join(", ", types)
        );
        if (!examples.isEmpty()) {
            AbilitySupport.message(player, "Examples: " + String.join("; ", examples));
        }

        AbilitySupport.actionbar(
            player, produces + consumes == 0 ? "No loaded recipe references found" : "Indexed " + (produces + consumes) + " recipe references"
        );
        AbilityFx.attached(player, 5, 9, 1.7F, 0.9F, 44, seed(context, 8));
        return true;
    }

    private static boolean structureLocator(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        if (context.blockUse() && context.clickedPos() != null) {
            BlockPos pos = context.clickedPos();
            if (context.level().hasChunkAt(pos) && context.level().mayInteract(player, pos)) {
                AbilityState.putPosition(root, "MindLandmark", context.level(), pos);
                root.putString("MindLandmarkName", context.level().getBlockState(pos).getBlock().getName().getString());
                addJournalEntry(player, "discovery", root.getString("MindLandmarkName"), pos);
                AbilitySupport.actionbar(player, "Recorded permitted landmark: " + root.getString("MindLandmarkName"));
                AbilityFx.marker(context.level(), Vec3.atCenterOf(pos), 5, 6, 2.2F, 1.0F, 90, seed(context, 9));
                return true;
            } else {
                AbilitySupport.actionbar(player, "Only a loaded, permitted landmark can be recorded");
                return true;
            }
        } else {
            Optional<AbilityState.SavedPosition> landmark = AbilityState.getPosition(root, "MindLandmark");
            if (landmark.isEmpty()) {
                AbilitySupport.actionbar(player, "Use on a discovered, permitted landmark to record it first");
                return true;
            } else if (!landmark.get().is(context.level().dimension())) {
                AbilitySupport.actionbar(player, root.getString("MindLandmarkName") + " is in " + landmark.get().dimension());
                AbilityFx.ring(context.level(), player.position(), 5, 6, 2.8F, 0.7F, 28, seed(context, 9));
                return true;
            } else {
                BlockPos pos = landmark.get().pos();
                AbilitySupport.actionbar(
                    player,
                    String.format(
                        Locale.ROOT,
                        "%s • %.0fm %s",
                        root.getString("MindLandmarkName"),
                        Math.sqrt(pos.distSqr(player.blockPosition())),
                        direction(player.position(), Vec3.atCenterOf(pos))
                    )
                );
                AbilityFx.marker(context.level(), Vec3.atCenterOf(pos), 5, 6, 2.0F, 0.9F, 160, seed(context, 9));
                return true;
            }
        }
    }

    private static boolean routePlanner(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        if (context.blockUse() && context.clickedPos() != null) {
            BlockPos target = context.clickedPos();
            if (context.level().hasChunkAt(target) && context.level().mayInteract(player, target)) {
                AbilityState.putPosition(root, "MindRoute", context.level(), target);
                root.putBoolean("RouteActive", true);
                AbilitySupport.actionbar(player, "Route planned to " + compact(target));
                AbilityFx.beam(context.level(), player.position(), Vec3.atCenterOf(target), 5, 9, 0.35F, 0.8F, 50, seed(context, 10));
                return true;
            } else {
                AbilitySupport.actionbar(player, "The route target must be loaded and permitted");
                return true;
            }
        } else {
            if (AbilityState.getPosition(root, "MindRoute").isEmpty()) {
                Optional<AbilityState.SavedPosition> death = AbilityState.getPosition(root, "SoulDeath");
                if (!death.isPresent() || !death.get().is(context.level().dimension())) {
                    if (death.isPresent()) {
                        AbilitySupport.actionbar(player, "Your latest death route is in " + death.get().dimension());
                        return true;
                    } else {
                        AbilitySupport.actionbar(player, "Use on a block to set the route destination");
                        return true;
                    }
                }

                AbilityState.putPosition(root, "MindRoute", context.level(), death.get().pos());
            }

            boolean active = !root.getBoolean("RouteActive");
            root.putBoolean("RouteActive", active);
            AbilitySupport.actionbar(player, active ? "Route markers enabled" : "Route markers hidden");
            AbilityFx.attached(player, 5, active ? 9 : 10, 1.6F, 0.75F, 30, seed(context, 10));
            return true;
        }
    }

    private static boolean mobCommand(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        if (context.blockUse() && context.clickedPos() != null && root.hasUUID("CommandMob")) {
            if (context.level().getEntity(root.getUUID("CommandMob")) instanceof TamableAnimal tame && tame.isOwnedBy(player)) {
                BlockPos target = context.clickedPos();
                if (context.level().hasChunkAt(target) && context.level().mayInteract(player, target)) {
                    tame.setOrderedToSit(false);
                    tame.getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.1);
                    AbilitySupport.actionbar(player, "Move order sent to " + tame.getName().getString());
                    AbilityFx.beam(context.level(), tame.position(), Vec3.atCenterOf(target), 5, 6, 0.35F, 0.9F, 45, seed(context, 11));
                    return true;
                } else {
                    AbilitySupport.actionbar(player, "That move order is not permitted");
                    return true;
                }
            } else {
                AbilitySupport.actionbar(player, "The commanded companion is not loaded");
                return true;
            }
        } else {
            Optional<LivingEntity> aimed = AbilitySupport.targetLiving(
                player, 24.0, candidate -> candidate instanceof TamableAnimal tamex && tamex.isOwnedBy(player)
            );
            if (aimed.isEmpty()) {
                AbilitySupport.actionbar(player, "Aim at an owned tame companion, or Use on a block after binding one");
                return true;
            }

            TamableAnimal tame = (TamableAnimal)aimed.get();
            if (context.sneaking()) {
                root.remove("CommandMob");
                AbilitySupport.actionbar(player, "Dismissed " + tame.getName().getString() + " from the command link");
                AbilityFx.attached(tame, 5, 10, 1.2F, 0.7F, 24, seed(context, 11));
                return true;
            }

            root.putUUID("CommandMob", tame.getUUID());
            boolean stay = !tame.isOrderedToSit();
            tame.setOrderedToSit(stay);
            if (!stay) {
                tame.getNavigation().moveTo(player, 1.1);
            }

            AbilitySupport.actionbar(player, tame.getName().getString() + (stay ? " ordered to stay" : " ordered to follow"));
            AbilityFx.tether(player, tame, 5, 6, 0.45F, 0.9F, 55, seed(context, 11));
            return true;
        }
    }

    private static boolean aggroRedirect(AbilityContext context) {
        ServerPlayer player = context.player();
        Optional<LivingEntity> aimed = AbilitySupport.targetLiving(
            player,
            32.0,
            candidate -> candidate != player && !(candidate instanceof Player) && !(candidate instanceof EnderDragon) && !(candidate instanceof WitherBoss)
        );
        if (aimed.isEmpty()) {
            AbilitySupport.actionbar(player, "Aim at a visible decoy or target");
            return true;
        }

        LivingEntity target = aimed.get();
        long until = context.level().getGameTime() + 600L;
        int redirected = 0;

        for (Monster monster : context.level().getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(24.0), MindAbilities::ordinaryMob)) {
            if (monster != target && monster.getSensing().hasLineOfSight(target) && monster.canAttack(target)) {
                CompoundTag state = monster.getPersistentData();
                if (state.getLong("MinefinityPacifiedUntil") <= context.level().getGameTime()
                    && state.getLong("MinefinityPossessedUntil") <= context.level().getGameTime()) {
                    monster.getPersistentData().putLong("MinefinityRedirectUntil", until);
                    monster.getPersistentData().putUUID("MinefinityRedirectTarget", target.getUUID());
                    monster.setTarget(target);
                    monster.setAggressive(true);
                    if (redirected < 48) {
                        AbilityFx.tether(monster, target, 5, 13, 0.5F, 1.1F, 600, seed(context, 12) ^ monster.getId());
                    }

                    redirected++;
                }
            }
        }

        AbilitySupport.actionbar(player, "Dominated " + redirected + " hostile minds toward " + target.getName().getString() + " for 30 seconds");
        AbilityFx.burst(context.level(), target.position(), 5, 6, 8.0F, 1.6F, 70, seed(context, 12));
        return true;
    }

    private static boolean blueprintAnalyzer(AbilityContext context) {
        ServerPlayer player = context.player();
        BlockPos center = context.origin();
        if (!context.blockUse() && !context.sneaking() && AbilityState.data(player).contains("MindBlueprint", 10)) {
            int differences = AbilityHistory.differences(player, "MindBlueprint");
            AbilitySupport.actionbar(
                player,
                differences < 0
                    ? "The blueprint belongs to another dimension"
                    : differences + " blueprint block" + (differences == 1 ? " differs" : "s differ")
            );
            AbilityFx.area(context.level(), Vec3.atCenterOf(center), 5, differences == 0 ? 12 : 8, 4.0F, 1.0F, 60, seed(context, 14));
            return true;
        }

        List<BlockPos> volume = new ArrayList<>(125);

        for (BlockPos cursor : BlockPos.betweenClosed(center.offset(-2, -2, -2), center.offset(2, 2, 2))) {
            volume.add(cursor.immutable());
        }

        int captured = AbilityHistory.capture(player, "MindBlueprint", volume);
        AbilityState.putPosition(AbilityState.data(player), "BlueprintOrigin", context.level(), center);
        AbilitySupport.actionbar(player, "Captured " + captured + " blocks in the 5×5×5 blueprint");
        AbilityFx.area(context.level(), Vec3.atCenterOf(center), 5, 9, 4.0F, 1.0F, 50, seed(context, 14));
        return true;
    }

    private static boolean containerAuditor(AbilityContext context) {
        ServerPlayer player = context.player();
        BlockPos center = player.blockPosition();
        int containers = 0;
        int stacks = 0;
        int items = 0;
        List<String> summaries = new ArrayList<>();

        for (BlockPos cursor : BlockPos.betweenClosed(center.offset(-12, -4, -12), center.offset(12, 4, 12))) {
            BlockPos pos = cursor.immutable();
            if (context.level().hasChunkAt(pos)) {
                BlockEntity blockEntity = context.level().getBlockEntity(pos);
                if (blockEntity instanceof Container container
                    && context.level().mayInteract(player, pos)
                    && player.mayUseItemAt(pos, Direction.UP, player.getMainHandItem())
                    && (!(blockEntity instanceof BaseContainerBlockEntity locked) || locked.canOpen(player))
                    && visible(player, pos)) {
                    int localStacks = 0;
                    int localItems = 0;

                    for (int slot = 0; slot < container.getContainerSize(); slot++) {
                        ItemStack stack = container.getItem(slot);
                        if (!stack.isEmpty()) {
                            localStacks++;
                            localItems += stack.getCount();
                        }
                    }

                    containers++;
                    stacks += localStacks;
                    items += localItems;
                    if (summaries.size() < 5) {
                        summaries.add(
                            context.level().getBlockState(pos).getBlock().getName().getString()
                                + " "
                                + compact(pos)
                                + ": "
                                + localStacks
                                + " stacks / "
                                + localItems
                                + " items"
                        );
                    }

                    AbilityFx.marker(context.level(), Vec3.atCenterOf(pos), 5, 15, 1.0F, 0.7F, 80, seed(context, 15) ^ pos.asLong());
                }
            }
        }

        AbilitySupport.message(player, "Container Auditor • visible permitted containers " + containers + " • stacks " + stacks + " • items " + items);
        if (!summaries.isEmpty()) {
            AbilitySupport.message(player, String.join("; ", summaries));
        }

        AbilitySupport.actionbar(player, "Audited " + containers + " visible containers without transferring items");
        AbilityFx.area(context.level(), player.position(), 5, 15, 12.0F, 0.75F, 50, seed(context, 15));
        return true;
    }

    private static boolean villagerAdvisor(AbilityContext context) {
        ServerPlayer player = context.player();
        Optional<LivingEntity> aimed = AbilitySupport.targetLiving(player, 16.0, candidate -> candidate instanceof Villager);
        if (aimed.isEmpty()) {
            AbilitySupport.actionbar(player, "Aim at a visible villager");
            return true;
        }

        Villager villager = (Villager)aimed.get();
        int offers = villager.getOffers().size();
        long out = villager.getOffers().stream().filter(MerchantOffer::isOutOfStock).count();
        List<String> deals = new ArrayList<>();

        for (MerchantOffer offer : villager.getOffers().stream().limit(4L).toList()) {
            String price = offer.getCostA().getCount() + "× " + offer.getCostA().getHoverName().getString();
            if (!offer.getCostB().isEmpty()) {
                price = price + " + " + offer.getCostB().getCount() + "× " + offer.getCostB().getHoverName().getString();
            }

            deals.add(
                price + " → " + offer.getResult().getCount() + "× " + offer.getResult().getHoverName().getString() + (offer.isOutOfStock() ? " [out]" : "")
            );
        }

        AbilitySupport.message(
            player,
            "Villager Advisor • "
                + villager.getVillagerData().getProfession().name()
                + " level "
                + villager.getVillagerData().getLevel()
                + " • "
                + offers
                + " offers • "
                + out
                + " out of stock • can restock "
                + villager.canRestock()
        );
        if (!deals.isEmpty()) {
            AbilitySupport.message(player, String.join("; ", deals));
        }

        AbilitySupport.actionbar(player, "Analyzed " + villager.getName().getString() + "'s visible offers");
        AbilityFx.tether(player, villager, 5, 9, 0.45F, 0.9F, 70, seed(context, 16));
        return true;
    }

    private static boolean enchantmentPlanner(AbilityContext context) {
        ServerPlayer player = context.player();
        ItemStack stack = player.getOffhandItem();
        if (stack.isEmpty()) {
            AbilitySupport.actionbar(player, "Hold equipment in your offhand to analyze it");
            return true;
        } else {
            ItemEnchantments current = EnchantmentHelper.getEnchantmentsForCrafting(stack);
            List<String> compatible = player.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .listElements()
                .filter(holder -> holder.value().canEnchant(stack))
                .limit(24L)
                .map(holder -> holder.value().description().getString() + " I-" + holder.value().getMaxLevel())
                .toList();
            List<String> existing = current.entrySet()
                .stream()
                .map(entry -> entry.getKey().value().description().getString() + " " + entry.getIntValue())
                .toList();
            AbilitySupport.message(
                player,
                "Enchantment Planner • " + stack.getHoverName().getString() + " • existing: " + (existing.isEmpty() ? "none" : String.join(", ", existing))
            );
            AbilitySupport.message(
                player, "Compatible (up to 24): " + (compatible.isEmpty() ? "none" : String.join(", ", compatible)) + " • exact table rolls remain random"
            );
            AbilitySupport.actionbar(player, "Found " + compatible.size() + " compatible enchantment paths");
            AbilityFx.attached(player, 5, 9, 1.8F, 0.9F, 55, seed(context, 18));
            return true;
        }
    }

    private static boolean memoryJournal(AbilityContext context) {
        ServerPlayer player = context.player();
        if (context.sneaking()) {
            addJournalEntry(player, "location", "Marked location", player.blockPosition());
            AbilitySupport.actionbar(player, "Added current coordinates to the Memory Journal");
            AbilityFx.marker(context.level(), player.position(), 5, 6, 1.8F, 0.9F, 55, seed(context, 19));
            return true;
        }

        ListTag journal = AbilityState.data(player).getList("MindJournal", 10);
        AbilitySupport.message(player, "Memory Journal • " + journal.size() + "/48 entries");

        for (int index = Math.max(0, journal.size() - 8); index < journal.size(); index++) {
            CompoundTag entry = journal.getCompound(index);
            BlockPos pos = BlockPos.of(entry.getLong("Pos"));
            AbilitySupport.message(
                player, entry.getString("Type") + " • " + entry.getString("Label") + " • " + entry.getString("Dimension") + " • " + compact(pos)
            );
        }

        AbilitySupport.actionbar(
            player, journal.isEmpty() ? "Journal empty • Sneak + Use to add this location" : "Showing the latest " + Math.min(8, journal.size()) + " entries"
        );
        AbilityFx.attached(player, 5, 6, 1.7F, 0.85F, 45, seed(context, 19));
        return true;
    }

    static void addJournalEntry(ServerPlayer player, String type, String label, BlockPos pos) {
        CompoundTag root = AbilityState.data(player);
        ListTag journal = root.getList("MindJournal", 10);

        while (journal.size() >= 48) {
            journal.remove(0);
        }

        CompoundTag entry = new CompoundTag();
        entry.putString("Type", type);
        entry.putString("Label", label);
        entry.putString("Dimension", player.serverLevel().dimension().location().toString());
        entry.putLong("Pos", pos.asLong());
        entry.putLong("Time", player.serverLevel().getGameTime());
        journal.add(entry);
        root.put("MindJournal", journal);
    }

    private static boolean remoteView(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        if (root.contains("RemoteViewEntity", 8)) {
            endRemoteView(player);
            AbilitySupport.actionbar(player, "Remote View released");
            AbilityFx.ring(context.level(), player.position(), 5, 10, 2.5F, 0.6F, 20, seed(context, 20));
            return true;
        }

        Optional<LivingEntity> aimed = AbilitySupport.targetLiving(player, 48.0);
        LivingEntity view = null;
        if (aimed.isPresent()) {
            view = aimed.get();
            root.putUUID("RemoteViewBound", view.getUUID());
            if (context.sneaking()) {
                AbilitySupport.actionbar(player, "Bound Remote View to " + view.getName().getString());
                AbilityFx.tether(player, view, 5, 6, 0.4F, 0.8F, 45, seed(context, 20));
                return true;
            }
        } else if (root.hasUUID("RemoteViewBound")
            && context.level().getEntity(root.getUUID("RemoteViewBound")) instanceof LivingEntity living
            && living.isAlive()) {
            view = living;
        }

        if (view == null) {
            AbilitySupport.actionbar(player, "Aim at a loaded entity to bind a remote view");
            return true;
        } else {
            root.putString("RemoteViewEntity", view.getUUID().toString());
            root.putLong("RemoteViewUntil", context.level().getGameTime() + 1200L);
            root.putDouble("RemoteBodyX", player.getX());
            root.putDouble("RemoteBodyY", player.getY());
            root.putDouble("RemoteBodyZ", player.getZ());
            player.setCamera(view);
            AbilitySupport.actionbar(player, "Observing " + view.getName().getString() + " • body remains vulnerable • release Use to return");
            AbilityFx.tether(player, view, 5, 6, 0.55F, 1.0F, 80, seed(context, 20));
            return true;
        }
    }

    private static boolean mindWard(AbilityContext context) {
        ServerPlayer player = context.player();
        AbilityState.data(player).putLong("MindWardUntil", context.level().getGameTime() + 1200L);
        player.removeEffect(MobEffects.BLINDNESS);
        player.removeEffect(MobEffects.CONFUSION);
        player.removeEffect(MobEffects.DARKNESS);

        for (Monster monster : context.level().getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(24.0), mob -> mob.getTarget() == player)) {
            monster.getPersistentData().remove("MinefinityRedirectUntil");
            monster.getPersistentData().remove("MinefinityRedirectTarget");
            monster.setTarget(null);
            monster.setAggressive(false);
        }

        AbilitySupport.actionbar(player, "Sovereign Mind Ward raised for 60 seconds");
        AbilityFx.attached(player, 5, 11, 2.8F, 1.5F, 1200, seed(context, 21));
        AbilityFx.ring(context.level(), player.position(), 5, 6, 9.0F, 1.6F, 80, seed(context, 21));
        return true;
    }

    private static boolean confusionPulse(AbilityContext context) {
        ServerPlayer player = context.player();
        long until = context.level().getGameTime() + 600L;
        int count = 0;

        for (Monster monster : context.level().getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(20.0), MindAbilities::ordinaryMob)) {
            monster.getPersistentData().putLong("MinefinityConfusedUntil", until);
            monster.setTarget(null);
            monster.setAggressive(false);
            monster.getNavigation().stop();
            monster.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 600, 2, false, true));
            monster.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 600, 0, false, true));
            monster.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600, 3, false, true));
            monster.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600, 4, false, true));
            double dx = (context.level().random.nextDouble() - 0.5) * 24.0;
            double dz = (context.level().random.nextDouble() - 0.5) * 24.0;
            monster.getNavigation().moveTo(monster.getX() + dx, monster.getY(), monster.getZ() + dz, 0.8);
            Vec3 recoil = monster.position().subtract(player.position());
            if (recoil.horizontalDistanceSqr() > 0.01) {
                monster.push(recoil.x * 0.04, 0.12, recoil.z * 0.04);
            }

            if (count < 48) {
                AbilityFx.attached(monster, 5, 8, 1.8F, 1.2F, 600, seed(context, 22) ^ monster.getId());
            }

            count++;
        }

        AbilitySupport.actionbar(player, "Cataclysmic Confusion disabled " + count + " ordinary hostiles for 30 seconds");
        AbilityFx.burst(context.level(), player.position().add(0.0, 0.7, 0.0), 5, 8, 20.0F, 1.9F, 95, seed(context, 22));
        AbilityFx.ring(context.level(), player.position(), 5, 6, 20.0F, 1.6F, 90, seed(context, 22) ^ 49406L);
        return true;
    }

    private static void tickThreatRadar(ServerPlayer player) {
        List<Mob> threats = player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32.0), mob -> radarThreat(mob, player));
        threats.sort(Comparator.<Mob>comparingInt(mob -> mob.getTarget() == player ? 0 : 1).thenComparingDouble(player::distanceToSqr));
        List<ThreatRadarNetwork.Highlight> highlights = threats.stream()
            .limit(128L)
            .map(mob -> new ThreatRadarNetwork.Highlight(mob.getId(), radarColor(mob, player)))
            .toList();
        ThreatRadarNetwork.sendSnapshot(player, highlights);
    }

    private static boolean radarThreat(Mob mob, ServerPlayer player) {
        return mob.isAlive()
            && !mob.isNoAi()
            && player.distanceToSqr(mob) <= 1024.0
            && mob.canAttack(player)
            && (mob instanceof Enemy || mob instanceof EnderDragon);
    }

    private static int radarColor(Mob mob, ServerPlayer player) {
        if (mob instanceof EnderDragon || mob instanceof WitherBoss || mob.getMaxHealth() >= 100.0F) {
            return 14179583;
        } else if (mob.getTarget() == player) {
            return 16724804;
        } else {
            return mob.getTarget() == null && !mob.isAggressive() ? 16769626 : 16747046;
        }
    }

    private static void tickSpawnOverlay(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        int viable = 0;
        int marked = 0;
        if (level.getDifficulty() != Difficulty.PEACEFUL) {
            BlockPos center = player.blockPosition();

            for (int x = -6; x <= 6; x++) {
                for (int z = -6; z <= 6; z++) {
                    BlockPos spawn = findSpawnCell(level, center.offset(x, 0, z));
                    if (spawn != null && level.getMaxLocalRawBrightness(spawn) <= 7) {
                        viable++;
                        if (marked++ < 28) {
                            AbilityFx.marker(level, Vec3.atBottomCenterOf(spawn), 5, 13, 0.65F, 0.7F, 28, level.getGameTime() ^ spawn.asLong());
                        }
                    }
                }
            }
        }

        AbilitySupport.actionbar(player, "Spawn Safety • " + viable + " dark viable cells in the local grid");
        AbilityFx.area(level, player.position(), 5, 9, 7.0F, 0.45F, 28, level.getGameTime() ^ player.getId());
    }

    private static void tickRedstone(ServerPlayer player) {
        CompoundTag root = AbilityState.data(player);
        if (player.serverLevel().dimension().location().toString().equals(root.getString("RedstonePinDimension"))) {
            BlockPos pos = BlockPos.of(root.getLong("RedstonePinPos"));
            if (player.serverLevel().hasChunkAt(pos)) {
                int previous = root.getInt("RedstoneSignal");
                int current = player.serverLevel().getBestNeighborSignal(pos);
                if (previous != current) {
                    root.putInt("RedstoneSignal", current);
                    AbilitySupport.actionbar(player, "Redstone change at " + compact(pos) + " • " + previous + " → " + current);
                    AbilityFx.burst(player.serverLevel(), Vec3.atCenterOf(pos), 5, 0, 2.0F, 0.9F, 24, player.serverLevel().getGameTime() ^ pos.asLong());
                } else if (player.serverLevel().getGameTime() % 40L == 0L) {
                    AbilitySupport.actionbar(
                        player, "Redstone pin " + compact(pos) + " • signal " + current + " • direct " + player.serverLevel().getDirectSignalTo(pos)
                    );
                    AbilityFx.marker(player.serverLevel(), Vec3.atCenterOf(pos), 5, 9, 1.1F, 0.55F, 45, player.serverLevel().getGameTime() ^ pos.asLong());
                }
            }
        }
    }

    private static void tickRoute(ServerPlayer player) {
        CompoundTag root = AbilityState.data(player);
        Optional<AbilityState.SavedPosition> saved = AbilityState.getPosition(root, "MindRoute");
        if (!saved.isEmpty() && saved.get().is(player.serverLevel().dimension())) {
            Vec3 start = player.position();
            Vec3 end = Vec3.atCenterOf(saved.get().pos());
            double distance = start.distanceTo(end);
            AbilitySupport.actionbar(
                player, String.format(Locale.ROOT, "Route • %.0fm %s • destination %s", distance, direction(start, end), compact(saved.get().pos()))
            );

            for (int step = 1; step <= 6; step++) {
                double progress = Math.min(1.0, step * Math.min(8.0, distance / 6.0) / Math.max(1.0, distance));
                BlockPos projected = BlockPos.containing(start.lerp(end, progress));
                BlockPos safe = safeRouteCell(player.serverLevel(), projected);
                if (safe != null) {
                    AbilityFx.marker(
                        player.serverLevel(), Vec3.atBottomCenterOf(safe), 5, 9, 0.65F, 0.65F, 28, player.serverLevel().getGameTime() ^ safe.asLong()
                    );
                }
            }
        } else {
            root.putBoolean("RouteActive", false);
            AbilitySupport.actionbar(player, "Route paused: destination is in another dimension");
        }
    }

    private static void tickTeamLink(ServerPlayer owner) {
        CompoundTag own = AbilityState.data(owner);
        Optional<AbilityState.SavedPosition> route = AbilityState.getPosition(own, "MindRoute");
        Monster threat = owner.serverLevel()
            .getEntitiesOfClass(Monster.class, owner.getBoundingBox().inflate(24.0), monster -> ordinaryMob(monster) && monster.canAttack(owner))
            .stream()
            .min(Comparator.comparingDouble(owner::distanceToSqr))
            .orElse(null);

        for (ServerPlayer teammate : owner.getServer().getPlayerList().getPlayers()) {
            if (teammate != owner
                && GauntletStones.hasCarriedStone(teammate, 5)
                && AbilitySupport.allied(owner, teammate)
                && AbilityState.data(teammate).getBoolean("TeamLink")) {
                if (owner.serverLevel() != teammate.serverLevel()) {
                    AbilitySupport.actionbar(teammate, "Team Link • " + owner.getName().getString() + " in " + owner.serverLevel().dimension().location());
                } else {
                    String shared = owner.getName().getString();
                    if (threat != null) {
                        shared = shared
                            + String.format(
                                Locale.ROOT,
                                " • threat %s %.0fm %s",
                                threat.getName().getString(),
                                teammate.distanceTo(threat),
                                direction(teammate.position(), threat.position())
                            );
                    } else if (route.isPresent() && route.get().is(owner.serverLevel().dimension())) {
                        shared = shared
                            + String.format(
                                Locale.ROOT,
                                " • route %.0fm %s",
                                Math.sqrt(route.get().pos().distSqr(teammate.blockPosition())),
                                direction(teammate.position(), Vec3.atCenterOf(route.get().pos()))
                            );
                    } else {
                        shared = shared + " • clear";
                    }

                    AbilitySupport.actionbar(teammate, "Team Link • " + shared);
                    AbilityFx.tether(owner, teammate, 5, 6, 0.25F, 0.55F, 48, owner.serverLevel().getGameTime() ^ owner.getId() ^ teammate.getId());
                }
            }
        }
    }

    private static void tickFarming(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos center = player.blockPosition();
        int crops = 0;
        int mature = 0;
        int dark = 0;
        int dry = 0;
        int marked = 0;

        for (BlockPos cursor : BlockPos.betweenClosed(center.offset(-8, -3, -8), center.offset(8, 3, 8))) {
            BlockPos pos = cursor.immutable();
            if (level.hasChunkAt(pos)) {
                BlockState state = level.getBlockState(pos);
                if (state.getBlock() instanceof CropBlock crop) {
                    crops++;
                    boolean ready = crop.isMaxAge(state);
                    if (ready) {
                        mature++;
                    }

                    if (level.getMaxLocalRawBrightness(pos) < 9) {
                        dark++;
                    }

                    if (marked++ < 24) {
                        AbilityFx.marker(level, Vec3.atBottomCenterOf(pos), 5, ready ? 12 : 9, 0.55F, 0.65F, 28, level.getGameTime() ^ pos.asLong());
                    }
                } else if (state.getBlock() instanceof FarmBlock && state.getValue(FarmBlock.MOISTURE) == 0) {
                    dry++;
                }
            }
        }

        AbilitySupport.actionbar(player, "Farming • crops " + crops + " • mature " + mature + " • low light " + dark + " • dry farmland " + dry);
        AbilityFx.area(level, player.position(), 5, 9, 8.0F, 0.4F, 28, level.getGameTime() ^ player.getId());
    }

    private static void tickRemoteView(ServerPlayer player) {
        CompoundTag root = AbilityState.data(player);
        if (entityByString(player.serverLevel(), root, "RemoteViewEntity") instanceof LivingEntity living
            && living.isAlive()
            && player.isUsingItem()
            && player.serverLevel().getGameTime() < root.getLong("RemoteViewUntil")) {
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0.0F;
            player.teleportTo(root.getDouble("RemoteBodyX"), root.getDouble("RemoteBodyY"), root.getDouble("RemoteBodyZ"));
            if (player.serverLevel().getGameTime() % 10L == 0L) {
                AbilitySupport.actionbar(
                    player, "Remote View • " + living.getName().getString() + " • " + compact(living.blockPosition()) + " • release Use to return"
                );
                AbilityFx.tether(player, living, 5, 6, 0.35F, 0.65F, 18, player.serverLevel().getGameTime() ^ living.getId());
            }
        } else {
            endRemoteView(player);
        }
    }

    static void endRemoteView(ServerPlayer player) {
        CompoundTag root = AbilityState.data(player);
        root.remove("RemoteViewEntity");
        root.remove("RemoteViewUntil");
        root.remove("RemoteBodyX");
        root.remove("RemoteBodyY");
        root.remove("RemoteBodyZ");
        if (player.getCamera() != player) {
            player.setCamera(player);
        }
    }

    private static BlockPos findSpawnCell(ServerLevel level, BlockPos column) {
        for (int dy = 3; dy >= -3; dy--) {
            BlockPos feet = column.offset(0, dy, 0);
            if (level.hasChunkAt(feet) && level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir() && level.getFluidState(feet).isEmpty()
                )
             {
                BlockPos floor = feet.below();
                if (level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) {
                    return feet;
                }
            }
        }

        return null;
    }

    private static BlockPos safeRouteCell(ServerLevel level, BlockPos projected) {
        for (int dy = 3; dy >= -3; dy--) {
            BlockPos feet = projected.offset(0, dy, 0);
            if (level.hasChunkAt(feet)
                && level.getBlockState(feet).isAir()
                && level.getBlockState(feet.above()).isAir()
                && !level.getBlockState(feet.below()).isAir()) {
                return feet;
            }
        }

        return null;
    }

    private static boolean visible(ServerPlayer player, BlockPos pos) {
        Vec3 end = Vec3.atCenterOf(pos);
        BlockHitResult hit = player.serverLevel().clip(new ClipContext(player.getEyePosition(), end, Block.COLLIDER, Fluid.NONE, player));
        return hit.getType() == Type.MISS || hit.getBlockPos().equals(pos);
    }

    private static boolean ordinaryMob(Mob mob) {
        return eligibleMindTarget(mob) && !mob.isNoAi();
    }

    private static boolean eligibleMindTarget(Mob mob) {
        return mob.isAlive() && !(mob instanceof EnderDragon) && !(mob instanceof WitherBoss) && !mob.isPassenger();
    }

    private static Entity entityByString(ServerLevel level, CompoundTag root, String key) {
        if (!root.contains(key, 8)) {
            return null;
        }

        try {
            return level.getEntity(UUID.fromString(root.getString(key)));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static String compact(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }

    private static String shortUuid(UUID uuid) {
        return uuid.toString().substring(0, 8);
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
