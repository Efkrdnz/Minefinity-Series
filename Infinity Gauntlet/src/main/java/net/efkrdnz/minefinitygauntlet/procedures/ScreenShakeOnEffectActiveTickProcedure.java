package net.efkrdnz.minefinitygauntlet.procedures;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public class ScreenShakeOnEffectActiveTickProcedure {
    public static void execute(Entity entity) {
        if (entity != null) {
            double rand = 0.0;
            rand = Mth.nextInt(RandomSource.create(), 1, 8);
            if (rand == 1.0) {
                Entity _ent = entity;
                _ent.setYRot((float)(entity.getYRot() + 0.5));
                _ent.setXRot(entity.getXRot() + 0.0F);
                _ent.setYBodyRot(_ent.getYRot());
                _ent.setYHeadRot(_ent.getYRot());
                _ent.yRotO = _ent.getYRot();
                _ent.xRotO = _ent.getXRot();
                if (_ent instanceof LivingEntity _entity) {
                    _entity.yBodyRotO = _entity.getYRot();
                    _entity.yHeadRotO = _entity.getYRot();
                }
            }

            if (rand == 2.0) {
                Entity _ent = entity;
                _ent.setYRot((float)(entity.getYRot() - 0.5));
                _ent.setXRot(entity.getXRot() + 0.0F);
                _ent.setYBodyRot(_ent.getYRot());
                _ent.setYHeadRot(_ent.getYRot());
                _ent.yRotO = _ent.getYRot();
                _ent.xRotO = _ent.getXRot();
                if (_ent instanceof LivingEntity _entity) {
                    _entity.yBodyRotO = _entity.getYRot();
                    _entity.yHeadRotO = _entity.getYRot();
                }
            }

            if (rand == 3.0) {
                Entity _ent = entity;
                _ent.setYRot(entity.getYRot() + 0.0F);
                _ent.setXRot((float)(entity.getXRot() + 0.5));
                _ent.setYBodyRot(_ent.getYRot());
                _ent.setYHeadRot(_ent.getYRot());
                _ent.yRotO = _ent.getYRot();
                _ent.xRotO = _ent.getXRot();
                if (_ent instanceof LivingEntity _entity) {
                    _entity.yBodyRotO = _entity.getYRot();
                    _entity.yHeadRotO = _entity.getYRot();
                }
            }

            if (rand == 4.0) {
                Entity _ent = entity;
                _ent.setYRot(entity.getYRot() + 0.0F);
                _ent.setXRot((float)(entity.getXRot() - 0.5));
                _ent.setYBodyRot(_ent.getYRot());
                _ent.setYHeadRot(_ent.getYRot());
                _ent.yRotO = _ent.getYRot();
                _ent.xRotO = _ent.getXRot();
                if (_ent instanceof LivingEntity _entity) {
                    _entity.yBodyRotO = _entity.getYRot();
                    _entity.yHeadRotO = _entity.getYRot();
                }
            }

            if (rand == 5.0) {
                Entity _ent = entity;
                _ent.setYRot((float)(entity.getYRot() + 0.5));
                _ent.setXRot((float)(entity.getXRot() + 0.5));
                _ent.setYBodyRot(_ent.getYRot());
                _ent.setYHeadRot(_ent.getYRot());
                _ent.yRotO = _ent.getYRot();
                _ent.xRotO = _ent.getXRot();
                if (_ent instanceof LivingEntity _entity) {
                    _entity.yBodyRotO = _entity.getYRot();
                    _entity.yHeadRotO = _entity.getYRot();
                }
            }

            if (rand == 6.0) {
                Entity _ent = entity;
                _ent.setYRot((float)(entity.getYRot() + 0.5));
                _ent.setXRot((float)(entity.getXRot() - 0.5));
                _ent.setYBodyRot(_ent.getYRot());
                _ent.setYHeadRot(_ent.getYRot());
                _ent.yRotO = _ent.getYRot();
                _ent.xRotO = _ent.getXRot();
                if (_ent instanceof LivingEntity _entity) {
                    _entity.yBodyRotO = _entity.getYRot();
                    _entity.yHeadRotO = _entity.getYRot();
                }
            }

            if (rand == 7.0) {
                Entity _ent = entity;
                _ent.setYRot((float)(entity.getYRot() - 0.5));
                _ent.setXRot((float)(entity.getXRot() + 0.5));
                _ent.setYBodyRot(_ent.getYRot());
                _ent.setYHeadRot(_ent.getYRot());
                _ent.yRotO = _ent.getYRot();
                _ent.xRotO = _ent.getXRot();
                if (_ent instanceof LivingEntity _entity) {
                    _entity.yBodyRotO = _entity.getYRot();
                    _entity.yHeadRotO = _entity.getYRot();
                }
            }

            if (rand == 8.0) {
                Entity _ent = entity;
                _ent.setYRot((float)(entity.getYRot() - 0.5));
                _ent.setXRot((float)(entity.getXRot() - 0.5));
                _ent.setYBodyRot(_ent.getYRot());
                _ent.setYHeadRot(_ent.getYRot());
                _ent.yRotO = _ent.getYRot();
                _ent.xRotO = _ent.getXRot();
                if (_ent instanceof LivingEntity _entity) {
                    _entity.yBodyRotO = _entity.getYRot();
                    _entity.yHeadRotO = _entity.getYRot();
                }
            }
        }
    }
}
