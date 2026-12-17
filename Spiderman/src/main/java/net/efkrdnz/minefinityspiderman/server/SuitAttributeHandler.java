package net.efkrdnz.minefinityspiderman.server;

import net.efkrdnz.minefinityspiderman.suit.SpidermanSuitAccess;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;

@EventBusSubscriber(modid = "minefinity_spiderman")
public final class SuitAttributeHandler {
    private static final int CHECK_INTERVAL_TICKS = 10;
    private static final ResourceLocation STEP_HEIGHT_ID = id("suit_step_height");
    private static final double STEP_HEIGHT_BONUS = 0.45;
    private static final ResourceLocation ATTACK_DAMAGE_ID = id("suit_attack_damage");
    private static final double ATTACK_DAMAGE_BONUS = 5.0;

    private SuitAttributeHandler() {
    }

    @SubscribeEvent
    public static void onPlayerTick(Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 10 == 0) {
            boolean suited = SpidermanSuitAccess.canUsePowers(player);
            apply(player, Attributes.STEP_HEIGHT, STEP_HEIGHT_ID, 0.45, suited);
            apply(player, Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE_ID, 5.0, suited);
        }
    }

    private static void apply(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id, double amount, boolean wanted) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null) {
            if (wanted) {
                if (instance.getModifier(id) == null) {
                    instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, Operation.ADD_VALUE));
                }
            } else {
                instance.removeModifier(id);
            }
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", path);
    }
}
