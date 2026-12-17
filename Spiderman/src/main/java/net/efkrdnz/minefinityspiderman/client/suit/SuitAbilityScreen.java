package net.efkrdnz.minefinityspiderman.client.suit;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.efkrdnz.minefinityspiderman.client.webshooter.WebShooterClientState;
import net.efkrdnz.minefinityspiderman.network.SuitAbilityTogglePayload;
import net.efkrdnz.minefinityspiderman.network.WebLoadoutEquipPayload;
import net.efkrdnz.minefinityspiderman.server.WebShooterAccess;
import net.efkrdnz.minefinityspiderman.suit.SpidermanSuit;
import net.efkrdnz.minefinityspiderman.suit.SuitAbility;
import net.efkrdnz.minefinityspiderman.webshooter.WebLoadout;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.efkrdnz.minefinityspiderman.webshooter.WebType;
import net.efkrdnz.minefinityspiderman.webshooter.WebTypeRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public final class SuitAbilityScreen extends Screen {
    private static final int MARGIN = 12;
    private static final int COLUMN_WIDTH = 142;
    private static final int COLUMN_GAP = 10;
    private static final int TOGGLE_WIDTH = 150;
    private static final int RAIL_GAP = 18;
    private static final int PANEL_WIDTH = 486;
    private static final int CONTENT_TOP = 58;
    private static final int ENTRY_HEIGHT = 18;
    private static final int ENTRY_GAP = 3;
    private static final int PAGE_SIZE = 5;
    private static final int TOGGLE_ROW_HEIGHT = 22;
    private static final int FOOTER_HEIGHT = 40;
    private static final int PANEL_COLOR = -1073082596;
    private static final int BORDER_COLOR = -13733976;
    private static final int DIVIDER_COLOR = 1429106600;
    private static final int ACCENT_COLOR = -8595201;
    private final SpidermanSuit suit;
    private final int[] pages = new int[WebShooterArm.values().length];
    private int panelLeft;
    private int panelTop;
    private int panelHeight;

    public SuitAbilityScreen(SpidermanSuit suit) {
        super(suit.displayName());
        this.suit = suit;
    }

    public SpidermanSuit suit() {
        return this.suit;
    }

    public void refresh() {
        this.rebuildWidgets();
    }

    @Override
    protected void init() {
        int loadoutRows = 105 + (totalPages() > 1 ? 22 : 0);
        int toggleRows = this.toggles().size() * 22;
        this.panelHeight = 58 + Math.max(loadoutRows, toggleRows) + 40;
        this.panelLeft = (this.width - 486) / 2;
        this.panelTop = (this.height - this.panelHeight) / 2;
        if (this.hasLoadout()) {
            for (WebShooterArm arm : WebShooterArm.values()) {
                this.buildArmColumn(arm);
            }
        }

        this.buildToggleRail();
        this.addRenderableWidget(
            Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
                .bounds(this.panelLeft + 193, this.panelTop + this.panelHeight - 28, 100, 20)
                .build()
        );
    }

    private void buildArmColumn(WebShooterArm arm) {
        List<Optional<WebType>> options = options();
        int totalPages = totalPages();
        this.pages[arm.ordinal()] = Math.clamp(this.pages[arm.ordinal()], 0, totalPages - 1);
        int columnLeft = this.columnLeft(arm);
        int entryTop = this.panelTop + 58;
        int firstIndex = this.pages[arm.ordinal()] * 5;
        Optional<ResourceLocation> equipped = WebShooterClientState.loadout().equipped(arm);

        for (int slot = 0; slot < 5; slot++) {
            int index = firstIndex + slot;
            if (index >= options.size()) {
                break;
            }

            Optional<WebType> option = options.get(index);
            boolean selected = option.<Boolean>map(type -> equipped.filter(type.id()::equals).isPresent()).orElseGet(equipped::isEmpty);
            Component name = option.map(WebType::displayName).orElseGet(() -> Component.translatable("gui.minefinity_spiderman.web_shooter.empty"));
            Component label = index < 9
                ? Component.literal(index + 1 + "  ").withStyle(ChatFormatting.DARK_AQUA).append(selected ? name.copy().withStyle(ChatFormatting.AQUA) : name)
                : (selected ? name.copy().withStyle(ChatFormatting.AQUA) : name);
            this.addRenderableWidget(
                Button.builder(label, button -> this.select(arm, option.map(WebType::id))).bounds(columnLeft, entryTop + slot * 21, 142, 18).build()
            );
        }

        if (totalPages > 1) {
            int pagerTop = entryTop + 105 + 4;
            this.addRenderableWidget(Button.builder(Component.literal("<"), button -> this.turnPage(arm, -1)).bounds(columnLeft, pagerTop, 20, 18).build());
            this.addRenderableWidget(
                Button.builder(Component.literal(">"), button -> this.turnPage(arm, 1)).bounds(columnLeft + 142 - 20, pagerTop, 20, 18).build()
            );
        }
    }

    private void turnPage(WebShooterArm arm, int delta) {
        this.pages[arm.ordinal()] = Math.floorMod(this.pages[arm.ordinal()] + delta, totalPages());
        this.rebuildWidgets();
    }

    private void select(WebShooterArm arm, Optional<ResourceLocation> typeId) {
        WebShooterClientState.setLoadout(WebShooterClientState.loadout().with(arm, typeId));
        PacketDistributor.sendToServer(new WebLoadoutEquipPayload(arm, typeId));
        this.rebuildWidgets();
    }

    public static List<Optional<WebType>> options() {
        List<Optional<WebType>> options = new ArrayList<>();
        options.add(Optional.empty());

        for (WebType type : WebTypeRegistry.selectable()) {
            options.add(Optional.of(type));
        }

        return options;
    }

    private static int totalPages() {
        return Math.max(1, (options().size() + 5 - 1) / 5);
    }

    private int columnLeft(WebShooterArm arm) {
        int left = this.panelLeft + 12;
        return arm == WebShooterArm.LEFT ? left : left + 142 + 10;
    }

    private int railLeft() {
        return this.panelLeft + 486 - 12 - 150;
    }

    private boolean hasLoadout() {
        return this.suit.orderedAbilities().stream().anyMatch(ability -> !ability.isToggle());
    }

    private List<SuitAbility> toggles() {
        return this.suit.orderedAbilities().stream().filter(SuitAbility::isToggle).toList();
    }

    private void buildToggleRail() {
        int rowTop = this.panelTop + 58;

        for (SuitAbility ability : this.toggles()) {
            boolean on = SuitClientState.isEnabled(ability);
            Component label = Component.empty()
                .append(ability.displayName())
                .append(Component.literal("  "))
                .append(
                    on
                        ? Component.translatable("gui.minefinity_spiderman.suit.on").withStyle(ChatFormatting.GREEN)
                        : Component.translatable("gui.minefinity_spiderman.suit.off").withStyle(ChatFormatting.GRAY)
                );
            this.addRenderableWidget(Button.builder(label, button -> this.toggle(ability, !on)).bounds(this.railLeft(), rowTop, 150, 20).build());
            rowTop += 22;
        }
    }

    private void toggle(SuitAbility ability, boolean enabled) {
        SuitClientState.predict(ability, enabled);
        PacketDistributor.sendToServer(new SuitAbilityTogglePayload(ability.id(), enabled));
        this.rebuildWidgets();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(this.panelLeft, this.panelTop, this.panelLeft + 486, this.panelTop + this.panelHeight, -1073082596);
        graphics.renderOutline(this.panelLeft, this.panelTop, 486, this.panelHeight, -13733976);
        int dividerX = this.railLeft() - 9;
        graphics.fill(dividerX, this.panelTop + 24, dividerX + 1, this.panelTop + this.panelHeight - 34, 1429106600);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.panelLeft + 243, this.panelTop + 10, -8595201);
        if (this.hasLoadout()) {
            WebLoadout loadout = WebShooterClientState.loadout();

            for (WebShooterArm arm : WebShooterArm.values()) {
                this.renderColumnHeader(graphics, arm, loadout);
            }

            if (WebTypeRegistry.isEmpty()) {
                graphics.drawCenteredString(
                    this.font,
                    Component.translatable("gui.minefinity_spiderman.web_shooter.none_installed").withStyle(ChatFormatting.GRAY),
                    this.columnLeft(WebShooterArm.LEFT) + 142 + 5,
                    this.panelTop + 58 + 24,
                    -5592406
                );
            }
        }

        graphics.drawCenteredString(
            this.font,
            Component.translatable("gui.minefinity_spiderman.suit.abilities").withStyle(ChatFormatting.GRAY),
            this.railLeft() + 75,
            this.panelTop + 30,
            -5592406
        );
        if (this.toggles().isEmpty()) {
            graphics.drawCenteredString(
                this.font,
                Component.translatable("gui.minefinity_spiderman.suit.none").withStyle(ChatFormatting.GRAY),
                this.railLeft() + 75,
                this.panelTop + 58,
                -5592406
            );
        }

        graphics.drawCenteredString(
            this.font,
            Component.translatable("gui.minefinity_spiderman.suit.quick_equip").withStyle(ChatFormatting.DARK_GRAY),
            this.panelLeft + 243,
            this.panelTop + this.panelHeight - 42,
            -8355712
        );
    }

    private void renderColumnHeader(GuiGraphics graphics, WebShooterArm arm, WebLoadout loadout) {
        int columnLeft = this.columnLeft(arm);
        int centerX = columnLeft + 71;
        graphics.drawCenteredString(this.font, Component.translatable(arm.translationKey()), centerX, this.panelTop + 28, -8595201);
        Optional<WebType> loaded = this.minecraft != null && this.minecraft.player != null
            ? WebShooterAccess.loaded(this.minecraft.player, loadout, arm)
            : loadout.resolved(arm);
        Component loadedName = loaded.map(WebType::displayName).orElseGet(() -> Component.translatable("gui.minefinity_spiderman.web_shooter.empty"));
        graphics.drawCenteredString(
            this.font, Component.translatable("gui.minefinity_spiderman.web_shooter.loaded", loadedName), centerX, this.panelTop + 42, -2236963
        );
        loaded.ifPresent(type -> {
            ItemStack icon = type.icon().get();
            if (!icon.isEmpty()) {
                graphics.renderItem(icon, columnLeft + 2, this.panelTop + 24);
            }
        });
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
