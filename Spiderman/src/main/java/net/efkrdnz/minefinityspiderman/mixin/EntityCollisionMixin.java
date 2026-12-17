package net.efkrdnz.minefinityspiderman.mixin;

import java.util.ArrayList;
import java.util.List;
import net.efkrdnz.minefinityspiderman.link.WebCollisionSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
public abstract class EntityCollisionMixin {
    @ModifyVariable(method = "collide", at = @At("STORE"), ordinal = 0)
    private List<VoxelShape> minefinitySpiderman$addWebCollisions(List<VoxelShape> original, Vec3 movement) {
        Entity self = (Entity)(Object)this;
        AABB query = self.getBoundingBox().expandTowards(movement);
        List<VoxelShape> webShapes = WebCollisionSource.shapes(self.level(), query);
        if (webShapes.isEmpty()) {
            return original;
        }

        List<VoxelShape> combined = new ArrayList<>(original.size() + webShapes.size());
        combined.addAll(original);
        combined.addAll(webShapes);
        return combined;
    }
}
