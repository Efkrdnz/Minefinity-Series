package net.efkrdnz.minefinitygauntlet.procedures;

import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelAccessor;

public class DecayOnEffectActiveTickProcedure {
    public static void execute(LevelAccessor world, Entity entity) {
        if (entity != null) {
            if ((entity instanceof LivingEntity _livEnt ? _livEnt.hurtTime : 0) == 0
                && (
                    (new Object() {
                                public boolean checkGamemode(Entity _ent) {
                                    if (_ent instanceof ServerPlayer _serverPlayer) {
                                        return _serverPlayer.gameMode.getGameModeForPlayer() == GameType.SURVIVAL;
                                    } else {
                                        return _ent.level().isClientSide() && _ent instanceof Player _player
                                            ? Minecraft.getInstance().getConnection().getPlayerInfo(_player.getGameProfile().getId()) != null
                                                && Minecraft.getInstance().getConnection().getPlayerInfo(_player.getGameProfile().getId()).getGameMode()
                                                    == GameType.SURVIVAL
                                            : false;
                                    }
                                }
                            })
                            .checkGamemode(entity)
                        || (new Object() {
                                public boolean checkGamemode(Entity _ent) {
                                    if (_ent instanceof ServerPlayer _serverPlayer) {
                                        return _serverPlayer.gameMode.getGameModeForPlayer() == GameType.ADVENTURE;
                                    } else {
                                        return _ent.level().isClientSide() && _ent instanceof Player _player
                                            ? Minecraft.getInstance().getConnection().getPlayerInfo(_player.getGameProfile().getId()) != null
                                                && Minecraft.getInstance().getConnection().getPlayerInfo(_player.getGameProfile().getId()).getGameMode()
                                                    == GameType.ADVENTURE
                                            : false;
                                    }
                                }
                            })
                            .checkGamemode(entity)
                )) {
                entity.hurt(
                    new DamageSource(world.holderOrThrow(DamageTypes.GENERIC_KILL)),
                    (entity instanceof LivingEntity _livEnt ? _livEnt.getMaxHealth() : -1.0F) / 10.0F
                );
            }
        }
    }
}
