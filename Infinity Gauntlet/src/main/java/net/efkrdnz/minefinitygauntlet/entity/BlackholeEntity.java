package net.efkrdnz.minefinitygauntlet.entity;

import java.util.List;
import java.util.UUID;
import net.efkrdnz.minefinitygauntlet.ability.DespawnAttackCredit;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.SynchedEntityData.Builder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;

public class BlackholeEntity extends PathfinderMob {
    public static final EntityDataAccessor<Integer> DATA_size = SynchedEntityData.defineId(BlackholeEntity.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Boolean> DATA_charging = SynchedEntityData.defineId(BlackholeEntity.class, EntityDataSerializers.BOOLEAN);
    private UUID ownerUUID;
    private Vec3 targetDirection;
    private Vec3 initialVelocity;
    private int mergeCooldown = 0;
    private int deletionCooldown = 0;

    public BlackholeEntity(EntityType<BlackholeEntity> type, Level world) {
        super(type, world);
        this.xpReward = 0;
        this.setNoAi(false);
        this.setPersistenceRequired();
        this.moveControl = new FlyingMoveControl(this, 10, true);
    }

    @Override
    protected void defineSynchedData(Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_size, 0);
        builder.define(DATA_charging, true);
    }

    @Override
    protected PathNavigation createNavigation(Level world) {
        return new FlyingPathNavigation(this, world);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public SoundEvent getHurtSound(DamageSource ds) {
        return BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.parse("entity.generic.hurt"));
    }

    @Override
    public SoundEvent getDeathSound() {
        return BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.parse("entity.generic.death"));
    }

    @Override
    public boolean causeFallDamage(float l, float d, DamageSource source) {
        return false;
    }

    @Override
    public boolean hurt(DamageSource damagesource, float amount) {
        if (damagesource.is(DamageTypes.IN_FIRE)) {
            return false;
        } else if (damagesource.getDirectEntity() instanceof AbstractArrow) {
            return false;
        } else if (damagesource.getDirectEntity() instanceof ThrownPotion
            || damagesource.getDirectEntity() instanceof AreaEffectCloud
            || damagesource.typeHolder().is(NeoForgeMod.POISON_DAMAGE)) {
            return false;
        } else if (damagesource.is(DamageTypes.FALL)) {
            return false;
        } else if (damagesource.is(DamageTypes.CACTUS)) {
            return false;
        } else if (damagesource.is(DamageTypes.DROWN)) {
            return false;
        } else if (damagesource.is(DamageTypes.LIGHTNING_BOLT)) {
            return false;
        } else if (damagesource.is(DamageTypes.EXPLOSION) || damagesource.is(DamageTypes.PLAYER_EXPLOSION)) {
            return false;
        } else if (damagesource.is(DamageTypes.TRIDENT)) {
            return false;
        } else if (damagesource.is(DamageTypes.FALLING_ANVIL)) {
            return false;
        } else if (damagesource.is(DamageTypes.DRAGON_BREATH)) {
            return false;
        } else {
            return !damagesource.is(DamageTypes.WITHER) && !damagesource.is(DamageTypes.WITHER_SKULL) ? super.hurt(damagesource, amount) : false;
        }
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return true;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putInt("Datasize", this.getEntityData().get(DATA_size));
        compound.putBoolean("Charging", this.getEntityData().get(DATA_charging));
        compound.putInt("MergeCooldown", this.mergeCooldown);
        compound.putInt("DeletionCooldown", this.deletionCooldown);
        if (this.ownerUUID != null) {
            compound.putUUID("OwnerUUID", this.ownerUUID);
        }

        if (this.targetDirection != null) {
            compound.putDouble("TargetDirX", this.targetDirection.x);
            compound.putDouble("TargetDirY", this.targetDirection.y);
            compound.putDouble("TargetDirZ", this.targetDirection.z);
        }

        if (this.initialVelocity != null) {
            compound.putDouble("InitVelX", this.initialVelocity.x);
            compound.putDouble("InitVelY", this.initialVelocity.y);
            compound.putDouble("InitVelZ", this.initialVelocity.z);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        if (compound.contains("Datasize")) {
            this.getEntityData().set(DATA_size, compound.getInt("Datasize"));
        }

        if (compound.contains("Charging")) {
            this.getEntityData().set(DATA_charging, compound.getBoolean("Charging"));
        }

        if (compound.contains("MergeCooldown")) {
            this.mergeCooldown = compound.getInt("MergeCooldown");
        }

        if (compound.contains("DeletionCooldown")) {
            this.deletionCooldown = compound.getInt("DeletionCooldown");
        }

        if (compound.hasUUID("OwnerUUID")) {
            this.ownerUUID = compound.getUUID("OwnerUUID");
        }

        if (compound.contains("TargetDirX")) {
            this.targetDirection = new Vec3(compound.getDouble("TargetDirX"), compound.getDouble("TargetDirY"), compound.getDouble("TargetDirZ"));
        }

        if (compound.contains("InitVelX")) {
            this.initialVelocity = new Vec3(compound.getDouble("InitVelX"), compound.getDouble("InitVelY"), compound.getDouble("InitVelZ"));
        }
    }

    @Override
    protected void checkFallDamage(double y, boolean onGroundIn, BlockState state, BlockPos pos) {
    }

    @Override
    public void setNoGravity(boolean ignored) {
        super.setNoGravity(true);
    }

    public void setOwner(Entity owner) {
        if (owner != null) {
            this.ownerUUID = owner.getUUID();
        }
    }

    public Entity getOwner() {
        return this.ownerUUID != null && this.level() != null ? this.level().getPlayerByUUID(this.ownerUUID) : null;
    }

    public void setTargetDirection(Vec3 direction) {
        this.targetDirection = direction.normalize();
    }

    public void setInitialVelocity(Vec3 velocity) {
        this.initialVelocity = velocity;
    }

    public void setCharging(boolean charging) {
        this.getEntityData().set(DATA_charging, charging);
    }

    public boolean isCharging() {
        return this.getEntityData().get(DATA_charging);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        this.setNoGravity(true);
        if (!this.level().isClientSide()) {
            if (this.mergeCooldown > 0) {
                this.mergeCooldown--;
            }

            if (this.deletionCooldown > 0) {
                this.deletionCooldown--;
            }

            this.maintainMinimumHeight();
            boolean charging = this.getEntityData().get(DATA_charging);
            if (charging) {
                this.setDeltaMovement(Vec3.ZERO);
            } else {
                int currentSize = this.getEntityData().get(DATA_size);
                if (currentSize > 0 && this.tickCount % 20 == 0) {
                    double decayRate = 1.0 / Math.max(1.0, Math.sqrt(currentSize));
                    if (this.random.nextDouble() < decayRate) {
                        this.getEntityData().set(DATA_size, Math.max(0, currentSize - 1));
                    }
                }

                if (currentSize <= 0) {
                    this.discard();
                    return;
                }

                if (this.initialVelocity != null) {
                    Vec3 currentVel = this.getDeltaMovement();
                    Vec3 newVel = new Vec3(
                        this.lerp(currentVel.x, this.initialVelocity.x, 0.1), currentVel.y, this.lerp(currentVel.z, this.initialVelocity.z, 0.1)
                    );
                    this.setDeltaMovement(newVel);
                }

                int mySize = this.getEntityData().get(DATA_size);
                double searchRadius = Math.min(50.0 + mySize * 0.5, 100.0);
                AABB searchBox = this.getBoundingBox().inflate(searchRadius);

                for (BlackholeEntity other : this.level()
                    .getEntitiesOfClass(BlackholeEntity.class, searchBox, e -> e != this && e.isAlive() && !e.isCharging())) {
                    if (other.isAlive() && !other.isRemoved()) {
                        int otherSize = other.getEntityData().get(DATA_size);
                        double distance = this.distanceTo(other);
                        if (distance < 0.1) {
                            distance = 0.1;
                        }

                        if (distance < 4.0 && this.mergeCooldown <= 0) {
                            if (mySize > otherSize) {
                                int newSize = mySize + otherSize;
                                this.getEntityData().set(DATA_size, newSize);
                                other.discard();
                                this.mergeCooldown = 10;
                            } else if (mySize == otherSize && this.getId() > other.getId()) {
                                int newSize = mySize + otherSize;
                                this.getEntityData().set(DATA_size, newSize);
                                other.discard();
                                this.mergeCooldown = 10;
                            }
                        } else if (distance < searchRadius) {
                            Vec3 toOther = other.position().subtract(this.position());
                            Vec3 direction = toOther.normalize();
                            double distanceSquared = Math.max(1.0, distance * distance);
                            double myMass = mySize * mySize;
                            double otherMass = otherSize * otherSize;
                            double baseForce = myMass * otherMass / (distanceSquared * 10000.0);
                            baseForce = Math.min(baseForce, 0.5);
                            double myAcceleration = baseForce / Math.max(1.0, myMass);
                            Vec3 myForce = direction.scale(myAcceleration);
                            Vec3 myVel = this.getDeltaMovement();
                            Vec3 newMyVel = myVel.add(myForce);
                            double mySpeed = newMyVel.length();
                            if (mySpeed > 2.0) {
                                newMyVel = newMyVel.normalize().scale(2.0);
                            }

                            this.setDeltaMovement(newMyVel);
                            double otherAcceleration = baseForce / Math.max(1.0, otherMass);
                            Vec3 otherForce = direction.scale(-otherAcceleration);
                            Vec3 otherVel = other.getDeltaMovement();
                            Vec3 newOtherVel = otherVel.add(otherForce);
                            double otherSpeed = newOtherVel.length();
                            if (otherSpeed > 2.0) {
                                newOtherVel = newOtherVel.normalize().scale(2.0);
                            }

                            other.setDeltaMovement(newOtherVel);
                        }
                    }
                }

                this.attractNearbyEntities();
                if (this.deletionCooldown <= 0) {
                    this.deleteNearbyEntities();
                    this.deletionCooldown = 5;
                }
            }
        }
    }

    private void attractNearbyEntities() {
        int size = this.getEntityData().get(DATA_size);
        double attractionRadius = Math.min(10.0 + size * 0.3, 50.0);
        AABB attractionBox = this.getBoundingBox().inflate(attractionRadius);
        List<Entity> nearbyEntities = this.level().getEntities(this, attractionBox, e -> e.isAlive() && !(e instanceof BlackholeEntity));
        Vec3 blackholePos = this.position().add(0.0, this.getBbHeight() * 0.5, 0.0);

        for (Entity entity : nearbyEntities) {
            boolean attract = this.shouldAttractEntity(entity);
            if (attract) {
                double distance = this.distanceTo(entity);
                if (!(distance < 1.0)) {
                    double mass = size * size * size;
                    double distanceSquared = distance * distance;
                    double pullStrength = mass * 3.0E-4 / distanceSquared;
                    if (distance < 5.0) {
                        pullStrength *= 5.0 / distance;
                    }

                    float entityWidth = entity.getBbWidth();
                    float entityHeight = entity.getBbHeight();
                    double entityVolume = entityWidth * entityWidth * entityHeight;
                    double resistance = Math.max(0.5, Math.sqrt(entityVolume));
                    pullStrength /= resistance;
                    pullStrength = Math.min(pullStrength, 2.0);
                    Vec3 entityPos = entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0);
                    Vec3 toBlackhole = blackholePos.subtract(entityPos);
                    Vec3 direction = toBlackhole.normalize();
                    Vec3 currentVel = entity.getDeltaMovement();
                    Vec3 pullForce = direction.scale(pullStrength);
                    Vec3 newVel;
                    if (pullStrength > 0.5) {
                        newVel = currentVel.scale(0.3).add(pullForce);
                    } else {
                        newVel = currentVel.add(pullForce);
                    }

                    double maxSpeed = Math.min(5.0, 3.0 + size * 0.01);
                    double speed = newVel.length();
                    if (speed > maxSpeed) {
                        newVel = newVel.normalize().scale(maxSpeed);
                    }

                    entity.setDeltaMovement(newVel);
                    entity.hurtMarked = true;
                    entity.fallDistance = 0.0F;
                }
            }
        }
    }

    private boolean shouldAttractEntity(Entity entity) {
        if (!(entity instanceof Player)) {
            return true;
        }

        boolean isSurvivalOrAdventure = this.checkGamemode(entity, GameType.SURVIVAL) || this.checkGamemode(entity, GameType.ADVENTURE);
        if (!isSurvivalOrAdventure) {
            return false;
        }

        if (entity instanceof Player player) {
            boolean hasGauntlet = player.getInventory().contains(new ItemStack(MinefinityGauntletModItems.INFINITY_GAUNTLET.get()));
            if (hasGauntlet) {
                return false;
            }
        }

        return true;
    }

    private boolean checkGamemode(Entity entity, GameType gameType) {
        if (entity instanceof ServerPlayer serverPlayer) {
            return serverPlayer.gameMode.getGameModeForPlayer() == gameType;
        } else if (entity.level().isClientSide() && entity instanceof Player player) {
            PlayerInfo info = Minecraft.getInstance().getConnection().getPlayerInfo(player.getGameProfile().getId());
            return info != null && info.getGameMode() == gameType;
        } else {
            return false;
        }
    }

    private void deleteNearbyEntities() {
        int size = this.getEntityData().get(DATA_size);
        float visualRadius = 0.5F + size * 0.115F;
        double deletionRadius = visualRadius * 0.5;
        deletionRadius = Math.min(deletionRadius, 15.0);
        int maxEntitiesPerTick = 20;
        int deletedCount = 0;
        int massGained = 0;
        AABB deletionBox = this.getBoundingBox().inflate(deletionRadius);
        List<Entity> nearbyEntities = this.level().getEntities(this, deletionBox, e -> e.isAlive() && !(e instanceof BlackholeEntity));
        ServerPlayer owner = this.getOwner() instanceof ServerPlayer player ? player : null;

        for (Entity entity : nearbyEntities) {
            if (deletedCount >= maxEntitiesPerTick) {
                break;
            }

            double distance = this.distanceTo(entity);
            if (distance <= deletionRadius) {
                try {
                    boolean shouldKill = this.shouldAttractEntity(entity);
                    if (shouldKill || !(entity instanceof Player)) {
                        float width = entity.getBbWidth();
                        float height = entity.getBbHeight();
                        double volume = width * width * height;
                        int massToAdd = Math.max(1, (int)(volume * 2.0));
                        massToAdd = Math.min(massToAdd, 50);
                        massGained += massToAdd;
                        if (entity instanceof Player player) {
                            player.hurt(this.level().damageSources().fellOutOfWorld(), Float.MAX_VALUE);
                            entity.discard();
                        } else {
                            DespawnAttackCredit.discard(owner, entity);
                        }

                        deletedCount++;
                    }
                } catch (Exception var22) {
                }
            }
        }

        if (massGained > 0) {
            int currentSize = this.getEntityData().get(DATA_size);
            this.getEntityData().set(DATA_size, currentSize + massGained);
        }
    }

    private void maintainMinimumHeight() {
        int size = this.getEntityData().get(DATA_size);
        double minHeight = 2.0 + size * 0.02;
        BlockPos groundPos = this.findGroundBelow();
        if (groundPos != null) {
            double minY = groundPos.getY() + minHeight;
            double currentY = this.position().y;
            if (currentY < minY) {
                Vec3 currentVel = this.getDeltaMovement();
                double yDiff = minY - currentY;
                double yVel = Math.min(0.3, yDiff * 0.15);
                this.setDeltaMovement(currentVel.x, yVel, currentVel.z);
            }
        }
    }

    private BlockPos findGroundBelow() {
        BlockPos currentPos = this.blockPosition();

        for (int i = 0; i < 256; i++) {
            BlockPos checkPos = currentPos.below(i);
            if (checkPos.getY() < this.level().getMinBuildHeight()) {
                break;
            }

            BlockState state = this.level().getBlockState(checkPos);
            if (!state.isAir() && state.isSolid()) {
                return checkPos;
            }
        }

        return new BlockPos(currentPos.getX(), this.level().getMinBuildHeight(), currentPos.getZ());
    }

    private double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    public static void init(RegisterSpawnPlacementsEvent event) {
    }

    public static net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder createAttributes() {
        net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder builder = Mob.createMobAttributes();
        builder = builder.add(Attributes.MOVEMENT_SPEED, 0.3);
        builder = builder.add(Attributes.MAX_HEALTH, 10.0);
        builder = builder.add(Attributes.ARMOR, 0.0);
        builder = builder.add(Attributes.ATTACK_DAMAGE, 3.0);
        builder = builder.add(Attributes.FOLLOW_RANGE, 16.0);
        builder = builder.add(Attributes.STEP_HEIGHT, 0.6);
        return builder.add(Attributes.FLYING_SPEED, 0.3);
    }
}
