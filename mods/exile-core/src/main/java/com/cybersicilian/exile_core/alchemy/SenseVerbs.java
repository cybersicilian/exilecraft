package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.character.CharacterVerbs;
import com.cybersicilian.exile_core.net.PrivateGlow;
import com.cybersicilian.exile_core.spellcraft.FallenStars;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

/**
 * Alchemy's third wave of verbs (#1029): draughts that sharpen a sense or a tongue. Each reads its custom effect
 * through {@link AlchemyEffects#level}, once a second at most, with no block scans past a few random samples; what
 * they show are particles only the drinker sees.
 * <ul>
 *   <li>dowsing: groundwater within 32 blocks shows as blue motes on the ground above it.</li>
 *   <li>weatherglass: every half minute, the weather of the next few minutes shows around the drinker: drips before
 *       rain (more as it nears), a far rumble too before a storm, glints of sun before the rain clears.</li>
 *   <li>starwatch: fallen stars within 96 blocks rise as pillars of light.</li>
 *   <li>clearsight: invisible creatures within 32 blocks shimmer where they stand.</li>
 *   <li>soulsight (the soul bead's verb, #972): hostile creatures within 32 blocks glow through walls, as Echolocation
 *       lights what it hears, for the drinker alone ({@link PrivateGlow}, Ian, 30 Nov 2026), and the place you last
 *       died smokes.</li>
 *   <li>silvertongue: a tenth off a merchant's prices per grade, up to half: villagers here, townsfolk through
 *       {@link #priceFactor} (Exile Commons' shops).</li>
 * </ul>
 */
public final class SenseVerbs {
    static final String DOWSING = "dowsing_draught", WEATHERGLASS = "weatherglass_draught", STARWATCH = "starwatch_draught",
            CLEARSIGHT = "clearsight_draught", SOULSIGHT = "soulsight_draught", SILVERTONGUE = "silvertongue_draught";
    static final int DOWSE_RANGE = 32, DOWSE_DEPTH = 24, DOWSE_SAMPLES = 24, WEATHER_EVERY = 30, FORECAST_MINUTES = 5;
    static final double STAR_RANGE = 96, SIGHT_RANGE = 32, DEATH_RANGE = 64, SILVER_PER_GRADE = 0.1, SILVER_MAX = 0.5;
    private static final Vector3f WATER = new Vector3f(0.25f, 0.45f, 1f);
    private static final double TRADE_REACH = 8;

    /** What a silvertongue drinker pays of a merchant's price: 1 without the draught. */
    public static double priceFactor(Player p) {
        int grade = AlchemyEffects.level(p, SILVERTONGUE);
        return grade <= 0 ? 1 : 1 - Math.min(SILVER_MAX, SILVER_PER_GRADE * grade);
    }

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        if (AlchemyEffects.level(p, DOWSING) > 0) dowse(p);
        if (AlchemyEffects.level(p, STARWATCH) > 0) stars(p);
        if (AlchemyEffects.level(p, CLEARSIGHT) > 0) {
            for (LivingEntity l : near(p, SIGHT_RANGE, LivingEntity::isInvisible)) show(p, ParticleTypes.ENCHANT, l.position().add(0, l.getBbHeight() / 2, 0), 6);
        }
        if (soulsighted(p)) soulsight(p);
        else if (!PrivateGlow.lit(p).isEmpty() && !CharacterVerbs.scenting(p)) PrivateGlow.clear(p);
        if (p.tickCount % (20 * WEATHER_EVERY) == 0 && AlchemyEffects.level(p, WEATHERGLASS) > 0) weatherglass(p);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { PrivateGlow.forget(e.getEntity().getUUID()); }

    /** Villagers take the silvertongue's share off as the trade window opens (they reset when trading stops). */
    @SubscribeEvent
    public void onTradeOpen(PlayerContainerEvent.Open e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getContainer() instanceof MerchantMenu)) return;
        double off = 1 - priceFactor(p);
        if (off <= 0) return;
        for (Villager v : p.serverLevel().getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(TRADE_REACH), v -> v.getTradingPlayer() == p)) {
            for (MerchantOffer o : v.getOffers()) o.addToSpecialPriceDiff(-(int) Math.floor(o.getBaseCostA().getCount() * off));
        }
    }

    /** A few random columns a second: water below the surface shows on the ground over it. */
    private static void dowse(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        var r = p.getRandom();
        for (int i = 0; i < DOWSE_SAMPLES; i++) {
            BlockPos at = p.blockPosition().offset(r.nextInt(2 * DOWSE_RANGE + 1) - DOWSE_RANGE, -r.nextInt(DOWSE_DEPTH),
                    r.nextInt(2 * DOWSE_RANGE + 1) - DOWSE_RANGE);
            if (!level.isLoaded(at) || !level.getFluidState(at).is(FluidTags.WATER) || level.canSeeSky(at)) continue;
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
            show(p, new DustParticleOptions(WATER, 1.5f), Vec3.atBottomCenterOf(top).add(0, 0.2, 0), 4);
        }
    }

    private static void stars(ServerPlayer p) {
        for (ItemEntity star : p.serverLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(STAR_RANGE),
                i -> i.getItem().is(FallenStars.STAR.get()))) {
            for (int y = 1; y <= 8; y += 2) show(p, ParticleTypes.END_ROD, star.position().add(0, y, 0), 1);
        }
    }

    /** Whether Soulsight lights what the player sees now. */
    public static boolean soulsighted(ServerPlayer p) { return AlchemyEffects.level(p, SOULSIGHT) > 0; }

    static void soulsight(ServerPlayer p) {
        PrivateGlow.show(p, near(p, SIGHT_RANGE, l -> l instanceof Enemy));
        Optional<GlobalPos> death = p.getLastDeathLocation();
        death.filter(g -> g.dimension() == p.level().dimension() && g.pos().closerToCenterThan(p.position(), DEATH_RANGE))
                .ifPresent(g -> show(p, ParticleTypes.SOUL, Vec3.atCenterOf(g.pos()), 6));
    }

    /** What the weatherglass reads: the sky's next change within {@link #FORECAST_MINUTES}, else SETTLED. */
    enum Sky { SETTLED, RAIN, STORM, CLEARING }

    record Reading(Sky sky, int minutes) {}

    /** The weather to come: what the sky does next and in how many minutes. */
    static Reading forecast(ServerLevel level) {
        if (!(level.getLevelData() instanceof ServerLevelData d) || d.getClearWeatherTime() > 0) return new Reading(Sky.SETTLED, 0);
        int in = minutes(d.getRainTime());
        if (in > FORECAST_MINUTES) return new Reading(Sky.SETTLED, in);
        if (level.isRaining()) return new Reading(Sky.CLEARING, in);
        return new Reading(d.isThundering() ? Sky.STORM : Sky.RAIN, in);
    }

    /** The glass's sign around the drinker, only they see and hear it; the nearer the change, the more of it. */
    private static void weatherglass(ServerPlayer p) {
        Reading r = forecast(p.serverLevel());
        if (r.sky() == Sky.SETTLED) return;
        int n = FORECAST_MINUTES + 1 - r.minutes();
        Vec3 at = p.getEyePosition().add(0, 1.5, 0);
        var sign = r.sky() == Sky.CLEARING ? ParticleTypes.END_ROD : ParticleTypes.FALLING_WATER;
        p.serverLevel().sendParticles(p, sign, true, at.x, at.y, at.z, 2 * n, 1.2, 0.3, 1.2, 0);
        if (r.sky() == Sky.STORM) p.playNotifySound(SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 0.12f, 0.6f);
    }

    private static int minutes(int ticks) { return Math.max(1, Math.round(ticks / 1200f)); }

    private static java.util.List<LivingEntity> near(ServerPlayer p, double range, java.util.function.Predicate<LivingEntity> which) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range), l -> l != p && l.isAlive() && which.test(l));
    }

    /** Particles only {@code p} sees. */
    private static void show(ServerPlayer p, ParticleOptions what, Vec3 at, int n) {
        p.serverLevel().sendParticles(p, what, true, at.x, at.y, at.z, n, 0.15, 0.15, 0.15, 0);
    }
}
