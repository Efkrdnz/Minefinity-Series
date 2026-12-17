package net.efkrdnz.minefinityspiderman.registry;

import java.util.function.Supplier;
import net.efkrdnz.minefinityspiderman.restraint.WebRestraint;
import net.efkrdnz.minefinityspiderman.suit.SuitToggles;
import net.efkrdnz.minefinityspiderman.wall.WallMoveSnapshot;
import net.efkrdnz.minefinityspiderman.webshooter.WebLoadout;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class SpidermanAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(
        NeoForgeRegistries.ATTACHMENT_TYPES, "minefinity_spiderman"
    );
    public static final Supplier<AttachmentType<WebLoadout>> WEB_LOADOUT = ATTACHMENT_TYPES.register(
        "web_loadout", () -> AttachmentType.<WebLoadout>builder(() -> WebLoadout.EMPTY).serialize(WebLoadout.CODEC).copyOnDeath().build()
    );
    public static final Supplier<AttachmentType<WebRestraint>> WEB_RESTRAINT = ATTACHMENT_TYPES.register(
        "web_restraint", () -> AttachmentType.builder(() -> WebRestraint.NONE).build()
    );
    public static final Supplier<AttachmentType<SuitToggles>> SUIT_TOGGLES = ATTACHMENT_TYPES.register(
        "suit_toggles", () -> AttachmentType.<SuitToggles>builder(() -> SuitToggles.NONE).serialize(SuitToggles.CODEC).copyOnDeath().build()
    );
    public static final Supplier<AttachmentType<WallMoveSnapshot>> WALL_MOVE = ATTACHMENT_TYPES.register(
        "wall_move", () -> AttachmentType.builder(WallMoveSnapshot::new).build()
    );

    private SpidermanAttachments() {
    }
}
