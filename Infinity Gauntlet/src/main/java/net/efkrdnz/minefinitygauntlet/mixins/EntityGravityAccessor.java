package net.efkrdnz.minefinitygauntlet.mixins;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Entity.class)
public interface EntityGravityAccessor {
    @Invoker("getGravity")
    double minefinity$getGravity();
}
