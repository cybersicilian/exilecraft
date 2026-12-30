package com.cybersicilian.exile_core.skills;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile_core.body.BodyTemperature;
import static com.cybersicilian.exile_core.skills.FeatKit.*;
import com.cybersicilian.exile_core.world.weather.Sky;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;

final class FeatLight {
    record Death(BlockPos at, long until, String what) {}
    static void init() {
        ServerPerkTicks.add(e -> tick((ServerPlayer) e.getEntity()));
        NeoForge.EVENT_BUS.addListener(FeatLight::death);
        NeoForge.EVENT_BUS.addListener(FeatLight::rise);
        NeoForge.EVENT_BUS.addListener((LivingChangeTargetEvent e) -> {
            if (e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && e.getEntity() instanceof Mob m
                    && feat(p, "long_shadow") && twilight(p) && m instanceof Enemy && ready(p, "decoy", 100)) {
                Vec3 v = p.position().add(clock(p) < 6000 ? -4 : 4, 0, 0);
                e.setNewAboutToBeSetTarget(null);
                m.getNavigation().moveTo(v.x, v.y, v.z, 1);
            }
        });
        act("bone_reader", "Read bones at a death site.", c -> c.h.is(Items.BONE), c -> {
            for (var d : recent(c.l))
                if (close(c.p, d.at, 16)) {
                    guide(c.p, d.at);
                    return c.say(d.what);
                }
            return !read(c.h, "bones").isBlank() && c.say(read(c.h, "bones"));
        });
        act("star_born", "Find your birth star under a clear night sky.",
                c -> night(c.p) && c.l.canSeeSky(c.p.blockPosition()), FeatSky::star);
        act("frost_writer", "Breathe a named item’s word on cold glass.",
                c -> c.edit() && c.at(".*glass.*") && c.h.has(DataComponents.CUSTOM_NAME)
                        && c.face.getAxis().isHorizontal() && FrostWord.cold(c.l,c.b), FrostWord::write);
        FrostWord.init();
        act("sun_catcher", "Reflect sunlight with glass or a blade.",
                c
                -> !night(c.p) && c.l.canSeeSky(c.p.blockPosition())
                        && (c.hand(".*glass.*") || c.h.is(ItemTags.SWORDS)),
                c -> {
                    if (!ready(c.p, "glareFlash", 300)) return false;
                    var b = look(c.p, 24);
                    for (Mob m : near(c.p, Mob.class, 28))
                        if (m instanceof Enemy && m.blockPosition().closerThan(b, 4) && c.p.hasLineOfSight(m))
                            fx(m, MobEffects.MOVEMENT_SLOWDOWN, 100);
                    line(c.p, c.p.getEyePosition(), b.getCenter());
                    c.l.sendParticles(ParticleTypes.FLASH, b.getX() + .5, b.getY() + 1, b.getZ() + .5, 1, 0, 0, 0, 0);
                    return true;
                });
        act("shadow_clock", "Read your shadow in sunlight.",
                c -> !night(c.p) && c.l.canSeeSky(c.p.blockPosition()), c -> {
                    int until = (int) Math.floorMod(12000L - clock(c.p), 24000L);
                    return c.say(hour(c.p) + " · sunset in " + until / 1000 + " h "
                            + (until % 1000 * 60 / 1000) + " min");
                });
        act("shadow_puppet", "Cast a beast’s shadow on a wall. Name it on paper.",
                c -> c.block && c.face.getAxis().isHorizontal(), ShadowPuppet::cast);
        act("lantern_jaw", "Hold a lantern in your teeth or take it back.",
                c -> c.hand(".*lantern") || c.data.contains("jaw"), c -> {
                    if (c.data.contains("jaw")) {
                        var i = ItemStack.parseOptional(c.l.registryAccess(), c.data.getCompound("jaw"));
                        c.data.remove("jaw");
                        give(c.p, i);
                    } else
                        c.data.put("jaw", c.h.split(1).save(c.l.registryAccess()));
                    return true;
                });
        act("glow_hands", "Rub glow berries, ink or lichen onto your hands.",
                c -> c.hand("glow_(berries|lichen|ink_sac)"), c -> {
                    c.h.shrink(1);
                    start(c.p, "glow", 2400);
                    return true;
                });
        act("ember_keeper", "Take a live coal from a fire with a bare hand.",
                c -> c.edit() && hearth(c.s) && c.h.isEmpty(), c -> {
                    if (!ready(c.p, "ember", 1200))
                        return false;
                    ItemStack i = named(Items.CHARCOAL, "Live coal");
                    mark(i, "ember", Long.toString(c.now + 1200));
                    c.p.setItemInHand(InteractionHand.MAIN_HAND, i);
                    return true;
                });
        act("fire_reader", "Read the ashes of a fire.", c -> hearth(c.s) || c.at(".*(fire|furnace).*"), c -> ash(c));
        act("smoke_shaper", "Send a smoke ring from a fire. Crouch for puffs.", c -> hearth(c.s), c -> {
            if (!ready(c.p, "smokeSignal", 200)) return false;
            for (var friend : com.cybersicilian.exile_core.company.Fellows.partyNear(c.p, c.p.position(), 192))
                if (friend != c.p) tellSelf(friend, label(c.p) + " · " + c.b.toShortString()
                        + (c.p.isShiftKeyDown() ? " · Danger" : " · Camp"));
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI / 12, r = c.p.isShiftKeyDown() ? .15 : 1;
                c.l.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, c.b.getX() + .5 + r * Math.sin(a),
                        c.b.getY() + 1, c.b.getZ() + .5 + r * Math.cos(a), 1, 0, .05, 0, .04);
            }
            return true;
        });
        act("kindling_eye", "Inspect wood for moisture.",
                c
                -> c.block && (c.s.is(BlockTags.LOGS) || c.s.is(BlockTags.PLANKS)),
                c -> {
                    if (!Sky.wetFromSky(c.l, c.b.above()) && c.s.getFluidState().isEmpty()) return c.say("Dry");
                    for (var b : BlockPos.withinManhattan(c.b, 8, 3, 8)) {
                        if (!c.l.hasChunkAt(b)) continue;
                        var s = c.l.getBlockState(b);
                        if ((s.is(BlockTags.LOGS) || s.is(BlockTags.PLANKS)) && s.getFluidState().isEmpty()
                                && !Sky.wetFromSky(c.l, b.above())) return guide(c.p, b.immutable());
                    }
                    return c.say("Wet");
                });
        NeoForge.EVENT_BUS.addListener((LivingDropsEvent e) -> {
            if (!(e.getEntity().level() instanceof ServerLevel l)
                    || near(e.getEntity(), ServerPlayer.class, 32).stream().noneMatch(p -> feat(p, "bone_reader")))
                return;
            for (ItemEntity d : e.getDrops())
                if (d.getItem().is(Items.BONE))
                    mark(d.getItem(), "bones", label(e.getEntity()) + " · " + e.getSource().getMsgId());
        });
        FieldHistory.init();
    }
    static boolean ash(PerkAction c) {
        return c.say(FieldHistory.get(c.l).ash(c.b));
    }
    static boolean twilight(ServerPlayer p) {
        long t = clock(p);
        return t < 1000 || t > 23000 || t > 11000 && t < 13000;
    }
    static boolean eclipse(ServerPlayer p) {
        return FeatSky.eclipse(p,0);
    }
    static void death(LivingDeathEvent e) {
        if (e.getEntity() instanceof CampWildlife || !(e.getEntity().level() instanceof ServerLevel l))
            return;
        var q = recent(l);
        FieldHistory.get(l).setDirty();
        q.addFirst(new Death(e.getEntity().blockPosition(), l.getGameTime() + 24000,
                label(e.getEntity()) + " · " + e.getSource().getMsgId()));
        if (q.size() > 512)
            q.removeLast();
    }
    static Deque<Death> recent(ServerLevel l) {
        var q = FieldHistory.get(l).dead;
        while (!q.isEmpty() && q.getLast().until < l.getGameTime()) q.removeLast();
        return q;
    }
    static void rise(MobSpawnEvent.PositionCheck e) {
        if (!(e.getLevel() instanceof ServerLevel l) || !e.getEntity().getType().is(EntityTypeTags.UNDEAD))
            return;
        for (var p : l.players())
            if (p.distanceTo(e.getEntity()) < 24 && feat(p, "grave_calm") && !p.isSprinting()
                    && (find(p, 12, s -> name(s).matches(".*(grave|tomb|headstone).*")) != null
                            || recent(l).stream().anyMatch(d -> close(p, d.at, 12)))) {
                e.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
                return;
            }
    }
    static void glow(ServerPlayer p, BlockPos b) {
        var l = p.serverLevel();
        if (!l.isEmptyBlock(b) || !allowed(p, b))
            return;
        var map = FieldMarks.get(l);
        if (map.sites.size() >= 4096 || map.sites.containsKey(b.asLong()))
            return;
        if (!l.setBlockAndUpdate(b, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 12)))
            return;
        var t = new CompoundTag();
        t.putLong("pos", b.asLong());
        t.putString("kind", "glimmer");
        t.putLong("end", l.getGameTime() + 30);
        map.sites.put(b.asLong(), t);
        map.setDirty();
    }
    private record Light(ServerLevel level, Vec3 from, BlockPos lit) {}
    private static final Map<ServerPlayer, Light> lights = new WeakHashMap<>();

    private static boolean wick(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item
                && (item.getBlock() instanceof TorchBlock || item.getBlock() instanceof CandleBlock);
    }

    /** Follow the actual path, even for a client-driven player whose server velocity has no horizontal component. */
    private static void carried(ServerPlayer p) {
        Light old = lights.get(p);
        var level = p.serverLevel();
        boolean holding = p.isHolding(FeatLight::wick) && feat(p, "candle_saver") && !FeatKit.wetGear(p);
        if (old == null && !holding) return;
        var point = BlockPos.containing(p.getEyePosition());
        Vec3 step = old == null || old.level != level ? Vec3.ZERO : p.position().subtract(old.from);
        boolean forward = holding && step.lengthSqr() > 1e-6 && step.lengthSqr() < 64
                && step.normalize().dot(p.getLookAngle()) > 0;
        BlockPos lit = null;
        if (old != null && old.lit != null && old.level.hasChunkAt(old.lit)) {
            var marks = FieldMarks.get(old.level);
            var t = marks.sites.get(old.lit.asLong());
            if (t != null && "glimmer".equals(t.getString("kind")) && p.getStringUUID().equals(t.getString("wick"))) {
                if (forward && point.equals(old.lit) && old.level.getBlockState(point).is(Blocks.LIGHT)) {
                    if (p.tickCount % 10 == 0) t.putLong("end", level.getGameTime() + 30);
                    lit = point;
                } else {
                    marks.sites.remove(old.lit.asLong());
                    marks.setDirty();
                    var state = old.level.getBlockState(old.lit);
                    if (state.is(Blocks.LIGHT) && state.getValue(LightBlock.LEVEL) == 12)
                        old.level.setBlockAndUpdate(old.lit, state.getFluidState().createLegacyBlock());
                }
            }
        }
        if (!holding) {
            lights.remove(p);
            return;
        }
        if (forward && lit == null && (level.isEmptyBlock(point) || level.getBlockState(point).is(Blocks.WATER)
                && level.getFluidState(point).isSource()) && allowed(p, point)) {
            var map = FieldMarks.get(level);
            if (map.sites.size() < 4096 && !map.sites.containsKey(point.asLong())
                    && level.setBlockAndUpdate(point, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 12)
                            .setValue(LightBlock.WATERLOGGED, level.getBlockState(point).is(Blocks.WATER)))) {
                var t = new CompoundTag();
                t.putLong("pos", point.asLong());
                t.putString("kind", "glimmer");
                t.putString("wick", p.getStringUUID());
                t.putLong("end", level.getGameTime() + 30);
                map.sites.put(point.asLong(), t);
                map.setDirty();
                lit = point;
            }
        }
        lights.put(p, new Light(level, p.position(), lit));
    }

    static void tick(ServerPlayer p) {
        FeatSky.glare(p);
        if (!lights.isEmpty() || p.isHolding(FeatLight::wick)) carried(p);
        if (p.tickCount % 10 != 0)
            return;
        var d = state(p);
        var l = p.serverLevel();
        var b = p.blockPosition();
        if (feat(p, "comet_chaser") && !night(p) && l.canSeeSky(b) && p.isShiftKeyDown()
                && ready(p, "skyFall", 100))
            for (ItemEntity drop : near(p, ItemEntity.class, 32))
                if (is(drop.getItem(), ".*(star|meteor|comet|astral).*")) glance(p, drop);
        if (!d.contains("starY") && com.cybersicilian.exile_core.sky.LocalSky.drawsOverworldSky(l)
                && com.cybersicilian.exile_core.character.Characters.created(p)) FeatSky.birth(p);
        boolean flies = feat(p, "firefly") && night(p);
        if (flies) CampWildlife.swarm(p);
        if (feat(p, "lantern_jaw") && d.contains("jaw"))
            glow(p, b.above());
        if (active(p, "glow"))
            glow(p, look(p, 4).above());
        if (active(p, "ember") && marked(p.getMainHandItem(), "ember"))
            BodyTemperature.warmFor(p, 60);
        if (p.tickCount % 40 != 0)
            return;
        if (feat(p, "corpse_light") && p.isShiftKeyDown() && ready(p, "graveTrail", 100))
            recent(l).stream().filter(site -> close(p, site.at, 48)).findFirst()
                    .ifPresent(site -> guide(p, site.at));
        if (any(p, "ghost_sight", "corpse_light"))
            for (var site : recent(l))
                if (close(p, site.at, feat(p, "corpse_light") ? 48 : 24)) {
                    var at = site.at;
                    l.sendParticles(p, feat(p, "ghost_sight") ? ParticleTypes.SOUL : ParticleTypes.SOUL_FIRE_FLAME,
                            true, at.getX() + .5, at.getY() + 1, at.getZ() + .5, 4, .2, .3, .2, .01);
                    if (feat(p, "ghost_sight") && ready(p,"apparition",180)) CampWildlife.spirit(p,at);
                    if (feat(p, "ghost_sight") && close(p, at, 4) && ready(p, "ghost", 400))
                        tellSelf(p, site.what);
                }
        if (feat(p, "ghost_sight"))
            for (var m : near(p, Mob.class, 20))
                if (!(m instanceof CampWildlife) && kind(m).matches(".*(ghost|spirit|wraith).*")) {
                    glance(p, m);
                    m.getLookControl().setLookAt(p);
                }
        if (!any(p, "omen_bird", "eclipse_eye", "rainbow_s_end") || !l.canSeeSky(b))
            return;
        if (feat(p, "omen_bird") && !active(p,"omen")) {
            var forecast=Sky.outlook(l,b);
            var raid=l.getRaidAt(b);
            if(raid!=null && !raid.hasFirstWaveSpawned() || p.hasEffect(MobEffects.RAID_OMEN)
                    || forecast.next().name().equals("STORM") && forecast.inTicks()<2400
                    || !eclipse(p) && FeatSky.eclipse(p,600)) {
                CampWildlife.omen(p);
                start(p,"omen",1200);
            }
        }
        if (feat(p, "eclipse_eye")) {
            boolean obscured = eclipse(p);
            if (obscured || p.isShiftKeyDown())
                for (Mob m : near(p, Mob.class, 20))
                    if (m.isInvisible() || obscured && m instanceof Enemy) glance(p, m);
        }
        if (feat(p, "rainbow_s_end")) {
            if (active(p, "rainbowTrail") && close(p, pin(p, "rainbowEnd"), 4)) {
                d.remove("rainbowTrail");
                if (once(p, "rainbowPrize", 1)) {
                    fx(p, MobEffects.LUCK, 24000);
                    give(p, new ItemStack(Items.AMETHYST_SHARD));
                }
            }
            boolean rain = Sky.rainingNear(l, b);
            if (!rain && d.getBoolean("rainbow")) FeatSky.rainbow(p);
            d.putBoolean("rainbow", rain);
        }
    }
}
