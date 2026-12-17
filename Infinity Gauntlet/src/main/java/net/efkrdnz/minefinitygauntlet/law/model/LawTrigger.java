package net.efkrdnz.minefinitygauntlet.law.model;

import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

public record LawTrigger(ResourceLocation typeId, CompoundTag parameters) {
    public LawTrigger {
        typeId = Objects.requireNonNull(typeId, "typeId");
        parameters = parameters == null ? new CompoundTag() : parameters.copy();
    }

    public CompoundTag parameters() {
        return this.parameters.copy();
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Type", this.typeId.toString());
        tag.put("Parameters", this.parameters.copy());
        return tag;
    }

    public static LawTrigger fromTag(CompoundTag tag) {
        ResourceLocation type = ResourceLocation.tryParse(tag.getString("Type"));
        if (type == null) {
            type = UniversalLawIds.INVALID_TRIGGER;
        }

        CompoundTag parameters = tag.contains("Parameters", 10) ? tag.getCompound("Parameters") : new CompoundTag();
        return new LawTrigger(type, parameters);
    }
}
