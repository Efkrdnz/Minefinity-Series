package net.efkrdnz.minefinityspiderman.entity;

import net.efkrdnz.minefinityspiderman.registry.SpidermanDamageTypes;
import net.efkrdnz.minefinityspiderman.registry.SpidermanEntities;
import net.efkrdnz.minefinityspiderman.restraint.WebRestraintHandler;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData.Builder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class WebProjectileEntity extends ThrowableProjectile {
    private static final double GRAVITY = 0.012;
    private static final int MAX_LIFETIME_TICKS = 60;
    private double strands = 1.0;
    private float damage;

    public WebProjectileEntity(EntityType<? extends WebProjectileEntity> entityType, Level level) {
        super(entityType, level);
    }

    public WebProjectileEntity(Level level, LivingEntity shooter, double strands, float damage) {
        super(SpidermanEntities.WEB_PROJECTILE.get(), shooter, level);
        this.strands = strands;
        this.damage = damage;
    }

    @Override
    protected void defineSynchedData(Builder builder) {
    }

    @Override
    protected double getDefaultGravity() {
        return 0.012;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.tickCount > 60) {
            this.discard();
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!this.level().isClientSide && result.getEntity() instanceof LivingEntity target) {
            if (this.damage > 0.0F) {
                target.hurt(this.webDamageSource(), this.damage);
            }

            WebRestraintHandler.applyRestraint(target, this.strands);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level() instanceof ServerLevel level) {
            Vec3 location = result.getLocation();
            level.sendParticles(ParticleTypes.ITEM_COBWEB, location.x, location.y, location.z, 8, 0.12, 0.12, 0.12, 0.02);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!this.level().isClientSide) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SLIME_BLOCK_HIT, SoundSource.PLAYERS, 0.7F, 1.5F);
            this.discard();
        }
    }

    private DamageSource webDamageSource() {
        Holder<DamageType> type = this.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(SpidermanDamageTypes.WEB_SHOT);
        Entity owner = this.getOwner();
        return new DamageSource(type, this, owner);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble("Strands", this.strands);
        tag.putFloat("WebDamage", this.damage);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.strands = tag.getDouble("Strands");
        this.damage = tag.getFloat("WebDamage");
    }
}
