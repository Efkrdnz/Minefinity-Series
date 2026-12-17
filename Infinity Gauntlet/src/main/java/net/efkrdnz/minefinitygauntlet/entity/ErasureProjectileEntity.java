package net.efkrdnz.minefinitygauntlet.entity;

import net.efkrdnz.minefinitygauntlet.ability.DespawnAttackCredit;
import net.efkrdnz.minefinitygauntlet.beam.BeamOrigin;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModEntities;
import net.efkrdnz.minefinitygauntlet.network.EntityErasureNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.SynchedEntityData.Builder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public final class ErasureProjectileEntity extends ThrowableProjectile {
    private static final EntityDataAccessor<Integer> DATA_STYLE = SynchedEntityData.defineId(ErasureProjectileEntity.class, EntityDataSerializers.INT);
    private static final int MAX_LIFETIME_TICKS = 60;

    public ErasureProjectileEntity(EntityType<? extends ErasureProjectileEntity> type, Level level) {
        super(type, level);
    }

    private ErasureProjectileEntity(Level level, LivingEntity owner, EntityErasureNetwork.Style style) {
        super(MinefinityGauntletModEntities.ERASURE_PROJECTILE.get(), owner, level);
        this.setStyle(style);
    }

    public static ErasureProjectileEntity shoot(ServerLevel level, ServerPlayer owner, EntityErasureNetwork.Style style) {
        ErasureProjectileEntity projectile = new ErasureProjectileEntity(level, owner, style);
        Vec3 direction = owner.getLookAngle().normalize();
        Vec3 start = BeamOrigin.worldPalm(owner, direction, 1.0F).add(direction.scale(0.28));
        projectile.setPos(start.x, start.y, start.z);
        projectile.shoot(direction.x, direction.y, direction.z, 2.65F, 0.18F);
        level.addFreshEntity(projectile);
        return projectile;
    }

    @Override
    protected void defineSynchedData(Builder builder) {
        builder.define(DATA_STYLE, EntityErasureNetwork.Style.TIME.id());
    }

    public EntityErasureNetwork.Style style() {
        return EntityErasureNetwork.Style.byId(this.getEntityData().get(DATA_STYLE));
    }

    public void setStyle(EntityErasureNetwork.Style style) {
        this.getEntityData()
            .set(DATA_STYLE, style == EntityErasureNetwork.Style.REALITY ? EntityErasureNetwork.Style.REALITY.id() : EntityErasureNetwork.Style.TIME.id());
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide() && this.tickCount >= 60) {
            this.discard();
        }
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (this.level() instanceof ServerLevel serverLevel) {
            if (hit.getEntity() instanceof LivingEntity living && !(living instanceof ServerPlayer) && living.isAlive()) {
                long seed = living.getUUID().getMostSignificantBits() ^ living.getUUID().getLeastSignificantBits() ^ serverLevel.getGameTime();
                EntityErasureNetwork.Style erasureStyle = this.style() == EntityErasureNetwork.Style.REALITY
                    ? EntityErasureNetwork.Style.REALITY
                    : EntityErasureNetwork.Style.TIME;
                EntityErasureNetwork.erase(living, erasureStyle, erasureStyle == EntityErasureNetwork.Style.TIME ? 44 : 48, seed);
                serverLevel.playSound(
                    (Player)null,
                    living.blockPosition(),
                    erasureStyle == EntityErasureNetwork.Style.TIME ? SoundEvents.BEACON_DEACTIVATE : SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(),
                    SoundSource.PLAYERS,
                    1.35F,
                    erasureStyle == EntityErasureNetwork.Style.TIME ? 1.55F : 0.72F
                );
                DespawnAttackCredit.discard(this.getOwner() instanceof ServerPlayer player ? player : null, living);
            }

            this.discard();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        if (!this.level().isClientSide()) {
            this.level()
                .playSound(
                    (Player)null,
                    hit.getBlockPos(),
                    SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.PLAYERS,
                    0.55F,
                    this.style() == EntityErasureNetwork.Style.TIME ? 1.65F : 0.78F
                );
            this.discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ErasureStyle", this.style().id());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setStyle(EntityErasureNetwork.Style.byId(tag.getInt("ErasureStyle")));
    }
}
