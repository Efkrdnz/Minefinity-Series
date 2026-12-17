package net.efkrdnz.minefinityironman.client.entity;

import net.efkrdnz.minefinityironman.entity.HomingMissileEntity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

public final class HomingMissileRenderer extends EntityRenderer<HomingMissileEntity> {
    public HomingMissileRenderer(Context context) {
        super(context);
    }

    public ResourceLocation getTextureLocation(HomingMissileEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
