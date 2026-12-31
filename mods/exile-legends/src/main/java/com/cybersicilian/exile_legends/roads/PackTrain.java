package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.FieldShots;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.Mule;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** The same trip owns the carter, cart and pack train. The trip is the sole cargo inventory. */
final class PackTrain extends Mule {
    private final TravelerEntity lead;
    private final int side;
    private int bolting;

    private PackTrain(ServerLevel level, TravelerEntity lead, int side) {
        super(EntityType.MULE,level);
        this.lead=lead;
        this.side=side;
        setInvulnerable(true);
        setChest(true);
        setCanPickUpLoot(false);
        setPersistenceRequired();
    }

    static void accompany(ServerLevel level, TravelerEntity lead) {
        for (int side : new int[]{-1,1}) {
            var mule=new PackTrain(level,lead,side);
            var offset=lead.getLookAngle().cross(new Vec3(0,1,0)).normalize().scale(side*1.6);
            mule.moveTo(lead.getX()+offset.x,lead.getY(),lead.getZ()+offset.z,lead.getYRot(),0);
            if (level.noCollision(mule)) level.addFreshEntity(mule);
        }
    }

    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override protected boolean canAddPassenger(Entity entity) { return false; }
    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) { return InteractionResult.FAIL; }

    @Override public void tick() {
        if (lead.isRemoved() || lead.level()!=level() || distanceToSqr(lead)>48*48) { discard(); return; }
        super.tick();
        if (bolting>0) { bolting--; return; }
        if (tickCount%10==0 && distanceToSqr(lead)>9) getNavigation().moveTo(lead,1.15);
    }

    static List<PackTrain> crew(TravelerEntity lead) {
        return lead.level().getEntitiesOfClass(PackTrain.class,lead.getBoundingBox().inflate(48),
                mule -> mule.lead==lead && mule.isAlive());
    }

    void scatter() {
        bolting=70;
        var v=lead.getLookAngle().cross(new Vec3(0,1,0)).normalize().scale(side);
        getNavigation().stop();
        push(v.x*.45,.18,v.z*.45);
        getNavigation().moveTo(getX()+v.x*10,getY(),getZ()+v.z*10,1.45);
    }

    static boolean overhead(AABB body, Vec3 from, Vec3 to) {
        var lane=new AABB(body.minX-.75,body.maxY,body.minZ-.75,body.maxX+.75,body.maxY+4,body.maxZ+.75);
        return from.distanceToSqr(to)>.01 && (lane.contains(from) || lane.clip(from,to).isPresent());
    }

    static void flight(EntityTickEvent.Post e) {
        if (e.getEntity() instanceof Projectile shot && !shot.isRemoved() && FieldShots.warning(shot))
            pass(shot,new Vec3(shot.xo,shot.yo,shot.zo),shot.position());
    }

    static boolean pass(Projectile shot,Vec3 from,Vec3 to) {
        if (!(shot.level() instanceof ServerLevel level) || !FieldShots.warning(shot)
                || !(shot.getOwner() instanceof ServerPlayer player) || !NicheActs.real(player)
                || from.distanceToSqr(to)>128*128 || from.distanceToSqr(to)<=.01) return false;
        for (var animal:level.getEntitiesOfClass(PackTrain.class,new AABB(from,to).inflate(1,5,1))) {
            if (!overhead(animal.getBoundingBox(),from,to) || !ExileSkills.has(player,RoadAgent.SPOOK_THE_HORSES)) continue;
            return FieldShots.takeWarningShot(player,shot) && RoadAgent.spook(level,animal.lead,player)>0;
        }
        return false;
    }
}
