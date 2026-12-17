package net.efkrdnz.minefinitygauntlet.mixins;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.function.Supplier;
import net.efkrdnz.minefinitygauntlet.client.erasure.EntityErasureRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(RenderSystem.class)
public abstract class EntityErasureShaderMixin {
    @ModifyVariable(method = "setShader", at = @At("HEAD"), argsOnly = true)
    private static Supplier<ShaderInstance> minefinityGauntlet$useErasureShader(Supplier<ShaderInstance> requested) {
        return EntityErasureRenderer.overrideShader(requested);
    }
}
