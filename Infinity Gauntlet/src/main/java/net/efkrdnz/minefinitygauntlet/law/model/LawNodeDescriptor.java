package net.efkrdnz.minefinitygauntlet.law.model;

import java.util.List;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

public record LawNodeDescriptor(ResourceLocation id, LawNodeRole role, LawBranchPolicy branchPolicy, List<LawParameterSpec> parameters) {
    public LawNodeDescriptor {
        id = Objects.requireNonNull(id, "id");
        role = Objects.requireNonNull(role, "role");
        branchPolicy = Objects.requireNonNull(branchPolicy, "branchPolicy");
        parameters = parameters == null ? List.of() : List.copyOf(parameters);
    }
}
