package net.efkrdnz.minefinitygauntlet.ability.stone;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.efkrdnz.minefinitygauntlet.ability.AbilityContext;
import net.efkrdnz.minefinitygauntlet.ability.AbilityHistory;
import net.efkrdnz.minefinitygauntlet.ability.AbilityState;
import net.efkrdnz.minefinitygauntlet.ability.AbilitySupport;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.ability.fx.AbilityFx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class SpaceAbilities {
    private static final int STONE = 0;
    private static final int MAX_WAYPOINTS = 8;
    private static final int CACHE_SIZE = 9;
    private static final int MAX_SHIFT_VOLUME = 343;
    private static final Map<UUID, Set<UUID>> BOUNDARY_MEMBERS = new HashMap<>();

    private SpaceAbilities() {
    }

    public static boolean use(AbilityContext context, int power) {
        switch (power) {
            case 9:
                waypointAtlas(context);
                break;
            case 10:
                blinkChain(context);
                break;
            case 11:
                massRecall(context);
                break;
            case 12:
                rescueBeacon(context);
                break;
            case 13:
                spatialCache(context);
                break;
            case 14:
                itemVacuum(context);
                break;
            case 15:
                cargoPortal(context);
                break;
            case 16:
                remoteHand(context);
                break;
            case 17:
                structureShift(context);
                break;
            case 18:
                fallGate(context);
                break;
            case 19:
                spatialAnchor(context);
                break;
            case 20:
                boundaryWard(context);
                break;
            case 21:
                mobCorral(context);
                break;
            case 22:
                coordinateProbe(context);
                break;
            case 23:
                voidDisposal(context);
                break;
            case 24:
                antiGravity(context);
                break;
            default:
                return false;
        }

        return true;
    }

    public static void tick(AbilityContext context, int power) {
        if (power == 10) {
            CompoundTag root = AbilityState.data(context.player());
            if (root.getBoolean("SpaceBlinkActive")) {
                int nextTick = root.getInt("SpaceBlinkNextTick");
                if (context.player().getTicksUsingItem() >= nextTick) {
                    int steps = root.getInt("SpaceBlinkSteps");
                    if (steps >= 3) {
                        root.putBoolean("SpaceBlinkActive", false);
                    } else {
                        Vec3 start = context.player().position();
                        Vec3 desired = start.add(context.player().getLookAngle().normalize().scale(6.0));
                        Optional<Vec3> safe = findSafeArrival(context.level(), BlockPos.containing(desired), context.player(), 2);
                        if (safe.isEmpty()) {
                            root.putBoolean("SpaceBlinkActive", false);
                            AbilitySupport.actionbar(context.player(), "Blink chain stopped before obstructed space");
                        } else {
                            Vec3 end = safe.get();
                            context.player().teleportTo(end.x, end.y, end.z);
                            context.player().resetFallDistance();
                            AbilityFx.beam(context.level(), start.add(0.0, 0.9, 0.0), end.add(0.0, 0.9, 0.0), 0, 1, 0.55F, 1.15F, 12, seed(context, 10) + steps);
                            root.putInt("SpaceBlinkSteps", steps + 1);
                            root.putInt("SpaceBlinkNextTick", nextTick + 5);
                        }
                    }
                }
            }
        }
    }

    public static void release(ServerPlayer player, int stone, int power) {
        if (stone == 0 && power == 10) {
            AbilityState.data(player).putBoolean("SpaceBlinkActive", false);
        }
    }

    static void tickPersistent(ServerPlayer owner) {
        if (GauntletStones.hasCarriedStone(owner, 0)) {
            CompoundTag root = AbilityState.data(owner);
            long now = owner.serverLevel().getGameTime();
            expirePosition(root, "SpaceAnchor", now);
            Optional<AbilityState.SavedPosition> boundary = activePosition(owner, root, "SpaceBoundary", now);
            if (boundary.isPresent() && owner.tickCount % 5 == 0) {
                tickBoundary(owner, boundary.get().pos());
            } else if (boundary.isEmpty()) {
                BOUNDARY_MEMBERS.remove(owner.getUUID());
            }

            Optional<AbilityState.SavedPosition> corral = activePosition(owner, root, "SpaceCorral", now);
            if (corral.isPresent() && owner.tickCount % 5 == 0) {
                tickCorral(owner, corral.get().pos());
            }
        }
    }

    static boolean blocksTeleport(Entity entity, Vec3 previous, Vec3 target) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return false;
        } else {
            for (ServerPlayer owner : level.players()) {
                if (GauntletStones.hasCarriedStone(owner, 0) && owner != entity) {
                    CompoundTag root = AbilityState.data(owner);
                    Optional<AbilityState.SavedPosition> anchor = activePosition(owner, root, "SpaceAnchor", level.getGameTime());
                    if (!anchor.isEmpty()) {
                        Vec3 center = Vec3.atCenterOf(anchor.get().pos());
                        if (center.distanceToSqr(previous) <= 64.0 || center.distanceToSqr(target) <= 64.0) {
                            return true;
                        }
                    }
                }
            }

            return false;
        }
    }

    static void clearRuntime(ServerPlayer player) {
        BOUNDARY_MEMBERS.remove(player.getUUID());
        AbilityState.data(player).putBoolean("SpaceBlinkActive", false);
    }

    private static void waypointAtlas(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        ListTag waypoints = root.getList("SpaceWaypoints", 10);
        int active = Mth.clamp(root.getInt("SpaceWaypointActive"), 0, 7);
        if (!context.sneaking()) {
            if (context.blockUse()) {
                if (active < waypoints.size() && !waypoints.getCompound(active).isEmpty()) {
                    CompoundTag waypoint = waypoints.getCompound(active);
                    Optional<AbilityState.SavedPosition> saved = AbilityState.getPosition(waypoint, "Waypoint");
                    if (saved.isEmpty()) {
                        AbilitySupport.actionbar(player, "The active waypoint is invalid");
                    } else {
                        ResourceKey<Level> destinationKey = ResourceKey.create(Registries.DIMENSION, saved.get().dimension());
                        ServerLevel destination = player.getServer().getLevel(destinationKey);
                        if (destination != null && destination.hasChunkAt(saved.get().pos())) {
                            Optional<Vec3> safe = findSafeArrival(destination, saved.get().pos(), player, 3);
                            if (safe.isEmpty()) {
                                AbilitySupport.actionbar(player, "No safe arrival space exists near that waypoint");
                            } else if (begin(player, 9, 100, 2, 0.5F)) {
                                Vec3 from = player.position();
                                Vec3 to = safe.get();
                                AbilityFx.burst(context.level(), from.add(0.0, 0.8, 0.0), 0, 1, 2.2F, 1.2F, 22, seed(context, 9));
                                player.teleportTo(destination, to.x, to.y, to.z, player.getYRot(), player.getXRot());
                                AbilityFx.burst(destination, to.add(0.0, 0.8, 0.0), 0, 1, 2.2F, 1.2F, 22, seed(context, 9) + 1L);
                            }
                        } else {
                            AbilitySupport.actionbar(player, "That waypoint is not currently loaded");
                        }
                    }
                } else {
                    AbilitySupport.actionbar(player, "Sneak + Use first to save this waypoint slot");
                }
            } else if (waypoints.isEmpty()) {
                AbilitySupport.actionbar(player, "Sneak + Use to save Waypoint 1");
                AbilityFx.ring(context.level(), player.position(), 0, 9, 1.8F, 0.65F, 18, seed(context, 9));
            } else {
                int next = nextWaypoint(waypoints, active);
                root.putInt("SpaceWaypointActive", next);
                CompoundTag selected = waypoints.getCompound(next);
                String name = selected.getString("Name");
                AbilityState.getPosition(selected, "Waypoint")
                    .ifPresentOrElse(
                        position -> AbilitySupport.message(player, name + " — " + position.dimension() + " " + format(position.pos())),
                        () -> AbilitySupport.actionbar(player, "Waypoint " + (next + 1) + " is empty")
                    );
                AbilityFx.ring(context.level(), player.position(), 0, 9, 1.8F, 0.75F, 18, seed(context, 9));
            }
        } else {
            int saveSlot = context.blockUse() ? active : firstEmptyWaypoint(waypoints, active);
            if (saveSlot < 0) {
                AbilitySupport.actionbar(player, "All eight waypoint slots are full; Sneak + Use on a block to overwrite the active slot");
            } else if (begin(player, 9, 10, 1, 0.25F)) {
                while (waypoints.size() <= saveSlot) {
                    waypoints.add(new CompoundTag());
                }

                CompoundTag waypoint = new CompoundTag();
                AbilityState.putPosition(waypoint, "Waypoint", context.level(), player.blockPosition());
                ItemStack label = player.getOffhandItem();
                String name = label.has(DataComponents.CUSTOM_NAME) ? label.getHoverName().getString() : "Waypoint " + (saveSlot + 1);
                waypoint.putString("Name", name);
                waypoints.set(saveSlot, waypoint);
                root.put("SpaceWaypoints", waypoints);
                root.putInt("SpaceWaypointActive", saveSlot);
                AbilityFx.marker(context.level(), player.position(), 0, 1, 1.6F, 0.9F, 24, seed(context, 9));
                AbilitySupport.message(player, "Saved " + name + " in slot " + (saveSlot + 1) + " at " + format(player.blockPosition()));
            }
        }
    }

    private static void blinkChain(AbilityContext context) {
        if (!context.blockUse()) {
            ServerPlayer player = context.player();
            if (begin(player, 10, 80, 2, 0.5F)) {
                CompoundTag root = AbilityState.data(player);
                root.putBoolean("SpaceBlinkActive", true);
                root.putInt("SpaceBlinkSteps", 0);
                root.putInt("SpaceBlinkNextTick", 1);
                AbilityFx.attached(player, 0, 1, 1.2F, 1.0F, 20, seed(context, 10));
            }
        }
    }

    private static void massRecall(AbilityContext context) {
        if (!context.blockUse()) {
            ServerPlayer player = context.player();
            List<ServerPlayer> consenting = context.level()
                .players()
                .stream()
                .filter(other -> other != player && other.isAlive() && other.distanceToSqr(player) <= 576.0)
                .filter(other -> AbilitySupport.allied(player, other) && other.isShiftKeyDown())
                .limit(6L)
                .toList();
            if (consenting.isEmpty()) {
                AbilitySupport.actionbar(player, "No crouching allied teammates consented within 24 blocks");
            } else if (begin(player, 11, 400, 4, 1.0F)) {
                int recalled = 0;

                for (int index = 0; index < consenting.size(); index++) {
                    ServerPlayer teammate = consenting.get(index);
                    BlockPos near = player.blockPosition().offset(index % 3 - 1, 0, 2 + index / 3);
                    Optional<Vec3> safe = findSafeArrival(context.level(), near, teammate, 2);
                    if (!safe.isEmpty()) {
                        Vec3 from = teammate.position();
                        Vec3 to = safe.get();
                        AbilityFx.beam(context.level(), from.add(0.0, 1.0, 0.0), to.add(0.0, 1.0, 0.0), 0, 1, 0.45F, 1.0F, 24, seed(context, 11) + index);
                        teammate.teleportTo(context.level(), to.x, to.y, to.z, teammate.getYRot(), teammate.getXRot());
                        recalled++;
                    }
                }

                AbilityFx.area(context.level(), player.position(), 0, 1, 5.0F, 1.15F, 32, seed(context, 11));
                AbilitySupport.actionbar(player, "Recalled " + recalled + " consenting teammate" + (recalled == 1 ? "" : "s"));
            }
        }
    }

    private static void rescueBeacon(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        if (context.sneaking()) {
            Optional<LivingEntity> target = AbilitySupport.targetLiving(
                player, 32.0, candidate -> candidate instanceof ServerPlayer other && AbilitySupport.allied(player, other) && other.isShiftKeyDown()
            );
            if (target.isEmpty()) {
                AbilitySupport.actionbar(player, "Aim at a crouching allied player to record consent");
            } else {
                ServerPlayer teammate = (ServerPlayer)target.get();
                root.putUUID("SpaceRescueTarget", teammate.getUUID());
                AbilityState.data(teammate).putUUID("SpaceRescueOwner", player.getUUID());
                AbilityFx.tether(player, teammate, 0, 9, 0.35F, 0.9F, 36, seed(context, 12));
                AbilitySupport.message(player, "Rescue beacon bound to " + teammate.getGameProfile().getName());
            }
        } else if (!root.hasUUID("SpaceRescueTarget")) {
            AbilitySupport.actionbar(player, "Sneak + Use on a crouching ally to bind a rescue beacon");
        } else {
            ServerPlayer teammate = player.getServer().getPlayerList().getPlayer(root.getUUID("SpaceRescueTarget"));
            if (teammate != null
                && teammate.isAlive()
                && AbilitySupport.allied(player, teammate)
                && AbilityState.data(teammate).hasUUID("SpaceRescueOwner")
                && AbilityState.data(teammate).getUUID("SpaceRescueOwner").equals(player.getUUID())) {
                Optional<Vec3> safe = findSafeArrival(context.level(), player.blockPosition().relative(player.getDirection().getOpposite(), 2), teammate, 3);
                if (safe.isEmpty()) {
                    AbilitySupport.actionbar(player, "No safe rescue arrival exists nearby");
                } else if (begin(player, 12, 600, 4, 1.0F)) {
                    Vec3 from = teammate.position();
                    Vec3 to = safe.get();
                    AbilityFx.beam(teammate.serverLevel(), from.add(0.0, 1.0, 0.0), from.add(0.0, 8.0, 0.0), 0, 1, 0.7F, 1.25F, 28, seed(context, 12));
                    teammate.teleportTo(context.level(), to.x, to.y, to.z, teammate.getYRot(), teammate.getXRot());
                    teammate.resetFallDistance();
                    AbilityFx.burst(context.level(), to.add(0.0, 0.8, 0.0), 0, 12, 2.8F, 1.2F, 30, seed(context, 12) + 1L);
                }
            } else {
                AbilitySupport.actionbar(player, "The bound teammate is unavailable or revoked consent");
            }
        }
    }

    private static void spatialCache(AbilityContext context) {
        ServerPlayer player = context.player();
        CompoundTag root = AbilityState.data(player);
        NonNullList<ItemStack> cache = NonNullList.withSize(9, ItemStack.EMPTY);
        if (root.contains("SpaceCache", 10)) {
            ContainerHelper.loadAllItems(root.getCompound("SpaceCache"), cache, player.registryAccess());
        }

        if (context.sneaking()) {
            ItemStack held = player.getOffhandItem();
            if (held.isEmpty()) {
                AbilitySupport.actionbar(player, "Place the stack to cache in your off hand");
            } else {
                int empty = -1;

                for (int slot = 0; slot < cache.size(); slot++) {
                    if (cache.get(slot).isEmpty()) {
                        empty = slot;
                        break;
                    }
                }

                if (empty < 0) {
                    AbilitySupport.actionbar(player, "Spatial cache is full (9/9)");
                } else if (begin(player, 13, 10, 0, 0.0F)) {
                    cache.set(empty, held.copy());
                    player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                    saveCache(root, cache, player);
                    AbilityFx.burst(context.level(), player.getEyePosition().add(player.getLookAngle()), 0, 10, 1.2F, 0.8F, 20, seed(context, 13));
                    AbilitySupport.actionbar(player, "Cached stack in slot " + (empty + 1));
                }
            }
        } else {
            int occupied = -1;

            for (int slot = cache.size() - 1; slot >= 0; slot--) {
                if (!cache.get(slot).isEmpty()) {
                    occupied = slot;
                    break;
                }
            }

            if (occupied < 0) {
                AbilitySupport.actionbar(player, "Spatial cache is empty");
            } else if (begin(player, 13, 10, 0, 0.0F)) {
                ItemStack withdrawn = cache.get(occupied);
                cache.set(occupied, ItemStack.EMPTY);
                AbilitySupport.addToInventoryOrDrop(player, withdrawn);
                saveCache(root, cache, player);
                AbilityFx.burst(context.level(), player.getEyePosition().add(player.getLookAngle()), 0, 12, 1.2F, 0.85F, 20, seed(context, 13));
                AbilitySupport.actionbar(player, "Withdrew cached stack from slot " + (occupied + 1));
            }
        }
    }

    private static void itemVacuum(AbilityContext context) {
        ServerPlayer player = context.player();
        List<ItemEntity> items = context.level()
            .getEntitiesOfClass(
                ItemEntity.class,
                player.getBoundingBox().inflate(12.0),
                itemx -> itemx.isAlive() && !itemx.hasPickUpDelay() && (itemx.getOwner() == null || itemx.getOwner() == player)
            );
        if (items.isEmpty()) {
            AbilitySupport.actionbar(player, "No eligible dropped items nearby");
        } else if (begin(player, 14, 60, 1, 0.25F)) {
            int moved = 0;
            int stacks = 0;

            for (ItemEntity item : items.stream().limit(64L).toList()) {
                ItemStack stack = item.getItem();
                int before = stack.getCount();
                player.getInventory().add(stack);
                int inserted = before - stack.getCount();
                if (inserted > 0) {
                    moved += inserted;
                    stacks++;
                    AbilityFx.trail(item, 0, 1, 0.35F, 0.7F, 14, seed(context, 14) + stacks);
                    if (stack.isEmpty()) {
                        item.discard();
                    } else {
                        item.setItem(stack);
                    }
                }
            }

            AbilityFx.area(context.level(), player.position(), 0, 1, 12.0F, 0.8F, 24, seed(context, 14));
            AbilitySupport.actionbar(player, "Vacuumed " + moved + " item" + (moved == 1 ? "" : "s"));
        }
    }

    private static void cargoPortal(AbilityContext context) {
        if (context.blockUse() && context.clickedPos() != null) {
            ServerPlayer player = context.player();
            BlockPos targetPos = context.clickedPos();
            if (!AbilitySupport.canEdit(player, targetPos, context.face())) {
                AbilitySupport.actionbar(player, "You cannot link that container");
            } else {
                BlockEntity targetEntity = context.level().getBlockEntity(targetPos);
                if (!(targetEntity instanceof Container destination)) {
                    AbilitySupport.actionbar(player, "That block is not a supported container");
                } else if (targetEntity instanceof BaseContainerBlockEntity locked && !locked.canOpen(player)) {
                    AbilitySupport.actionbar(player, "That container is locked to you");
                } else {
                    CompoundTag root = AbilityState.data(player);
                    if (context.sneaking()) {
                        AbilityState.putPosition(root, "SpaceCargoSource", context.level(), targetPos);
                        AbilityFx.marker(context.level(), Vec3.atCenterOf(targetPos), 0, 9, 1.5F, 0.9F, 32, seed(context, 15));
                        AbilitySupport.message(player, "Cargo source linked at " + format(targetPos));
                    } else {
                        Optional<AbilityState.SavedPosition> sourceSaved = AbilityState.getPosition(root, "SpaceCargoSource");
                        if (!sourceSaved.isEmpty() && sourceSaved.get().is(context.level().dimension())) {
                            BlockPos sourcePos = sourceSaved.get().pos();
                            if (!sourcePos.equals(targetPos) && AbilitySupport.canEdit(player, sourcePos, Direction.UP)) {
                                BlockEntity sourceEntity = context.level().getBlockEntity(sourcePos);
                                if (!(sourceEntity instanceof Container source)) {
                                    AbilitySupport.actionbar(player, "The linked source is unavailable");
                                } else if (!player.mayUseItemAt(sourcePos, Direction.UP, player.getMainHandItem())
                                    || sourceEntity instanceof BaseContainerBlockEntity locked && !locked.canOpen(player)) {
                                    AbilitySupport.actionbar(player, "The linked source is locked or no longer accessible");
                                } else if (!hasTransferCapacity(source, destination)) {
                                    AbilitySupport.actionbar(player, "No source stack fits in the destination");
                                } else if (begin(player, 15, 40, 1, 0.25F)) {
                                    int moved = transferOneStack(source, destination);
                                    if (moved > 0) {
                                        source.setChanged();
                                        destination.setChanged();
                                        AbilityFx.beam(
                                            context.level(), Vec3.atCenterOf(sourcePos), Vec3.atCenterOf(targetPos), 0, 1, 0.55F, 1.0F, 32, seed(context, 15)
                                        );
                                        AbilitySupport.actionbar(player, "Transferred " + moved + " cargo item" + (moved == 1 ? "" : "s"));
                                    }
                                }
                            } else {
                                AbilitySupport.actionbar(player, "Cargo source is invalid or no longer permitted");
                            }
                        } else {
                            AbilitySupport.actionbar(player, "Sneak + Use on a source container in this dimension first");
                        }
                    }
                }
            }
        } else {
            AbilitySupport.actionbar(context.player(), "Use on a loaded container; sneak to bind the source");
        }
    }

    private static void remoteHand(AbilityContext context) {
        ServerPlayer player = context.player();
        BlockHitResult hit = AbilitySupport.rayBlock(player, 24.0, Fluid.NONE);
        ItemStack offhand = player.getOffhandItem();
        if (hit.getType() != Type.BLOCK
            || !AbilitySupport.canEdit(player, hit.getBlockPos(), hit.getDirection())
            || !player.mayUseItemAt(hit.getBlockPos(), hit.getDirection(), offhand)) {
            AbilitySupport.actionbar(player, "No permitted block is visible within 24 blocks");
        } else if (begin(player, 16, 20, 1, 0.25F)) {
            InteractionResult result = player.gameMode.useItemOn(player, context.level(), offhand, InteractionHand.OFF_HAND, hit);
            if (result == InteractionResult.PASS) {
                AbilitySupport.actionbar(player, "The remote interaction had no effect");
            } else {
                AbilityFx.beam(context.level(), player.getEyePosition().add(player.getLookAngle()), hit.getLocation(), 0, 9, 0.3F, 0.85F, 18, seed(context, 16));
            }
        }
    }

    private static void structureShift(AbilityContext context) {
        if (context.blockUse() && context.clickedPos() != null) {
            ServerPlayer player = context.player();
            BlockPos clicked = context.clickedPos();
            CompoundTag root = AbilityState.data(player);
            if (!AbilitySupport.canEdit(player, clicked, context.face())) {
                AbilitySupport.actionbar(player, "You cannot select that block");
            } else if (context.sneaking() || AbilityState.getPosition(root, "SpaceShiftA").isEmpty()) {
                AbilityState.putPosition(root, "SpaceShiftA", context.level(), clicked);
                AbilityState.removePosition(root, "SpaceShiftB");
                AbilityFx.marker(context.level(), Vec3.atCenterOf(clicked), 0, 9, 1.4F, 0.9F, 30, seed(context, 17));
                AbilitySupport.message(player, "Structure corner A set at " + format(clicked));
            } else if (AbilityState.getPosition(root, "SpaceShiftB").isEmpty()) {
                AbilityState.SavedPosition first = AbilityState.getPosition(root, "SpaceShiftA").orElseThrow();
                if (!first.is(context.level().dimension())) {
                    AbilityState.removePosition(root, "SpaceShiftA");
                    AbilitySupport.actionbar(player, "Corner A was in another dimension; selection cleared");
                } else if (volume(first.pos(), clicked) <= 343 && axisLength(first.pos(), clicked) <= 7) {
                    AbilityState.putPosition(root, "SpaceShiftB", context.level(), clicked);
                    AbilityFx.beam(context.level(), Vec3.atCenterOf(first.pos()), Vec3.atCenterOf(clicked), 0, 9, 0.35F, 0.8F, 34, seed(context, 17));
                    AbilitySupport.message(player, "Corner B set; Use a block face to shift the volume one block");
                } else {
                    AbilitySupport.actionbar(player, "Structure Shift is limited to a 7×7×7 volume");
                }
            } else {
                BlockPos first = AbilityState.getPosition(root, "SpaceShiftA").orElseThrow().pos();
                BlockPos second = AbilityState.getPosition(root, "SpaceShiftB").orElseThrow().pos();
                BlockPos delta = new BlockPos(context.face().getStepX(), context.face().getStepY(), context.face().getStepZ());
                List<BlockPos> sources = positions(first, second);
                Set<BlockPos> affected = new LinkedHashSet<>(sources);

                for (BlockPos source : sources) {
                    affected.add(source.offset(delta));
                }

                for (BlockPos pos : affected) {
                    BlockState state = context.level().getBlockState(pos);
                    if (!AbilitySupport.canEdit(player, pos, context.face())
                        || state.hasBlockEntity()
                        || state.is(BlockTags.WITHER_IMMUNE)
                        || state.getDestroySpeed(context.level(), pos) < 0.0F) {
                        AbilitySupport.actionbar(player, "Shift blocked by a protected, unbreakable, or data-bearing block at " + format(pos));
                        return;
                    }
                }

                long nonAir = sources.stream().filter(posx -> !context.level().getBlockState(posx).isAir()).count();
                if (beginWithExperience(player, 17, 200, 4 + (int)nonAir / 5)) {
                    AbilityHistory.capture(player, "SpaceStructureShiftUndo", affected);
                    Map<BlockPos, BlockState> snapshot = new HashMap<>();

                    for (BlockPos source : sources) {
                        snapshot.put(source.immutable(), context.level().getBlockState(source));
                    }

                    for (BlockPos source : sources) {
                        context.level().setBlock(source, Blocks.AIR.defaultBlockState(), 2);
                    }

                    for (Entry<BlockPos, BlockState> entry : snapshot.entrySet()) {
                        context.level().setBlock(entry.getKey().offset(delta), entry.getValue(), 3);
                    }

                    AbilityState.removePosition(root, "SpaceShiftA");
                    AbilityState.removePosition(root, "SpaceShiftB");
                    Vec3 center = Vec3.atCenterOf(first).add(Vec3.atCenterOf(second)).scale(0.5);
                    Vec3 shiftedCenter = center.add(delta.getX(), delta.getY(), delta.getZ());
                    float effectRadius = Math.max(3.0F, axisLength(first, second) * 1.15F);
                    AbilityFx.area(context.level(), center, 0, 1, effectRadius, 1.65F, 58, seed(context, 17));
                    AbilityFx.beam(context.level(), center, shiftedCenter, 0, 9, 0.85F, 1.5F, 42, seed(context, 17) + 1L);
                    AbilityFx.burst(context.level(), shiftedCenter, 0, 1, effectRadius * 0.75F, 1.75F, 46, seed(context, 17) + 2L);
                    AbilitySupport.actionbar(player, "Shifted " + nonAir + " structure blocks " + context.face().getName());
                }
            }
        } else {
            AbilitySupport.actionbar(context.player(), "Use on blocks to mark both corners and a shift direction");
        }
    }

    private static void fallGate(AbilityContext context) {
        ServerPlayer player = context.player();
        Optional<LivingEntity> aimed = AbilitySupport.targetLiving(
            player, 48.0, candidate -> candidate instanceof ServerPlayer fallingx && fallingx.fallDistance > 3.0F && AbilitySupport.allied(player, fallingx)
        );
        ServerPlayer falling;
        if (aimed.isPresent()) {
            falling = (ServerPlayer)aimed.get();
            if (falling != player && !falling.isShiftKeyDown()) {
                AbilitySupport.actionbar(player, "The falling teammate must crouch to consent");
                return;
            }
        } else {
            if (!(player.fallDistance > 3.0F)) {
                AbilitySupport.actionbar(player, "Aim at a falling ally, or use while falling yourself");
                return;
            }

            falling = player;
        }

        BlockHitResult exitHit = AbilitySupport.rayBlock(player, 18.0, Fluid.NONE);
        BlockPos near = exitHit.getType() == Type.BLOCK ? exitHit.getBlockPos().above() : player.blockPosition();
        Optional<Vec3> exit = findSafeArrival(context.level(), near, falling, 3);
        if (exit.isEmpty()) {
            AbilitySupport.actionbar(player, "No safe Fall Gate exit is visible");
        } else if (begin(player, 18, 160, 2, 0.5F)) {
            Vec3 entry = falling.position();
            Vec3 destination = exit.get();
            AbilityFx.ring(falling.serverLevel(), entry, 0, 1, 2.1F, 1.2F, 26, seed(context, 18));
            falling.teleportTo(context.level(), destination.x, destination.y, destination.z, falling.getYRot(), falling.getXRot());
            Vec3 launch = player.getLookAngle().normalize().scale(0.65).add(0.0, 0.3, 0.0);
            falling.setDeltaMovement(launch);
            falling.hurtMarked = true;
            falling.resetFallDistance();
            AbilityFx.ring(context.level(), destination, 0, 1, 2.1F, 1.2F, 26, seed(context, 18) + 1L);
        }
    }

    private static void spatialAnchor(AbilityContext context) {
        if (context.blockUse() && context.clickedPos() != null) {
            ServerPlayer player = context.player();
            CompoundTag root = AbilityState.data(player);
            if (context.sneaking() && AbilityState.getPosition(root, "SpaceAnchor").isPresent()) {
                AbilityState.removePosition(root, "SpaceAnchor");
                root.remove("SpaceAnchorUntil");
                AbilityFx.burst(context.level(), Vec3.atCenterOf(context.clickedPos()), 0, 10, 4.0F, 0.9F, 24, seed(context, 19));
                AbilitySupport.actionbar(player, "Spatial anchor dismissed");
            } else if (AbilitySupport.canEdit(player, context.clickedPos(), context.face()) && begin(player, 19, 400, 3, 0.75F)) {
                AbilityState.putPosition(root, "SpaceAnchor", context.level(), context.clickedPos());
                root.putLong("SpaceAnchorUntil", context.level().getGameTime() + 600L);
                AbilityFx.area(context.level(), Vec3.atCenterOf(context.clickedPos()), 0, 11, 8.0F, 1.15F, 600, seed(context, 19));
                AbilitySupport.message(player, "Spatial anchor rejects foreign teleports for 30 seconds");
            }
        } else {
            AbilitySupport.actionbar(context.player(), "Use on a block to center the spatial anchor");
        }
    }

    private static void boundaryWard(AbilityContext context) {
        if (context.blockUse() && context.clickedPos() != null) {
            ServerPlayer player = context.player();
            if (AbilitySupport.canEdit(player, context.clickedPos(), context.face()) && begin(player, 20, 200, 2, 0.5F)) {
                CompoundTag root = AbilityState.data(player);
                AbilityState.putPosition(root, "SpaceBoundary", context.level(), context.clickedPos());
                root.putLong("SpaceBoundaryUntil", context.level().getGameTime() + 1200L);
                BOUNDARY_MEMBERS.remove(player.getUUID());
                AbilityFx.area(context.level(), Vec3.atCenterOf(context.clickedPos()), 0, 9, 12.0F, 0.85F, 1200, seed(context, 20));
                AbilitySupport.message(player, "Boundary ward armed for 60 seconds");
            }
        } else {
            AbilitySupport.actionbar(context.player(), "Use on a block to center the boundary ward");
        }
    }

    private static void mobCorral(AbilityContext context) {
        if (context.blockUse() && context.clickedPos() != null) {
            ServerPlayer player = context.player();
            if (AbilitySupport.canEdit(player, context.clickedPos(), context.face()) && begin(player, 21, 300, 3, 0.75F)) {
                CompoundTag root = AbilityState.data(player);
                AbilityState.putPosition(root, "SpaceCorral", context.level(), context.clickedPos());
                root.putLong("SpaceCorralUntil", context.level().getGameTime() + 900L);
                AbilityFx.area(context.level(), Vec3.atCenterOf(context.clickedPos()), 0, 1, 10.0F, 0.9F, 900, seed(context, 21));
                AbilitySupport.message(player, "Mob corral folded for 45 seconds");
            }
        } else {
            AbilitySupport.actionbar(context.player(), "Use on a block to center the mob corral");
        }
    }

    private static void coordinateProbe(AbilityContext context) {
        ServerPlayer player = context.player();
        BlockPos pos;
        if (context.blockUse() && context.clickedPos() != null) {
            pos = context.clickedPos().relative(context.face());
        } else {
            BlockHitResult hit = AbilitySupport.rayBlock(player, 64.0, Fluid.ANY);
            pos = hit.getType() == Type.BLOCK ? hit.getBlockPos().relative(hit.getDirection()) : BlockPos.containing(hit.getLocation());
        }

        if (!context.level().hasChunkAt(pos)) {
            AbilitySupport.actionbar(player, "Probe refused to load the remote chunk");
        } else if (begin(player, 22, 20, 0, 0.0F)) {
            BlockState state = context.level().getBlockState(pos);
            boolean safe = findSafeArrival(context.level(), pos, player, 0).isPresent();
            int light = context.level().getMaxLocalRawBrightness(pos);
            String block = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
            String fluid = context.level().getFluidState(pos).isEmpty()
                ? "dry"
                : BuiltInRegistries.FLUID.getKey(context.level().getFluidState(pos).getType()).toString();
            AbilitySupport.message(
                player,
                context.level().dimension().location()
                    + " "
                    + format(pos)
                    + " | "
                    + block
                    + " | light "
                    + light
                    + " | "
                    + fluid
                    + " | "
                    + (safe ? "safe arrival" : "unsafe arrival")
            );
            AbilityFx.marker(context.level(), Vec3.atCenterOf(pos), 0, safe ? 15 : 13, 1.8F, 0.95F, 80, seed(context, 22));
        }
    }

    private static void voidDisposal(AbilityContext context) {
        ServerPlayer player = context.player();
        ItemStack offered = player.getOffhandItem();
        if (offered.isEmpty()) {
            AbilitySupport.actionbar(player, "Place the stack to erase in your off hand");
        } else {
            CompoundTag root = AbilityState.data(player);
            long now = context.level().getGameTime();
            ItemStack pending = root.contains("SpaceVoidPending", 10)
                ? ItemStack.parseOptional(player.registryAccess(), root.getCompound("SpaceVoidPending"))
                : ItemStack.EMPTY;
            boolean confirmed = root.getLong("SpaceVoidConfirmUntil") >= now
                && ItemStack.isSameItemSameComponents(pending, offered)
                && pending.getCount() == offered.getCount();
            if (!confirmed) {
                root.put("SpaceVoidPending", (CompoundTag)offered.saveOptional(player.registryAccess()));
                root.putLong("SpaceVoidConfirmUntil", now + 100L);
                Vec3 warning = player.getEyePosition().add(player.getLookAngle().scale(1.5));
                AbilityFx.ring(context.level(), warning, 0, 14, 3.0F, 1.35F, 100, seed(context, 23));
                AbilityFx.area(context.level(), warning, 0, 13, 4.5F, 0.85F, 100, seed(context, 23) + 1L);
                AbilityFx.attached(player, 0, 14, 1.8F, 1.0F, 100, seed(context, 23) + 2L);
                AbilitySupport.message(
                    player,
                    "Void Disposal armed for "
                        + offered.getCount()
                        + "× "
                        + offered.getHoverName().getString()
                        + "; Use again within 5 seconds to erase permanently"
                );
            } else if (begin(player, 23, 40, 0, 0.0F)) {
                int count = offered.getCount();
                String name = offered.getHoverName().getString();
                player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                root.remove("SpaceVoidPending");
                root.remove("SpaceVoidConfirmUntil");
                Vec3 collapse = player.getEyePosition().add(player.getLookAngle().scale(1.5));
                AbilityFx.beam(context.level(), player.getEyePosition(), collapse, 0, 10, 1.1F, 1.8F, 38, seed(context, 23));
                AbilityFx.ring(context.level(), collapse, 0, 14, 5.5F, 2.0F, 54, seed(context, 23) + 1L);
                AbilityFx.burst(context.level(), collapse, 0, 14, 6.5F, 2.25F, 64, seed(context, 23) + 2L);
                AbilitySupport.message(player, "Permanently erased " + count + "× " + name);
            }
        }
    }

    private static void antiGravity(AbilityContext context) {
        ServerPlayer player = context.player();
        boolean active = StoneFlightController.toggleAntiGravity(player);
        Vec3 center = player.position().add(0.0, player.getBbHeight() * 0.5, 0.0);
        if (!active) {
            AbilitySupport.actionbar(player, "Anti-Gravity disabled");
            AbilityFx.ring(context.level(), center, 0, 10, 3.2F, 0.8F, 28, seed(context, 24));
        } else {
            if (StoneFlightController.creativeFlightActive(player)) {
                AbilitySupport.actionbar(player, "Anti-Gravity armed • suspended by Creative Flight");
            } else {
                AbilitySupport.actionbar(player, "Anti-Gravity enabled • look to steer altitude • sneak to descend");
            }

            AbilityFx.ring(context.level(), center, 0, 1, 4.8F, 1.3F, 52, seed(context, 24));
            AbilityFx.attached(player, 0, 9, 2.0F, 1.05F, 52, seed(context, 24) + 1L);
        }
    }

    private static void tickBoundary(ServerPlayer owner, BlockPos centerPos) {
        ServerLevel level = owner.serverLevel();
        Vec3 center = Vec3.atCenterOf(centerPos);
        Set<UUID> current = new HashSet<>();

        for (LivingEntity entity : level.getEntitiesOfClass(
                LivingEntity.class, new AABB(center, center).inflate(12.0), entityx -> entityx != owner && entityx.isAlive()
            )
            .stream()
            .limit(48L)
            .toList()) {
            current.add(entity.getUUID());
        }

        Set<UUID> previous = BOUNDARY_MEMBERS.put(owner.getUUID(), current);
        if (previous != null) {
            int entered = 0;
            int exited = 0;

            for (UUID id : current) {
                if (!previous.contains(id)) {
                    entered++;
                }
            }

            for (UUID id : previous) {
                if (!current.contains(id)) {
                    exited++;
                }
            }

            if (entered > 0 || exited > 0) {
                AbilitySupport.actionbar(owner, "Boundary ward: " + entered + " entered, " + exited + " exited");
            }
        }
    }

    private static void tickCorral(ServerPlayer owner, BlockPos centerPos) {
        ServerLevel level = owner.serverLevel();
        Vec3 center = Vec3.atCenterOf(centerPos);

        for (Animal animal : level.getEntitiesOfClass(Animal.class, new AABB(center, center).inflate(14.0), LivingEntity::isAlive)) {
            Vec3 offset = center.subtract(animal.position());
            if (!(offset.horizontalDistanceSqr() <= 100.0)) {
                Vec3 pull = new Vec3(offset.x, 0.0, offset.z).normalize().scale(0.28);
                animal.setDeltaMovement(animal.getDeltaMovement().scale(0.45).add(pull.x, 0.08, pull.z));
                animal.hurtMarked = true;
            }
        }

        if (owner.tickCount % 40 == 0) {
            AbilityFx.area(level, center, 0, 1, 10.0F, 0.55F, 45, owner.getUUID().getLeastSignificantBits() ^ level.getGameTime());
        }
    }

    private static Optional<AbilityState.SavedPosition> activePosition(ServerPlayer owner, CompoundTag root, String key, long now) {
        if (root.getLong(key + "Until") < now) {
            AbilityState.removePosition(root, key);
            root.remove(key + "Until");
            return Optional.empty();
        } else {
            Optional<AbilityState.SavedPosition> saved = AbilityState.getPosition(root, key);
            return saved.filter(position -> position.is(owner.serverLevel().dimension()));
        }
    }

    private static void expirePosition(CompoundTag root, String key, long now) {
        if (root.contains(key + "Until", 4) && root.getLong(key + "Until") < now) {
            AbilityState.removePosition(root, key);
            root.remove(key + "Until");
        }
    }

    private static int nextWaypoint(ListTag waypoints, int active) {
        for (int offset = 1; offset <= 8; offset++) {
            int index = (active + offset) % 8;
            if (index < waypoints.size() && !waypoints.getCompound(index).isEmpty()) {
                return index;
            }
        }

        return active;
    }

    private static int firstEmptyWaypoint(ListTag waypoints, int active) {
        for (int offset = 0; offset < 8; offset++) {
            int index = (active + offset) % 8;
            if (index >= waypoints.size() || waypoints.getCompound(index).isEmpty()) {
                return index;
            }
        }

        return -1;
    }

    private static void saveCache(CompoundTag root, NonNullList<ItemStack> cache, ServerPlayer player) {
        CompoundTag saved = new CompoundTag();
        ContainerHelper.saveAllItems(saved, cache, true, player.registryAccess());
        root.put("SpaceCache", saved);
    }

    private static int transferOneStack(Container source, Container destination) {
        for (int sourceSlot = 0; sourceSlot < source.getContainerSize(); sourceSlot++) {
            ItemStack sourceStack = source.getItem(sourceSlot);
            if (!sourceStack.isEmpty()) {
                int remaining = sourceStack.getCount();
                int moved = 0;

                for (int destinationSlot = 0; destinationSlot < destination.getContainerSize() && remaining > 0; destinationSlot++) {
                    if (destination.canPlaceItem(destinationSlot, sourceStack)) {
                        ItemStack existing = destination.getItem(destinationSlot);
                        if (existing.isEmpty()) {
                            int amount = Math.min(remaining, Math.min(sourceStack.getMaxStackSize(), destination.getMaxStackSize(sourceStack)));
                            ItemStack inserted = sourceStack.copy();
                            inserted.setCount(amount);
                            destination.setItem(destinationSlot, inserted);
                            remaining -= amount;
                            moved += amount;
                        } else if (ItemStack.isSameItemSameComponents(existing, sourceStack)) {
                            int capacity = Math.min(existing.getMaxStackSize(), destination.getMaxStackSize(existing)) - existing.getCount();
                            int amount = Math.min(remaining, Math.max(0, capacity));
                            if (amount > 0) {
                                existing.grow(amount);
                                remaining -= amount;
                                moved += amount;
                            }
                        }
                    }
                }

                if (moved > 0) {
                    source.removeItem(sourceSlot, moved);
                    return moved;
                }
            }
        }

        return 0;
    }

    private static boolean hasTransferCapacity(Container source, Container destination) {
        for (int sourceSlot = 0; sourceSlot < source.getContainerSize(); sourceSlot++) {
            ItemStack sourceStack = source.getItem(sourceSlot);
            if (!sourceStack.isEmpty()) {
                for (int destinationSlot = 0; destinationSlot < destination.getContainerSize(); destinationSlot++) {
                    if (destination.canPlaceItem(destinationSlot, sourceStack)) {
                        ItemStack existing = destination.getItem(destinationSlot);
                        if (existing.isEmpty()
                            || ItemStack.isSameItemSameComponents(existing, sourceStack)
                                && existing.getCount() < Math.min(existing.getMaxStackSize(), destination.getMaxStackSize(existing))) {
                            return true;
                        }
                    }
                }
            }
        }

        return false;
    }

    private static Optional<Vec3> findSafeArrival(ServerLevel level, BlockPos near, Entity entity, int radius) {
        if (!level.hasChunkAt(near)) {
            return Optional.empty();
        }

        for (int vertical = -2; vertical <= 3; vertical++) {
            for (int ring = 0; ring <= radius; ring++) {
                for (int dx = -ring; dx <= ring; dx++) {
                    for (int dz = -ring; dz <= ring; dz++) {
                        if (ring <= 0 || Math.abs(dx) == ring || Math.abs(dz) == ring) {
                            BlockPos feet = near.offset(dx, vertical, dz);
                            if (level.getWorldBorder().isWithinBounds(feet)
                                && level.hasChunkAt(feet)
                                && level.getFluidState(feet).isEmpty()
                                && level.getFluidState(feet.above()).isEmpty()
                                && level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) {
                                Vec3 destination = Vec3.atBottomCenterOf(feet);
                                AABB moved = entity.getBoundingBox().move(destination.subtract(entity.position()));
                                if (level.noCollision(entity, moved)) {
                                    return Optional.of(destination);
                                }
                            }
                        }
                    }
                }
            }
        }

        return Optional.empty();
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

    private static boolean begin(ServerPlayer player, int power, int cooldown, int food, float saturation) {
        if (!AbilityState.beginCooldown(player, 0, power, cooldown)) {
            return false;
        } else if (!AbilitySupport.spendFood(player, food, saturation)) {
            AbilityState.clearCooldown(player, 0, power);
            return false;
        } else {
            return true;
        }
    }

    private static boolean beginWithExperience(ServerPlayer player, int power, int cooldown, int experience) {
        if (!AbilityState.beginCooldown(player, 0, power, cooldown)) {
            return false;
        } else if (!AbilitySupport.spendExperience(player, experience)) {
            AbilityState.clearCooldown(player, 0, power);
            return false;
        } else {
            return true;
        }
    }

    private static long seed(AbilityContext context, int power) {
        return context.player().getUUID().getLeastSignificantBits() ^ context.level().getGameTime() * 31L ^ power * 2654435769L;
    }

    private static String format(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }
}
