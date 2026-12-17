package net.efkrdnz.minefinityspiderman.webshooter.type;

import net.efkrdnz.minefinityspiderman.network.SymbioteReachPayload;
import net.efkrdnz.minefinityspiderman.restraint.WebRestraintHandler;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.efkrdnz.minefinityspiderman.webshooter.WebType;
import net.efkrdnz.minefinityspiderman.webshooter.WebTypeRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.neoforge.network.PacketDistributor;

public final class SymbioteWebTypes {
    private static final double REACH = 8.0;
    private static final double LASH_DAMAGE_SCALE = 0.7;
    private static final double LASH_PULL = 0.55;
    private static final double COIL_STRANDS = 1.4;
    private static final double COIL_DRAG = 0.32;
    private static boolean registered;

    private SymbioteWebTypes() {
    }

    public static synchronized void register() {
        if (!registered) {
            registered = true;
            WebTypeRegistry.register(
                WebType.builder(id("symbiote_lash"), SymbioteWebTypes::lash)
                    .displayName(Component.translatable("web_type.minefinity_spiderman.symbiote_lash"))
                    .description(Component.translatable("web_type.minefinity_spiderman.symbiote_lash.description"))
                    .icon(() -> new ItemStack(Items.BLACK_DYE))
                    .cooldownTicks(16)
                    .substituteOnly()
                    .build()
            );
            WebTypeRegistry.register(
                WebType.builder(id("symbiote_coil"), SymbioteWebTypes::coil)
                    .displayName(Component.translatable("web_type.minefinity_spiderman.symbiote_coil"))
                    .description(Component.translatable("web_type.minefinity_spiderman.symbiote_coil.description"))
                    .icon(() -> new ItemStack(Items.INK_SAC))
                    .cooldownTicks(12)
                    .substituteOnly()
                    .build()
            );
        }
    }

    private static boolean lash(ServerPlayer player, WebShooterArm arm, WebType type) {
        SymbioteWebTypes.Reach reach = reachOut(player, arm);
        show(player, arm, reach.point());
        if (reach.target() == null) {
            play(player, SoundEvents.SLIME_SQUISH, 0.9F);
            return true;
        } else {
            double damage = player.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.7;
            reach.target().hurt(player.damageSources().playerAttack(player), (float)damage);
            haul(player, reach.target(), 0.55);
            play(player, SoundEvents.SLIME_ATTACK, 1.0F);
            return true;
        }
    }

    private static boolean coil(ServerPlayer player, WebShooterArm arm, WebType type) {
        SymbioteWebTypes.Reach reach = reachOut(player, arm);
        show(player, arm, reach.point());
        if (reach.target() == null) {
            play(player, SoundEvents.SLIME_SQUISH, 0.8F);
            return true;
        } else {
            WebRestraintHandler.applyRestraint(reach.target(), 1.4);
            haul(player, reach.target(), 0.32);
            play(player, SoundEvents.SLIME_BLOCK_PLACE, 0.9F);
            return true;
        }
    }

    private static SymbioteWebTypes.Reach reachOut(ServerPlayer player, WebShooterArm arm) {
        Vec3 origin = SpidermanWebTypes.wristPosition(player, arm);
        Vec3 aim = player.getEyePosition().add(player.getLookAngle().scale(8.0));
        Vec3 limit = aim;
        if (player.level() instanceof ServerLevel level) {
            BlockHitResult blocked = level.clip(new ClipContext(player.getEyePosition(), aim, Block.COLLIDER, Fluid.NONE, player));
            if (blocked.getType() == Type.BLOCK) {
                limit = blocked.getLocation();
            }
        }

        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
            player, player.getEyePosition(), limit, new AABB(player.getEyePosition(), limit).inflate(1.0), SymbioteWebTypes::strikeable, 64.0
        );
        return hit != null && hit.getEntity() instanceof LivingEntity living
            ? new SymbioteWebTypes.Reach(hit.getLocation(), living, origin)
            : new SymbioteWebTypes.Reach(limit, null, origin);
    }

    private static boolean strikeable(Entity entity) {
        return entity instanceof LivingEntity && entity.isAlive() && !entity.isSpectator() && entity.isPickable();
    }

    private static void haul(ServerPlayer player, LivingEntity target, double strength) {
        Vec3 toPlayer = player.position().subtract(target.position());
        if (!(toPlayer.lengthSqr() < 1.0E-4)) {
            target.setDeltaMovement(target.getDeltaMovement().add(toPlayer.normalize().scale(strength)).add(0.0, strength * 0.35, 0.0));
            target.hurtMarked = true;
        }
    }

    private static void show(ServerPlayer player, WebShooterArm arm, Vec3 point) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new SymbioteReachPayload(player.getId(), arm, point.x, point.y, point.z));
    }

    private static void play(ServerPlayer player, SoundEvent sound, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 0.7F, pitch);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", path);
    }

    private record Reach(Vec3 point, LivingEntity target, Vec3 origin) {
    }
}
