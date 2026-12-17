package net.efkrdnz.minefinityironman.client.weaponfx;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.io.IOException;
import net.efkrdnz.minefinityironman.MinefinityIronmanMod;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

public final class WeaponEnergyShader {
    private static ShaderInstance shader;

    private WeaponEnergyShader() {
    }

    public static void registerShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(
                new ShaderInstance(
                    event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "weapon_energy"),
                    DefaultVertexFormat.POSITION_TEX_COLOR
                ),
                loaded -> shader = loaded
            );
        } catch (IOException exception) {
            shader = null;
            MinefinityIronmanMod.LOGGER.error("Could not load Iron Man weapon energy shader", exception);
        }
    }

    public static ShaderInstance shader() {
        return shader;
    }
}
