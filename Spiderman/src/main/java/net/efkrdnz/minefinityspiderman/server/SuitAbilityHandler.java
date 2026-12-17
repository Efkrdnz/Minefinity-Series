package net.efkrdnz.minefinityspiderman.server;

import java.util.Optional;
import net.efkrdnz.minefinityspiderman.network.SuitAbilityTogglePayload;
import net.efkrdnz.minefinityspiderman.network.SuitTogglesSyncPayload;
import net.efkrdnz.minefinityspiderman.registry.SpidermanAttachments;
import net.efkrdnz.minefinityspiderman.suit.SpidermanSuit;
import net.efkrdnz.minefinityspiderman.suit.SpidermanSuitAccess;
import net.efkrdnz.minefinityspiderman.suit.SuitAbility;
import net.efkrdnz.minefinityspiderman.suit.SuitToggles;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = "minefinity_spiderman")
public final class SuitAbilityHandler {
    private SuitAbilityHandler() {
    }

    public static void handleToggle(SuitAbilityTogglePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                toggle(player, payload.abilityId(), payload.enabled());
            }
        });
    }

    public static SuitToggles toggles(Player player) {
        return player == null ? SuitToggles.NONE : player.getData(SpidermanAttachments.SUIT_TOGGLES.get());
    }

    public static boolean isActive(Player player, SuitAbility ability) {
        return SpidermanSuitAccess.isActive(player, ability);
    }

    private static void toggle(ServerPlayer player, ResourceLocation abilityId, boolean enabled) {
        Optional<SpidermanSuit> suit = SpidermanSuitAccess.poweredSuit(player);
        if (!suit.isEmpty()) {
            Optional<SuitAbility> ability = suit.get()
                .orderedAbilities()
                .stream()
                .filter(candidate -> candidate.isToggle() && candidate.id().equals(abilityId))
                .findFirst();
            if (!ability.isEmpty()) {
                player.setData(SpidermanAttachments.SUIT_TOGGLES.get(), toggles(player).with(ability.get(), enabled));
                sync(player);
            }
        }
    }

    public static void sync(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new SuitTogglesSyncPayload(toggles(player)));
    }

    @SubscribeEvent
    public static void onLogin(PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sync(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sync(player);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sync(player);
        }
    }
}
