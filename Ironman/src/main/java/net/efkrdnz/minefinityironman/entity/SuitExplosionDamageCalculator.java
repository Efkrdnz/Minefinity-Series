package net.efkrdnz.minefinityironman.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import org.jetbrains.annotations.Nullable;

final class SuitExplosionDamageCalculator extends ExplosionDamageCalculator {
    private final Entity projectile;
    @Nullable
    private final Entity owner;

    SuitExplosionDamageCalculator(Entity projectile, @Nullable Entity owner) {
        this.projectile = projectile;
        this.owner = owner;
    }

    @Override
    public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
        return entity != this.projectile
            && entity != this.owner
            && (this.owner == null || !this.owner.isAlliedTo(entity) && !entity.isAlliedTo(this.owner))
            && super.shouldDamageEntity(explosion, entity);
    }
}
