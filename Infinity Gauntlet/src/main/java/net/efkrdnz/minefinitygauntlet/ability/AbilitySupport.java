package net.efkrdnz.minefinitygauntlet.ability;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class AbilitySupport {
    private AbilitySupport() {
    }

    public static void actionbar(ServerPlayer player, String message) {
        player.displayClientMessage(Component.literal(message), true);
    }

    public static void message(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.literal(message).withStyle(ChatFormatting.GRAY));
    }

    public static boolean spendFood(ServerPlayer player, int food, float saturation) {
        if (player.getAbilities().instabuild) {
            return true;
        } else if (player.getFoodData().getFoodLevel() < food) {
            actionbar(player, "Not enough hunger to channel this ability");
            return false;
        } else {
            player.getFoodData().setFoodLevel(player.getFoodData().getFoodLevel() - food);
            player.getFoodData().setSaturation(Math.max(0.0F, player.getFoodData().getSaturationLevel() - saturation));
            return true;
        }
    }

    public static boolean spendExperience(ServerPlayer player, int points) {
        if (player.getAbilities().instabuild) {
            return true;
        } else if (player.totalExperience < points) {
            actionbar(player, "Requires " + points + " experience points");
            return false;
        } else {
            player.giveExperiencePoints(-points);
            return true;
        }
    }

    public static BlockHitResult rayBlock(LivingEntity source, double range, Fluid fluidMode) {
        Vec3 start = source.getEyePosition();
        Vec3 end = start.add(source.getLookAngle().scale(range));
        return source.level().clip(new ClipContext(start, end, Block.OUTLINE, fluidMode, source));
    }

    public static Optional<LivingEntity> targetLiving(ServerPlayer source, double range) {
        return targetLiving(source, range, candidate -> true);
    }

    public static Optional<LivingEntity> targetLiving(ServerPlayer source, double range, Predicate<LivingEntity> filter) {
        Vec3 eye = source.getEyePosition();
        Vec3 look = source.getLookAngle().normalize();
        Vec3 end = eye.add(look.scale(range));
        BlockHitResult blockHit = source.level().clip(new ClipContext(eye, end, Block.COLLIDER, Fluid.NONE, source));
        double blockDistance = blockHit.getType() == Type.MISS ? range * range : eye.distanceToSqr(blockHit.getLocation());
        AABB search = source.getBoundingBox().expandTowards(look.scale(range)).inflate(2.0);
        return source.level()
            .getEntitiesOfClass(
                LivingEntity.class,
                search,
                candidate -> candidate != source && candidate.isAlive() && !candidate.isSpectator() && candidate.isPickable() && filter.test(candidate)
            )
            .stream()
            .map(candidate -> new AbilitySupport.Target(candidate, intersectDistance(eye, end, candidate.getBoundingBox().inflate(0.45))))
            .filter(target -> target.distance >= 0.0 && target.distance <= blockDistance)
            .min(Comparator.comparingDouble(AbilitySupport.Target::distance))
            .map(AbilitySupport.Target::entity);
    }

    private static double intersectDistance(Vec3 start, Vec3 end, AABB box) {
        return box.contains(start) ? 0.0 : box.clip(start, end).map(start::distanceToSqr).orElse(-1.0);
    }

    public static boolean canEdit(ServerPlayer player, BlockPos pos, Direction face) {
        ServerLevel level = player.serverLevel();
        return level.hasChunkAt(pos)
            && level.isInWorldBounds(pos)
            && level.mayInteract(player, pos)
            && player.mayUseItemAt(pos, face, player.getMainHandItem());
    }

    public static boolean safeForBulkEdit(ServerPlayer player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        return canEdit(player, pos, Direction.UP)
            && !state.isAir()
            && !state.is(BlockTags.WITHER_IMMUNE)
            && !state.hasBlockEntity()
            && state.getDestroySpeed(player.level(), pos) >= 0.0F;
    }

    public static boolean destroy(ServerPlayer player, BlockPos pos, boolean drops) {
        if (!safeForBulkEdit(player, pos)) {
            return false;
        } else {
            return drops ? player.gameMode.destroyBlock(pos) : player.serverLevel().removeBlock(pos, false);
        }
    }

    public static int addToInventoryOrDrop(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }

        int count = stack.getCount();
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }

        return count;
    }

    public static boolean allied(Player first, Player second) {
        return first == second || first.isAlliedTo(second) || first.getTeam() != null && first.getTeam() == second.getTeam();
    }

    public static List<Entity> entities(ServerLevel level, Vec3 center, double radius, Predicate<Entity> filter) {
        AABB bounds = new AABB(center, center).inflate(radius);
        return level.getEntities((Entity)null, bounds, entity -> entity.isAlive() && filter.test(entity));
    }

    public static boolean hasBlockEntity(ServerLevel level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        return blockEntity != null;
    }

    private record Target(LivingEntity entity, double distance) {
    }
}
