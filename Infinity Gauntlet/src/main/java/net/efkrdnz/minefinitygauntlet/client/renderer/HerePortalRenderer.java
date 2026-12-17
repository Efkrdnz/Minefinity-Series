package net.efkrdnz.minefinitygauntlet.client.renderer;

import net.efkrdnz.minefinitygauntlet.client.model.Modelinv;
import net.efkrdnz.minefinitygauntlet.entity.HerePortalEntity;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;

public class HerePortalRenderer extends MobRenderer<HerePortalEntity, Modelinv<HerePortalEntity>> {
    public HerePortalRenderer(Context context) {
        super(context, new Modelinv<>(context.bakeLayer(Modelinv.LAYER_LOCATION)), 0.5F);
    }

    public ResourceLocation getTextureLocation(HerePortalEntity entity) {
        return ResourceLocation.parse("minefinity_gauntlet:textures/entities/inv.png");
    }
}
