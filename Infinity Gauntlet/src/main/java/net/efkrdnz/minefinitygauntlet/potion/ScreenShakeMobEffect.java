package net.efkrdnz.minefinitygauntlet.potion;

import java.util.Set;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModMobEffects;
import net.efkrdnz.minefinitygauntlet.procedures.ScreenShakeOnEffectActiveTickProcedure;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.EffectCure;

@EventBusSubscriber(bus = Bus.MOD)
public class ScreenShakeMobEffect extends MobEffect {
    public ScreenShakeMobEffect() {
        super(MobEffectCategory.NEUTRAL, -1);
    }

    @Override
    public void fillEffectCures(Set<EffectCure> cures, MobEffectInstance effectInstance) {
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        ScreenShakeOnEffectActiveTickProcedure.execute(entity);
        return super.applyEffectTick(entity, amplifier);
    }

    @SubscribeEvent
    public static void registerMobEffectExtensions(RegisterClientExtensionsEvent event) {
        event.registerMobEffect(
            new IClientMobEffectExtensions() {
                @Override
                public boolean isVisibleInInventory(MobEffectInstance effect) {
                    return false;
                }

                @Override
                public boolean renderInventoryText(
                    MobEffectInstance instance, EffectRenderingInventoryScreen<?> screen, GuiGraphics guiGraphics, int x, int y, int blitOffset
                ) {
                    return false;
                }

                @Override
                public boolean isVisibleInGui(MobEffectInstance effect) {
                    return false;
                }
            },
            MinefinityGauntletModMobEffects.SCREEN_SHAKE.get()
        );
    }
}
