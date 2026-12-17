package net.efkrdnz.minefinityspiderman.link;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public interface WebAnchorContext {
    Entity entity(int var1);

    Vec3 webPoint(int var1, double var2);
}
