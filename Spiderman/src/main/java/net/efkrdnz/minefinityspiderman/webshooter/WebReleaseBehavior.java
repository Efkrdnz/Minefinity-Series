package net.efkrdnz.minefinityspiderman.webshooter;

import net.minecraft.server.level.ServerPlayer;

@FunctionalInterface
public interface WebReleaseBehavior {
    boolean release(ServerPlayer var1, WebShooterArm var2, WebType var3, int var4);
}
