package net.efkrdnz.minefinitygauntlet.procedures;

import java.util.HashMap;
import net.efkrdnz.minefinitygauntlet.entity.PortalEntity;
import net.efkrdnz.minefinitygauntlet.init.MinefinityGauntletModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;

public class S4GUIConfirmProcedure {
    public static void execute(LevelAccessor world, double x, double y, double z, Entity entity, HashMap guistate) {
        if (entity != null && guistate != null) {
            if (world instanceof ServerLevel _serverLevel) {
                Entity entityinstance = MinefinityGauntletModEntities.PORTAL
                    .get()
                    .create(
                        _serverLevel,
                        null,
                        BlockPos.containing(x + 3.0 * entity.getLookAngle().x, y + 1.5, z + 3.0 * entity.getLookAngle().z),
                        MobSpawnType.MOB_SUMMONED,
                        false,
                        false
                    );
                if (entityinstance != null) {
                    entityinstance.setYRot(world.getRandom().nextFloat() * 360.0F);
                    if (entityinstance instanceof PortalEntity _datEntSetI) {
                        _datEntSetI.getEntityData().set(PortalEntity.DATA_targetX, (int)((new Object() {
                            double convert(String s) {
                                try {
                                    return Double.parseDouble(s.trim());
                                } catch (Exception var3) {
                                    return 0.0;
                                }
                            }
                        }).convert(guistate.containsKey("textin:tppx") ? (String)guistate.get("textin:tppx") : "") * 10.0));
                    }

                    if (entityinstance instanceof PortalEntity _datEntSetI) {
                        _datEntSetI.getEntityData().set(PortalEntity.DATA_targetY, (int)((new Object() {
                            double convert(String s) {
                                try {
                                    return Double.parseDouble(s.trim());
                                } catch (Exception var3) {
                                    return 0.0;
                                }
                            }
                        }).convert(guistate.containsKey("textin:tppy") ? (String)guistate.get("textin:tppy") : "") * 10.0));
                    }

                    if (entityinstance instanceof PortalEntity _datEntSetI) {
                        _datEntSetI.getEntityData().set(PortalEntity.DATA_targetZ, (int)((new Object() {
                            double convert(String s) {
                                try {
                                    return Double.parseDouble(s.trim());
                                } catch (Exception var3) {
                                    return 0.0;
                                }
                            }
                        }).convert(guistate.containsKey("textin:tppz") ? (String)guistate.get("textin:tppz") : "") * 10.0));
                    }

                    if (entityinstance instanceof PortalEntity _datEntSetS) {
                        _datEntSetS.getEntityData().set(PortalEntity.DATA_master, entity.getStringUUID());
                    }

                    _serverLevel.addFreshEntity(entityinstance);
                }
            }

            if (entity instanceof Player _player) {
                _player.closeContainer();
            }
        }
    }
}
