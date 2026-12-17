package net.efkrdnz.minefinityironman.entity;

import net.efkrdnz.minefinityironman.network.weapon.WeaponFxNetwork;
import net.efkrdnz.minefinityironman.network.weapon.WeaponFxPayload;
import net.efkrdnz.minefinityironman.registry.MinefinityIronmanEntities;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponAbility;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.SynchedEntityData.Builder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class ArcProjectileEntity extends ThrowableItemProjectile {
    private static final EntityDataAccessor<Integer> DATA_EFFECT_SEED = SynchedEntityData.defineId(ArcProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_RIGHT_ARM = SynchedEntityData.defineId(ArcProjectileEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int MAX_LIFETIME_TICKS = 70;
    private static final double MAX_TRAVEL_DISTANCE = 144.0;
    private static final double PROJECTILE_SPEED = 2.55;
    private static final float DIRECT_DAMAGE = 14.0F;
    private static final float EXPLOSION_RADIUS = 2.6F;
    private int lifetimeTicks;
    private double distanceTraveled;
    private boolean detonated;

    public ArcProjectileEntity(EntityType<? extends ArcProjectileEntity> type, Level level) {
        super(type, level);
    }

    public static ArcProjectileEntity fire(ServerLevel level, LivingEntity owner, Vec3 launchPosition, Vec3 direction, boolean rightArm, int effectSeed) {
        ArcProjectileEntity projectile = new ArcProjectileEntity(MinefinityIronmanEntities.ARC_PROJECTILE.get(), level);
        projectile.setOwner(owner);
        projectile.setPos(launchPosition.x, launchPosition.y, launchPosition.z);
        projectile.getEntityData().set(DATA_EFFECT_SEED, effectSeed);
        projectile.getEntityData().set(DATA_RIGHT_ARM, rightArm);
        Vec3 launchDirection = direction.lengthSqr() > 1.0E-6 ? direction.normalize() : owner.getLookAngle().normalize();
        projectile.setDeltaMovement(launchDirection.scale(2.55));
        projectile.hasImpulse = true;
        level.addFreshEntity(projectile);
        level.playSound(null, launchPosition.x, launchPosition.y, launchPosition.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.9F, 1.75F);
        return projectile;
    }

    @Override
    protected void defineSynchedData(Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_EFFECT_SEED, 0);
        builder.define(DATA_RIGHT_ARM, true);
    }

    public int effectSeed() {
        return this.getEntityData().get(DATA_EFFECT_SEED);
    }

    public boolean rightArm() {
        return this.getEntityData().get(DATA_RIGHT_ARM);
    }

    @Override
    public void tick() {
        Vec3 previous = this.position();
        super.tick();
        this.distanceTraveled = this.distanceTraveled + previous.distanceTo(this.position());
        if (!this.detonated && !this.isRemoved() && !this.level().isClientSide()) {
            this.lifetimeTicks++;
            if (this.lifetimeTicks >= 70 || this.distanceTraveled >= 144.0) {
                this.fizzle();
            }
        }
    }

    @Override
    protected boolean canHitEntity(Entity candidate) {
        return super.canHitEntity(candidate) && !this.isProtected(candidate);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (!this.level().isClientSide()) {
            this.detonate(hit.getEntity(), hit.getLocation(), this.impactAxis());
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        if (!this.level().isClientSide()) {
            this.detonate(null, hit.getLocation(), Vec3.atLowerCornerOf(hit.getDirection().getNormal()));
        }
    }

    private void detonate(@Nullable Entity directTarget, Vec3 impactPosition, Vec3 impactAxis) {
        if (!this.detonated && this.level() instanceof ServerLevel serverLevel) {
            this.detonated = true;
            Vec3 impact = finite(impactPosition) ? impactPosition : this.position();
            Vec3 axis = finite(impactAxis) && impactAxis.lengthSqr() > 1.0E-7 ? impactAxis.normalize() : this.impactAxis();
            this.setPos(impact.x, impact.y, impact.z);
            Entity owner = this.getOwner();
            if (directTarget != null && !this.isProtected(directTarget)) {
                DamageSource source = owner == null ? this.damageSources().generic() : this.damageSources().thrown(this, owner);
                directTarget.hurt(source, 14.0F);
            }

            DamageSource explosionSource = this.damageSources().explosion(this, owner == null ? this : owner);
            serverLevel.explode(this, explosionSource, new SuitExplosionDamageCalculator(this, owner), impact, 2.6F, false, ExplosionInteraction.NONE);
            serverLevel.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.75F, 1.45F);
            WeaponFxNetwork.sendArcDetonation(serverLevel, owner == null ? -1 : owner.getId(), impact, axis, this.effectSeed(), 1.55F);
            this.discard();
        }
    }

    private Vec3 impactAxis() {
        Vec3 velocity = this.getDeltaMovement();
        return velocity.lengthSqr() > 1.0E-7 ? velocity.normalize() : new Vec3(0.0, 1.0, 0.0);
    }

    private static boolean finite(Vec3 vector) {
        return vector != null && Double.isFinite(vector.x) && Double.isFinite(vector.y) && Double.isFinite(vector.z);
    }

    private boolean isProtected(Entity candidate) {
        Entity owner = this.getOwner();
        return candidate == this || candidate == owner || owner != null && (owner.isAlliedTo(candidate) || candidate.isAlliedTo(owner));
    }

    private void fizzle() {
        if (this.level() instanceof ServerLevel serverLevel) {
            Entity owner = this.getOwner();
            WeaponFxNetwork.sendAt(
                serverLevel,
                WeaponFxPayload.FxType.MISSILE_FIZZLE,
                SuitWeaponAbility.HAND_CANNON,
                owner == null ? -1 : owner.getId(),
                this.position(),
                this.effectSeed(),
                9,
                0.8F
            );
            serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.3F, 1.8F);
        }

        this.discard();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    protected Item getDefaultItem() {
        return Items.FIRE_CHARGE;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ArcLifetime", this.lifetimeTicks);
        tag.putDouble("ArcDistance", this.distanceTraveled);
        tag.putInt("EffectSeed", this.effectSeed());
        tag.putBoolean("RightArm", this.rightArm());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.lifetimeTicks = Mth.clamp(tag.getInt("ArcLifetime"), 0, 69);
        this.distanceTraveled = Mth.clamp(tag.getDouble("ArcDistance"), 0.0, 144.0);
        this.getEntityData().set(DATA_EFFECT_SEED, tag.getInt("EffectSeed"));
        this.getEntityData().set(DATA_RIGHT_ARM, !tag.contains("RightArm") || tag.getBoolean("RightArm"));
    }
}
