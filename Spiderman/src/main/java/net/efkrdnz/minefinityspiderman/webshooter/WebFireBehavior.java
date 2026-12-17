package net.efkrdnz.minefinityspiderman.webshooter;

import net.minecraft.server.level.ServerPlayer;

@FunctionalInterface
public interface WebFireBehavior {
    boolean fire(ServerPlayer var1, WebShooterArm var2, WebType var3);
}
