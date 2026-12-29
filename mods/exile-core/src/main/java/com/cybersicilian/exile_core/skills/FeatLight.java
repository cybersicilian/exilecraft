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
    static final Map<ServerLevel, Deque<Death>> dead = new WeakHashMap<>();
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
                if (close(c.p, d.at, 16))
                    return c.say(d.what);
            return !read(c.h, "bones").isBlank() && c.say(read(c.h, "bones"));
        });
        act("star_born", "Find your birth star under a clear night sky.",
                c -> night(c.p) && c.l.canSeeSky(c.p.blockPosition()), c -> guide(c.p, pin(c.p, "birth")));
        act("frost_writer", "Breathe a named item’s word on cold glass.",
                c -> c.edit() && c.at(".*glass.*") && c.h.has(DataComponents.CUSTOM_NAME) && cold(c.p), c -> {
                    pin(c.p, "frost", c.b);
                    c.data.putString("word", label(c.h).split(" ")[0]);
                    return c.say(c.data.getString("word"));
                });
        act("sun_catcher", "Reflect sunlight with glass or a blade.",
                c
                -> !night(c.p) && c.l.canSeeSky(c.p.blockPosition())
                        && (c.hand(".*glass.*") || c.h.is(ItemTags.SWORDS)),
                c -> {
                    var b = look(c.p, 24);
                    line(c.p, c.p.getEyePosition(), b.getCenter());
                    c.l.sendParticles(ParticleTypes.FLASH, b.getX() + .5, b.getY() + 1, b.getZ() + .5, 1, 0, 0, 0, 0);
                    return true;
                });
        act("shadow_clock", "Read your shadow in sunlight.",
                c -> !night(c.p) && c.l.canSeeSky(c.p.blockPosition()), c -> c.say(hour(c.p)));
        act("shadow_puppet", "Cast a beast’s shadow on a wall. Name it on paper.",
                c -> c.block && c.face.getAxis().isHorizontal(), c -> puppet(c));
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
                c -> c.say(Sky.wetFromSky(c.l, c.b.above()) || !c.s.getFluidState().isEmpty() ? "Wet" : "Dry"));
        NeoForge.EVENT_BUS.addListener((LivingDropsEvent e) -> {
            if (!(e.getEntity().level() instanceof ServerLevel l)
                    || near(e.getEntity(), ServerPlayer.class, 32).stream().noneMatch(p -> feat(p, "bone_reader")))
                return;
            for (ItemEntity d : e.getDrops())
                if (d.getItem().is(Items.BONE))
                    mark(d.getItem(), "bones", label(e.getEntity()) + " · " + e.getSource().getMsgId());
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            if (e.getEntity() instanceof ServerPlayer p && feat(p, "fire_reader")
                    && hearth(p.level().getBlockState(e.getPos())) && !e.getItemStack().isEmpty()) {
                pin(p, "ash", e.getPos());
                state(p).putString("burnt", label(e.getItemStack()));
            }
        });
    }
    static boolean ash(PerkAction c) {
        if (c.l.getBlockEntity(c.b) instanceof CampfireBlockEntity fire)
            for (var s : fire.getItems())
                if (!s.isEmpty())
                    return c.say(label(s));
        for (ServerPlayer p : c.l.players())
            if (c.b.equals(pin(p, "ash")))
                return c.say(state(p).getString("burnt"));
        return c.say(name(c.s));
    }
    static boolean twilight(ServerPlayer p) {
        long t = clock(p);
        return t < 1000 || t > 23000 || t > 11000 && t < 13000;
    }
    static boolean eclipse(ServerPlayer p) {
        return p.level().getMoonPhase() == 4 && clock(p) > 5700 && clock(p) < 6300;
    }
    static boolean cold(ServerPlayer p) {
        return p.level().getBiome(p.blockPosition()).value().coldEnoughToSnow(p.blockPosition());
    }
    static void death(LivingDeathEvent e) {
        if (!(e.getEntity().level() instanceof ServerLevel l))
            return;
        var q = recent(l);
        q.addFirst(new Death(e.getEntity().blockPosition(), l.getGameTime() + 24000,
                label(e.getEntity()) + " · " + e.getSource().getMsgId()));
        if (q.size() > 512)
            q.removeLast();
    }
    static Deque<Death> recent(ServerLevel l) {
        var q = dead.computeIfAbsent(l, x -> new ArrayDeque<>());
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
    static boolean puppet(PerkAction c) {
        String animal = c.h.has(DataComponents.CUSTOM_NAME) ? label(c.h) : "wolf";
        var key = net.minecraft.resources.ResourceLocation.tryParse(animal.toLowerCase(Locale.ROOT).replace(' ', '_'));
        if (key == null)
            return false;
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(key);
        if (type.isEmpty() || type.get().getCategory() != MobCategory.CREATURE)
            return false;
        Vec3 center = c.b.getCenter().add(Vec3.atLowerCornerOf(c.face.getNormal()).scale(.6));
        double width = type.get().getWidth(), height = type.get().getHeight();
        for (int i = 0; i < 80; i++) {
            double x = (c.p.getRandom().nextDouble() - .5) * width, y = c.p.getRandom().nextDouble() * height;
            if (y < height * .4 && Math.abs(x) < width * .3 || y > height * .7 && x < width * .2)
                continue;
            c.l.sendParticles(ParticleTypes.SQUID_INK, center.x + (c.face.getStepZ() * x), center.y + y,
                    center.z + (c.face.getStepX() * x), 1, 0, 0, 0, 0);
        }
        return c.say(animal);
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
    static void tick(ServerPlayer p) {
        if (p.tickCount % 10 != 0)
            return;
        var d = state(p);
        var l = p.serverLevel();
        var b = p.blockPosition();
        if (feat(p, "star_born") && pin(p, "birth") == null)
            pin(p, "birth", b);
        boolean flies = feat(p, "firefly") && night(p);
        if (flies)
            l.sendParticles(ParticleTypes.GLOW, p.getX(), p.getY() + 1, p.getZ(), 3, 1, 1, 1, .04);
        if (flies || feat(p, "lantern_jaw") && d.contains("jaw")
                || feat(p, "candle_saver") && p.isHolding(i -> is(i, ".*(candle|torch)"))
                        && p.getLookAngle().dot(p.getDeltaMovement()) > 0)
            glow(p, b.above());
        if (active(p, "glow"))
            glow(p, look(p, 4).above());
        if (active(p, "ember") && marked(p.getMainHandItem(), "ember"))
            BodyTemperature.warmFor(p, 60);
        if (p.tickCount % 40 != 0)
            return;
        if (feat(p, "frost_writer") && pin(p, "frost") != null) {
            var glass = pin(p, "frost");
            if (l.hasChunkAt(glass)
                    && (!name(l.getBlockState(glass)).contains("glass")
                            || !l.getBiome(glass).value().coldEnoughToSnow(glass)))
                d.remove("dim:frost");
            else if (close(p, glass, 8)) {
                l.sendParticles(ParticleTypes.SNOWFLAKE, glass.getX() + .5, glass.getY() + .5, glass.getZ() + .5, 10,
                        .4, .4, .4, .01);
                if (look(p, 5).equals(glass))
                    tellSelf(p, d.getString("word"));
                for (ServerPlayer q : near(p, ServerPlayer.class, 8))
                    if (look(q, 5).equals(glass))
                        tell(q, p, d.getString("word"));
            }
        }
        if (any(p, "ghost_sight", "corpse_light"))
            for (var site : recent(l))
                if (close(p, site.at, 24)) {
                    var at = site.at;
                    l.sendParticles(p, feat(p, "ghost_sight") ? ParticleTypes.SOUL : ParticleTypes.SOUL_FIRE_FLAME,
                            true, at.getX() + .5, at.getY() + 1, at.getZ() + .5, 4, .2, .3, .2, .01);
                    if (feat(p, "ghost_sight") && close(p, at, 4) && ready(p, "ghost", 400))
                        tellSelf(p, site.what);
                }
        if (feat(p, "ghost_sight"))
            for (var m : near(p, Mob.class, 20))
                if (kind(m).matches(".*(ghost|spirit|wraith).*")) {
                    glance(p, m);
                    m.getLookControl().setLookAt(p);
                }
        if (!any(p, "omen_bird", "comet_chaser", "eclipse_eye", "rainbow_s_end") || !l.canSeeSky(b))
            return;
        if (feat(p, "omen_bird") && ready(p, "omen", 400)
                && (l.isRaided(b) || Sky.outlook(l, b).next().name().equals("STORM") || eclipse(p))) {
            sound(p, SoundEvents.PARROT_FLY, .7f);
            Vec3 v = p.getLookAngle().scale(5).add(p.getEyePosition());
            line(p, v.add(-4, 3, 0), v.add(4, 3, 0));
        }
        if (feat(p, "comet_chaser") && !night(p) && p.tickCount % 600 == 0) {
            Vec3 a = p.getEyePosition().add(p.getLookAngle().scale(14)).add(0, 9, 0);
            line(p, a, a.add(6, -5, 0));
        }
        if (feat(p, "eclipse_eye") && eclipse(p))
            for (Mob m : near(p, Mob.class, 20))
                if (m instanceof Enemy || m.isInvisible())
                    glance(p, m);
        if (feat(p, "rainbow_s_end")) {
            boolean rain = Sky.rainingNear(l, b);
            if (!rain && d.getBoolean("rainbow")) {
                BlockPos end = b.relative(Direction.EAST, 32);
                if (l.hasChunkAt(end))
                    guide(p, end.atY(surface(l, end)));
            }
            d.putBoolean("rainbow", rain);
        }
    }
}
