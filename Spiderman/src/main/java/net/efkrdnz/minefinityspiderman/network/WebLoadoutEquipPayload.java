package net.efkrdnz.minefinityspiderman.network;

import java.util.Optional;
import net.efkrdnz.minefinityspiderman.webshooter.WebLoadout;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record WebLoadoutEquipPayload(WebShooterArm arm, Optional<ResourceLocation> typeId) implements CustomPacketPayload {
    public static final Type<WebLoadoutEquipPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "web_loadout_equip"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WebLoadoutEquipPayload> STREAM_CODEC = StreamCodec.of(
        WebLoadoutEquipPayload::encode, WebLoadoutEquipPayload::decode
    );

    private static void encode(RegistryFriendlyByteBuf buffer, WebLoadoutEquipPayload payload) {
        buffer.writeByte(payload.arm.wireId());
        WebLoadout.writeOptionalId(buffer, payload.typeId);
    }

    private static WebLoadoutEquipPayload decode(RegistryFriendlyByteBuf buffer) {
        WebShooterArm arm = WebShooterArm.byWireId(buffer.readUnsignedByte());
        return new WebLoadoutEquipPayload(arm, WebLoadout.readOptionalId(buffer));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
