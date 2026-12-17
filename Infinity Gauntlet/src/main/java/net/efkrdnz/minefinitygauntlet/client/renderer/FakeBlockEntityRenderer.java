package net.efkrdnz.minefinitygauntlet.client.renderer;

import net.efkrdnz.minefinitygauntlet.client.model.Modelfakeblockentity;
import net.efkrdnz.minefinitygauntlet.entity.FakeBlockEntityEntity;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;

public class FakeBlockEntityRenderer extends MobRenderer<FakeBlockEntityEntity, Modelfakeblockentity<FakeBlockEntityEntity>> {
    public FakeBlockEntityRenderer(Context context) {
        super(context, new Modelfakeblockentity<>(context.bakeLayer(Modelfakeblockentity.LAYER_LOCATION)), 1.0F);
    }

    public ResourceLocation getTextureLocation(FakeBlockEntityEntity entity) {
        return ResourceLocation.parse("minefinity_gauntlet:textures/entities/fakeblockentity1.png");
    }
}
