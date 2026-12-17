package net.efkrdnz.minefinitygauntlet.ability;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public record AbilityContext(ServerPlayer player, ServerLevel level, @Nullable BlockPos clickedPos, Direction face, boolean blockUse) {
    public boolean sneaking() {
        return this.player.isShiftKeyDown();
    }

    public BlockPos origin() {
        return this.clickedPos == null ? this.player.blockPosition() : this.clickedPos;
    }
}
