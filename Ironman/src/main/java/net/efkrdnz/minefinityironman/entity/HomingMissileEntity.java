package net.efkrdnz.minefinityironman.entity;

import java.util.UUID;
import net.efkrdnz.minefinityironman.network.weapon.WeaponFxNetwork;
import net.efkrdnz.minefinityironman.network.weapon.WeaponFxPayload;
import net.efkrdnz.minefinityironman.registry.MinefinityIronmanEntities;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponAbility;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponGroup;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class HomingMissileEntity extends ThrowableItemProjectile {
    private static final EntityDataAccessor<Integer> DATA_TARGET_ID = SynchedEntityData.defineId(HomingMissileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_VISUAL_ABILITY = SynchedEntityData.defineId(HomingMissileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_EFFECT_SEED = SynchedEntityData.defineId(HomingMissileEntity.class, EntityDataSerializers.INT);
    private static final int NO_TARGET = -1;
    private static final int MAX_LIFETIME_TICKS = 160;
    private static final int GRENADE_FUSE_TICKS = 50;
    private static final int GUIDANCE_IGNITION_TICKS = 3;
    private static final int TARGET_LOOKUP_GRACE_TICKS = 20;
    private static final int PROXIMITY_ARM_TICKS = 4;
    private static final double PROXIMITY_ARM_DISTANCE = 2.5;
    private static final double MAX_TRAVEL_DISTANCE = 224.0;
    private static final double MAX_TARGET_DISTANCE = 176.0;
    private static final double MAX_TARGET_PREDICTION_SPEED = 2.25;
    private static final double MAX_INHERITED_LAUNCH_SPEED = 0.48;
    private static final double MAX_LEAD_TICKS = 18.0;
    private static final double CRUISE_SPEED = 2.08;
    private static final double LAUNCH_SPEED = 1.15;
    private static final double ACCELERATION_PER_TICK = 0.115;
    private static final double BASE_TURN_RADIANS = Math.toRadians(24.0);
    private static final double CLOSE_TURN_BONUS_RADIANS = Math.toRadians(16.0);
    private static final double REAR_TARGET_BONUS_RADIANS = Math.toRadians(8.0);
    private static final double CLOSE_GUIDANCE_DISTANCE = 28.0;
    private static final double PROXIMITY_FUSE_RADIUS = 1.05;
    private static final float DIRECT_DAMAGE = 8.0F;
    private static final float EXPLOSION_RADIUS = 1.75F;
    @Nullable
    private UUID targetUuid;
    private int lifetimeTicks;
    private int targetLookupMissTicks;
    private double distanceTraveled;
    private boolean detonated;

    public HomingMissileEntity(EntityType<? extends HomingMissileEntity> type, Level level) {
        super(type, level);
    }

    public static HomingMissileEntity fire(
        ServerLevel level,
        LivingEntity owner,
        @Nullable LivingEntity target,
        Vec3 launchPosition,
        Vec3 initialDirection,
        SuitWeaponAbility ability,
        int effectSeed
    ) {
        HomingMissileEntity missile = new HomingMissileEntity(MinefinityIronmanEntities.HOMING_MISSILE.get(), level);
        missile.setOwner(owner);
        missile.setPos(launchPosition.x, launchPosition.y, launchPosition.z);
        missile.setTarget(target);
        missile.getEntityData().set(DATA_VISUAL_ABILITY, ability.id());
        missile.getEntityData().set(DATA_EFFECT_SEED, effectSeed);
        Vec3 direction = initialDirection.lengthSqr() > 1.0E-6 ? initialDirection.normalize() : owner.getLookAngle().normalize();
        boolean grenade = ability.group() == WeaponGroup.GRENADES;
        double launchSpeed = grenade ? 0.92 : 1.15;
        Vec3 inheritedVelocity = owner.getDeltaMovement().scale(grenade ? 0.2 : 0.35);
        if (!grenade && inheritedVelocity.lengthSqr() > 0.2304) {
            inheritedVelocity = inheritedVelocity.normalize().scale(0.48);
        }

        missile.setDeltaMovement(direction.scale(launchSpeed).add(inheritedVelocity));
        missile.hasImpulse = true;
        level.addFreshEntity(missile);
        level.playSound(
            null,
            launchPosition.x,
            launchPosition.y,
            launchPosition.z,
            SoundEvents.FIREWORK_ROCKET_LAUNCH,
            SoundSource.PLAYERS,
            0.55F,
            1.25F + level.random.nextFloat() * 0.15F
        );
        return missile;
    }

    @Override
    protected void defineSynchedData(Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TARGET_ID, -1);
        builder.define(DATA_VISUAL_ABILITY, SuitWeaponAbility.MICRO_MISSILE.id());
        builder.define(DATA_EFFECT_SEED, 0);
    }

    public int targetEntityId() {
        return this.getEntityData().get(DATA_TARGET_ID);
    }

    public SuitWeaponAbility visualAbility() {
        return SuitWeaponAbility.byId(this.getEntityData().get(DATA_VISUAL_ABILITY));
    }

    public int effectSeed() {
        return this.getEntityData().get(DATA_EFFECT_SEED);
    }

    @Nullable
    public Entity target() {
        int targetId = this.targetEntityId();
        return targetId == -1 ? null : this.level().getEntity(targetId);
    }

    public void setTarget(@Nullable LivingEntity target) {
        if (target != null && target.isAlive() && !this.isProtected(target)) {
            this.targetUuid = target.getUUID();
            this.targetLookupMissTicks = 0;
            this.getEntityData().set(DATA_TARGET_ID, target.getId());
        } else {
            this.clearTarget();
        }
    }

    @Override
    public void tick() {
        Vec3 before = this.position();
        super.tick();
        this.distanceTraveled = this.distanceTraveled + before.distanceTo(this.position());
        if (!this.detonated && !this.isRemoved()) {
            if (!this.level().isClientSide()) {
                this.lifetimeTicks++;
                if (this.isGrenade() && this.lifetimeTicks >= 50) {
                    this.detonate(null);
                } else if (this.lifetimeTicks >= 160 || this.distanceTraveled >= 224.0) {
                    this.fizzle();
                } else if (!this.isGrenade()) {
                    LivingEntity target = this.resolveServerTarget();
                    if (target == null || this.lifetimeTicks < 3) {
                        this.accelerateStraight();
                    } else if (this.isProximityArmed() && this.crossedProximityFuse(target, before)) {
                        this.detonate(target);
                    } else {
                        this.steerToward(target);
                    }
                }
            }
        }
    }

    private void steerToward(LivingEntity target) {
        Vec3 current = this.getDeltaMovement();
        double distance = Math.sqrt(this.distanceToSqr(target));
        double speed = nextSpeed(current.length());
        Vec3 targetVelocity = boundedTargetVelocity(target.getDeltaMovement());
        MissileGuidance.Vector3 intercept = MissileGuidance.interceptPoint(
            vector(this.position()), vector(target.getBoundingBox().getCenter()), vector(targetVelocity), speed, 18.0
        );
        Vec3 aimPoint = vec3(intercept);
        Vec3 toTarget = aimPoint.subtract(this.position());
        if (!(toTarget.lengthSqr() < 1.0E-6)) {
            Vec3 desired = toTarget.normalize();
            Vec3 heading = current.lengthSqr() > 1.0E-6 ? current.normalize() : desired;
            double closeFactor = 1.0 - Math.clamp(distance / 28.0, 0.0, 1.0);
            double turnLimit = BASE_TURN_RADIANS + CLOSE_TURN_BONUS_RADIANS * closeFactor;
            if (heading.dot(desired) < 0.0) {
                turnLimit += REAR_TARGET_BONUS_RADIANS;
            }

            MissileGuidance.Vector3 steered = MissileGuidance.turnToward(vector(heading), vector(desired), turnLimit);
            this.setDeltaMovement(vec3(steered).scale(speed));
            this.hasImpulse = true;
        }
    }

    private void accelerateStraight() {
        Vec3 current = this.getDeltaMovement();
        if (!(current.lengthSqr() <= 1.0E-6)) {
            this.setDeltaMovement(current.normalize().scale(nextSpeed(current.length())));
            this.hasImpulse = true;
        }
    }

    private static double nextSpeed(double currentSpeed) {
        return Math.clamp(currentSpeed + 0.115, 1.15, 2.08);
    }

    private static Vec3 boundedTargetVelocity(Vec3 velocity) {
        if (!Double.isFinite(velocity.lengthSqr())) {
            return Vec3.ZERO;
        }

        double maximumSquared = 5.0625;
        return velocity.lengthSqr() > maximumSquared ? velocity.normalize().scale(2.25) : velocity;
    }

    private boolean isProximityArmed() {
        return this.lifetimeTicks >= 4 || this.distanceTraveled >= 2.5;
    }

    private boolean crossedProximityFuse(LivingEntity target, Vec3 previousPosition) {
        AABB sweptTarget = target.getBoundingBox().expandTowards(target.getDeltaMovement().reverse()).inflate(1.05);
        return sweptTarget.contains(this.position()) || sweptTarget.clip(previousPosition, this.position()).isPresent();
    }

    @Nullable
    private LivingEntity resolveServerTarget() {
        Entity resolved = this.target();
        if (resolved != null && this.targetUuid != null && !this.targetUuid.equals(resolved.getUUID())) {
            resolved = null;
        }

        if (!(resolved instanceof LivingEntity living) && this.targetUuid != null && this.level() instanceof ServerLevel serverLevel) {
            resolved = serverLevel.getEntity(this.targetUuid);
            if (!(resolved instanceof LivingEntity restored)) {
                this.getEntityData().set(DATA_TARGET_ID, -1);
                this.targetLookupMissTicks++;
                if (this.targetLookupMissTicks > 20) {
                    this.targetUuid = null;
                }

                return null;
            }

            this.getEntityData().set(DATA_TARGET_ID, restored.getId());
            this.targetLookupMissTicks = 0;
        }

        if (resolved instanceof LivingEntity living
            && living.isAlive()
            && !living.isRemoved()
            && !living.isSpectator()
            && !this.isProtected(living)
            && !(this.distanceToSqr(living) > 30976.0)) {
            this.targetLookupMissTicks = 0;
            return living;
        } else {
            this.clearTarget();
            return null;
        }
    }

    private void clearTarget() {
        this.targetUuid = null;
        this.targetLookupMissTicks = 0;
        this.getEntityData().set(DATA_TARGET_ID, -1);
    }

    private static MissileGuidance.Vector3 vector(Vec3 vector) {
        return new MissileGuidance.Vector3(vector.x, vector.y, vector.z);
    }

    private static Vec3 vec3(MissileGuidance.Vector3 vector) {
        return new Vec3(vector.x(), vector.y(), vector.z());
    }

    @Override
    protected boolean canHitEntity(Entity candidate) {
        return super.canHitEntity(candidate) && !this.isProtected(candidate);
    }

    private boolean isProtected(Entity candidate) {
        Entity owner = this.getOwner();
        return candidate == this || candidate == owner || owner != null && (owner.isAlliedTo(candidate) || candidate.isAlliedTo(owner));
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (!this.level().isClientSide()) {
            this.detonate(hit.getEntity());
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        if (!this.level().isClientSide()) {
            this.detonate(null);
        }
    }

    private void detonate(@Nullable Entity directTarget) {
        if (!this.detonated && this.level() instanceof ServerLevel serverLevel) {
            this.detonated = true;
            Entity var8 = this.getOwner();
            SuitWeaponAbility ability = this.visualAbility();

            float directDamage = switch (ability) {
                case CONCUSSION_GRENADE -> 4.0F;
                case EMP_GRENADE -> 2.0F;
                default -> 8.0F;
            };
            if (directTarget != null && !this.isProtected(directTarget)) {
                DamageSource directSource = var8 == null ? this.damageSources().generic() : this.damageSources().thrown(this, var8);
                directTarget.hurt(directSource, directDamage);
            }

            if (ability == SuitWeaponAbility.EMP_GRENADE) {
                this.applyEmp(serverLevel, var8);
            } else {
                DamageSource explosionSource = this.damageSources().explosion(this, var8 == null ? this : var8);
                float radius = ability == SuitWeaponAbility.CONCUSSION_GRENADE ? 2.8F : 1.75F;
                serverLevel.explode(
                    this, explosionSource, new SuitExplosionDamageCalculator(this, var8), this.position(), radius, false, ExplosionInteraction.NONE
                );
            }

            WeaponFxNetwork.sendAt(
                serverLevel,
                WeaponFxPayload.FxType.MISSILE_DETONATION,
                ability,
                var8 == null ? -1 : var8.getId(),
                this.position(),
                this.effectSeed(),
                18,
                ability == SuitWeaponAbility.EMP_GRENADE ? 1.65F : (ability == SuitWeaponAbility.CONCUSSION_GRENADE ? 1.5F : 1.25F)
            );
            this.discard();
        }
    }

    private void applyEmp(ServerLevel level, @Nullable Entity owner) {
        for (LivingEntity target : level.getEntitiesOfClass(
            LivingEntity.class, this.getBoundingBox().inflate(4.25), candidate -> candidate.isAlive() && !this.isProtected(candidate)
        )) {
            DamageSource source = owner == null ? this.damageSources().generic() : this.damageSources().thrown(this, owner);
            target.hurt(source, 3.0F);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 2));
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 140, 1));
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
        }

        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.0F, 1.65F);
    }

    private void fizzle() {
        if (this.level() instanceof ServerLevel serverLevel) {
            Entity var3 = this.getOwner();
            WeaponFxNetwork.sendAt(
                serverLevel,
                WeaponFxPayload.FxType.MISSILE_FIZZLE,
                this.visualAbility(),
                var3 == null ? -1 : var3.getId(),
                this.position(),
                this.effectSeed(),
                10,
                0.7F
            );
            serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.35F, 1.45F);
            this.discard();
        } else {
            this.discard();
        }
    }

    @Override
    protected double getDefaultGravity() {
        return this.isGrenade() ? 0.045 : 0.0;
    }

    private boolean isGrenade() {
        return this.visualAbility().group() == WeaponGroup.GRENADES;
    }

    @Override
    protected Item getDefaultItem() {
        return Items.FIREWORK_ROCKET;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.targetUuid != null) {
            tag.putUUID("HomingTarget", this.targetUuid);
        }

        tag.putInt("MissileLifetime", this.lifetimeTicks);
        tag.putDouble("MissileDistance", this.distanceTraveled);
        tag.putInt("VisualAbility", this.visualAbility().id());
        tag.putInt("EffectSeed", this.effectSeed());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.targetUuid = tag.hasUUID("HomingTarget") ? tag.getUUID("HomingTarget") : null;
        this.lifetimeTicks = Mth.clamp(tag.getInt("MissileLifetime"), 0, 159);
        this.distanceTraveled = Mth.clamp(tag.getDouble("MissileDistance"), 0.0, 224.0);
        this.getEntityData().set(DATA_VISUAL_ABILITY, SuitWeaponAbility.byId(tag.getInt("VisualAbility")).id());
        this.getEntityData().set(DATA_EFFECT_SEED, tag.getInt("EffectSeed"));
    }
}
