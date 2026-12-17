package net.efkrdnz.minefinityspiderman.suit;

import com.mojang.serialization.Codec;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

public record SuitToggles(Set<ResourceLocation> flipped) {
    public static final SuitToggles NONE = new SuitToggles(Set.of());
    public static final Codec<SuitToggles> CODEC = ResourceLocation.CODEC
        .listOf()
        .xmap(ids -> new SuitToggles(new LinkedHashSet<>((Collection<? extends ResourceLocation>)ids)), toggles -> List.copyOf(toggles.flipped()))
        .fieldOf("flipped")
        .codec();
    public static final StreamCodec<RegistryFriendlyByteBuf, SuitToggles> STREAM_CODEC = StreamCodec.of(SuitToggles::encode, SuitToggles::decode);

    public SuitToggles {
        Objects.requireNonNull(flipped, "flipped");
        flipped = Set.copyOf(flipped);
    }

    public boolean isEnabled(SuitAbility ability) {
        return ability != null && ability.defaultEnabled() != this.flipped.contains(ability.id());
    }

    public SuitToggles with(SuitAbility ability, boolean on) {
        Set<ResourceLocation> updated = new LinkedHashSet<>(this.flipped);
        if (on == ability.defaultEnabled()) {
            updated.remove(ability.id());
        } else {
            updated.add(ability.id());
        }

        return new SuitToggles(updated);
    }

    private static void encode(RegistryFriendlyByteBuf buffer, SuitToggles toggles) {
        buffer.writeVarInt(toggles.flipped.size());
        toggles.flipped.forEach(buffer::writeResourceLocation);
    }

    private static SuitToggles decode(RegistryFriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        Set<ResourceLocation> flipped = new LinkedHashSet<>();

        for (int index = 0; index < count; index++) {
            flipped.add(buffer.readResourceLocation());
        }

        return new SuitToggles(flipped);
    }
}
