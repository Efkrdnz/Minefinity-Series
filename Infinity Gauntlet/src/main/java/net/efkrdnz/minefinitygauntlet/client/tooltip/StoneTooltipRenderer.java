package net.efkrdnz.minefinitygauntlet.client.tooltip;

import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.datafixers.util.Either;
import java.util.Optional;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.ability.StoneType;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.StoneTheme;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModItems;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent.Color;
import net.neoforged.neoforge.client.event.RenderTooltipEvent.GatherComponents;

@EventBusSubscriber(modid = "minefinity_gauntlet", value = Dist.CLIENT)
public final class StoneTooltipRenderer {
    private static final int TOOLTIP_Z = 400;

    private StoneTooltipRenderer() {
    }

    @SubscribeEvent
    public static void gather(GatherComponents event) {
        Optional<StoneType> resolved = resolve(event.getItemStack());
        if (!resolved.isEmpty()) {
            event.getTooltipElements().removeIf(StoneTooltipRenderer::isLegacyPlaceholder);
            StoneType stone = resolved.get();
            boolean gauntlet = stone == StoneType.INFINITY;
            int mask = gauntlet ? GauntletStones.installedMask(event.getItemStack()) : 1 << stone.id();
            int insertion = Math.min(1, event.getTooltipElements().size());
            event.getTooltipElements().add(insertion, Either.right(new StoneTooltipData(stone, mask, gauntlet)));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void color(Color event) {
        Optional<StoneType> resolved = resolve(event.getItemStack());
        if (!resolved.isEmpty()) {
            int width = 0;
            int height = event.getComponents().size() == 1 ? -2 : 0;

            for (ClientTooltipComponent component : event.getComponents()) {
                width = Math.max(width, component.getWidth(event.getFont()));
                height += component.getHeight();
            }

            StoneType stone = resolved.get();
            int mask = stone == StoneType.INFINITY ? GauntletStones.installedMask(event.getItemStack()) : 1 << stone.id();
            drawBackground(event.getGraphics(), event.getX() - 4, event.getY() - 4, width + 8, Math.max(8, height + 8), theme(stone), mask);
            event.setBackground(0);
            event.setBorderStart(0);
            event.setBorderEnd(0);
        }
    }

    private static void drawBackground(GuiGraphics graphics, int left, int top, int width, int height, StoneTheme theme, int installedMask) {
        int right = left + width;
        int bottom = top + height;
        if (!StoneTooltipShader.available()) {
            drawFallback(graphics, left, top, right, bottom, theme);
        } else {
            graphics.flush();
            ShaderInstance shader = StoneTooltipShader.shader();
            set(shader, "RectOrigin", left, top);
            set(shader, "RectSize", width, height);
            set(shader, "Time", (float)(System.currentTimeMillis() % 120000L) / 1000.0F);
            set(shader, "PrimaryColor", theme.red(), theme.green(), theme.blue());
            set(shader, "SecondaryColor", theme.secondaryRed(), theme.secondaryGreen(), theme.secondaryBlue());
            set(shader, "Mode", theme.mode());
            set(shader, "InstalledMask", installedMask);
            graphics.fill(StoneTooltipShader.renderType(), left, top, right, bottom, 400, -1);
            graphics.flush();
        }
    }

    private static void drawFallback(GuiGraphics graphics, int left, int top, int right, int bottom, StoneTheme theme) {
        int dark = -267908848;
        int tinted = withAlpha(mixRgb(526608, theme.secondary(), 0.22F), 244);
        int border = withAlpha(theme.primary(), 220);
        graphics.fillGradient(left + 1, top + 1, right - 1, bottom - 1, 400, dark, tinted);
        graphics.fill(left, top, right, top + 1, 400, border);
        graphics.fill(left, bottom - 1, right, bottom, 400, withAlpha(theme.secondary(), 205));
        graphics.fill(left, top + 1, left + 1, bottom - 1, 400, border);
        graphics.fill(right - 1, top + 1, right, bottom - 1, 400, withAlpha(theme.secondary(), 205));
    }

    private static Optional<StoneType> resolve(ItemStack stack) {
        if (stack.isEmpty()) {
            return Optional.empty();
        } else if (stack.is(MinefinityGauntletModItems.INFINITY_GAUNTLET.get())) {
            return Optional.of(StoneType.INFINITY);
        } else if (stack.is(MinefinityGauntletModItems.SPACE_STONE.get())) {
            return Optional.of(StoneType.SPACE);
        } else if (stack.is(MinefinityGauntletModItems.POWER_STONE.get())) {
            return Optional.of(StoneType.POWER);
        } else if (stack.is(MinefinityGauntletModItems.REALITY_STONE.get())) {
            return Optional.of(StoneType.REALITY);
        } else if (stack.is(MinefinityGauntletModItems.TIME_STONE.get())) {
            return Optional.of(StoneType.TIME);
        } else if (stack.is(MinefinityGauntletModItems.SOUL_STONE.get())) {
            return Optional.of(StoneType.SOUL);
        } else {
            return stack.is(MinefinityGauntletModItems.MIND_STONE.get()) ? Optional.of(StoneType.MIND) : Optional.empty();
        }
    }

    private static StoneTheme theme(StoneType stone) {
        return switch (stone) {
            case SPACE -> StoneTheme.SPACE;
            case POWER -> StoneTheme.POWER;
            case REALITY -> StoneTheme.REALITY;
            case TIME -> StoneTheme.TIME;
            case SOUL -> StoneTheme.SOUL;
            case MIND -> StoneTheme.MIND;
            case INFINITY -> StoneTheme.INFINITY;
        };
    }

    private static boolean isLegacyPlaceholder(Either<FormattedText, TooltipComponent> element) {
        return element.left().map(text -> {
            String value = text.getString();
            return "Holds the space".equals(value) || "Pure Power".equals(value);
        }).orElse(false);
    }

    private static int withAlpha(int rgb, int alpha) {
        return Mth.clamp(alpha, 0, 255) << 24 | rgb & 16777215;
    }

    private static int mixRgb(int first, int second, float amount) {
        float t = Mth.clamp(amount, 0.0F, 1.0F);
        int r = Math.round(Mth.lerp(t, first >> 16 & 0xFF, second >> 16 & 0xFF));
        int g = Math.round(Mth.lerp(t, first >> 8 & 0xFF, second >> 8 & 0xFF));
        int b = Math.round(Mth.lerp(t, first & 0xFF, second & 0xFF));
        return r << 16 | g << 8 | b;
    }

    private static void set(ShaderInstance shader, String name, float value) {
        Uniform uniform = shader.getUniform(name);
        if (uniform != null) {
            uniform.set(value);
        }
    }

    private static void set(ShaderInstance shader, String name, float x, float y) {
        Uniform uniform = shader.getUniform(name);
        if (uniform != null) {
            uniform.set(x, y);
        }
    }

    private static void set(ShaderInstance shader, String name, float x, float y, float z) {
        Uniform uniform = shader.getUniform(name);
        if (uniform != null) {
            uniform.set(x, y, z);
        }
    }
}
