package net.efkrdnz.minefinityironman.network.weapon;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record OpenWeaponScreenPayload(OpenWeaponScreenPayload.ScreenType screen) implements CustomPacketPayload {
    public static final Type<OpenWeaponScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "open_weapon_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenWeaponScreenPayload> STREAM_CODEC = StreamCodec.of(
        (buffer, payload) -> buffer.writeByte(payload.screen.id()),
        buffer -> new OpenWeaponScreenPayload(OpenWeaponScreenPayload.ScreenType.byId(buffer.readUnsignedByte()))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public enum ScreenType {
        LOADOUT(0),
        ABILITIES(1);

        private final int id;

        ScreenType(int id) {
            this.id = id;
        }

        public int id() {
            return this.id;
        }

        public static OpenWeaponScreenPayload.ScreenType byId(int id) {
            return id == 1 ? ABILITIES : LOADOUT;
        }
    }
}
