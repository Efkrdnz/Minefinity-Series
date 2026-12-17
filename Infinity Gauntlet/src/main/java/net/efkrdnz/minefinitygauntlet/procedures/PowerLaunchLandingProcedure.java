package net.efkrdnz.minefinitygauntlet.procedures;

import java.util.Comparator;
import javax.annotation.Nullable;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModMobEffects;
import net.efkrdnz.minefinitygauntlet.network.PowerFxNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;

@EventBusSubscriber
public class PowerLaunchLandingProcedure {
    @SubscribeEvent
    public static void onPlayerTick(Post event) {
        execute(event, event.getEntity().level(), event.getEntity());
    }

    public static void execute(LevelAccessor world, Entity entity) {
        execute(null, world, entity);
    }

    private static void execute(@Nullable Event event, LevelAccessor world, Entity entity) {
        if (entity != null) {
            if (!world.isClientSide() && entity.getPersistentData().getBoolean("powerleap")) {
                entity.fallDistance = 0.0F;
                if (world instanceof ServerLevel && entity.tickCount % 3 == 0) {
                    PowerFxNetwork.sendAttached(entity, PowerFxNetwork.FxType.LAUNCH_TRAIL, 1.15F);
                }

                if (entity.onGround()) {
                    entity.getPersistentData().putBoolean("powerleap", false);
                    if (world instanceof Level _level && !_level.isClientSide()) {
                        _level.explode(entity, entity.getX(), entity.getY(), entity.getZ(), 5.0F, false, ExplosionInteraction.NONE);
                    }

                    Vec3 _center = new Vec3(entity.getX(), entity.getY(), entity.getZ());

                    for (Entity entityiterator : world.getEntitiesOfClass(Entity.class, new AABB(_center, _center).inflate(5.0), e -> true)
                        .stream()
                        .sorted(Comparator.comparingDouble(_entcnd -> _entcnd.distanceToSqr(_center)))
                        .toList()) {
                        if (entityiterator instanceof LivingEntity _entity && !_entity.level().isClientSide()) {
                            _entity.addEffect(new MobEffectInstance(MinefinityGauntletModMobEffects.SCREEN_SHAKE, 20, 1, false, false));
                        }
                    }

                    if (world instanceof ServerLevel level) {
                        PowerFxNetwork.sendAt(level, PowerFxNetwork.FxType.LANDING_IMPACT, entity.position().add(0.0, 0.15, 0.0), 1.35F);
                    }
                }
            }
        }
    }
}
