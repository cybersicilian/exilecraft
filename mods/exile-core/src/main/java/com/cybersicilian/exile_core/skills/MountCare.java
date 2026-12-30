package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.house.Houses;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import static com.cybersicilian.exile_core.skills.OddJobsWaveNinePerks.*;

public final class MountCare {
    private MountCare() {}
    private static final String HOME = "exile_limp_home", BREATHE = "exile_catch_breath";
    private static final Map<ServerPlayer, Press> INPUT = new WeakHashMap<>();
    private static final Set<Animal> BUSY = Collections.newSetFromMap(new WeakHashMap<>());
    private record Press(int vehicle, boolean held, long first) {}

    static void init() {
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent e) -> {
            if (e.getLevel() instanceof ServerLevel && e.getEntity() instanceof Animal a
                    && (a.getPersistentData().contains(HOME) || a.getPersistentData().contains(BREATHE))) BUSY.add(a);
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (!BUSY.isEmpty() && e.getServer().getTickCount() % 10 == 0) BUSY.removeIf(MountCare::rest);
        });
        NeoForge.EVENT_BUS.addListener((EntityMountEvent e) -> {
            if (e.isMounting() && e.getEntityBeingMounted() instanceof Animal a && a.level() instanceof ServerLevel
                    && a.getPersistentData().contains(HOME)) a.getPersistentData().remove(HOME);
        });
    }

    static void inspect(PlayerInteractEvent.EntityInteract event, ServerPlayer p, AbstractHorse horse) {
        var held = p.getMainHandItem();
        if (held.isEmpty() && horse.isTamed() && FieldAnimals.ours(horse,p) && !horse.isLeashed()
                && TailoringPerks.isFittedSaddle(horse.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.BODY))) {
            // Transfer the existing lead. No lead is created or spent, and neither end can form a cycle.
            var pack=p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.horse.AbstractChestedHorse.class,
                    horse.getBoundingBox().inflate(6),h -> h!=horse && h.hasChest() && h.isTamed()
                            && h.getLeashHolder()==p && FieldAnimals.ours(h,p) && h.hasLineOfSight(horse))
                    .stream().min(Comparator.comparingDouble(h -> h.distanceToSqr(horse))).orElse(null);
            if(pack!=null) {
                pack.setLeashedTo(horse,true);
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }
        }
        if (held.is(Items.LEAD) && ExileSkills.has(p, STRING) && eligible(p,horse)) {
            var chain = new ArrayList<AbstractHorse>();
            chain.add(horse);
            while (chain.size() < 3 && (p.hasInfiniteMaterials() || chain.size() < held.getCount())) {
                var last = chain.getLast();
                var next = p.serverLevel().getEntitiesOfClass(AbstractHorse.class, last.getBoundingBox().inflate(6),
                        h -> !chain.contains(h) && eligible(p,h) && h.distanceToSqr(last) < 36 && last.hasLineOfSight(h))
                        .stream().min(Comparator.comparingDouble(h -> h.distanceToSqr(last))).orElse(null);
                if (next == null) break;
                chain.add(next);
            }
            for (int i=0; i<chain.size(); i++) {
                var h = chain.get(i);
                Tether.free(h,StancePerks.GROUND_TIED);
                h.setLeashedTo(i == 0 ? p : chain.get(i-1), true);
            }
            held.consume(chain.size(),p);
            if (chain.size() > 1) ExileXp.awardFirst(p,Skill.named("riding"),5,"string");
        } else if (held.isEmpty() && ExileSkills.has(p, READ_THE_HORSE)) {
            p.displayClientMessage(Component.translatable("exile_core.riding.traits",
                    String.format(Locale.ROOT,"%.3f",horse.getAttributeBaseValue(Attributes.MOVEMENT_SPEED)),
                    String.format(Locale.ROOT,"%.3f",horse.getAttributeBaseValue(Attributes.JUMP_STRENGTH)),
                    horse.getTemper(),horse.getMaxTemper()), true);
            ExileXp.awardFirst(p,Skill.named("riding"),4,"read_the_horse");
        } else return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static boolean eligible(ServerPlayer p, AbstractHorse h) {
        return h.isAlive() && h.isTamed() && !h.isVehicle() && !h.isPassenger() && !h.isLeashed()
                && h.canBeLeashed() && (h.getOwnerUUID()==null || p.getUUID().equals(h.getOwnerUUID()));
    }

    static boolean secondTap(long now, long first) {
        return first >= 0 && now > first && now - first <= 7;
    }

    static void tick(ServerPlayer p) {
        if (!(p.getVehicle() instanceof Animal mount) || mount.getControllingPassenger() != p) {
            if (!INPUT.isEmpty()) INPUT.remove(p);
            return;
        }
        var last = INPUT.get(p);
        boolean forward = p.zza > .5f;
        long now = p.level().getGameTime();
        if (last != null && last.vehicle == mount.getId() && last.held == forward) return;
        long first = last == null || last.vehicle != mount.getId() ? -1 : last.first;
        boolean burst = forward && secondTap(now,first);
        INPUT.put(p,new Press(mount.getId(),forward,burst ? -1 : forward ? now : first));
        if (!burst || !NicheActs.real(p) || !ExileSkills.has(p,GALLOP)
                || mount.getPersistentData().getLong(BREATHE) > now) return;
        mount.getPersistentData().putLong(BREATHE,now+160);
        BUSY.add(mount);
        mount.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,80,1));
        mount.playSound(SoundEvents.HORSE_GALLOP,.8f,1.15f);
        ExileXp.awardFirst(p,Skill.named("riding"),5,"gallop");
    }

    static void home(Animal a, ServerPlayer p) {
        BlockPos home = Houses.bed(p,p.level().dimension());
        if (home == null) home = FeatKit.home(p);
        if (home == null && a.hasRestriction()) home = a.getRestrictCenter();
        if (home == null) home = p.serverLevel().getSharedSpawnPos();
        send(a,home);
    }

    /** A loaded animal navigates in short segments. Its cargo and destination stay on the same entity. */
    public static void send(Animal a, BlockPos home) {
        Tether.free(a,StancePerks.GROUND_TIED);
        a.getPersistentData().putString("exile_route_dimension",a.level().dimension().location().toString());
        a.getPersistentData().putLong(HOME,home.asLong());
        BUSY.add(a);
    }

    private static boolean rest(Animal a) {
        if (a.isRemoved() || !(a.level() instanceof ServerLevel l)) return true;
        var d = a.getPersistentData();
        long left = d.getLong(BREATHE) - l.getGameTime();
        if (left <= 0) d.remove(BREATHE);
        else if (left <= 80 && !a.hasEffect(MobEffects.MOVEMENT_SLOWDOWN))
            a.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,(int)left,0));
        if (d.contains(HOME)) {
            var dest = BlockPos.of(d.getLong(HOME));
            if (a.isVehicle() || a.isLeashed() || dest.closerToCenterThan(a.position(),4)
                    || d.contains("exile_route_dimension") && !d.getString("exile_route_dimension").equals(l.dimension().location().toString())) {
                d.remove("exile_route_dimension");
                a.getNavigation().stop();
                d.remove(HOME);
            } else {
                var delta = dest.getCenter().subtract(a.position());
                var step = a.position().add(delta.normalize().scale(Math.min(12,delta.length())));
                if (l.hasChunkAt(BlockPos.containing(step))) {
                    var target = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosTowards(a,12,5,
                            dest.getCenter(),Math.PI / 4);
                    if (delta.lengthSqr() > 144 && target != null) step = target;
                    a.getNavigation().moveTo(step.x,step.y,step.z,.65);
                }
            }
        }
        return !d.contains(HOME) && !d.contains(BREATHE);
    }
}
