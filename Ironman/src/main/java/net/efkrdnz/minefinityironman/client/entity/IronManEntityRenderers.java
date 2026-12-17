package net.efkrdnz.minefinityironman.client.entity;

import net.efkrdnz.minefinityironman.client.suit.IronManSuitLayer;
import net.efkrdnz.minefinityironman.registry.MinefinityIronmanEntities;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin.Model;
import net.neoforged.neoforge.client.event.EntityRenderersEvent.AddLayers;
import net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers;

public final class IronManEntityRenderers {
    private IronManEntityRenderers() {
    }

    public static void registerRenderers(RegisterRenderers event) {
        event.registerEntityRenderer(MinefinityIronmanEntities.HOMING_MISSILE.get(), HomingMissileRenderer::new);
        event.registerEntityRenderer(MinefinityIronmanEntities.ARC_PROJECTILE.get(), ArcProjectileRenderer::new);
    }

    public static void addLayers(AddLayers event) {
        for (Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new IronManSuitLayer(renderer));
            }
        }
    }
}
