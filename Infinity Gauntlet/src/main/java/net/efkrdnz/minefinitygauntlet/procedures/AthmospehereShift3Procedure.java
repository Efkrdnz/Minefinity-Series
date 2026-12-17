package net.efkrdnz.minefinitygauntlet.procedures;

import javax.annotation.Nullable;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent.ComputeFogColor;

@EventBusSubscriber(Dist.CLIENT)
public class AthmospehereShift3Procedure {
    public static ComputeFogColor provider = null;

    public static void setColor(int color) {
        provider.setRed((color >> 16 & 0xFF) / 255.0F);
        provider.setGreen((color >> 8 & 0xFF) / 255.0F);
        provider.setBlue((color & 0xFF) / 255.0F);
    }

    public static void setColor(float level, int color) {
        if (!(level <= 0.0F)) {
            if (level >= 1.0F) {
                provider.setRed((color >> 16 & 0xFF) / 255.0F);
                provider.setGreen((color >> 8 & 0xFF) / 255.0F);
                provider.setBlue((color & 0xFF) / 255.0F);
            } else {
                level = Mth.clamp(level, 0.0F, 1.0F);
                provider.setRed(Mth.clamp(Mth.lerp(level, Mth.clamp(provider.getRed(), 0.0F, 1.0F), (color >> 16 & 0xFF) / 255.0F), 0.0F, 1.0F));
                provider.setGreen(Mth.clamp(Mth.lerp(level, Mth.clamp(provider.getGreen(), 0.0F, 1.0F), (color >> 8 & 0xFF) / 255.0F), 0.0F, 1.0F));
                provider.setBlue(Mth.clamp(Mth.lerp(level, Mth.clamp(provider.getBlue(), 0.0F, 1.0F), (color & 0xFF) / 255.0F), 0.0F, 1.0F));
            }
        }
    }

    @SubscribeEvent
    public static void computeFogColor(ComputeFogColor event) {
        provider = event;
        ClientLevel level = Minecraft.getInstance().level;
        Entity entity = provider.getCamera().getEntity();
        if (level != null && entity != null) {
            Vec3 entPos = entity.getPosition((float)provider.getPartialTick());
            execute(provider, level, level.dimension(), entity);
        }
    }

    public static void execute(LevelAccessor world, ResourceKey<Level> dimension, Entity entity) {
        execute(null, world, dimension, entity);
    }

    private static void execute(@Nullable Event event, LevelAccessor world, ResourceKey<Level> dimension, Entity entity) {
        if (dimension != null && entity != null) {
            if (MinefinityGauntletModVariables.MapVariables.get(world).colorshift && dimension == entity.level().dimension()) {
                setColor(2.0F, -1572864);
            }
        }
    }
}
