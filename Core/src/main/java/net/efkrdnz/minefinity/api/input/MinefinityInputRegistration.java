package net.efkrdnz.minefinity.api.input;

import net.minecraft.resources.ResourceLocation;

public interface MinefinityInputRegistration extends AutoCloseable {
    ResourceLocation id();

    boolean isRegistered();

    @Override
    void close();
}
