package net.efkrdnz.minefinityironman.client.suit;

import java.util.EnumSet;
import java.util.Set;
import net.efkrdnz.minefinityironman.MinefinityIronmanMod;
import net.efkrdnz.minefinityironman.network.suit.SuitStatePayload;
import net.efkrdnz.minefinityironman.suit.IronManSuitAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/** Decides which parts of a player are drawn with the suit skin instead of their own. */
public final class IronManSuitSkin {
    /** A regular 64x64 player skin. */
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("minefinity_ironman", "textures/entity/iron_man_suit.png");
    private static Boolean present;

    private IronManSuitSkin() {
    }

    public static void registerReloadListener(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener)manager -> present = null);
    }

    public static Set<EquipmentSlot> coveredSlots(Player player) {
        Set<EquipmentSlot> covered = EnumSet.noneOf(EquipmentSlot.class);
        if (player == null || !hasTexture()) {
            return covered;
        }

        if (IronManSuitAccess.hasHelmet(player) && isHelmetClosed(player)) {
            covered.add(EquipmentSlot.HEAD);
        }

        if (IronManSuitAccess.hasChestplate(player)) {
            covered.add(EquipmentSlot.CHEST);
        }

        if (IronManSuitAccess.hasLeggings(player)) {
            covered.add(EquipmentSlot.LEGS);
        }

        if (IronManSuitAccess.hasBoots(player)) {
            covered.add(EquipmentSlot.FEET);
        }

        return covered;
    }

    /** Sets the visibility of every model part that belongs to the given slots and leaves the rest alone. */
    public static void setPartsVisible(PlayerModel<?> model, Set<EquipmentSlot> slots, boolean visible) {
        if (slots.contains(EquipmentSlot.HEAD)) {
            model.head.visible = visible;
            model.hat.visible = visible;
        }

        if (slots.contains(EquipmentSlot.CHEST)) {
            model.body.visible = visible;
            model.jacket.visible = visible;
            model.leftArm.visible = visible;
            model.rightArm.visible = visible;
            model.leftSleeve.visible = visible;
            model.rightSleeve.visible = visible;
        }

        if (slots.contains(EquipmentSlot.LEGS) || slots.contains(EquipmentSlot.FEET)) {
            model.leftLeg.visible = visible;
            model.rightLeg.visible = visible;
            model.leftPants.visible = visible;
            model.rightPants.visible = visible;
        }
    }

    private static boolean isHelmetClosed(Player player) {
        SuitStatePayload state = IronManClientState.state(player.getId());
        return state == null || state.helmetClosed();
    }

    private static boolean hasTexture() {
        if (present == null) {
            present = Minecraft.getInstance().getResourceManager().getResource(TEXTURE).isPresent();
            if (!present) {
                MinefinityIronmanMod.LOGGER.warn("Suit skin {} is missing; wearers keep their own skin", TEXTURE);
            }
        }

        return present;
    }
}
