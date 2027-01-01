package pt.aerion;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;

public class HumanNpc extends PathfinderMob {
    public HumanNpc(EntityType<? extends PathfinderMob> type, Level level) { super(type, level); }
    /** "" = Steve; um nick; ou um URL (com "slim " à frente para braços finos). */
    private static final EntityDataAccessor<String> SKIN =
            SynchedEntityData.defineId(HumanNpc.class, EntityDataSerializers.STRING);

    @Override protected void defineSynchedData(SynchedEntityData.Builder dados) {
        super.defineSynchedData(dados);
        dados.define(SKIN, "");
    }

    public String getSkin() { return entityData.get(SKIN); }
    public void setSkin(String skin) { entityData.set(SKIN, skin); }

    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean isPushable() { return false; }
}
