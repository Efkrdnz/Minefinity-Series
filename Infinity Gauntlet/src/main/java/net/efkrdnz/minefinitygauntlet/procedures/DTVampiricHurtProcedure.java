package net.efkrdnz.minefinitygauntlet.procedures;

import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post;

@EventBusSubscriber
public class DTVampiricHurtProcedure {
    @SubscribeEvent
    public static void onEntityAttacked(Post event) {
        if (event.getEntity() != null) {
            execute(event, event.getEntity().level(), event.getSource(), event.getEntity(), event.getSource().getEntity(), event.getNewDamage());
        }
    }

    public static void execute(LevelAccessor world, DamageSource damagesource, Entity entity, Entity sourceentity, double amount) {
        execute(null, world, damagesource, entity, sourceentity, amount);
    }

    private static void execute(@Nullable Event event, LevelAccessor world, DamageSource damagesource, Entity entity, Entity sourceentity, double amount) {
        if (damagesource != null && entity != null && sourceentity != null) {
            if (!world.isClientSide()
                && damagesource.is(ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.parse("minefinity_gauntlet:vampiric")))
                && sourceentity instanceof LivingEntity _entity) {
                _entity.heal((float)amount * 0.65F);
            }
        }
    }
}
