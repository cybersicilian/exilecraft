package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.inventory.AbstractContainerMenu;

public final class FieldSignals {
    private FieldSignals() {}
    private static final Map<ServerPlayer,List<ItemStack>> sessions=new WeakHashMap<>();
    private static final Map<ServerPlayer,BlockPos> lids=new WeakHashMap<>();
    private static boolean sleeveBlade(ItemStack stack) {
        String id = PerkAction.name(stack);
        return id.contains("knife") || id.contains("dagger") || id.contains("blade");
    }

    static void init() {
        OffhandUse.register("exile_core.ledger.offhand.sleeve", FieldSignals::sleeveBlade);
        NeoForge.EVENT_BUS.addListener(FieldSignals::noise);
        NeoForge.EVENT_BUS.addListener(FieldSignals::open);
        NeoForge.EVENT_BUS.addListener(FieldSignals::close);
        ServerPerkTicks.add(e->tick((ServerPlayer)e.getEntity()));
        add("pyrotechnics.sparkler","a torch and off-hand gunpowder","Light a sparkler for 30 seconds. Swing to draw.",
                c->c.h.is(Items.TORCH) && c.o.is(Items.GUNPOWDER),c->{ c.o.shrink(1); return c.buff("spark",600); });
        add("pyrotechnics.smoke_pot","a flower pot, off-hand dye and gunpowder","Set a coloured smoke beacon for a minute.",
                c->c.edit() && c.h.is(Items.FLOWER_POT) && c.o.getItem() instanceof DyeItem,c->{
            for(var powder:c.p.getInventory().items) if(powder.is(Items.GUNPOWDER) && FieldMarks.place(c,"smoke",1,1200)) {
                var dye=(DyeItem)c.o.getItem();
                FieldMarks.get(c.l).sites.get(c.b.asLong()).putInt("colour",dye.getDyeColor().getFireworkColor());
                powder.shrink(1); c.o.shrink(1); return true;
            }
            return false;
        });
        add("throwing.up_the_sleeve","a knife in your off hand","Hide or reveal your off-hand blade.",
                c->sleeveBlade(c.o),c->cover(c.p,c.o,"sleeve"));
    }
    static boolean cover(ServerPlayer p,ItemStack s,String key) {
        if(s.isEmpty()) return false;
        mark(s,key,covered(p,s,key)?"":p.getStringUUID()); return true;
    }
    public static boolean covered(LivingEntity player,ItemStack s,String key) {
        return !s.isEmpty() && s.has(DataComponents.CUSTOM_DATA) && read(s,key).equals(player.getStringUUID());
    }
    static void smoke(ServerLevel l,BlockPos b,int rgb) {
        var dust=new DustParticleOptions(new org.joml.Vector3f((rgb>>16&255)/255f,(rgb>>8&255)/255f,(rgb&255)/255f),2);
        for(int y=1;y<=8;y++) l.sendParticles(dust,b.getX()+.5,b.getY()+y,b.getZ()+.5,5,y*.08,.4,y*.08,.03);
    }
    static void tick(ServerPlayer p) {
        if(!p.getMainHandItem().is(Items.TORCH) || !active(p,"spark") || !has(p,"pyrotechnics.sparkler")) return;
        Vec3 at=p.getEyePosition().add(p.getLookAngle().scale(1.4));
        if(p.swinging || p.tickCount%4==0) Cue.motes(p.serverLevel(),at,ParticleTypes.FIREWORK,p.swinging?8:1,.05);
        if(p.tickCount%20==0) fx(p,MobEffects.NIGHT_VISION,240);
    }
    // Delay the vibration until close. A transfer or rearrangement still makes a noise.
    static void noise(VanillaGameEvent e) {
        if(!(e.getCause() instanceof ServerPlayer p) || !(e.getVanillaEvent().is(GameEvent.CONTAINER_OPEN)
                || e.getVanillaEvent().is(GameEvent.CONTAINER_CLOSE)) || !has(p,"rummaging.leave_it_tidy")) return;
        if(e.getVanillaEvent().is(GameEvent.CONTAINER_OPEN)) {
            lids.put(p,BlockPos.containing(e.getEventPosition())); e.setCanceled(true);
        } else if(e.getVanillaEvent().is(GameEvent.CONTAINER_CLOSE) && (lids.containsKey(p) || active(p,"quietClose"))) e.setCanceled(true);
    }
    static List<ItemStack> snapshot(ServerPlayer p,AbstractContainerMenu menu) {
        return menu.slots.stream().filter(s->s.container!=p.getInventory()).map(s->s.getItem().copy()).toList();
    }
    static void open(PlayerContainerEvent.Open e) {
        if(e.getEntity() instanceof ServerPlayer p && has(p,"rummaging.leave_it_tidy")) sessions.put(p,snapshot(p,e.getContainer()));
    }
    static void close(PlayerContainerEvent.Close e) {
        if(!(e.getEntity() instanceof ServerPlayer p)) return;
        var before=sessions.remove(p);
        var pos=lids.remove(p);
        if(before==null || pos==null) return;
        var after=snapshot(p,e.getContainer());
        if(!ItemStack.listMatches(before,after)) p.level().gameEvent(p,GameEvent.CONTAINER_CLOSE,pos);
        else start(p,"quietClose",2);
    }
}
