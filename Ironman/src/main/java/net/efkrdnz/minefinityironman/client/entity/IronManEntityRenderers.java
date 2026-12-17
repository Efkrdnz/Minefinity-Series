package net.efkrdnz.minefinityironman.client.entity;

import net.efkrdnz.minefinityironman.registry.MinefinityIronmanEntities;
import net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers;

public final class IronManEntityRenderers {
    private IronManEntityRenderers() {
    }

    public static void registerRenderers(RegisterRenderers event) {
        event.registerEntityRenderer(MinefinityIronmanEntities.HOMING_MISSILE.get(), HomingMissileRenderer::new);
        event.registerEntityRenderer(MinefinityIronmanEntities.ARC_PROJECTILE.get(), ArcProjectileRenderer::new);
    }
}
