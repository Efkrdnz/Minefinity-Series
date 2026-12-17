package net.efkrdnz.minefinity.api.mixin;

import java.util.ArrayList;
import java.util.List;
import net.efkrdnz.minefinity.api.creative.MinefinityCreativeAlignment;
import net.efkrdnz.minefinity.api.creative.MinefinityCreativeCollection;
import net.efkrdnz.minefinity.api.creative.MinefinityCreativeRegistry;
import net.efkrdnz.minefinity.api.creative.MinefinityCreativeTabs;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.Button.OnPress;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen.ItemPickerMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenMixin extends AbstractContainerScreen<ItemPickerMenu> {
    @Unique
    private static final int MINEFINITY_BUTTON_HEIGHT = 17;
    @Unique
    private static final int MINEFINITY_ROW_STEP = 18;
    @Unique
    private static final int MINEFINITY_COLLECTIONS_PER_PAGE = 3;
    @Shadow
    private static CreativeModeTab selectedTab;
    @Shadow
    private float scrollOffs;
    @Unique
    private final List<Button> minefinity$filterButtons = new ArrayList<>();
    @Unique
    private MinefinityCreativeAlignment minefinity$alignmentFilter;
    @Unique
    private ResourceLocation minefinity$collectionFilter;
    @Unique
    private int minefinity$collectionPage;

    protected CreativeModeInventoryScreenMixin(ItemPickerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void minefinity$addCreativeFilters(CallbackInfo callback) {
        this.minefinity$rebuildFilterButtons();
    }

    @Inject(method = "selectTab", at = @At("TAIL"))
    private void minefinity$selectedCreativeTab(CreativeModeTab tab, CallbackInfo callback) {
        this.minefinity$rebuildFilterButtons();
        if (MinefinityCreativeTabs.isSuperpowersTab(tab)) {
            this.minefinity$applyFilter();
        }
    }

    @Unique
    private void minefinity$rebuildFilterButtons() {
        for (Button button : this.minefinity$filterButtons) {
            this.removeWidget(button);
        }

        this.minefinity$filterButtons.clear();
        if (MinefinityCreativeTabs.isSuperpowersTab(selectedTab)) {
            int leftSpace = this.leftPos - 4;
            int rightSpace = this.width - this.leftPos - this.imageWidth - 4;
            int buttonWidth = Math.min(96, Math.max(leftSpace, rightSpace));
            if (buttonWidth >= 50) {
                int x = leftSpace >= rightSpace ? this.leftPos - buttonWidth - 4 : this.leftPos + this.imageWidth + 4;
                int y = this.topPos;
                Button allButton = this.minefinity$addButton(Component.translatable("item_group.minefinity_core.filter.all"), x, y, buttonWidth, button -> {
                    this.minefinity$alignmentFilter = null;
                    this.minefinity$collectionFilter = null;
                    this.minefinity$collectionPage = 0;
                    this.minefinity$applyFilter();
                    this.minefinity$rebuildFilterButtons();
                });
                allButton.active = this.minefinity$alignmentFilter != null || this.minefinity$collectionFilter != null;
                y += 18;

                for (MinefinityCreativeAlignment alignment : MinefinityCreativeAlignment.values()) {
                    boolean selected = alignment == this.minefinity$alignmentFilter;
                    boolean hasCollections = !MinefinityCreativeRegistry.collections(alignment).isEmpty();
                    Component label = selected ? Component.literal("> ").append(alignment.displayName()) : alignment.displayName();
                    Button alignmentButton = this.minefinity$addButton(label, x, y, buttonWidth, button -> {
                        this.minefinity$alignmentFilter = alignment;
                        this.minefinity$collectionFilter = null;
                        this.minefinity$collectionPage = 0;
                        this.minefinity$applyFilter();
                        this.minefinity$rebuildFilterButtons();
                    });
                    alignmentButton.active = hasCollections && (!selected || this.minefinity$collectionFilter != null);
                    y += 18;
                }

                if (this.minefinity$alignmentFilter != null) {
                    List<MinefinityCreativeCollection> collections = MinefinityCreativeRegistry.collections(this.minefinity$alignmentFilter);
                    int pageCount = Math.max(1, (collections.size() + 3 - 1) / 3);
                    this.minefinity$collectionPage = Math.max(0, Math.min(this.minefinity$collectionPage, pageCount - 1));
                    int start = this.minefinity$collectionPage * 3;
                    int end = Math.min(start + 3, collections.size());

                    for (int index = start; index < end; index++) {
                        MinefinityCreativeCollection collection = collections.get(index);
                        boolean selected = collection.id().equals(this.minefinity$collectionFilter);
                        Component label = selected ? Component.literal("> ").append(collection.displayName()) : collection.displayName();
                        Button collectionButton = this.minefinity$addButton(label, x, y, buttonWidth, button -> {
                            this.minefinity$collectionFilter = collection.id();
                            this.minefinity$applyFilter();
                            this.minefinity$rebuildFilterButtons();
                        });
                        collectionButton.active = !selected;
                        collectionButton.setTooltip(Tooltip.create(collection.displayName()));
                        y += 18;
                    }

                    if (pageCount > 1) {
                        int gap = 2;
                        int halfWidth = (buttonWidth - gap) / 2;
                        Button previous = this.minefinity$addButton(Component.literal("<"), x, y, halfWidth, button -> {
                            this.minefinity$collectionPage--;
                            this.minefinity$rebuildFilterButtons();
                        });
                        previous.active = this.minefinity$collectionPage > 0;
                        Button next = this.minefinity$addButton(Component.literal(">"), x + halfWidth + gap, y, buttonWidth - halfWidth - gap, button -> {
                            this.minefinity$collectionPage++;
                            this.minefinity$rebuildFilterButtons();
                        });
                        next.active = this.minefinity$collectionPage + 1 < pageCount;
                    }
                }
            }
        }
    }

    @Unique
    private Button minefinity$addButton(Component label, int x, int y, int buttonWidth, OnPress onPress) {
        Button button = Button.builder(label, onPress).bounds(x, y, buttonWidth, 17).build();
        this.minefinity$filterButtons.add(button);
        return this.addRenderableWidget(button);
    }

    @Unique
    private void minefinity$applyFilter() {
        List<ItemStack> stacks;
        if (this.minefinity$collectionFilter != null) {
            stacks = MinefinityCreativeRegistry.items(this.minefinity$collectionFilter);
        } else if (this.minefinity$alignmentFilter != null) {
            stacks = MinefinityCreativeRegistry.items(this.minefinity$alignmentFilter);
        } else {
            stacks = MinefinityCreativeRegistry.items();
        }

        this.menu.items.clear();
        this.menu.items.addAll(stacks);
        this.scrollOffs = 0.0F;
        this.menu.scrollTo(this.scrollOffs);
    }
}
