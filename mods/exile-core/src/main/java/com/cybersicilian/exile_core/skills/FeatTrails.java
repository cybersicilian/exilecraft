package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.company.Fellows;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile_core.sky.LocalSky;
import static com.cybersicilian.exile_core.skills.FeatKit.*;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.minecraft.world.level.material.MapColor;

final class FeatTrails {
    record Print(BlockPos pos, String name, String meal, long time, long hour, boolean web, long ate) {}
    static void init() {
        NeoForge.EVENT_BUS.addListener(FeatTrails::track);
        ServerPerkTicks.add(e -> tick((ServerPlayer) e.getEntity()));
        act("dew_reader", "Read dawn tracks in the grass.", c -> c.at(".*grass.*"), c -> trace(c, 12000, "dew"));
        act("web_reader", "Inspect a web.", c -> c.at(".*web"), c -> trace(c, 24000, "web"));
        act("track_reader", "Inspect the ground.", c -> c.block, c -> trace(c, 24000, "print"));
        act("scat_reader", "Look for animal droppings.", c -> c.block, c -> trace(c, 24000, "meal"));
        act("trail_blaze", "Cut a notch with an axe.",
                c -> c.edit() && c.s.is(BlockTags.LOGS) && c.h.is(ItemTags.AXES), c -> {
                    for (var q : Fellows.partyAwake(c.p))
                        if (q.level() == c.l)
                            pin(q, "blaze", c.b);
                    pin(c.p, "blaze", c.b);
                    c.h.hurtAndBreak(1, c.p, EquipmentSlot.MAINHAND);
                    return true;
                });
        act("thumb_map", "Draw today's trail on paper.",
                c -> c.edit() && c.h.is(Items.PAPER) && c.face == Direction.UP, c -> map(c));
        act("landmark", "Name a landmark with paper. Recall with an empty hand.",
                c -> c.h.isEmpty() && c.data.contains("at:landmark") || c.block && c.h.is(Items.PAPER), c -> {
                    if (c.h.isEmpty())
                        return guide(c.p, pin(c.p, "landmark"));
                    pin(c.p, "landmark", c.b);
                    return c.say(c.b.toShortString());
                });
        act("homing", "Follow your trail back.", c -> true, c -> guide(c.p, pin(c.p, "start")));
        act("shortcut_nose", "Look along a passage to check your trail.", c -> true, c -> passage(c, true));
        act("dead_end_sense", "Look down a tunnel.", c -> true, c -> passage(c, false));
        act("bridge_sense", "Inspect a bridge or branch.",
                c
                -> c.block,
                c
                -> c.say(c.s.isFaceSturdy(c.l, c.b, Direction.UP) && !(c.s.getBlock() instanceof FallingBlock) ? "✓"
                                                                                                               : "↓"));
        act("ford_finder", "Watch an animal beside water.",
                c -> c.mob instanceof Animal, c -> ford(c, c.mob.blockPosition()));
        act("pass_finder", "Survey the hills ahead.", c -> true, c -> pass(c));
        act("camp_nose", "Sniff for a sheltered camp.", c -> true, c -> camp(c));
        act("river_reader", "Look for shallow water.", c -> true, c -> ford(c, c.p.blockPosition()));
    }
    // Do not sample every loaded creature on servers without an active tracker.
    private static final Map<ServerLevel, Long> listening = new WeakHashMap<>();
    static void track(EntityTickEvent.Post event) {
        Entity m = event.getEntity();
        if (!(m instanceof Mob || m instanceof ServerPlayer) || !(m.level() instanceof ServerLevel l)
                || m.tickCount % 40 != 0 || listening.getOrDefault(l, -1L) < l.getGameTime() || !m.onGround()
                || m.isSpectator() || m.isInvisible())
            return;
        if (m instanceof ServerPlayer p && feat(p, "ash_walker")
                && name(l.getBlockState(p.getOnPos())).matches(".*(ash|dust|snow).*"))
            return;
        var history=FieldHistory.get(l);
        var q=history.tracks;
        var data=m.getPersistentData().getCompound("exile_actions");
        long ate=data.getLong("ate");
        boolean scat=ate>0 && l.getGameTime()-ate>=600 && !data.getBoolean("passedMeal");
        if(scat)data.putBoolean("passedMeal",true);
        if(!scat && m.getDeltaMovement().horizontalDistanceSqr()<.0001 && m.xOld==m.getX() && m.zOld==m.getZ()
                && !l.getBlockState(m.blockPosition()).is(Blocks.COBWEB))return;
        history.setDirty();
        while (q.size() >= 2048) q.removeLast();
        q.addFirst(new Print(m.blockPosition(), label(m),
                scat ? data.getString("meal") : "", l.getGameTime(),
                LocalSky.solarTickOfDayAt(l, m.blockPosition()), l.getBlockState(m.blockPosition()).is(Blocks.COBWEB),ate));
    }
    static boolean trace(PerkAction c, int age, String mode) {
        var list = FieldHistory.get(c.l).tracks;
        if (list != null)
            for (Print v : list) {
                if (c.now - v.time > age)
                    break;
                if (!v.pos.closerThan(c.b, 1.5) || v.name.equals(label(c.p))
                        || mode.equals("web") && !v.web || mode.equals("dew") && v.hour < 18000
                        || mode.equals("meal") && v.meal.isBlank())
                    continue;
                point(c.p, v.pos);
                return c.say(
                        v.name + " · " + (c.now - (mode.equals("meal")?v.ate:v.time)) / 20 + " s" + (mode.equals("meal") ? " · " + v.meal : ""));
            }
        return c.say("—");
    }
    static void tick(ServerPlayer p) {
        if (p.tickCount % 20 != 0)
            return;
        if (any(p, "snake_tongue", "dew_reader", "web_reader", "track_reader", "scat_reader"))
            listening.put(p.serverLevel(), p.level().getGameTime() + 40);
        var blaze = pin(p, "blaze");
        if (close(p, blaze, 28) && p.level().getBlockState(blaze).is(BlockTags.LOGS))
            point(p, blaze);
        if (!any(p, "path_memory", "thumb_map", "homing", "shortcut_nose"))
            return;
        var d = state(p);
        BlockPos b = p.blockPosition();
        if (d.getLong("trailDay") != day(p) || pin(p, "start") == null) {
            d.putLong("trailDay", day(p));
            pin(p, "start", b);
            d.put("route", new CompoundTag());
        }
        var route = d.getCompound("route");
        var prev = pin(p, "last");
        if (prev == null || !prev.closerThan(b, 2)) {
            var key = Long.toString(b.asLong());
            if (route.contains(key))
                route.putBoolean(key, true);
            else if (route.size() < 768)
                route.putBoolean(key, false);
            pin(p, "last", b);
        }
        if (feat(p, "path_memory") && dark(p))
            for (String key : route.getAllKeys()) {
                var pos = BlockPos.of(Long.parseLong(key));
                if (route.getBoolean(key) && pos.closerThan(b, 10))
                    point(p, pos);
            }
    }
    static boolean map(PerkAction c) {
        var route = c.data.getCompound("route");
        if (route.isEmpty())
            return false;
        ItemStack map = MapItem.create(c.l, c.b.getX(), c.b.getZ(), (byte) 3, false, false);
        MapItemSavedData sheet = MapItem.getSavedData(map, c.l);
        if (sheet == null)
            return false;
        for (String key : route.getAllKeys()) {
            var pos = BlockPos.of(Long.parseLong(key));
            int x = 64 + (pos.getX() - sheet.centerX) / 8, z = 64 + (pos.getZ() - sheet.centerZ) / 8;
            if (x >= 0 && x < 128 && z >= 0 && z < 128)
                sheet.setColor(x, z, MapColor.COLOR_RED.getPackedId(MapColor.Brightness.NORMAL));
        }
        c.l.setMapData(map.get(DataComponents.MAP_ID), sheet.locked());
        sign(map, "Trail · " + day(c.p));
        return c.make(map);
    }
    static boolean passage(PerkAction c, boolean familiar) {
        var route = c.data.getCompound("route");
        var queue = new ArrayDeque<BlockPos>();
        var seen = new HashSet<BlockPos>();
        var start = c.p.blockPosition();
        var dir = c.p.getDirection();
        queue.add(start.relative(dir));
        while (!queue.isEmpty() && seen.size() < 256) {
            var b = queue.remove();
            if (!seen.add(b) || Vec3.atLowerCornerOf(b.subtract(start)).dot(Vec3.atLowerCornerOf(dir.getNormal())) < 1
                    || !c.l.hasChunkAt(b) || !c.l.getBlockState(b).getCollisionShape(c.l, b).isEmpty()
                    || !c.l.getBlockState(b.above()).getCollisionShape(c.l, b.above()).isEmpty())
                continue;
            if (familiar ? !b.closerThan(start, 4) && route.contains(Long.toString(b.asLong()))
                         : !b.closerThan(start, 12))
                return guide(c.p, b);
            for (Direction side : Direction.Plane.HORIZONTAL) queue.add(b.relative(side));
        }
        return c.say(familiar ? "—" : "Dead end");
    }
    static boolean ford(PerkAction c, BlockPos base) {
        for (var b : BlockPos.withinManhattan(base, 12, 2, 12))
            if (c.l.hasChunkAt(b) && c.l.getFluidState(b).is(FluidTags.WATER) && c.l.isEmptyBlock(b.above())
                    && c.l.getBlockState(b.below()).isSolid())
                return guide(c.p, b.immutable());
        return false;
    }
    static boolean pass(PerkAction c) {
        BlockPos best = null;
        for (int i = -4; i <= 4; i++) {
            var at = c.p.blockPosition()
                             .relative(c.p.getDirection(), 32)
                             .relative(c.p.getDirection().getClockWise(), i * 5);
            if (!c.l.hasChunkAt(at))
                continue;
            int h = surface(c.l, at);
            if (best == null || h < best.getY())
                best = new BlockPos(at.getX(), h, at.getZ());
        }
        return guide(c.p, best);
    }
    static boolean camp(PerkAction c) {
        for (var b : BlockPos.withinManhattan(c.p.blockPosition(), 10, 3, 10))
            if (c.l.hasChunkAt(b) && c.l.isEmptyBlock(b) && c.l.isEmptyBlock(b.above())
                    && c.l.getBlockState(b.below()).isSolid() && !c.l.canSeeSky(b)
                    && c.l.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, new AABB(b).inflate(6))
                            .isEmpty())
                return guide(c.p, b.immutable());
        return false;
    }
}
