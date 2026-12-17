package net.efkrdnz.minefinitygauntlet.client.erasure;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.io.IOException;
import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

@EventBusSubscriber(modid = "minefinity_gauntlet", value = Dist.CLIENT, bus = Bus.MOD)
public final class EntityErasureShader {
    private static ShaderInstance shader;

    private EntityErasureShader() {
    }

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(
                new ShaderInstance(
                    event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "entity_erasure"), DefaultVertexFormat.NEW_ENTITY
                ),
                loaded -> shader = loaded
            );
        } catch (IOException exception) {
            shader = null;
            MinefinityGauntletMod.LOGGER.error("Could not load entity erasure shader", exception);
        }
    }

    public static ShaderInstance shader() {
        return shader;
    }
}
