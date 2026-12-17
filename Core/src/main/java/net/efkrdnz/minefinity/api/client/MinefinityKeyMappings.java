package net.efkrdnz.minefinity.api.client;

import net.efkrdnz.minefinity.api.input.MinefinityInputAction;
import net.efkrdnz.minefinity.api.network.MinefinityInputPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "minefinity_core", bus = Bus.MOD, value = Dist.CLIENT)
public final class MinefinityKeyMappings {
    public static final KeyMapping POWER_SELECTOR = new KeyMapping("key.minefinity_core.power_selector", 82, "key.categories.minefinity_core");
    public static final KeyMapping ABILITY_SELECTOR = new KeyMapping("key.minefinity_core.ability_selector", 86, "key.categories.minefinity_core");
    public static final KeyMapping SUIT_ABILITY_1 = new KeyMapping("key.minefinity_core.suit_ability_1", 90, "key.categories.minefinity_core");
    public static final KeyMapping SUIT_ABILITY_2 = new KeyMapping("key.minefinity_core.suit_ability_2", 88, "key.categories.minefinity_core");
    public static final KeyMapping SUIT_ABILITY_3 = new KeyMapping("key.minefinity_core.suit_ability_3", 67, "key.categories.minefinity_core");

    private MinefinityKeyMappings() {
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(POWER_SELECTOR);
        event.register(ABILITY_SELECTOR);
        event.register(SUIT_ABILITY_1);
        event.register(SUIT_ABILITY_2);
        event.register(SUIT_ABILITY_3);
    }

    @EventBusSubscriber(modid = "minefinity_core", value = Dist.CLIENT)
    public static final class ClientEvents {
        private static boolean powerSelectorDown;
        private static boolean abilitySelectorDown;
        private static boolean suitAbility1Down;
        private static boolean suitAbility2Down;
        private static boolean suitAbility3Down;

        private ClientEvents() {
        }

        @SubscribeEvent
        public static void onClientTick(Post event) {
            Minecraft minecraft = Minecraft.getInstance();
            boolean acceptPresses = minecraft.player != null && minecraft.screen == null;
            powerSelectorDown = routeTransition(
                MinefinityKeyMappings.POWER_SELECTOR,
                powerSelectorDown,
                acceptPresses,
                MinefinityInputAction.POWER_SELECTOR_PRESSED,
                MinefinityInputAction.POWER_SELECTOR_RELEASED
            );
            abilitySelectorDown = routeTransition(
                MinefinityKeyMappings.ABILITY_SELECTOR,
                abilitySelectorDown,
                acceptPresses,
                MinefinityInputAction.ABILITY_SELECTOR_PRESSED,
                MinefinityInputAction.ABILITY_SELECTOR_RELEASED
            );
            suitAbility1Down = routeTransition(
                MinefinityKeyMappings.SUIT_ABILITY_1,
                suitAbility1Down,
                acceptPresses,
                MinefinityInputAction.SUIT_ABILITY_1_PRESSED,
                MinefinityInputAction.SUIT_ABILITY_1_RELEASED
            );
            suitAbility2Down = routeTransition(
                MinefinityKeyMappings.SUIT_ABILITY_2,
                suitAbility2Down,
                acceptPresses,
                MinefinityInputAction.SUIT_ABILITY_2_PRESSED,
                MinefinityInputAction.SUIT_ABILITY_2_RELEASED
            );
            suitAbility3Down = routeTransition(
                MinefinityKeyMappings.SUIT_ABILITY_3,
                suitAbility3Down,
                acceptPresses,
                MinefinityInputAction.SUIT_ABILITY_3_PRESSED,
                MinefinityInputAction.SUIT_ABILITY_3_RELEASED
            );
        }

        private static boolean routeTransition(
            KeyMapping mapping, boolean wasDown, boolean acceptPresses, MinefinityInputAction pressed, MinefinityInputAction released
        ) {
            boolean isDown = mapping.isDown();
            if (isDown != wasDown) {
                if (isDown && acceptPresses) {
                    PacketDistributor.sendToServer(new MinefinityInputPayload(pressed));
                } else if (!isDown && Minecraft.getInstance().player != null) {
                    PacketDistributor.sendToServer(new MinefinityInputPayload(released));
                }
            }

            return isDown;
        }
    }
}
