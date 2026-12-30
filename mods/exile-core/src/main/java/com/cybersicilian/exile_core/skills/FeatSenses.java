package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.cue.Cue;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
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
import com.cybersicilian.exile_core.body.BodyTemperature;
import static com.cybersicilian.exile_core.skills.FeatKit.*;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile.rules.weather.Storm;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.ClipContext;

final class FeatSenses {
    static void init() {
        ServerPerkTicks.add(e -> sense((ServerPlayer) e.getEntity()));
        NeoForge.EVENT_BUS.addListener(FeatSenses::tap);
        NeoForge.EVENT_BUS.addListener(FeatSenses::glare);
        act("bloodhound", "Smell the nearest kitchen or fire.",
                c -> true, c -> guide(c.p, nearestHearth(c.p)));
        act("hawk_eyes", "Look at a distant name or sign.", c -> true, c -> readAhead(c));
        act("lodestone_head", "Find north.", c -> true, c -> guide(c.p, c.p.blockPosition().north(128)));
        act("tide_blood", "Feel the tide.",
                c -> true, c -> c.say(switch (com.cybersicilian.exile.rules.sky.CelestialEvents.current(
                        c.l.getDayTime(), c.l.getMoonPhase())) {
                    case HIGH -> "High water";
                    case LOW -> "Low water";
                    case FLOOD -> "↑ Flood";
                    case EBB -> "↓ Ebb";
                }));
        act("deep_sense", "Gauge the depth.",
                c -> true, c -> c.say("↑ " + Math.max(0, surface(c.l, c.b) - c.p.getBlockY()) + " m"));
        act("home_sick", "Feel for your bed.", c -> home(c.p) != null, c -> {
            BlockPos b = home(c.p);
            double distance = c.p.position().distanceTo(b.getCenter());
            guide(c.p, b);
            sound(c.p, SoundEvents.AMETHYST_BLOCK_CHIME, (float) Math.min(2, .5 + distance / 100));
            return c.say(Math.round(distance) + " m");
        });
        act("salt_tongue", "Sample water within reach.", c -> c.h.isEmpty(), c -> taste(c));
        act("cave_shout", "Call out underground.", c -> !c.l.canSeeSky(c.p.blockPosition()), c -> echo(c.p, true));
        act("rail_ear", "Listen at a rail or pipe.", c -> c.block && (c.s.getBlock() instanceof BaseRailBlock
                || c.at(".*pipe.*")), RailEar::listen);
        act("snake_tongue", "Sample a passing scent.", c -> true, c -> FeatTrails.trace(c, 1200, "scent"));
    }
    static boolean salt(ServerPlayer p, BlockPos b) {
        var biome=p.level().getBiome(b);
        return biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_BEACH);
    }
    static boolean taste(PerkAction c) {
        var hit = (BlockHitResult) c.p.pick(c.p.blockInteractionRange(), 1, true);
        var b = hit.getBlockPos();
        if (!c.l.getFluidState(b).is(FluidTags.WATER))
            return false;
        var biome = c.l.getBiome(b);
        return c.say(salt(c.p,b)   ? "Salt"
                        : biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP) ? "Foul"
                                                                                    : "Fresh");
    }
    /** Expand only as needed, never request terrain from outside the server view. */
    private static int sight(ServerPlayer p) {
        return Math.min(p.requestedViewDistance(), p.serverLevel().getServer().getPlayerList().getViewDistance()) * 16;
    }
    private static BlockPos nearestHearth(ServerPlayer p) {
        int range = Math.max(16, sight(p));
        for (int r = 16; ; r = Math.min(range, r * 2)) {
            BlockPos at = find(p, r, FeatKit::hearth);
            if (r == range || at != null && at.distSqr(p.blockPosition()) <= (long) r * r) return at;
        }
    }
    static boolean readAhead(PerkAction c) {
        var eye = c.p.getEyePosition();
        var hit = (BlockHitResult) c.p.pick(sight(c.p), 1, false);
        Vec3 end = hit.getLocation();
        var entity = ProjectileUtil.getEntityHitResult(c.p, eye, end, new AABB(eye, end).inflate(1),
                e -> e instanceof LivingEntity && !e.isInvisibleTo(c.p) && !e.isSpectator(), eye.distanceToSqr(end));
        if (entity != null) {
            var target = (LivingEntity) entity.getEntity();
            return !FieldSignals.covered(target, target.getItemBySlot(EquipmentSlot.HEAD), "hood")
                    && c.say(label(target));
        }
        if (hit.getType() == HitResult.Type.BLOCK && c.l.hasChunkAt(hit.getBlockPos())
                && c.l.getBlockEntity(hit.getBlockPos()) instanceof SignBlockEntity sign) {
            var side = sign.getText(sign.isFacingFrontText(c.p));
            var lines = new ArrayList<Component>();
            for (int i = 0; i < 4; i++) lines.add(side.getMessage(i, c.p.isTextFilteringEnabled()));
            Cue.read(c.p, lines);
            return true;
        }
        return false;
    }
    static void tap(PlayerInteractEvent.LeftClickBlock e) {
        if (e.getEntity() instanceof ServerPlayer p && feat(p, "bat_ears") && dark(p) && ready(p, "sonar", 30))
            echo(p, false);
    }
    static boolean echo(ServerPlayer p, boolean call) {
        int total = 0;
        for (Direction d : Direction.values()) {
            var eye = p.getEyePosition();
            var end = eye.add(Vec3.atLowerCornerOf(d.getNormal()).scale(24));
            var hit = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            double length = eye.distanceTo(hit.getLocation());
            total += Math.round(length);
            line(p, eye, hit.getLocation());
            p.playNotifySound(SoundEvents.STONE_HIT, SoundSource.BLOCKS, .35f, (float) (1.9 - length / 20));
        }
        if (call) {
            tellSelf(p, "↔ " + total / 3 + " m");
            for (Mob m : near(p, Mob.class, 24))
                if (m instanceof net.minecraft.world.entity.monster.Enemy && p.hasLineOfSight(m)) glance(p, m);
        }
        return true;
    }
    static final String CLEAR_STORM = "weather.clear_storm";
    static boolean clearStorm(ServerPlayer p) {
        if (!any(p, "sand_eyes", "snow_eyes")) return false;
        var storm = Sky.whiteoutAt(p.level(), p.blockPosition());
        if (storm == null) return false;
        return storm.kind() == Storm.Kind.SANDSTORM && feat(p, "sand_eyes")
                || storm.kind() == Storm.Kind.SNOWSTORM && feat(p, "snow_eyes");
    }
    static void glare(MobEffectEvent.Applicable e) {
        if (!(e.getEntity() instanceof ServerPlayer p))
            return;
        var type = e.getEffectInstance().getEffect();
        if (type != MobEffects.BLINDNESS && type != MobEffects.DARKNESS)
            return;
        if (feat(p, "flue") && !p.level().canSeeSky(p.blockPosition())
                        && BodyTemperature.fireNear(p.level(), p.blockPosition())
                || clearStorm(p) && p.level().canSeeSky(p.blockPosition().above())
                || feat(p, "smoke_eater") && BodyTemperature.fireNear(p.level(), p.blockPosition())
                || feat(p, "squid_ink") && !near(p, Squid.class, 10).isEmpty())
            e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }
    static void sense(ServerPlayer p) {
        if (p.tickCount % 10 != 0)
            return;
        var l = p.serverLevel();
        var b = p.blockPosition();
        if (feat(p, "whisker_sense") && dark(p)) {
            var ahead = b.relative(p.getDirection());
            if (!l.noCollision(p, p.getBoundingBox().move(Vec3.atLowerCornerOf(p.getDirection().getNormal())))
                    || l.isEmptyBlock(ahead.below())) {
                point(p, ahead);
                if (ready(p, "whiskers", 40))
                    p.playNotifySound(SoundEvents.WOOL_HIT, SoundSource.BLOCKS, .5f, .8f);
            }
        }
        if (feat(p, "dark_adapted") && dark(p))
            fx(p, MobEffects.NIGHT_VISION, 245);
        if (feat(p, "smoke_eater") && BodyTemperature.fireNear(l, b)) {
            p.setAirSupply(p.getMaxAirSupply());
            fx(p, MobEffects.NIGHT_VISION, 240);
        }
        if (p.tickCount % 60 == 0 && feat(p, "cold_nose")) {
            var sky = Sky.outlook(l, b);
            if (!sky.raining() && sky.inTicks() <= 2400
                    && (sky.next().name().equals("RAIN") || sky.next().name().equals("STORM"))
                    && l.getBiome(b).value().coldEnoughToSnow(b) && ready(p, "coldNose", 2400))
                Cue.show(p, b, new ItemStack(Items.SNOWBALL));
        }
        if (feat(p, "cold_nose") && p.isShiftKeyDown() && l.getBiome(b).value().coldEnoughToSnow(b)
                && ready(p, "winterShelter", 100)) {
            BlockPos shelter = find(p, 12, FeatKit::hearth);
            if (shelter != null) guide(p, shelter);
        }
        if (feat(p, "flue") && !l.canSeeSky(b) && p.tickCount % 40 == 0 && BodyTemperature.fireNear(l, b))
            for (ServerPlayer q : near(p, ServerPlayer.class, 6)) {
                if (!com.cybersicilian.exile_core.company.Fellows.sameParty(p, q) || !p.hasLineOfSight(q)) continue;
                q.removeEffect(MobEffects.BLINDNESS);
                q.removeEffect(MobEffects.DARKNESS);
                q.setAirSupply(q.getMaxAirSupply());
            }
        if (feat(p, "wide_eyed"))
            for (var m : near(p, Mob.class, 12)) {
                var v = m.position().subtract(p.position()).normalize();
                if (Math.abs(v.dot(p.getLookAngle())) < .5 && p.hasLineOfSight(m))
                    point(p, m.blockPosition());
            }
    }
}
