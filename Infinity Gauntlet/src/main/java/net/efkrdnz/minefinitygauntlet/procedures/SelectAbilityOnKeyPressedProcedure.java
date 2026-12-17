package net.efkrdnz.minefinitygauntlet.procedures;

import io.netty.buffer.Unpooled;
import net.efkrdnz.minefinitygauntlet.ability.GauntletAccess;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityInfinityMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityMindMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityPowerMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityRealityMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilitySoulMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilitySpaceMenu;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityTimeMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.LevelAccessor;

public class SelectAbilityOnKeyPressedProcedure {
    public static void execute(LevelAccessor world, double x, double y, double z, Entity entity) {
        if (entity != null) {
            if (entity instanceof ServerPlayer player && GauntletAccess.isHoldingGauntlet(player)) {
                int selectedStone = (int)Math.round(entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone);
                if (!GauntletStones.canUseStone(player, selectedStone)) {
                    String requirement = selectedStone == 6
                        ? "Install all six Infinity Stones first."
                        : "Install the " + GauntletStones.stoneName(selectedStone) + " Stone first.";
                    player.displayClientMessage(Component.literal(requirement), true);
                } else {
                    if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone == 0.0 && entity instanceof ServerPlayer _ent) {
                        final BlockPos _bpos = BlockPos.containing(x, y, z);
                        _ent.openMenu(new MenuProvider() {
                            @Override
                            public Component getDisplayName() {
                                return Component.literal("SelectAbilitySpace");
                            }

                            @Override
                            public boolean shouldTriggerClientSideContainerClosingOnOpen() {
                                return false;
                            }

                            @Override
                            public AbstractContainerMenu createMenu(int id, Inventory inventory, Player playerx) {
                                return new SelectAbilitySpaceMenu(id, inventory, new FriendlyByteBuf(Unpooled.buffer()).writeBlockPos(_bpos));
                            }
                        }, _bpos);
                    }

                    if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone == 1.0 && entity instanceof ServerPlayer _ent) {
                        final BlockPos _bpos = BlockPos.containing(x, y, z);
                        _ent.openMenu(new MenuProvider() {
                            @Override
                            public Component getDisplayName() {
                                return Component.literal("SelectAbilityPower");
                            }

                            @Override
                            public boolean shouldTriggerClientSideContainerClosingOnOpen() {
                                return false;
                            }

                            @Override
                            public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
                                return new SelectAbilityPowerMenu(id, inventory, new FriendlyByteBuf(Unpooled.buffer()).writeBlockPos(_bpos));
                            }
                        }, _bpos);
                    }

                    if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone == 2.0 && entity instanceof ServerPlayer _ent) {
                        final BlockPos _bpos = BlockPos.containing(x, y, z);
                        _ent.openMenu(new MenuProvider() {
                            @Override
                            public Component getDisplayName() {
                                return Component.literal("SelectAbilityReality");
                            }

                            @Override
                            public boolean shouldTriggerClientSideContainerClosingOnOpen() {
                                return false;
                            }

                            @Override
                            public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
                                return new SelectAbilityRealityMenu(id, inventory, new FriendlyByteBuf(Unpooled.buffer()).writeBlockPos(_bpos));
                            }
                        }, _bpos);
                    }

                    if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone == 3.0 && entity instanceof ServerPlayer _ent) {
                        final BlockPos _bpos = BlockPos.containing(x, y, z);
                        _ent.openMenu(new MenuProvider() {
                            @Override
                            public Component getDisplayName() {
                                return Component.literal("SelectAbilityTime");
                            }

                            @Override
                            public boolean shouldTriggerClientSideContainerClosingOnOpen() {
                                return false;
                            }

                            @Override
                            public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
                                return new SelectAbilityTimeMenu(id, inventory, new FriendlyByteBuf(Unpooled.buffer()).writeBlockPos(_bpos));
                            }
                        }, _bpos);
                    }

                    if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone == 4.0 && entity instanceof ServerPlayer _ent) {
                        final BlockPos _bpos = BlockPos.containing(x, y, z);
                        _ent.openMenu(new MenuProvider() {
                            @Override
                            public Component getDisplayName() {
                                return Component.literal("SelectAbilitySoul");
                            }

                            @Override
                            public boolean shouldTriggerClientSideContainerClosingOnOpen() {
                                return false;
                            }

                            @Override
                            public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
                                return new SelectAbilitySoulMenu(id, inventory, new FriendlyByteBuf(Unpooled.buffer()).writeBlockPos(_bpos));
                            }
                        }, _bpos);
                    }

                    if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone == 5.0 && entity instanceof ServerPlayer _ent) {
                        final BlockPos _bpos = BlockPos.containing(x, y, z);
                        _ent.openMenu(new MenuProvider() {
                            @Override
                            public Component getDisplayName() {
                                return Component.literal("SelectAbilityMind");
                            }

                            @Override
                            public boolean shouldTriggerClientSideContainerClosingOnOpen() {
                                return false;
                            }

                            @Override
                            public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
                                return new SelectAbilityMindMenu(id, inventory, new FriendlyByteBuf(Unpooled.buffer()).writeBlockPos(_bpos));
                            }
                        }, _bpos);
                    }

                    if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone == 6.0 && entity instanceof ServerPlayer _ent) {
                        final BlockPos _bpos = BlockPos.containing(x, y, z);
                        _ent.openMenu(new MenuProvider() {
                            @Override
                            public Component getDisplayName() {
                                return Component.literal("SelectAbilityInfinity");
                            }

                            @Override
                            public boolean shouldTriggerClientSideContainerClosingOnOpen() {
                                return false;
                            }

                            @Override
                            public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
                                return new SelectAbilityInfinityMenu(id, inventory, new FriendlyByteBuf(Unpooled.buffer()).writeBlockPos(_bpos));
                            }
                        }, _bpos);
                    }
                }
            }
        }
    }
}
