package net.efkrdnz.minefinitygauntlet.procedures;

import io.netty.buffer.Unpooled;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.efkrdnz.minefinitygauntlet.world.inventory.SelectAbilityRealityMenu;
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

public class StoneCycleRealityProcedure {
    public static void execute(LevelAccessor world, double x, double y, double z, Entity entity) {
        if (entity != null) {
            if (entity instanceof Player player && GauntletStones.canUseStone(player, 2)) {
                MinefinityGauntletModVariables.PlayerVariables _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                _vars.SelectedStone = 2.0;
                _vars.syncPlayerVariables(entity);
                _vars = entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES);
                _vars.SelectedPower = 1.0;
                _vars.syncPlayerVariables(entity);
                if (entity instanceof ServerPlayer _ent) {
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
                        public AbstractContainerMenu createMenu(int id, Inventory inventory, Player playerx) {
                            return new SelectAbilityRealityMenu(id, inventory, new FriendlyByteBuf(Unpooled.buffer()).writeBlockPos(_bpos));
                        }
                    }, _bpos);
                }
            }
        }
    }
}
