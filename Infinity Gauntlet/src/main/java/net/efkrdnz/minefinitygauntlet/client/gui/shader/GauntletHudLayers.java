package net.efkrdnz.minefinitygauntlet.client.gui.shader;

import java.util.Locale;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.efkrdnz.minefinitygauntlet.procedures.MainOverlayDisplayOverlayIngameProcedure;
import net.efkrdnz.minefinitygauntlet.procedures.ReturnPowerNameProcedure;
import net.efkrdnz.minefinitygauntlet.procedures.SoulBarrierConProcedure;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

@EventBusSubscriber(modid = "minefinity_gauntlet", value = Dist.CLIENT, bus = Bus.MOD)
public final class GauntletHudLayers {
    private GauntletHudLayers() {
    }

    @SubscribeEvent
    public static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(ResourceLocation.parse("minefinity_gauntlet:soul_barrier"), (graphics, deltaTracker) -> {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null && SoulBarrierConProcedure.execute(player)) {
                GauntletGuiRenderer.renderBarrier(graphics, deltaTracker.getGameTimeDeltaPartialTick(true));
            }
        });
        event.registerAboveAll(ResourceLocation.parse("minefinity_gauntlet:selected_power"), (graphics, deltaTracker) -> {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null && MainOverlayDisplayOverlayIngameProcedure.execute(player)) {
                String powerName = ReturnPowerNameProcedure.execute(player);
                if (powerName != null && !powerName.isBlank()) {
                    int stone = (int)player.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).SelectedStone;

                    StoneTheme theme = switch (stone) {
                        case 0 -> StoneTheme.SPACE;
                        case 1 -> StoneTheme.POWER;
                        case 2 -> StoneTheme.REALITY;
                        case 3 -> StoneTheme.TIME;
                        case 4 -> StoneTheme.SOUL;
                        case 5 -> StoneTheme.MIND;
                        default -> StoneTheme.INFINITY;
                    };
                    GauntletGuiRenderer.drawHudPill(graphics, Component.literal(powerName.toUpperCase(Locale.ROOT)), theme);
                }
            }
        });
    }
}
