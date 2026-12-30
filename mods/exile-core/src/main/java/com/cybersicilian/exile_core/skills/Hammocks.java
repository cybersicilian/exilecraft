package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.mojang.math.Transformation;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.joml.Vector3f;

/** One persistent interaction target owns the sling and its two strings. Cloth strips have no loot. */
final class Hammocks {
    private Hammocks() {}
    private static final String SLING = "exile_hammock", STRIP = "exile_sling_panel", USING = "sleeping_in_hammock";

    static void init() {
        NeoForge.EVENT_BUS.addListener(Hammocks::use);
        NeoForge.EVENT_BUS.addListener(Hammocks::tick);
        NeoForge.EVENT_BUS.addListener(Hammocks::asleep);
        NeoForge.EVENT_BUS.addListener((PlayerWakeUpEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) p.getPersistentData().remove(USING);
        });
    }

    private static boolean allowed(ServerPlayer p, BlockPos at) {
        return PerkAction.allowed(p,at) && !Locks.keepsOut(p.serverLevel(),at,p);
    }

    static boolean sling(PerkAction c) {
        if (!c.edit() || !allowed(c.p,c.b) || c.h.getCount()<2 || !c.h.is(Items.STRING) || !c.s.is(BlockTags.LOGS)) return false;
        for (var dir : Direction.Plane.HORIZONTAL) {
            for (int d=1;d<=5;d++) {
                var at = c.b.relative(dir,d);
                if (!allowed(c.p,at)) break;
                if (c.l.getBlockState(at).is(BlockTags.LOGS)) {
                    if (d>=3 && deploy(c,dir,d)) return true;
                    break;
                }
                if (!c.l.isEmptyBlock(at) || !c.l.isEmptyBlock(at.above())) break;
            }
        }
        return false;
    }

    private static boolean deploy(PerkAction c, Direction dir, int distance) {
        var end = c.b.relative(dir,distance);
        var center = c.b.relative(dir,distance/2);
        var bounds = AABB.encapsulatingFullBlocks(c.b,end).inflate(1);
        if (!c.l.getEntitiesOfClass(Interaction.class,bounds,e -> e.getPersistentData().contains(SLING)).isEmpty()) return false;
        var sling = EntityType.INTERACTION.create(c.l);
        if (sling == null) return false;
        var setup = sling.saveWithoutId(new CompoundTag());
        setup.putFloat("width",1.5f);
        setup.putFloat("height",.7f);
        sling.load(setup);
        sling.setPos(center.getCenter().add(0,-.5,0));
        var data = sling.getPersistentData();
        data.putLong(SLING,c.b.asLong());
        data.putLong("other",end.asLong());
        data.putBoolean("recover",!c.p.isCreative());
        if (!c.l.addFreshEntity(sling)) return false;
        var installed = new ArrayList<Entity>();
        installed.add(sling);
        boolean x = dir.getAxis()==Direction.Axis.X;
        for (int i=1;i<distance;i++) {
            var panel = EntityType.BLOCK_DISPLAY.create(c.l);
            var pos = c.b.relative(dir,i);
            if (panel != null) {
                var tag = panel.saveWithoutId(new CompoundTag());
                tag.put("block_state",NbtUtils.writeBlockState((i==1 || i==distance-1
                        ? Blocks.WHITE_WOOL : Blocks.CYAN_WOOL).defaultBlockState()));
                float lift = distance>3 && (i==1 || i==distance-1) ? .12f : 0;
                var t = new Transformation(new Vector3f(x?0:.1f,.36f+lift,x?.1f:0),null,
                        new Vector3f(x?1:.8f,.13f,x?.8f:1),null);
                tag.put("transformation",Transformation.EXTENDED_CODEC.encodeStart(NbtOps.INSTANCE,t).getOrThrow());
                panel.load(tag);
                panel.setPos(pos.getX(),pos.getY(),pos.getZ());
                panel.getPersistentData().putUUID(STRIP,sling.getUUID());
                panel.getPersistentData().putLong(SLING,center.asLong());
            }
            if (panel == null || !c.l.addFreshEntity(panel)) {
                installed.forEach(Entity::discard);
                return false;
            }
            installed.add(panel);
        }
        c.h.consume(2,c.p);
        return true;
    }

    private static boolean occupied(ServerLevel level, Interaction sling) {
        return level.players().stream().anyMatch(s -> s.isSleeping() && s.getPersistentData().hasUUID(USING)
                && s.getPersistentData().getUUID(USING).equals(sling.getUUID()));
    }

    private static void use(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || e.getHand()!=InteractionHand.MAIN_HAND
                || !(e.getTarget() instanceof Interaction sling) || !sling.getPersistentData().contains(SLING)
                || !sling.isAlive() || !allowed(p,sling.blockPosition()) || occupied(p.serverLevel(),sling)) return;
        var level = p.serverLevel();
        if (p.isShiftKeyDown()) {
            if (!allowed(p,BlockPos.of(sling.getPersistentData().getLong(SLING)))
                    || !allowed(p,BlockPos.of(sling.getPersistentData().getLong("other")))) return;
            remove(sling);
        } else {
            if (p.isSleeping() || p.isPassenger() || !FeatKit.night(p) || !level.dimensionType().natural()
                    || !level.isEmptyBlock(sling.blockPosition()) || !level.isEmptyBlock(sling.blockPosition().above())
                    || com.cybersicilian.exile_core.world.weather.StormSleep.monstersNear(p,sling.blockPosition())
                    || p.startSleepInBed(sling.blockPosition()).left().isPresent()) return;
            p.getPersistentData().putUUID(USING,sling.getUUID());
        }
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }

    private static void asleep(CanContinueSleepingEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.getPersistentData().hasUUID(USING)) return;
        Entity sling = p.serverLevel().getEntity(p.getPersistentData().getUUID(USING));
        if (sling instanceof Interaction && p.getSleepingPos().filter(sling.blockPosition()::equals).isPresent()) {
            e.setContinueSleeping(sling.isAlive() && FeatKit.night(p));
        } else {
            p.getPersistentData().remove(USING);
        }
    }

    private static void remove(Interaction sling) {
        if (!sling.isAlive()) return;
        if (sling.getPersistentData().getBoolean("recover")) sling.spawnAtLocation(new ItemStack(Items.STRING,2));
        sling.discard();
    }

    private static void tick(EntityTickEvent.Post e) {
        var entity = e.getEntity();
        if (entity.tickCount%20!=0 || !(entity.level() instanceof ServerLevel level)) return;
        if (entity instanceof Display.BlockDisplay panel && panel.getPersistentData().hasUUID(STRIP)) {
            var data = entity.getPersistentData();
            if (level.hasChunkAt(BlockPos.of(data.getLong(SLING))) && level.getEntity(data.getUUID(STRIP))==null)
                panel.discard();
        } else if (entity instanceof Interaction sling && sling.getPersistentData().contains(SLING)) {
            var data = sling.getPersistentData();
            BlockPos a = BlockPos.of(data.getLong(SLING)), b = BlockPos.of(data.getLong("other"));
            if (level.hasChunkAt(a) && level.hasChunkAt(b)
                    && (!level.getBlockState(a).is(BlockTags.LOGS) || !level.getBlockState(b).is(BlockTags.LOGS))) remove(sling);
        }
    }
}
