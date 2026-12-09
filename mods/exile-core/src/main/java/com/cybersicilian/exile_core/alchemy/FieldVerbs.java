package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.resist.Resist;
import com.cybersicilian.exile.rules.resist.Resists;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.resist.Resistances;
import com.cybersicilian.exile_core.skills.SkinPerks;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

/**
 * Alchemy's draughts for the road and the field (#86): each is read by the system it bends, registered here or read
 * through {@link AlchemyEffects#level}.
 * <ul>
 *   <li>lantern: the drinker lights the dark round them, with Afterglow's moving light ({@link SkinPerks#lightsWhile}).</li>
 *   <li>hearthblood: a cold pip per grade on the body ({@link Resistances#addBody}), on top of what is worn.</li>
 *   <li>strider's: the drinker stands on water; sneaking sinks ({@link #walksOnWater}, read by
 *       {@code mixin/StriderWaterMixin}; the client reads its own player's brews through {@link MotionVerbs}).</li>
 *   <li>lure: every {@link #LURE_SECONDS} seconds the world tries one more natural spawn of monsters, and one of
 *       animals, a little way off the drinker, by the usual spawn rules.</li>
 *   <li>wrecker's and sounding: Tide's hook reads them ({@code skills/Fishing}: crates bite more often, and the drinker
 *       learns what bit, as the echo rod shows it).</li>
 *   <li>survey: where one biome meets another within {@link #SURVEY_RANGE} blocks, a curtain of motes stands, coloured
 *       by the climate past it (blue cold, green mild, orange hot); Dissonance ground ({@code
 *       #exile_core:dissonant_ground}) shows purple.</li>
 *   <li>tether (instant): the drinker steps to the nearest party member who is awake, in any world.</li>
 *   <li>round trip (instant): the drinker goes home (bed or spawn), and a rift stands where they arrive for
 *       {@link #RIFT_SECONDS} seconds; stepping into it takes them back to where they drank.</li>
 * </ul>
 * The legion flask is read by Iron's summons ({@code compat/irons/IronsSpellcraft}).
 */
public final class FieldVerbs {
    static final String LANTERN = "lantern_draught", HEARTHBLOOD = "hearthblood_draught", STRIDERS = "striders_draught",
            LURE = "lure_draught", WRECKERS = "wreckers_draught", SOUNDING = "sounding_draught", SURVEY = "survey_draught";
    public static final String LEGION = "legion", TETHER = "tether", ROUND_TRIP = "round_trip";
    /** Wrecker's: crates bite this much more often per grade. */
    static final double WRECKERS_PER_GRADE = 1.0;
    static final int LURE_SECONDS = 10, LURE_NEAR = 28, LURE_FAR = 44, RIFT_SECONDS = 60;
    static final double RIFT_REACH = 1.2;
    static final int SURVEY_RANGE = 32, SURVEY_SAMPLES = 24, SURVEY_STEP = 4;
    /** Ground the Dissonance has taken, shown to a survey drinker. */
    public static final TagKey<Block> DISSONANT_GROUND = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "dissonant_ground"));
    private static final Vector3f COLD = new Vector3f(0.4f, 0.7f, 1f), MILD = new Vector3f(0.4f, 0.9f, 0.4f),
            HOT = new Vector3f(1f, 0.6f, 0.2f), DISSONANT = new Vector3f(0.6f, 0.2f, 0.8f);

    /**
     * A round trip's way back: where the rift stands, where it leads, the game tick it closes, and whether the drinker
     * has stepped out of it since arriving (only stepping back in takes them).
     */
    record Rift(ResourceKey<Level> at, Vec3 pos, ResourceKey<Level> backLevel, Vec3 back, float yaw, long until, boolean armed) {
        Rift arm() { return new Rift(at, pos, backLevel, back, yaw, until, true); }
    }

    private static final Map<UUID, Rift> RIFTS = new ConcurrentHashMap<>();

    public FieldVerbs() {
        SkinPerks.lightsWhile(p -> AlchemyEffects.level(p, LANTERN) > 0);
        Resistances.addBody(e -> e instanceof ServerPlayer p && AlchemyEffects.level(p, HEARTHBLOOD) > 0
                ? new Resists(Map.of(Resist.COLD, AlchemyEffects.level(p, HEARTHBLOOD))) : Resists.NONE);
    }

    /** Whether this player stands on {@code fluid} (strider's): water only, and not while sneaking. */
    public static boolean walksOnWater(Player p, FluidState fluid) {
        if (!fluid.is(FluidTags.WATER) || p.isShiftKeyDown() || p.isSpectator()) return false;
        if (p instanceof ServerPlayer sp) return AlchemyEffects.level(sp, STRIDERS) > 0;
        return p.isLocalPlayer() && MotionVerbs.clientHas(STRIDERS);
    }

    /** The factor on crates' bite weight for this angler (wrecker's): 1 without the draught. */
    public static double crateWeight(Player p) {
        return p instanceof ServerPlayer sp ? 1 + WRECKERS_PER_GRADE * AlchemyEffects.level(sp, WRECKERS) : 1;
    }

    /** Whether this angler learns what bit (sounding). */
    public static boolean seesHook(Player p) { return p instanceof ServerPlayer sp && AlchemyEffects.level(sp, SOUNDING) > 0; }

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (p.tickCount % 10 == 0 && RIFTS.containsKey(p.getUUID())) rift(p);
        if (p.tickCount % (20 * LURE_SECONDS) == 0 && AlchemyEffects.level(p, LURE) > 0) lure(p);
        if (p.tickCount % 20 == 0 && AlchemyEffects.level(p, SURVEY) > 0) survey(p);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { RIFTS.remove(e.getEntity().getUUID()); }

    /** One pass of the lure: a natural spawn tried for monsters and for animals, off the drinker. */
    static void lure(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        var r = p.getRandom();
        for (MobCategory c : List.of(MobCategory.MONSTER, MobCategory.CREATURE)) {
            double a = r.nextDouble() * Math.PI * 2, d = LURE_NEAR + r.nextDouble() * (LURE_FAR - LURE_NEAR);
            BlockPos at = BlockPos.containing(p.getX() + Math.cos(a) * d, p.getY(), p.getZ() + Math.sin(a) * d);
            if (!level.isLoaded(at)) continue;
            if (level.canSeeSky(p.blockPosition())) at = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, at);
            NaturalSpawner.spawnCategoryForPosition(c, level, at);
        }
    }

    /** A few random columns a second: biome borders and Dissonance ground in range, for the drinker alone. */
    static void survey(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        var r = p.getRandom();
        for (int i = 0; i < SURVEY_SAMPLES; i++) {
            BlockPos col = p.blockPosition().offset(r.nextInt(2 * SURVEY_RANGE + 1) - SURVEY_RANGE, 0, r.nextInt(2 * SURVEY_RANGE + 1) - SURVEY_RANGE);
            if (!level.isLoaded(col)) continue;
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col);
            if (level.getBlockState(top.below()).is(DISSONANT_GROUND)) mote(p, DISSONANT, Vec3.atBottomCenterOf(top).add(0, 0.2, 0));
            BlockPos next = top.offset(r.nextBoolean() ? SURVEY_STEP : 0, 0, r.nextBoolean() ? SURVEY_STEP : -SURVEY_STEP);
            if (!level.isLoaded(next)) continue;
            Holder<Biome> past = level.getBiome(next);
            if (past.unwrapKey().equals(level.getBiome(top).unwrapKey())) continue;
            float t = past.value().getBaseTemperature();
            Vector3f c = t < 0.3f ? COLD : t > 1.0f ? HOT : MILD;
            for (int y = 0; y < 3; y++) mote(p, c, Vec3.atBottomCenterOf(top).add(0, 0.5 + y, 0));
        }
    }

    private static void mote(ServerPlayer p, Vector3f colour, Vec3 at) {
        p.serverLevel().sendParticles(p, new DustParticleOptions(colour, 1.5f), true, at.x, at.y, at.z, 2, 0.2, 0.2, 0.2, 0);
    }

    /** Tether: to the nearest awake party member, this world first; false when there is none. */
    static boolean tether(ServerPlayer p) {
        ServerPlayer to = Fellows.partyAwake(p).stream().filter(o -> o.isAlive() && !o.isSpectator())
                .min(Comparator.comparingDouble((ServerPlayer o) -> o.level() == p.level() ? 0 : 1).thenComparingDouble(o -> o.distanceToSqr(p)))
                .orElse(null);
        if (to == null) return false;
        go(p, to.serverLevel(), to.position(), to.getYRot());
        return true;
    }

    /** Round trip: home, with a rift standing there back to where the draught was drunk. */
    static boolean roundTrip(ServerPlayer p) {
        ResourceKey<Level> backLevel = p.level().dimension();
        Vec3 back = p.position();
        float yaw = p.getYRot();
        p.changeDimension(p.findRespawnPositionAndUseSpawnBlock(true, DimensionTransition.DO_NOTHING));
        RIFTS.put(p.getUUID(), new Rift(p.level().dimension(), p.position(), backLevel, back, yaw,
                p.serverLevel().getGameTime() + 20L * RIFT_SECONDS, false));
        return true;
    }

    /** The rift shimmers where it stands, and takes the drinker back when they step into it. */
    private static void rift(ServerPlayer p) {
        Rift rift = RIFTS.get(p.getUUID());
        ServerLevel level = p.server.getLevel(rift.at());
        if (level == null || level.getGameTime() > rift.until()) {
            RIFTS.remove(p.getUUID());
            return;
        }
        level.sendParticles(ParticleTypes.PORTAL, rift.pos().x, rift.pos().y + 1, rift.pos().z, 12, 0.3, 0.9, 0.3, 0.1);
        boolean in = p.level() == level && p.position().distanceTo(rift.pos()) <= RIFT_REACH;
        if (!in) {
            if (!rift.armed()) RIFTS.put(p.getUUID(), rift.arm());
            return;
        }
        if (!rift.armed()) return;
        ServerLevel back = p.server.getLevel(rift.backLevel());
        RIFTS.remove(p.getUUID());
        if (back != null) go(p, back, rift.back(), rift.yaw());
    }

    private static void go(ServerPlayer p, ServerLevel level, Vec3 pos, float yaw) {
        p.changeDimension(new DimensionTransition(level, pos, Vec3.ZERO, yaw, p.getXRot(), DimensionTransition.DO_NOTHING));
        level.playSound(null, BlockPos.containing(pos), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 1.2f);
    }
}
