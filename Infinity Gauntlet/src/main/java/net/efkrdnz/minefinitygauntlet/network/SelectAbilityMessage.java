package net.efkrdnz.minefinitygauntlet.network;

import net.efkrdnz.minefinitygauntlet.MinefinityGauntletMod;
import net.efkrdnz.minefinitygauntlet.procedures.SelectAbilityOnKeyPressedProcedure;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(bus = Bus.MOD)
public record SelectAbilityMessage(int eventType, int pressedms) implements CustomPacketPayload {
    public static final Type<SelectAbilityMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "key_select_ability"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SelectAbilityMessage> STREAM_CODEC = StreamCodec.of((buffer, message) -> {
        buffer.writeInt(message.eventType);
        buffer.writeInt(message.pressedms);
    }, buffer -> new SelectAbilityMessage(buffer.readInt(), buffer.readInt()));

    @Override
    public Type<SelectAbilityMessage> type() {
        return TYPE;
    }

    public static void handleData(SelectAbilityMessage message, IPayloadContext context) {
        if (context.flow() == PacketFlow.SERVERBOUND) {
            context.enqueueWork(() -> pressAction(context.player(), message.eventType, message.pressedms)).exceptionally(e -> {
                context.connection().disconnect(Component.literal(e.getMessage()));
                return null;
            });
        }
    }

    public static void pressAction(Player entity, int type, int pressedms) {
        Level world = entity.level();
        double x = entity.getX();
        double y = entity.getY();
        double z = entity.getZ();
        if (world.hasChunkAt(entity.blockPosition())) {
            if (type == 0) {
                SelectAbilityOnKeyPressedProcedure.execute(world, x, y, z, entity);
            }
        }
    }

    @SubscribeEvent
    public static void registerMessage(FMLCommonSetupEvent event) {
        MinefinityGauntletMod.addNetworkMessage(TYPE, STREAM_CODEC, SelectAbilityMessage::handleData);
    }
}
