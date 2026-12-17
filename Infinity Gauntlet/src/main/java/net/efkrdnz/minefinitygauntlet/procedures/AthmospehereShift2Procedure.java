package net.efkrdnz.minefinitygauntlet.procedures;

import com.mojang.blaze3d.shaders.FogShape;
import javax.annotation.Nullable;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer.FogMode;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent.RenderFog;

@EventBusSubscriber(Dist.CLIENT)
public class AthmospehereShift2Procedure {
    public static RenderFog provider = null;

    public static void setDistance(float start, float end) {
        provider.setNearPlaneDistance(start);
        provider.setFarPlaneDistance(end);
        if (!provider.isCanceled()) {
            provider.setCanceled(true);
        }
    }

    public static void setShape(FogShape shape) {
        provider.setFogShape(shape);
        if (!provider.isCanceled()) {
            provider.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void renderFog(RenderFog event) {
        provider = event;
        if (provider.getMode() == FogMode.FOG_TERRAIN) {
            ClientLevel level = Minecraft.getInstance().level;
            Entity entity = provider.getCamera().getEntity();
            if (level != null && entity != null) {
                Vec3 pos = entity.getPosition((float)provider.getPartialTick());
                execute(provider, level, level.dimension(), entity);
            }
        }
    }

    public static void execute(LevelAccessor world, ResourceKey<Level> dimension, Entity entity) {
        execute(null, world, dimension, entity);
    }

    private static void execute(@Nullable Event event, LevelAccessor world, ResourceKey<Level> dimension, Entity entity) {
        if (dimension != null && entity != null) {
            if (MinefinityGauntletModVariables.MapVariables.get(world).colorshift && dimension == entity.level().dimension()) {
                setDistance(5.0F, 20.0F);
            }
        }
    }
}
