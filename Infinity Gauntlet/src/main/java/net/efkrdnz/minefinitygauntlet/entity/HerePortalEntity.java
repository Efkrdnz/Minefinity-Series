package net.efkrdnz.minefinitygauntlet.entity;

import net.efkrdnz.minefinitygauntlet.procedures.HerePortalOnEntityTickUpdateProcedure;
import net.efkrdnz.minefinitygauntlet.procedures.HerePortalRightClickedOnEntityProcedure;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.SynchedEntityData.Builder;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;

public class HerePortalEntity extends PathfinderMob {
    public static final EntityDataAccessor<String> DATA_master = SynchedEntityData.defineId(HerePortalEntity.class, EntityDataSerializers.STRING);
    public static final EntityDataAccessor<Integer> DATA_life = SynchedEntityData.defineId(HerePortalEntity.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Integer> DATA_maxlife = SynchedEntityData.defineId(HerePortalEntity.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<String> DATA_type = SynchedEntityData.defineId(HerePortalEntity.class, EntityDataSerializers.STRING);
    public static final EntityDataAccessor<Integer> DATA_radius = SynchedEntityData.defineId(HerePortalEntity.class, EntityDataSerializers.INT);

    public HerePortalEntity(EntityType<HerePortalEntity> type, Level world) {
        super(type, world);
        this.xpReward = 0;
        this.setNoAi(true);
        this.setPersistenceRequired();
        this.moveControl = new FlyingMoveControl(this, 10, true);
    }

    @Override
    protected void defineSynchedData(Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_master, "");
        builder.define(DATA_life, 0);
        builder.define(DATA_maxlife, 0);
        builder.define(DATA_type, "");
        builder.define(DATA_radius, 0);
    }

    @Override
    protected PathNavigation createNavigation(Level world) {
        return new FlyingPathNavigation(this, world);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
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
        } else if (damagesource.getDirectEntity() instanceof Player) {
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
        compound.putString("Datamaster", this.entityData.get(DATA_master));
        compound.putInt("Datalife", this.entityData.get(DATA_life));
        compound.putInt("Datamaxlife", this.entityData.get(DATA_maxlife));
        compound.putString("Datatype", this.entityData.get(DATA_type));
        compound.putInt("Dataradius", this.entityData.get(DATA_radius));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        if (compound.contains("Datamaster")) {
            this.entityData.set(DATA_master, compound.getString("Datamaster"));
        }

        if (compound.contains("Datalife")) {
            this.entityData.set(DATA_life, compound.getInt("Datalife"));
        }

        if (compound.contains("Datamaxlife")) {
            this.entityData.set(DATA_maxlife, compound.getInt("Datamaxlife"));
        }

        if (compound.contains("Datatype")) {
            this.entityData.set(DATA_type, compound.getString("Datatype"));
        }

        if (compound.contains("Dataradius")) {
            this.entityData.set(DATA_radius, compound.getInt("Dataradius"));
        }
    }

    @Override
    public InteractionResult mobInteract(Player sourceentity, InteractionHand hand) {
        ItemStack itemstack = sourceentity.getItemInHand(hand);
        InteractionResult retval = InteractionResult.sidedSuccess(this.level().isClientSide());
        super.mobInteract(sourceentity, hand);
        double x = this.getX();
        double y = this.getY();
        double z = this.getZ();
        Entity entity = this;
        Level world = this.level();
        HerePortalRightClickedOnEntityProcedure.execute(entity, sourceentity);
        return retval;
    }

    @Override
    public void baseTick() {
        super.baseTick();
        HerePortalOnEntityTickUpdateProcedure.execute(this.level(), this.getX(), this.getY(), this.getZ(), this);
    }

    @Override
    protected void checkFallDamage(double y, boolean onGroundIn, BlockState state, BlockPos pos) {
    }

    @Override
    public void setNoGravity(boolean ignored) {
        super.setNoGravity(true);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        this.setNoGravity(true);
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
