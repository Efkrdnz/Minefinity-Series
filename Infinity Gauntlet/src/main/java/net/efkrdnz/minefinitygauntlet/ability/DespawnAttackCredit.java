package net.efkrdnz.minefinitygauntlet.ability;

import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity.RemovalReason;

public final class DespawnAttackCredit {
    private DespawnAttackCredit() {
    }

    public static boolean credit(@Nullable ServerPlayer source, Entity target) {
        if (source != null
            && target != source
            && !target.isRemoved()
            && target instanceof LivingEntity living
            && living.isAlive()
            && living.level() instanceof ServerLevel targetLevel) {
            DamageSource var5 = source.damageSources().playerAttack(source);
            living.setLastHurtByPlayer(source);
            living.setLastHurtByMob(source);
            source.awardKillScore(living, 0, var5);
            source.killedEntity(targetLevel, living);
            return true;
        } else {
            return false;
        }
    }

    public static void discard(@Nullable ServerPlayer source, Entity target) {
        credit(source, target);
        target.discard();
    }

    public static void removeKilled(@Nullable ServerPlayer source, Entity target) {
        credit(source, target);
        target.remove(RemovalReason.KILLED);
    }
}
