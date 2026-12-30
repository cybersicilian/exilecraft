package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.function.Predicate;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/** Written feats use the same ownership, targeting and item checks as deliberate skill actions. */
public final class FeatKit {
    private FeatKit() {}
    static void init() {
        FeatSenses.init();
        FeatTrails.init();
        FeatRest.init();
        FeatMeals.init();
        FeatCalls.init();
        FeatAnimals.init();
        FeatTravel.init();
        FeatTools.init();
        FeatTown.init();
        FeatLuck.init();
        FeatMasks.init();
        FeatLight.init();
        FeatWild.init();
        FeatCamp.init();
    }
    static void act(String id, String how, Predicate<PerkAction> when, Predicate<PerkAction> effect) {
        add("feat." + id, "Feat", how, when, effect);
    }
    /** Exposure of carried items only. Swimming still soaks the character and enables aquatic movement. */
    public static boolean wetGear(net.minecraft.world.entity.LivingEntity holder) {
        return holder.isInWaterOrRain() && !(holder instanceof Player p && p.isInWaterOrBubble() && feat(p, "oilskin"));
    }

    public static boolean feat(Player p, String id) {
        return !p.isSpectator() && Characters.has(p, id);
    }
    /** Legends supplies the dated Starfall event and the projectile. Core owns sight eligibility. */
    public static boolean daylightStreak(ServerPlayer p) {
        return feat(p,"comet_chaser") && p.level().canSeeSky(p.blockPosition());
    }
    static boolean any(Player p, String... ids) {
        for (String id : ids)
            if (feat(p, id))
                return true;
        return false;
    }
    static long day(ServerPlayer p) {
        return LocalSky.localDayAt(p.level(), p.blockPosition());
    }
    static boolean once(ServerPlayer p, String id, int days) {
        var data = state(p);
        String key = "day:" + id;
        if (data.contains(key) && data.getLong(key) + days > day(p))
            return false;
        data.putLong(key, day(p));
        return true;
    }
    static boolean night(ServerPlayer p) {
        return LocalSky.nightAt(p.serverLevel(), p.blockPosition());
    }
    static boolean dark(ServerPlayer p) {
        return p.level().getMaxLocalRawBrightness(p.blockPosition()) < 6;
    }
    static long clock(ServerPlayer p) {
        return LocalSky.solarTickOfDayAt(p.level(), p.blockPosition());
    }
    static String hour(ServerPlayer p) {
        return String.format(Locale.ROOT, "%02d:%02d", (clock(p) / 1000 + 6) % 24, clock(p) % 1000 * 60 / 1000);
    }
    static BlockPos home(ServerPlayer p) {
        return p.getRespawnDimension() == p.level().dimension() ? p.getRespawnPosition() : null;
    }
    static boolean village(Mob m) {
        return town(m) && !(m instanceof net.minecraft.world.entity.monster.Enemy);
    }
    static boolean wild(Mob m) {
        return !(m instanceof OwnableEntity o) || o.getOwnerUUID() == null;
    }
    static boolean owns(Mob m, Player p) {
        return m instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID());
    }
    static boolean close(ServerPlayer p, BlockPos b, int distance) {
        return b != null && p.blockPosition().closerThan(b, distance);
    }
    static BlockPos find(ServerPlayer p, int r, Predicate<BlockState> test) {
        return BlockSense.near(p.serverLevel(), p.blockPosition(), r, test, 8)
                .stream()
                .min(Comparator.comparingDouble(b -> b.distSqr(p.blockPosition())))
                .orElse(null);
    }
    static boolean guide(ServerPlayer p, BlockPos b) {
        if (b == null)
            return false;
        NavigationPerks.lead(p, b, 300);
        point(p, b);
        return true;
    }
    static void point(ServerPlayer p, BlockPos b) {
        Vec3 eye = p.getEyePosition(), v = b.getCenter().subtract(eye);
        line(p, eye, eye.add(v.normalize().scale(Math.min(v.length(), 6))));
    }
    static BlockPos look(ServerPlayer p, int distance) {
        return BlockPos.containing(p.pick(distance, 1, false).getLocation());
    }
    static int surface(Level l, BlockPos pos) {
        return l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
    }
    static boolean still(ServerPlayer p) {
        return StillnessPerks.stillTicks(p) >= 10;
    }
    static boolean hearth(BlockState s) {
        return CampfireBlock.isLitCampfire(s) || name(s).matches(".*(cooking_pot|kitchen|stove|hearth)");
    }
    static void tellSelf(ServerPlayer p, String msg) {
        tell(p, p, msg);
    }
    static void flee(Mob m, Entity from) {
        Vec3 v = m.position().subtract(from.position()).normalize().scale(8).add(m.position());
        if (m.getTarget() == from)
            m.setTarget(null);
        m.getNavigation().moveTo(v.x, v.y, v.z, 1.25);
    }
    static boolean step(ServerPlayer p, Vec3 dest) {
        var box = p.getBoundingBox().move(dest.subtract(p.position()));
        if (!p.level().getWorldBorder().isWithinBounds(box) || !p.level().noCollision(p, box))
            return false;
        p.teleportTo(dest.x, dest.y, dest.z);
        return true;
    }
    static boolean chance(ServerPlayer p, String id) {
        return feat(p, id) && ready(p, "cue:" + id, 120);
    }
    static void pin(ServerPlayer p, String id, BlockPos pos) {
        state(p).putLong("at:" + id, pos.asLong());
        state(p).putString("dim:" + id, p.level().dimension().location().toString());
    }
    static BlockPos pin(ServerPlayer p, String id) {
        var d = state(p);
        return p.level().dimension().location().toString().equals(d.getString("dim:" + id))
                ? BlockPos.of(d.getLong("at:" + id))
                : null;
    }
}
