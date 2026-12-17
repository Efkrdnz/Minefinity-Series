package net.efkrdnz.minefinityironman.jarvis;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

public record JarvisTelemetry(
    String playerName,
    String dimension,
    int x,
    int y,
    int z,
    float health,
    float maximumHealth,
    int armor,
    int hunger,
    boolean onGround,
    boolean inWater,
    boolean flying,
    long dayTime
) {
    public static JarvisTelemetry capture(ServerPlayer player) {
        BlockPos position = player.blockPosition();
        return new JarvisTelemetry(
            player.getGameProfile().getName(),
            player.level().dimension().location().toString(),
            position.getX(),
            position.getY(),
            position.getZ(),
            player.getHealth(),
            player.getMaxHealth(),
            player.getArmorValue(),
            player.getFoodData().getFoodLevel(),
            player.onGround(),
            player.isInWater(),
            player.getAbilities().flying,
            player.level().getDayTime()
        );
    }

    public String asPrompt() {
        return String.format(
            Locale.ROOT,
            "player=%s; dimension=%s; position=%d,%d,%d; health=%.1f/%.1f; armor=%d; hunger=%d; on_ground=%s; in_water=%s; flying=%s; day_time=%d",
            this.playerName,
            this.dimension,
            this.x,
            this.y,
            this.z,
            this.health,
            this.maximumHealth,
            this.armor,
            this.hunger,
            this.onGround,
            this.inWater,
            this.flying,
            this.dayTime
        );
    }
}
