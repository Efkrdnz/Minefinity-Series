package net.efkrdnz.minefinityspiderman.webshooter.type;

import net.efkrdnz.minefinityspiderman.entity.WebProjectileEntity;
import net.efkrdnz.minefinityspiderman.server.WebLinkHandler;
import net.efkrdnz.minefinityspiderman.server.WebStretchHandler;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.efkrdnz.minefinityspiderman.webshooter.WebType;
import net.efkrdnz.minefinityspiderman.webshooter.WebTypeRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class SpidermanWebTypes {
    private static final float PROJECTILE_SPEED = 2.2F;
    private static final float PROJECTILE_INACCURACY = 0.6F;
    private static final double WRIST_FORWARD = 0.5;
    private static final double WRIST_SIDE = 0.32;
    private static final double WRIST_DROP = 0.22;
    private static boolean registered;

    private SpidermanWebTypes() {
    }

    public static synchronized void register() {
        if (!registered) {
            registered = true;
            WebTypeRegistry.register(
                WebType.builder(id("restraining_web"), (player, arm, type) -> fireWeb(player, arm, 1.0, 0.0F))
                    .displayName(Component.translatable("web_type.minefinity_spiderman.restraining_web"))
                    .description(Component.translatable("web_type.minefinity_spiderman.restraining_web.description"))
                    .icon(() -> new ItemStack(Items.COBWEB))
                    .cooldownTicks(10)
                    .build()
            );
            WebTypeRegistry.register(
                WebType.builder(id("attack_web"), (player, arm, type) -> fireWeb(player, arm, 1.0, 4.0F))
                    .displayName(Component.translatable("web_type.minefinity_spiderman.attack_web"))
                    .description(Component.translatable("web_type.minefinity_spiderman.attack_web.description"))
                    .icon(() -> new ItemStack(Items.STRING))
                    .cooldownTicks(14)
                    .build()
            );
            WebTypeRegistry.register(
                WebType.builder(id("link_web"), (player, arm, type) -> WebLinkHandler.beginLink(player, arm))
                    .onRelease((player, arm, type, heldTicks) -> WebLinkHandler.completeLink(player, arm))
                    .displayName(Component.translatable("web_type.minefinity_spiderman.link_web"))
                    .description(Component.translatable("web_type.minefinity_spiderman.link_web.description"))
                    .icon(() -> new ItemStack(Items.LEAD))
                    .cooldownTicks(8)
                    .build()
            );
            WebTypeRegistry.register(
                WebType.builder(id("stretchy_web"), (player, arm, type) -> WebStretchHandler.anchor(player, arm))
                    .onRelease((player, arm, type, heldTicks) -> WebStretchHandler.release(player, arm))
                    .displayName(Component.translatable("web_type.minefinity_spiderman.stretchy_web"))
                    .description(Component.translatable("web_type.minefinity_spiderman.stretchy_web.description"))
                    .icon(() -> new ItemStack(Items.SLIME_BALL))
                    .cooldownTicks(6)
                    .build()
            );
        }
    }

    private static boolean fireWeb(ServerPlayer player, WebShooterArm arm, double strands, float damage) {
        WebProjectileEntity projectile = new WebProjectileEntity(player.level(), player, strands, damage);
        projectile.setPos(wristPosition(player, arm));
        projectile.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 2.2F, 0.6F);
        if (!player.level().addFreshEntity(projectile)) {
            return false;
        }

        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.6F, 1.7F);
        return true;
    }

    static Vec3 wristPosition(ServerPlayer player, WebShooterArm arm) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z);
        flat = flat.lengthSqr() < 0.001 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
        Vec3 right = new Vec3(-flat.z, 0.0, flat.x);
        double side = arm == WebShooterArm.RIGHT ? 0.32 : -0.32;
        return player.getEyePosition().add(look.scale(0.5)).add(right.scale(side)).add(0.0, -0.22, 0.0);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", path);
    }
}
