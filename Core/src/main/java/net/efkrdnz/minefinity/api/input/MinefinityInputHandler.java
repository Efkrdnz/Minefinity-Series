package net.efkrdnz.minefinity.api.input;

import net.minecraft.server.level.ServerPlayer;

@FunctionalInterface
public interface MinefinityInputHandler {
    MinefinityInputResult handle(ServerPlayer var1, MinefinityInputAction var2);
}
