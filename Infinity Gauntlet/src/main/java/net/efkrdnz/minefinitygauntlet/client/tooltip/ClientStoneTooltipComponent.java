package net.efkrdnz.minefinitygauntlet.client.tooltip;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.efkrdnz.minefinitygauntlet.ability.StoneType;
import net.efkrdnz.minefinitygauntlet.client.gui.shader.StoneTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import org.joml.Matrix4f;

public final class ClientStoneTooltipComponent implements ClientTooltipComponent {
    private static final int LINE_HEIGHT = 10;
    private static final int ICON_INDENT = 9;
    private static final int[] INFINITY_COLORS = new int[]{
        StoneTheme.SPACE.primary(),
        StoneTheme.POWER.primary(),
        StoneTheme.REALITY.primary(),
        StoneTheme.TIME.primary(),
        StoneTheme.SOUL.primary(),
        StoneTheme.MIND.primary()
    };
    private final StoneTooltipData data;

    public ClientStoneTooltipComponent(StoneTooltipData data) {
        this.data = data;
    }

    @Override
    public int getHeight() {
        return this.lines().size() * 10;
    }

    @Override
    public int getWidth(Font font) {
        int width = 0;

        for (ClientStoneTooltipComponent.Line line : this.lines()) {
            width = Math.max(width, font.width(line.text()) + (line.iconStone() == null ? 0 : 9));
        }

        return width;
    }

    @Override
    public void renderText(Font font, int x, int y, Matrix4f matrix, BufferSource bufferSource) {
        List<ClientStoneTooltipComponent.Line> lines = this.lines();
        float now = (float)(System.currentTimeMillis() % 120000L) / 1000.0F;

        for (int index = 0; index < lines.size(); index++) {
            ClientStoneTooltipComponent.Line line = lines.get(index);
            int textX = x + (line.iconStone() == null ? 0 : 9);
            Component component = line.rainbow()
                ? rainbow(line.text(), now + index * 0.31F)
                : shimmer(line.text(), line.primary(), line.secondary(), now + index * 0.37F, line.bold());
            font.drawInBatch(component.getVisualOrderText(), textX, y + index * 10, -1, true, matrix, bufferSource, DisplayMode.NORMAL, 0, 15728880);
        }
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
        List<ClientStoneTooltipComponent.Line> lines = this.lines();
        float pulse = 0.65F + 0.35F * (float)Math.sin(System.currentTimeMillis() / 240.0);

        for (int index = 0; index < lines.size(); index++) {
            StoneType stone = lines.get(index).iconStone();
            if (stone != null) {
                int color = theme(stone).primary();
                int alpha = 185 + Math.round(70.0F * pulse);
                int argb = alpha << 24 | color;
                int centerX = x + 3;
                int centerY = y + index * 10 + 4;
                graphics.fill(centerX, centerY - 3, centerX + 1, centerY + 4, argb);
                graphics.fill(centerX - 2, centerY - 1, centerX + 3, centerY + 2, argb);
                graphics.fill(centerX - 1, centerY - 2, centerX + 2, centerY + 3, -1);
            }
        }
    }

    private List<ClientStoneTooltipComponent.Line> lines() {
        List<ClientStoneTooltipComponent.Line> lines = new ArrayList<>();
        if (!this.data.gauntlet()) {
            StoneTheme theme = theme(this.data.stone());
            lines.add(
                new ClientStoneTooltipComponent.Line(
                    translate("tooltip.minefinity_gauntlet.stone.classification", this.data.stone().displayName().toUpperCase(Locale.ROOT)),
                    theme.primary(),
                    theme.secondary(),
                    true,
                    null,
                    false
                )
            );
            lines.add(
                new ClientStoneTooltipComponent.Line(
                    translate("tooltip.minefinity_gauntlet.stone." + this.data.stone().key()),
                    mixRgb(theme.primary(), 14279410, 0.68F),
                    theme.secondary(),
                    false,
                    null,
                    false
                )
            );
            return lines;
        }

        int count = Integer.bitCount(this.data.installedMask() & 63);
        lines.add(
            new ClientStoneTooltipComponent.Line(
                translate("tooltip.minefinity_gauntlet.gauntlet.matrix", count, 6), 16777215, StoneTheme.INFINITY.secondary(), true, null, true
            )
        );
        if (count == 0) {
            lines.add(new ClientStoneTooltipComponent.Line(translate("tooltip.minefinity_gauntlet.gauntlet.empty"), 11449797, 5331306, false, null, false));
            return lines;
        }

        for (int stoneId = 0; stoneId < 6; stoneId++) {
            if ((this.data.installedMask() & 1 << stoneId) != 0) {
                StoneType stone = StoneType.require(stoneId);
                StoneTheme theme = theme(stone);
                String itemName = translate("item.minefinity_gauntlet." + stone.key() + "_stone").toUpperCase(Locale.ROOT);
                lines.add(
                    new ClientStoneTooltipComponent.Line(
                        translate("tooltip.minefinity_gauntlet.gauntlet.contains", itemName), theme.primary(), theme.secondary(), true, stone, false
                    )
                );
            }
        }

        if (count == 6) {
            lines.add(
                new ClientStoneTooltipComponent.Line(
                    translate("tooltip.minefinity_gauntlet.gauntlet.complete"), 16777215, StoneTheme.INFINITY.secondary(), true, null, true
                )
            );
        }

        return lines;
    }

    private static Component shimmer(String text, int primary, int secondary, float phase, boolean bold) {
        MutableComponent result = Component.empty();
        int length = Math.max(1, text.length() - 1);

        for (int index = 0; index < text.length(); index++) {
            float across = (float)index / length;
            float wave = 0.5F + 0.5F * (float)Math.sin(phase * 3.1F - index * 0.54F);
            int base = mixRgb(secondary, primary, 0.3F + across * 0.48F);
            int color = mixRgb(base, 16777215, wave * wave * 0.58F);
            Style style = Style.EMPTY.withColor(TextColor.fromRgb(color)).withBold(bold);
            result.append(Component.literal(String.valueOf(text.charAt(index))).setStyle(style));
        }

        return result;
    }

    private static Component rainbow(String text, float phase) {
        MutableComponent result = Component.empty();

        for (int index = 0; index < text.length(); index++) {
            float position = positiveModulo(index * 0.28F - phase * 0.85F, INFINITY_COLORS.length);
            int first = (int)Math.floor(position);
            int second = (first + 1) % INFINITY_COLORS.length;
            int color = mixRgb(INFINITY_COLORS[first], INFINITY_COLORS[second], position - first);
            float flash = Math.max(0.0F, (float)Math.sin(phase * 4.0F - index * 0.72F));
            color = mixRgb(color, 16777215, flash * flash * 0.42F);
            result.append(Component.literal(String.valueOf(text.charAt(index))).setStyle(Style.EMPTY.withColor(TextColor.fromRgb(color)).withBold(true)));
        }

        return result;
    }

    private static float positiveModulo(float value, float divisor) {
        return (value % divisor + divisor) % divisor;
    }

    private static String translate(String key, Object... arguments) {
        return Component.translatable(key, arguments).getString();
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

    private static int mixRgb(int first, int second, float amount) {
        float t = Math.max(0.0F, Math.min(1.0F, amount));
        int r = Math.round((first >> 16 & 0xFF) + ((second >> 16 & 0xFF) - (first >> 16 & 0xFF)) * t);
        int g = Math.round((first >> 8 & 0xFF) + ((second >> 8 & 0xFF) - (first >> 8 & 0xFF)) * t);
        int b = Math.round((first & 0xFF) + ((second & 0xFF) - (first & 0xFF)) * t);
        return r << 16 | g << 8 | b;
    }

    private record Line(String text, int primary, int secondary, boolean bold, StoneType iconStone, boolean rainbow) {
    }

    @EventBusSubscriber(modid = "minefinity_gauntlet", value = Dist.CLIENT, bus = Bus.MOD)
    public static final class Registration {
        private Registration() {
        }

        @SubscribeEvent
        public static void register(RegisterClientTooltipComponentFactoriesEvent event) {
            event.register(StoneTooltipData.class, ClientStoneTooltipComponent::new);
        }
    }
}
