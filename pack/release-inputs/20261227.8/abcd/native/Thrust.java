package trial;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent;
import java.util.*;

/** Use the existing remappable swap key. Cancel on dropped, switched or transferred weapons. */
final class Thrust {
    record Pending(ItemStack gun,long tick){}
    static final Map<Player,Pending> active=new WeakHashMap<>();
    static void begin(ServerPlayer p,ItemStack gun,LivingSwapItemsEvent.Hands event){
        event.setCanceled(true);
        if(p.getCooldowns().isOnCooldown(gun.getItem())||active.containsKey(p))return;
        p.stopUsingItem();p.getCooldowns().addCooldown(gun.getItem(),12);
        active.put(p,new Pending(gun,p.level().getGameTime()+6));
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND,true);
    }
    static void tick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        Pending hit=active.get(p);
        if(hit==null)return;
        if(!p.isAlive()||p.isSpectator()||p.getMainHandItem()!=hit.gun()||!Arms.fitted(hit.gun()).contains("cgs:big_bayonet")){
            active.remove(p);return;
        }
        if(p.level().getGameTime()<hit.tick())return;
        active.remove(p);
        var origin=p.getEyePosition();var vector=p.getLookAngle();
        p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(5),other->{
            if(other==p||!other.isAlive()||other.isSpectator()||!other.isPickable()||!p.hasLineOfSight(other))return false;
            if(other instanceof Player q&&!p.canHarmPlayer(q))return false;
            var delta=other.getBoundingBox().getCenter().subtract(origin);
            return Flight.inReach(delta.length(),delta.normalize().dot(vector));
        }).stream().min(Comparator.comparingDouble(p::distanceToSqr)).ifPresent(target->{
            if(target.hurt(p.damageSources().playerAttack(p),12))target.knockback(.3,-vector.x,-vector.z);
        });
    }
}
