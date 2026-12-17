package net.efkrdnz.minefinityspiderman.webshooter;

import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public record WebType(
    ResourceLocation id,
    Component displayName,
    Component description,
    Supplier<ItemStack> icon,
    int cooldownTicks,
    WebFireBehavior behavior,
    WebReleaseBehavior releaseBehavior,
    boolean selectable
) {
    public WebType {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(icon, "icon");
        Objects.requireNonNull(behavior, "behavior");
        if (cooldownTicks < 0) {
            throw new IllegalArgumentException("Web type " + id + " cannot have a negative cooldown");
        }
    }

    public boolean isSelectable() {
        return this.selectable;
    }

    public boolean isHoldType() {
        return this.releaseBehavior != null;
    }

    public static WebType.Builder builder(ResourceLocation id, WebFireBehavior behavior) {
        return new WebType.Builder(id, behavior);
    }

    public static final class Builder {
        private final ResourceLocation id;
        private final WebFireBehavior behavior;
        private Component displayName;
        private Component description = Component.empty();
        private boolean selectable = true;
        private Supplier<ItemStack> icon = () -> new ItemStack(Items.STRING);
        private int cooldownTicks = 10;
        private WebReleaseBehavior releaseBehavior;

        private Builder(ResourceLocation id, WebFireBehavior behavior) {
            this.id = Objects.requireNonNull(id, "id");
            this.behavior = Objects.requireNonNull(behavior, "behavior");
            this.displayName = Component.translatable("web_type." + id.getNamespace() + "." + id.getPath());
        }

        public WebType.Builder displayName(Component displayName) {
            this.displayName = Objects.requireNonNull(displayName, "displayName");
            return this;
        }

        public WebType.Builder description(Component description) {
            this.description = Objects.requireNonNull(description, "description");
            return this;
        }

        public WebType.Builder icon(Supplier<ItemStack> icon) {
            this.icon = Objects.requireNonNull(icon, "icon");
            return this;
        }

        public WebType.Builder cooldownTicks(int cooldownTicks) {
            this.cooldownTicks = cooldownTicks;
            return this;
        }

        public WebType.Builder onRelease(WebReleaseBehavior releaseBehavior) {
            this.releaseBehavior = Objects.requireNonNull(releaseBehavior, "releaseBehavior");
            return this;
        }

        public WebType.Builder substituteOnly() {
            this.selectable = false;
            return this;
        }

        public WebType build() {
            return new WebType(this.id, this.displayName, this.description, this.icon, this.cooldownTicks, this.behavior, this.releaseBehavior, this.selectable);
        }
    }
}
