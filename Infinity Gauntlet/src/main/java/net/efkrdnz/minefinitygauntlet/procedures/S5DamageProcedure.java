package net.efkrdnz.minefinitygauntlet.procedures;

import java.util.Comparator;
import javax.annotation.Nullable;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent.Pre;

@EventBusSubscriber
public class S5DamageProcedure {
    @SubscribeEvent
    public static void onEntityTick(Pre event) {
        execute(event, event.getEntity().level(), event.getEntity().getX(), event.getEntity().getY(), event.getEntity().getZ(), event.getEntity());
    }

    public static void execute(LevelAccessor world, double x, double y, double z, Entity entity) {
        execute(null, world, x, y, z, entity);
    }

    private static void execute(@Nullable Event event, LevelAccessor world, double x, double y, double z, Entity entity) {
        if (entity != null) {
            if (entity instanceof FallingBlockEntity) {
                Vec3 _center = new Vec3(x, y, z);

                for (Entity entityiterator : world.getEntitiesOfClass(Entity.class, new AABB(_center, _center).inflate(2.0), e -> true)
                    .stream()
                    .sorted(Comparator.comparingDouble(_entcnd -> _entcnd.distanceToSqr(_center)))
                    .toList()) {
                    if (!entity.getPersistentData().getString("ownerentity").equals(entityiterator.getStringUUID())
                        && !entity.getPersistentData().getString("alreadyhit").contains(entityiterator.getStringUUID())
                        && entity != entityiterator
                        && entityiterator instanceof LivingEntity) {
                        entityiterator.hurt(new DamageSource(world.holderOrThrow(DamageTypes.GENERIC)), 10.0F);
                        entity.getPersistentData().putString("alreadyhit", entity.getPersistentData().getString("alreadyhit") + entityiterator.getStringUUID());
                    }
                }
            }
        }
    }
}
