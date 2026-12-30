package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.garbage.GarbageRegistry;
import com.cybersicilian.exile_core.garbage.LandfillBlock;
import com.cybersicilian.exile_core.garbage.LandfillBlockEntity;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.OddJobsWaveFourPerks;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Board collections go from town to pit. Weekly deliveries go from a resident to the operator's own pit. */
public final class TownWaste {
    public static final String HAUL = "exile_commons:haul_refuse";
    private static final String SITE = "exile_landfill", OWNER = "exile_pit_owner", JOB = "exile_haul";
    private static final String WEEK = "exile_garbage_week";
    private TownWaste() {}

    public static void init() {
        LandfillBlock.hauled = TownWaste::buried;
        LandfillBlock.select = TownWaste::select;
        NeoForge.EVENT_BUS.addListener(TownWaste::place);
        NeoForge.EVENT_BUS.addListener(TownWaste::tick);
    }

    public record Request(int count, int remaining, int price, boolean taken) {
        int afterDeposit(int accepted) {
            return taken ? remaining-Math.clamp(accepted,0,remaining) : remaining;
        }
        boolean canCollect(long treasury, long balance) {
            return taken && remaining==0 && price>0 && treasury>=price && balance<=Long.MAX_VALUE-price;
        }
    }

    private static int price(ServerPlayer p, int count) {
        return 1+(int)Math.floor(count*ExileSkills.bonus(p,"waste_management.coin_garbage_requests"));
    }

    private static boolean eligible(ServerPlayer p) {
        return NicheActs.real(p) && !p.isCreative() && !p.isSpectator() && p.isAlive() && CountingHouse.local();
    }

    private static String key(ServerPlayer p, UUID town) {
        return JOB+"_"+Characters.id(p)+"_"+town;
    }

    private static CompoundTag saved(ServerPlayer p) {
        var data=p.getPersistentData();
        String key=net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG;
        if (!data.contains(key)) data.put(key,new CompoundTag());
        return data.getCompound(key);
    }

    public static Request request(ServerPlayer p, SettlementData.Town town) {
        if (!ExileSkills.has(p,OddJobsWaveFourPerks.LANDLORD) || !eligible(p) || TownShop.shunned(p)) return null;
        var data=saved(p).getCompound(key(p,town.settlement.id));
        long day=WorldCalendar.today(p.server);
        if (data.contains("paid") && data.getLong("paid")>=day) return null;
        if (data.contains("left")) return new Request(data.getInt("size"),data.getInt("left"),data.getInt("price"),true);
        int count=Math.clamp(town.settlement.people.size(),1,16);
        return new Request(count,count,price(p,count),false);
    }

    /** Picking up a load does not issue a reward. Returning to the same board after disposal settles once. */
    public static boolean take(ServerPlayer p, SettlementData.Town town) {
        Request req=request(p,town);
        if (req==null) return false;
        var tag=saved(p);
        String key=key(p,town.settlement.id);
        var market=town.settlement.market;
        if (market.treasury()<req.price()) return false;
        var data=new CompoundTag();
        if (!req.taken()) {
            String active=JOB+Characters.id(p);
            if (tag.hasUUID(active) || p.getInventory().getFreeSlot()<0) return false;
            var bag=new ItemStack(GarbageRegistry.GARBAGE_ITEM.get(),req.count());
            if (!p.getInventory().add(bag)) return false;
            tag.putUUID(active,town.settlement.id);
            data.putInt("size",req.count());
            data.putInt("left",req.count());
            data.putInt("price",req.price());
        } else {
            if (!req.canCollect(market.treasury(),Purse.balance(p))) return false;
            data.putLong("paid",WorldCalendar.today(p.server));
            tag.put(key,data);
            market.addTreasury(-req.price());
            SettlementData.get(p.server).setDirty();
            Purse.add(p,req.price());
            ExileXp.awardFirst(p,Skill.require("waste_management"),3,"landlord:"+town.settlement.id);
        }
        tag.put(key,data);
        return true;
    }

    private static void buried(ServerPlayer p, int amount) {
        String active=JOB+Characters.id(p);
        var tag=saved(p);
        if (!tag.hasUUID(active) || amount<=0 || !eligible(p)) return;
        var data=tag.getCompound(key(p,tag.getUUID(active)));
        if (!data.contains("left")) return;
        int left=new Request(data.getInt("size"),data.getInt("left"),data.getInt("price"),true).afterDeposit(amount);
        data.putInt("left",left);
        if (left==0) {
            tag.remove(active);
            Cue.done(p.serverLevel(),p.blockPosition());
        }
    }

    private static void place(BlockEvent.EntityPlaceEvent e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p)
                || !(e.getLevel().getBlockEntity(e.getPos()) instanceof LandfillBlockEntity pit) || pit.unmakes()) return;
        select(p,pit);
    }

    private static void select(ServerPlayer p, LandfillBlockEntity pit) {
        if (pit.unmakes() || (pit.getPersistentData().hasUUID(OWNER)
                && !Characters.is(p,pit.getPersistentData().getUUID(OWNER)))) return;
        pit.getPersistentData().putUUID(OWNER,Characters.id(p));
        pit.setChanged();
        var data=new CompoundTag();
        data.putString("world",p.level().dimension().location().toString());
        data.putLong("at",pit.getBlockPos().asLong());
        saved(p).put(SITE+Characters.id(p),data);
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount%100!=41
                || !ExileSkills.has(p,OddJobsWaveFourPerks.GARBAGE_DAY) || !eligible(p)) return;
        var level=p.serverLevel();
        var tag=saved(p);
        var site=tag.getCompound(SITE+Characters.id(p));
        long week=Math.floorDiv(WorldCalendar.today(p.server),7);
        String weekKey=WEEK+Characters.id(p);
        if (site.isEmpty() || tag.contains(weekKey) && tag.getLong(weekKey)>=week
                || !site.getString("world").equals(level.dimension().location().toString())) return;
        var at=BlockPos.of(site.getLong("at"));
        if (!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof LandfillBlockEntity pit)
                || pit.unmakes() || !pit.getPersistentData().hasUUID(OWNER)
                || !Characters.is(p,pit.getPersistentData().getUUID(OWNER))) return;
        var data=SettlementData.get(p.server);
        var town=data.townAt(level,at).orElse(null);
        if (town==null) return;
        int count=Math.clamp(town.settlement.people.size(),1,16);
        var load=new ItemStack(GarbageRegistry.GARBAGE_ITEM.get(),count);
        int fee=price(p,count);
        if (town.settlement.market.treasury()<fee || !pit.insert(load,true).isEmpty()) return;
        var residents=level.getEntitiesOfClass(TownspersonEntity.class,new AABB(at).inflate(24),
                m -> m.isAlive() && !m.isBaby() && !m.isBound() && !m.isSleeping() && !m.isMigrating()
                        && !m.occupied() && m.getTarget()==null && town.settlement.person(m.getUUID()).isPresent());
        residents.sort(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(at.getCenter())));
        for (var courier:residents) {
            if (!at.closerToCenterThan(courier.position(),3)) {
                if (!courier.getNavigation().isDone()) continue;
                if (courier.getNavigation().moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,1)) return;
                continue;
            }
            ItemEntity payment=new ItemEntity(level,at.getX()+.5,at.getY()+1.1,at.getZ()+.5,Purse.coin(Purse.Kind.GARNET,fee));
            payment.setTarget(p.getUUID());
            // Reserve the week before publishing the entity. A cancelled spawn must not consume space.
            tag.putLong(weekKey,week);
            if (!level.addFreshEntity(payment)) {
                tag.remove(weekKey);
                return;
            }
            if (pit.isRemoved() || !CountingHouse.local() || town.settlement.market.treasury()<fee
                    || !pit.insert(load,true).isEmpty() || !pit.insert(load,false).isEmpty()) {
                tag.remove(weekKey);
                payment.discard();
                return;
            }
            town.settlement.market.addTreasury(-fee);
            data.setDirty();
            level.playSound(null,at,SoundEvents.VILLAGER_TRADE,SoundSource.NEUTRAL,.8F,1F);
            ExileXp.awardFirst(p,Skill.require("waste_management"),5,"garbage_day");
            return;
        }
    }
}
