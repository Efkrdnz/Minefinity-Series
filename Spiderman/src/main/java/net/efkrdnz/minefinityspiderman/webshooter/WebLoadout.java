package net.efkrdnz.minefinityspiderman.webshooter;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

public record WebLoadout(Optional<ResourceLocation> left, Optional<ResourceLocation> right) {
    public static final WebLoadout EMPTY = new WebLoadout(Optional.empty(), Optional.empty());
    public static final Codec<WebLoadout> CODEC = RecordCodecBuilder.create(
        instance -> instance.group(
                ResourceLocation.CODEC.optionalFieldOf("left").forGetter(WebLoadout::left),
                ResourceLocation.CODEC.optionalFieldOf("right").forGetter(WebLoadout::right)
            )
            .apply(instance, WebLoadout::new)
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, WebLoadout> STREAM_CODEC = StreamCodec.of(WebLoadout::encode, WebLoadout::decode);

    public WebLoadout {
        Objects.requireNonNull(left, "left");
        Objects.requireNonNull(right, "right");
    }

    public Optional<ResourceLocation> equipped(WebShooterArm arm) {
        return arm == WebShooterArm.RIGHT ? this.right : this.left;
    }

    public Optional<WebType> resolved(WebShooterArm arm) {
        return this.equipped(arm).flatMap(WebTypeRegistry::get);
    }

    public WebLoadout with(WebShooterArm arm, Optional<ResourceLocation> typeId) {
        Objects.requireNonNull(typeId, "typeId");
        return arm == WebShooterArm.RIGHT ? new WebLoadout(this.left, typeId) : new WebLoadout(typeId, this.right);
    }

    public boolean isEmpty() {
        return this.left.isEmpty() && this.right.isEmpty();
    }

    private static void encode(RegistryFriendlyByteBuf buffer, WebLoadout loadout) {
        writeOptionalId(buffer, loadout.left);
        writeOptionalId(buffer, loadout.right);
    }

    private static WebLoadout decode(RegistryFriendlyByteBuf buffer) {
        return new WebLoadout(readOptionalId(buffer), readOptionalId(buffer));
    }

    public static void writeOptionalId(FriendlyByteBuf buffer, Optional<ResourceLocation> id) {
        buffer.writeBoolean(id.isPresent());
        id.ifPresent(buffer::writeResourceLocation);
    }

    public static Optional<ResourceLocation> readOptionalId(FriendlyByteBuf buffer) {
        return buffer.readBoolean() ? Optional.of(buffer.readResourceLocation()) : Optional.empty();
    }
}
