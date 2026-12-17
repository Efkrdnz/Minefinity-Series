package net.efkrdnz.minefinitygauntlet.ability;

import javax.annotation.Nullable;
import net.efkrdnz.minefinitygauntlet.ability.stone.InfinityAbilities;
import net.efkrdnz.minefinitygauntlet.ability.stone.MindAbilities;
import net.efkrdnz.minefinitygauntlet.ability.stone.PowerAbilities;
import net.efkrdnz.minefinitygauntlet.ability.stone.RealityAbilities;
import net.efkrdnz.minefinitygauntlet.ability.stone.SoulAbilities;
import net.efkrdnz.minefinitygauntlet.ability.stone.SpaceAbilities;
import net.efkrdnz.minefinitygauntlet.ability.stone.TimeAbilities;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;

public final class StoneAbilityDispatcher {
    private StoneAbilityDispatcher() {
    }

    public static boolean use(LevelAccessor world, Entity entity) {
        return use(world, entity, null, Direction.UP, false);
    }

    public static boolean useOn(LevelAccessor world, Entity entity, BlockPos pos, Direction face) {
        return use(world, entity, pos, face, true);
    }

    private static boolean use(LevelAccessor world, Entity entity, @Nullable BlockPos pos, Direction face, boolean blockUse) {
        if (!(entity instanceof ServerPlayer player && world instanceof ServerLevel level)) {
            return false;
        } else {
            if (!GauntletAccess.isHoldingGauntlet(player)) {
                return false;
            }

            MinefinityGauntletModVariables.PlayerVariables vars = player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            int stone = (int)Math.round(vars.SelectedStone);
            if (!GauntletStones.canUseStone(player, stone)) {
                return false;
            }

            int power = (int)Math.round(vars.SelectedPower);
            if (!isExpandedPower(stone, power)) {
                return false;
            }

            AbilityContext context = new AbilityContext(player, level, pos, face, blockUse);

            return switch (stone) {
                case 0 -> SpaceAbilities.use(context, power);
                case 1 -> PowerAbilities.use(context, power);
                case 2 -> RealityAbilities.use(context, power);
                case 3 -> TimeAbilities.use(context, power);
                case 4 -> SoulAbilities.use(context, power);
                case 5 -> MindAbilities.use(context, power);
                case 6 -> InfinityAbilities.use(context, power);
                default -> false;
            };
        }
    }

    public static void tick(LevelAccessor world, Entity entity) {
        if (entity instanceof ServerPlayer player && world instanceof ServerLevel level) {
            if (GauntletAccess.isHoldingGauntlet(player)) {
                MinefinityGauntletModVariables.PlayerVariables vars = player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                int stone = (int)Math.round(vars.SelectedStone);
                if (GauntletStones.canUseStone(player, stone)) {
                    int power = (int)Math.round(vars.SelectedPower);
                    AbilityContext context = new AbilityContext(player, level, null, Direction.UP, false);
                    switch (stone) {
                        case 0:
                            SpaceAbilities.tick(context, power);
                            break;
                        case 1:
                            PowerAbilities.tick(context, power);
                            break;
                        case 2:
                            RealityAbilities.tick(context, power);
                            break;
                        case 3:
                            TimeAbilities.tick(context, power);
                            break;
                        case 4:
                            SoulAbilities.tick(context, power);
                            break;
                        case 5:
                            MindAbilities.tick(context, power);
                            break;
                        case 6:
                            InfinityAbilities.tick(context, power);
                    }
                }
            }
        }
    }

    public static void release(Entity entity) {
        if (entity instanceof ServerPlayer player) {
            int stone = (int)Math.round(player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone);
            int power = (int)Math.round(player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedPower);
            SpaceAbilities.release(player, stone, power);
            PowerAbilities.release(player, stone, power);
            RealityAbilities.release(player, stone, power);
            InfinityAbilities.release(player, stone, power);
        }
    }

    public static void select(ServerPlayer player, int stone, int power) {
        if (GauntletStones.canUseStone(player, stone)) {
            MinefinityGauntletModVariables.PlayerVariables vars = player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            int pending = (int)Math.round(vars.apending);
            if (pending <= 0) {
                vars.SelectedStone = stone;
                vars.SelectedPower = power;
            } else {
                setSlot(vars, pending, stone, power);
            }

            vars.syncPlayerVariables(player);
        }
    }

    public static boolean hasExpandedSelection(Entity entity) {
        if (entity == null) {
            return false;
        }

        MinefinityGauntletModVariables.PlayerVariables vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
        return isExpandedPower((int)Math.round(vars.SelectedStone), (int)Math.round(vars.SelectedPower));
    }

    private static void setSlot(MinefinityGauntletModVariables.PlayerVariables vars, int slot, int stone, int power) {
        switch (slot) {
            case 1:
                vars.s1s = stone;
                vars.s1p = power;
                break;
            case 2:
                vars.s2s = stone;
                vars.s2p = power;
                break;
            case 3:
                vars.s3s = stone;
                vars.s3p = power;
                break;
            case 4:
                vars.s4s = stone;
                vars.s4p = power;
                break;
            case 5:
                vars.s5s = stone;
                vars.s5p = power;
                break;
            case 6:
                vars.s6s = stone;
                vars.s6p = power;
        }
    }

    public static boolean isExpandedPower(int stone, int power) {
        return power > switch (stone) {
            case 0 -> 8;
            case 1 -> 4;
            case 2 -> 4;
            case 3 -> 2;
            case 4 -> 5;
            case 5 -> 1;
            case 6 -> 0;
            default -> Integer.MAX_VALUE;
        };
    }
}
