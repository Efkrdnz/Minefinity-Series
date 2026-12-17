package net.efkrdnz.minefinityspiderman.restraint;

import net.efkrdnz.minefinityspiderman.registry.SpidermanAttachments;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent.Post;

@EventBusSubscriber(modid = "minefinity_spiderman")
public final class WebRestraintHandler {
    private static final ResourceLocation SPEED_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "web_restraint");
    private static final double MIN_EFFECT_RATIO = 0.05;
    private static final double LOCKED_RATIO = 0.98;
    private static final int MAX_PLAYER_SLOWNESS_AMPLIFIER = 3;
    private static final int PLAYER_SLOWNESS_REFRESH_TICKS = 25;

    private WebRestraintHandler() {
    }

    public static double applyRestraint(LivingEntity target, double strands) {
        if (target != null && target.isAlive() && !(strands <= 0.0)) {
            int now = target.tickCount;
            WebRestraint updated = restraint(target).add(target, strands, now);
            target.setData(SpidermanAttachments.WEB_RESTRAINT.get(), updated);
            double ratio = updated.ratio(target);
            applyEffects(target, ratio);
            spawnWebParticles(target, ratio);
            return ratio;
        } else {
            return 0.0;
        }
    }

    public static void holdRestraint(LivingEntity target, double minimumLoad) {
        if (target != null && target.isAlive() && !(minimumLoad <= 0.0)) {
            WebRestraint current = restraint(target);
            double held = Math.max(current.load(), minimumLoad);
            target.setData(SpidermanAttachments.WEB_RESTRAINT.get(), new WebRestraint(held, target.tickCount));
            applyEffects(target, new WebRestraint(held, target.tickCount).ratio(target));
        }
    }

    public static WebRestraint restraint(LivingEntity target) {
        return target.getData(SpidermanAttachments.WEB_RESTRAINT.get());
    }

    public static double restraintRatio(LivingEntity target) {
        return restraint(target).ratio(target);
    }

    public static boolean isLocked(LivingEntity target) {
        return !(target instanceof Player) && restraintRatio(target) >= 0.98;
    }

    @SubscribeEvent
    public static void onEntityTick(Post event) {
        if (event.getEntity() instanceof LivingEntity target && !target.level().isClientSide) {
            WebRestraint current = restraint(target);
            if (current.isActive()) {
                WebRestraint decayed = current.decayed(target.tickCount);
                if (decayed != current) {
                    target.setData(SpidermanAttachments.WEB_RESTRAINT.get(), decayed);
                }

                double ratio = decayed.ratio(target);
                applyEffects(target, ratio);
                if (ratio >= 0.98 && !(target instanceof Player)) {
                    Vec3 movement = target.getDeltaMovement();
                    target.setDeltaMovement(0.0, Math.min(0.0, movement.y), 0.0);
                    target.hurtMarked = true;
                }
            }
        }
    }

    private static void applyEffects(LivingEntity target, double ratio) {
        if (target instanceof Player player) {
            applyPlayerSlowness(player, ratio);
        } else {
            applyMobSlowdown(target, ratio);
        }
    }

    private static void applyPlayerSlowness(Player player, double ratio) {
        if (ratio < 0.05) {
            clearSpeedModifier(player);
        } else {
            int amplifier = Math.clamp((int)Math.floor(ratio * 4.0), 0, 3);
            MobEffectInstance existing = player.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            if (existing == null || existing.getAmplifier() <= amplifier || existing.getDuration() <= 25) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, amplifier, false, true, true));
            }
        }
    }

    private static void applyMobSlowdown(LivingEntity target, double ratio) {
        AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            if (ratio < 0.05) {
                speed.removeModifier(SPEED_MODIFIER_ID);
            } else {
                AttributeModifier modifier = new AttributeModifier(SPEED_MODIFIER_ID, -ratio, Operation.ADD_MULTIPLIED_TOTAL);
                AttributeModifier existing = speed.getModifier(SPEED_MODIFIER_ID);
                if (existing == null || existing.amount() != modifier.amount()) {
                    speed.addOrUpdateTransientModifier(modifier);
                }
            }
        }
    }

    private static void clearSpeedModifier(LivingEntity target) {
        AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(SPEED_MODIFIER_ID);
        }
    }

    private static void spawnWebParticles(LivingEntity target, double ratio) {
        if (target.level() instanceof ServerLevel level) {
            int var5 = 3 + (int)(ratio * 9.0);
            level.sendParticles(
                ParticleTypes.ITEM_COBWEB,
                target.getX(),
                target.getY() + target.getBbHeight() * 0.5,
                target.getZ(),
                var5,
                target.getBbWidth() * 0.4,
                target.getBbHeight() * 0.35,
                target.getBbWidth() * 0.4,
                0.01
            );
        }
    }
}
