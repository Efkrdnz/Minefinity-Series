package net.efkrdnz.minefinityironman.client.entity;

import net.efkrdnz.minefinityironman.entity.ArcProjectileEntity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

public final class ArcProjectileRenderer extends EntityRenderer<ArcProjectileEntity> {
    public ArcProjectileRenderer(Context context) {
        super(context);
    }

    public ResourceLocation getTextureLocation(ArcProjectileEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
