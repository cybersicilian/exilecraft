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
    record Print(BlockPos pos, String name, String meal, long time, long hour, boolean web, long ate, String species, String animal) {}
    /** A top face need not be a full cube. Test a landing with this character's actual hitbox. */
    private static String bearing(PerkAction c) {
        if (!c.s.canSurvive(c.l, c.b)) return "↓";
        if (c.s.getBlock() instanceof FallingBlock && FallingBlock.isFree(c.l.getBlockState(c.b.below()))) return "↓";
        if (c.s.is(Blocks.SCAFFOLDING) && ScaffoldingBlock.getDistance(c.l, c.b) >= 7) return "↓";
        var feet = net.minecraft.world.phys.shapes.CollisionContext.of(c.p);
        var shape = c.s.getCollisionShape(c.l, c.b, feet);
        if (shape.isEmpty()) return "↓";
        var centre = c.b.getCenter();
        for (var box : shape.toAabbs()) {
            var landing = c.p.getBoundingBox().move(centre.x - c.p.getX(), c.b.getY() + box.maxY - c.p.getY(),
                    centre.z - c.p.getZ());
            if (box.move(c.b).intersects(landing.move(0, -.001, 0)) && c.l.noCollision(c.p, landing))
                return "✓";
        }
        return "↓";
    }

    private static boolean landmark(PerkAction c) {
        String dim = c.l.dimension().location().toString();
        var all = c.data.getCompound("landmarks");
        if (c.data.contains("at:landmark")) {
            var legacy = new CompoundTag();
            String world = c.data.getString("dim:landmark");
            var pos = BlockPos.of(c.data.getLong("at:landmark"));
            legacy.putString(Long.toString(pos.asLong()), pos.toShortString());
            all.put(world, legacy);
            c.data.remove("at:landmark");
            c.data.remove("dim:landmark");
            c.data.put("landmarks", all);
        }
        var pins = all.getCompound(dim);
        if (!c.h.isEmpty()) {
            var name = c.h.get(DataComponents.CUSTOM_NAME);
            String title = name == null ? c.s.getBlock().getName().getString() : name.getString(80);
            String key = Long.toString(c.b.asLong());
            pins.putString(key, title);
            all.put(dim, pins);
            c.data.put("landmarks", all);
            c.data.putString("nextLandmark", key);
            return c.say(title + " · " + c.b.toShortString());
        }
        if (pins.isEmpty()) return false;
        var keys = new ArrayList<>(pins.getAllKeys());
        Collections.sort(keys);
        int at = Math.max(0, keys.indexOf(c.data.getString("nextLandmark")));
        String key = keys.get(at);
        c.data.putString("nextLandmark", keys.get((at + 1) % keys.size()));
        var b = BlockPos.of(Long.parseLong(key));
        c.say(pins.getString(key) + " · " + b.toShortString());
        return guide(c.p, b);
    }
    static void init() {
        NeoForge.EVENT_BUS.addListener(FeatTrails::track);
        ServerPerkTicks.add(e -> tick((ServerPlayer) e.getEntity()));
        act("dew_reader", "Read dawn tracks in the grass.", c -> c.at(".*grass.*"), c -> trace(c, 12000, "dew"));
        act("web_reader", "Inspect a web.", c -> c.at(".*web"), c -> trace(c, 24000, "web"));
        act("track_reader", "Inspect the ground.", c -> c.block, c -> trace(c, 24000, "print"));
        act("scat_reader", "Look for animal droppings.", c -> c.block, c -> trace(c, 24000, "meal"));
        act("trail_blaze", "Cut a notch with an axe.",
                c -> c.edit() && c.s.is(BlockTags.LOGS) && c.h.is(ItemTags.AXES), c -> {
                    if (!FieldMarks.place(c, "notch", 0, Long.MAX_VALUE - c.now)) return false;
                    var mark = FieldMarks.get(c.l).sites.get(c.b.asLong());
                    Fellows.party(c.p).ifPresent(party -> mark.putUUID("company", party.id()));
                    c.h.hurtAndBreak(1, c.p, EquipmentSlot.MAINHAND);
                    return true;
                });
        act("thumb_map", "Draw today's trail on paper.",
                c -> c.edit() && c.h.is(Items.PAPER) && c.face == Direction.UP, c -> map(c));
        act("landmark", "Name a landmark with paper. Recall with an empty hand.",
                c -> c.h.isEmpty() && (c.data.contains("landmarks") || c.data.contains("at:landmark"))
                        || c.block && c.h.is(Items.PAPER), FeatTrails::landmark);
        act("homing", "Follow your trail back.", c -> true, FeatTrails::retrace);
        act("shortcut_nose", "Look along a passage to check your trail.", c -> true, FeatTrails::passage);
        act("dead_end_sense", "Look down a tunnel.", c -> true, PassageSurvey::inspect);
        act("bridge_sense", "Inspect a bridge or branch.", c -> c.block, c -> c.say(bearing(c)));
        act("ford_finder", "Watch an animal beside water.",
                c -> c.mob instanceof Animal, c -> {
                    if (!ford(c, c.mob.blockPosition())) return false;
                    fx(c.p, MobEffects.WATER_BREATHING, 600);
                    return true;
                });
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
        boolean quarry = m instanceof Animal a && QuarrySigns.game(a);
        q.addFirst(new Print(m.blockPosition(), label(m),
                scat ? data.getString("meal") : "", l.getGameTime(),
                LocalSky.solarTickOfDayAt(l, m.blockPosition()), l.getBlockState(m.blockPosition()).is(Blocks.COBWEB),ate,
                quarry ? net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString() : "",
                quarry ? m.getStringUUID() : ""));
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
                if (mode.equals("dew") || mode.equals("web")) {
                    // Follow a more recent print of this kind, even if the creature has already moved on.
                    for (Print later : list) {
                        if (later.time <= v.time) break;
                        if (later.name.equals(v.name) && close(c.p, later.pos, 48)) {
                            guide(c.p, later.pos);
                            break;
                        }
                    }
                    if (mode.equals("web")) fx(c.p, MobEffects.DIG_SPEED, 300);
                } else point(c.p, v.pos);
                return c.say(
                        v.name + " · " + (c.now - (mode.equals("meal")?v.ate:v.time)) / 20 + " s" + (mode.equals("meal") ? " · " + v.meal : ""));
            }
        return c.say("—");
    }
    static boolean notch(ServerLevel level, BlockPos b, CompoundTag mark) {
        if (!level.getBlockState(b).is(BlockTags.LOGS)) return false;
        if (level.getGameTime() % 20 != 0) return true;
        for (var p : level.players()) {
            if (!b.closerToCenterThan(p.position(), 28)) continue;
            if (com.cybersicilian.exile_core.character.Characters.is(p, mark.getUUID("owner"))
                    || mark.hasUUID("company") && Fellows.party(p).filter(party ->
                            party.id().equals(mark.getUUID("company"))).isPresent())
                point(p, b);
        }
        return true;
    }
    // A return journey follows the bends in reverse order. Recording it as an outward
    // journey while following it would send the walker back and forth between two points.
    private static boolean retrace(PerkAction c) {
        var d = c.data;
        if (active(c.p, "returning")) {
            d.remove("returning");
            return c.say("×");
        }
        var path = d.getList("journey", 4);
        if (path.isEmpty() || !c.l.dimension().location().toString().equals(d.getString("journeyWorld")))
            return false;
        start(c.p, "returning", 1200);
        return back(c.p, path);
    }
    private static boolean back(ServerPlayer p, net.minecraft.nbt.ListTag path) {
        while (!path.isEmpty()) {
            var b = BlockPos.of(((net.minecraft.nbt.LongTag) path.get(path.size() - 1)).getAsLong());
            if (!b.closerToCenterThan(p.position(), 2)) return guide(p, b);
            path.remove(path.size() - 1);
        }
        state(p).remove("returning");
        return true;
    }
    private static void journey(ServerPlayer p, BlockPos b) {
        var d = state(p);
        String dim = p.level().dimension().location().toString();
        if (!dim.equals(d.getString("journeyWorld"))) {
            d.remove("returning");
            d.remove("journey");
            d.putString("journeyWorld", dim);
        }
        var path = d.getList("journey", 4);
        if (active(p, "returning")) {
            back(p, path);
            return;
        }
        if (!path.isEmpty() && BlockPos.of(((net.minecraft.nbt.LongTag) path.get(path.size() - 1)).getAsLong()).closerThan(b, 2)) return;
        if (path.size() >= 512) path.remove(0);
        path.add(net.minecraft.nbt.LongTag.valueOf(b.asLong()));
        d.put("journey", path);
    }
    // Keep the map for today's paper print separate from learned paths.
    private static void memory(ServerPlayer p, BlockPos b, boolean moved) {
        var d = state(p);
        var world = "paths:" + p.level().dimension().location();
        var cells = d.getCompound(world);
        int x = b.getX() >> 4, z = b.getZ() >> 4;
        if (moved) {
            String cell = x + "," + z;
            var samples = cells.getCompound(cell);
            String key = Long.toString(b.asLong());
            if (!samples.getBoolean(key)) {
                samples.putBoolean(key, samples.contains(key));
                cells.put(cell, samples);
                d.put(world, cells);
            }
        }
        if (!dark(p)) return;
        int count = 0;
        for (int i = x-1; i <= x+1; i++) for (int j = z-1; j <= z+1; j++) {
            var samples = cells.getCompound(i + "," + j);
            for (String key : samples.getAllKeys()) {
                if (!samples.getBoolean(key)) continue;
                var pos = BlockPos.of(Long.parseLong(key));
                if (pos.closerThan(b, 10)) {
                    point(p, pos);
                    if (++count == 8) return;
                }
            }
        }
    }
    static void tick(ServerPlayer p) {
        if (p.tickCount % 20 != 0)
            return;
        if (any(p, "snake_tongue", "dew_reader", "web_reader", "track_reader", "scat_reader")
                || PerkAction.has(p,"hunting.read_the_scat") || PerkAction.has(p,HuntingPerks.QUARRY_SIGN))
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
        if (feat(p, "homing")) journey(p, b);
        if (feat(p, "path_memory")) memory(p, b, prev == null || !prev.closerThan(b, 2));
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
    static boolean passage(PerkAction c) {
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
            if (!b.closerThan(start, 4) && route.contains(Long.toString(b.asLong())))
                return guide(c.p, b);
            for (Direction side : Direction.Plane.HORIZONTAL) queue.add(b.relative(side));
        }
        return c.say("—");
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
        var foes = near(c.p, Mob.class, 32).stream()
                .filter(m -> m instanceof net.minecraft.world.entity.monster.Enemy).toList();
        for (var b : BlockPos.withinManhattan(c.p.blockPosition(), 10, 3, 10)) {
            if (!c.l.hasChunkAt(b) || !c.l.isEmptyBlock(b) || !c.l.isEmptyBlock(b.above())
                    || !c.l.getBlockState(b.below()).isFaceSturdy(c.l, b.below(), Direction.UP)
                    || !c.l.getFluidState(b.below()).isEmpty() || c.l.isRainingAt(b) || c.l.canSeeSky(b)) continue;
            var eye = b.getCenter().add(0, 1, 0);
            boolean exposed = false;
            for (var m : foes) {
                if (m.distanceToSqr(eye) < 36 || c.l.clip(new net.minecraft.world.level.ClipContext(m.getEyePosition(),
                        eye, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.NONE, m)).getType() == HitResult.Type.MISS) {
                    exposed = true;
                    break;
                }
            }
            if (!exposed) return guide(c.p, b.immutable());
        }
        return false;
    }
}
