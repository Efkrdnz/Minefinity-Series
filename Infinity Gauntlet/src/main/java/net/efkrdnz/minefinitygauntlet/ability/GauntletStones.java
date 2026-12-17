package net.efkrdnz.minefinitygauntlet.ability;

import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModItems;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class GauntletStones {
    public static final int STONE_COUNT = 6;
    public static final int ALL_STONES_MASK = 63;
    private static final String INSTALLED_STONES = "MinefinityInstalledStones";

    private GauntletStones() {
    }

    public static int installedMask(ItemStack gauntlet) {
        if (!GauntletAccess.isGauntlet(gauntlet)) {
            return 0;
        }

        CustomData data = gauntlet.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        return data.getUnsafe().getInt("MinefinityInstalledStones") & 63;
    }

    public static boolean hasStone(ItemStack gauntlet, int stoneId) {
        return validStone(stoneId) && (installedMask(gauntlet) & bit(stoneId)) != 0;
    }

    public static boolean hasAllStones(ItemStack gauntlet) {
        return installedMask(gauntlet) == 63;
    }

    public static boolean canUseStone(Player player, int stoneId) {
        ItemStack gauntlet = GauntletAccess.heldGauntlet(player);
        return stoneId == StoneType.INFINITY.id() ? hasAllStones(gauntlet) : hasStone(gauntlet, stoneId);
    }

    public static boolean canUseStone(Player player, ItemStack gauntlet, int stoneId) {
        if (player != null && GauntletAccess.isGauntlet(gauntlet)) {
            return stoneId == StoneType.INFINITY.id() ? hasAllStones(gauntlet) : hasStone(gauntlet, stoneId);
        } else {
            return false;
        }
    }

    public static boolean canUseSelected(Player player) {
        return canUseSelected(player, GauntletAccess.heldGauntlet(player));
    }

    public static boolean canUseSelected(Player player, ItemStack gauntlet) {
        if (player == null) {
            return false;
        }

        int selectedStone = (int)Math.round(player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone);
        return canUseStone(player, gauntlet, selectedStone);
    }

    public static boolean hasCarriedStone(Player player, int stoneId) {
        if (player != null && validStone(stoneId)) {
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                if (hasStone(player.getInventory().getItem(slot), stoneId)) {
                    return true;
                }
            }

            return false;
        } else {
            return false;
        }
    }

    public static boolean hasCarriedFullGauntlet(Player player) {
        if (player == null) {
            return false;
        }

        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (hasAllStones(player.getInventory().getItem(slot))) {
                return true;
            }
        }

        return false;
    }

    public static boolean hasLooseStone(Player player, int stoneId) {
        if (player != null && validStone(stoneId)) {
            Item stone = stoneItem(stoneId);

            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                if (player.getInventory().getItem(slot).is(stone)) {
                    return true;
                }
            }

            return false;
        } else {
            return false;
        }
    }

    public static boolean equip(ServerPlayer player, int stoneId) {
        if (!validStone(stoneId)) {
            return false;
        }

        ItemStack gauntlet = GauntletAccess.heldGauntlet(player);
        if (!gauntlet.isEmpty() && !hasStone(gauntlet, stoneId)) {
            int sourceSlot = findLooseStone(player, stoneId);
            if (sourceSlot < 0) {
                player.displayClientMessage(Component.literal("Carry the " + stoneName(stoneId) + " Stone to install it."), true);
                return false;
            }

            if (!player.getAbilities().instabuild) {
                player.getInventory().getItem(sourceSlot).shrink(1);
            }

            int newMask = installedMask(gauntlet) | bit(stoneId);
            CustomData.update(DataComponents.CUSTOM_DATA, gauntlet, tag -> tag.putInt("MinefinityInstalledStones", newMask));
            player.getInventory().setChanged();
            MinefinityGauntletModVariables.PlayerVariables variables = player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
            variables.SelectedStone = stoneId;
            variables.SelectedPower = 1.0;
            variables.syncPlayerVariables(player);
            player.inventoryMenu.broadcastChanges();
            player.containerMenu.broadcastChanges();
            player.displayClientMessage(Component.literal(stoneName(stoneId) + " Stone installed."), true);
            return true;
        } else {
            return false;
        }
    }

    public static boolean unequip(ServerPlayer player, int stoneId) {
        if (!validStone(stoneId)) {
            return false;
        }

        ItemStack gauntlet = GauntletAccess.heldGauntlet(player);
        if (!hasStone(gauntlet, stoneId)) {
            return false;
        }

        int newMask = installedMask(gauntlet) & ~bit(stoneId);
        CustomData.update(DataComponents.CUSTOM_DATA, gauntlet, tag -> tag.putInt("MinefinityInstalledStones", newMask));
        if (!player.getAbilities().instabuild) {
            ItemStack returned = new ItemStack(stoneItem(stoneId));
            if (!player.getInventory().add(returned)) {
                player.drop(returned, false);
            }
        }

        MinefinityGauntletModVariables.PlayerVariables variables = player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
        clearQuickSlots(variables, stoneId);
        clearQuickSlots(variables, StoneType.INFINITY.id());
        int selected = (int)Math.round(variables.SelectedStone);
        if (selected == stoneId || selected == StoneType.INFINITY.id()) {
            int fallback = firstInstalledStone(newMask);
            variables.SelectedStone = fallback >= 0 ? fallback : StoneType.SPACE.id();
            variables.SelectedPower = fallback >= 0 ? 1.0 : 0.0;
        }

        variables.syncPlayerVariables(player);
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        player.containerMenu.broadcastChanges();
        player.displayClientMessage(Component.literal(stoneName(stoneId) + " Stone removed."), true);
        return true;
    }

    public static boolean select(ServerPlayer player, int stoneId) {
        if (!canUseStone(player, stoneId)) {
            return false;
        }

        MinefinityGauntletModVariables.PlayerVariables variables = player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
        variables.SelectedStone = stoneId;
        variables.SelectedPower = 1.0;
        variables.syncPlayerVariables(player);
        player.closeContainer();
        return true;
    }

    public static boolean canRecallSlot(Player player, int slot) {
        if (player != null && slot >= 1 && slot <= 6) {
            MinefinityGauntletModVariables.PlayerVariables variables = player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);

            int stone = (int)Math.round(switch (slot) {
                case 1 -> variables.s1s;
                case 2 -> variables.s2s;
                case 3 -> variables.s3s;
                case 4 -> variables.s4s;
                case 5 -> variables.s5s;
                default -> variables.s6s;
            });

            int power = (int)Math.round(switch (slot) {
                case 1 -> variables.s1p;
                case 2 -> variables.s2p;
                case 3 -> variables.s3p;
                case 4 -> variables.s4p;
                case 5 -> variables.s5p;
                default -> variables.s6p;
            });
            return power > 0 && canUseStone(player, stone);
        } else {
            return false;
        }
    }

    public static String stoneName(int stoneId) {
        return StoneType.byId(stoneId).map(StoneType::displayName).orElse("Unknown");
    }

    private static int findLooseStone(Player player, int stoneId) {
        Item stone = stoneItem(stoneId);

        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).is(stone)) {
                return slot;
            }
        }

        return -1;
    }

    private static void clearQuickSlots(MinefinityGauntletModVariables.PlayerVariables variables, int stoneId) {
        if ((int)Math.round(variables.s1s) == stoneId) {
            variables.s1s = 0.0;
            variables.s1p = 0.0;
        }

        if ((int)Math.round(variables.s2s) == stoneId) {
            variables.s2s = 0.0;
            variables.s2p = 0.0;
        }

        if ((int)Math.round(variables.s3s) == stoneId) {
            variables.s3s = 0.0;
            variables.s3p = 0.0;
        }

        if ((int)Math.round(variables.s4s) == stoneId) {
            variables.s4s = 0.0;
            variables.s4p = 0.0;
        }

        if ((int)Math.round(variables.s5s) == stoneId) {
            variables.s5s = 0.0;
            variables.s5p = 0.0;
        }

        if ((int)Math.round(variables.s6s) == stoneId) {
            variables.s6s = 0.0;
            variables.s6p = 0.0;
        }
    }

    private static int firstInstalledStone(int mask) {
        for (int stoneId = 0; stoneId < 6; stoneId++) {
            if ((mask & bit(stoneId)) != 0) {
                return stoneId;
            }
        }

        return -1;
    }

    private static Item stoneItem(int stoneId) {
        return switch (stoneId) {
            case 0 -> (Item)MinefinityGauntletModItems.SPACE_STONE.get();
            case 1 -> (Item)MinefinityGauntletModItems.POWER_STONE.get();
            case 2 -> (Item)MinefinityGauntletModItems.REALITY_STONE.get();
            case 3 -> (Item)MinefinityGauntletModItems.TIME_STONE.get();
            case 4 -> (Item)MinefinityGauntletModItems.SOUL_STONE.get();
            case 5 -> (Item)MinefinityGauntletModItems.MIND_STONE.get();
            default -> throw new IllegalArgumentException("Unknown stone ID " + stoneId);
        };
    }

    private static int bit(int stoneId) {
        return 1 << stoneId;
    }

    private static boolean validStone(int stoneId) {
        return stoneId >= 0 && stoneId < 6;
    }
}
