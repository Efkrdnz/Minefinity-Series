package net.efkrdnz.minefinitygauntlet.procedures;

import net.efkrdnz.minefinitygauntlet.entity.InvEntity;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModEntities;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class TestItemRightclickedProcedure {
    public static void execute(Entity entity) {
        if (entity != null) {
            double delay = 0.0;
            Entity _shootFrom = entity;
            Level projectileLevel = _shootFrom.level();
            if (!projectileLevel.isClientSide()) {
                Projectile _entityToSpawn = (new Object() {
                    public Projectile getArrow(Level level, Entity shooter, float damage, final int knockback, final byte piercing) {
                        AbstractArrow entityToSpawn = new InvEntity(MinefinityGauntletModEntities.INV.get(), level) {
                            @Override
                            public byte getPierceLevel() {
                                return piercing;
                            }

                            @Override
                            protected void doKnockback(LivingEntity livingEntity, DamageSource damageSource) {
                                if (knockback > 0) {
                                    double d1 = Math.max(0.0, 1.0 - livingEntity.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
                                    Vec3 vec3 = this.getDeltaMovement().multiply(1.0, 0.0, 1.0).normalize().scale(knockback * 0.6 * d1);
                                    if (vec3.lengthSqr() > 0.0) {
                                        livingEntity.push(vec3.x, 0.1, vec3.z);
                                    }
                                }
                            }
                        };
                        entityToSpawn.setOwner(shooter);
                        entityToSpawn.setBaseDamage(damage);
                        entityToSpawn.setSilent(true);
                        return entityToSpawn;
                    }
                }).getArrow(projectileLevel, entity, 0.0F, 0, (byte)0);
                _entityToSpawn.setPos(_shootFrom.getX(), _shootFrom.getEyeY() - 0.1, _shootFrom.getZ());
                _entityToSpawn.shoot(_shootFrom.getLookAngle().x, _shootFrom.getLookAngle().y, _shootFrom.getLookAngle().z, 2.0F, 0.0F);
                projectileLevel.addFreshEntity(_entityToSpawn);
            }
        }
    }
}
