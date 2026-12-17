package net.efkrdnz.minefinitygauntlet.init;

import net.efkrdnz.minefinitygauntlet.client.renderer.BlackholeRenderer;
import net.efkrdnz.minefinitygauntlet.client.renderer.ErasureProjectileRenderer;
import net.efkrdnz.minefinitygauntlet.client.renderer.ExpRenderer;
import net.efkrdnz.minefinitygauntlet.client.renderer.FakeBlockEntityRenderer;
import net.efkrdnz.minefinitygauntlet.client.renderer.HerePortalRenderer;
import net.efkrdnz.minefinitygauntlet.client.renderer.IllusionBlockEntityRenderer;
import net.efkrdnz.minefinitygauntlet.client.renderer.InvRenderer;
import net.efkrdnz.minefinitygauntlet.client.renderer.PortalRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers;

@EventBusSubscriber(bus = Bus.MOD, value = Dist.CLIENT)
public class MinefinityGauntletModEntityRenderers {
    @SubscribeEvent
    public static void registerEntityRenderers(RegisterRenderers event) {
        event.registerBlockEntityRenderer(MinefinityGauntletModBlockEntities.ILLUSION_BLOCK.get(), IllusionBlockEntityRenderer::new);
        event.registerEntityRenderer(MinefinityGauntletModEntities.INV.get(), InvRenderer::new);
        event.registerEntityRenderer(MinefinityGauntletModEntities.EXP.get(), ExpRenderer::new);
        event.registerEntityRenderer(MinefinityGauntletModEntities.PORTAL.get(), PortalRenderer::new);
        event.registerEntityRenderer(MinefinityGauntletModEntities.FAKE_BLOCK_ENTITY.get(), FakeBlockEntityRenderer::new);
        event.registerEntityRenderer(MinefinityGauntletModEntities.HERE_PORTAL.get(), HerePortalRenderer::new);
        event.registerEntityRenderer(MinefinityGauntletModEntities.BLACKHOLE.get(), BlackholeRenderer::new);
        event.registerEntityRenderer(MinefinityGauntletModEntities.ERASURE_PROJECTILE.get(), ErasureProjectileRenderer::new);
    }
}
