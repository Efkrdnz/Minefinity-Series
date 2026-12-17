package net.efkrdnz.minefinitygauntlet.law.runtime;

import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public record LawEventContext(
    ServerLevel level,
    ResourceLocation triggerType,
    @Nullable Entity actor,
    @Nullable Entity subject,
    @Nullable Entity attacker,
    Vec3 position,
    @Nullable BlockPos blockPos,
    float damage,
    boolean simulated
) {
    public LawEventContext {
        level = Objects.requireNonNull(level, "level");
        triggerType = Objects.requireNonNull(triggerType, "triggerType");
        position = position == null ? Vec3.ZERO : position;
        blockPos = blockPos == null ? null : blockPos.immutable();
    }

    public static LawEventContext of(
        ServerLevel level,
        ResourceLocation triggerType,
        @Nullable Entity actor,
        @Nullable Entity subject,
        @Nullable Entity attacker,
        Vec3 position,
        @Nullable BlockPos blockPos,
        float damage
    ) {
        return new LawEventContext(level, triggerType, actor, subject, attacker, position, blockPos, damage, false);
    }

    public LawEventContext asSimulation() {
        return this.simulated
            ? this
            : new LawEventContext(this.level, this.triggerType, this.actor, this.subject, this.attacker, this.position, this.blockPos, this.damage, true);
    }
}
