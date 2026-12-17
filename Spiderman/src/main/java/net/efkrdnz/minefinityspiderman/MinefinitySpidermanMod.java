package net.efkrdnz.minefinityspiderman;

import com.mojang.logging.LogUtils;
import net.efkrdnz.minefinityspiderman.animation.SpidermanAnimations;
import net.efkrdnz.minefinityspiderman.network.SpidermanNetwork;
import net.efkrdnz.minefinityspiderman.registry.SpidermanArmorMaterials;
import net.efkrdnz.minefinityspiderman.registry.SpidermanAttachments;
import net.efkrdnz.minefinityspiderman.registry.SpidermanCreativeContent;
import net.efkrdnz.minefinityspiderman.registry.SpidermanEntities;
import net.efkrdnz.minefinityspiderman.registry.SpidermanItems;
import net.efkrdnz.minefinityspiderman.registry.SpidermanSuits;
import net.efkrdnz.minefinityspiderman.suit.SpidermanInputBridge;
import net.efkrdnz.minefinityspiderman.webshooter.type.SpidermanWebTypes;
import net.efkrdnz.minefinityspiderman.webshooter.type.SymbioteWebTypes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod("minefinity_spiderman")
public final class MinefinitySpidermanMod {
    public static final String MOD_ID = "minefinity_spiderman";
    public static final String NETWORK_VERSION = "1";
    public static final Logger LOGGER = LogUtils.getLogger();

    public MinefinitySpidermanMod(IEventBus modEventBus) {
        SpidermanArmorMaterials.ARMOR_MATERIALS.register(modEventBus);
        SpidermanItems.ITEMS.register(modEventBus);
        SpidermanEntities.ENTITY_TYPES.register(modEventBus);
        SpidermanAttachments.ATTACHMENT_TYPES.register(modEventBus);
        SpidermanCreativeContent.register();
        SpidermanSuits.register();
        SpidermanWebTypes.register();
        SymbioteWebTypes.register();
        SpidermanAnimations.load();
        SpidermanInputBridge.register();
        modEventBus.addListener(SpidermanNetwork::registerPayloads);
        LOGGER.info("Minefinity Spiderman initialized");
    }
}
