package net.efkrdnz.minefinityspiderman.client.entity;

import net.efkrdnz.minefinityspiderman.client.suit.SpidermanSuitLayer;
import net.efkrdnz.minefinityspiderman.registry.SpidermanEntities;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin.Model;
import net.neoforged.neoforge.client.event.EntityRenderersEvent.AddLayers;
import net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers;

public final class SpidermanEntityRenderers {
    private SpidermanEntityRenderers() {
    }

    public static void registerRenderers(RegisterRenderers event) {
        event.registerEntityRenderer(SpidermanEntities.WEB_PROJECTILE.get(), WebProjectileRenderer::new);
    }

    public static void addLayers(AddLayers event) {
        for (Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new SpidermanSuitLayer(renderer));
                renderer.addLayer(new WebSwingHandLayer(renderer));
            }
        }
    }
}
