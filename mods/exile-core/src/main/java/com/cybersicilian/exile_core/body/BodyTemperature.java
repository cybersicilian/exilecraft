package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.BodyHeat;
import com.cybersicilian.exile.rules.resist.Resist;
import com.cybersicilian.exile.rules.weather.Exposure;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.TableEffects;
import com.cybersicilian.exile_core.resist.Resistances;
import com.cybersicilian.exile_core.vanity.CloakItem;
import com.cybersicilian.exile_core.vanity.ClothesItem;
import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.VanityItems;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Body temperature (docs/body-temperature.md, rules in exile-rules {@code body/BodyHeat}). Every two seconds a player's
 * body drifts toward what they feel: the room climate's air where they stand (biome, altitude, season, room, warm
 * springs), their worn layers and cold or fire pips, a lit fire or furnace within three blocks, a warm or cool dish
 * or drink inside them, and being wet. No meter: the cold shows as vanilla frost creeping in from the screen's edge
 * (and, fully frozen, vanilla's shake, slowness and freezing harm), and the breath mists in freezing air; the heat
 * shows as sweat, then heatstroke's slowness and weakness, then harm. Players with no bodily needs ({@link Needs})
 * feel none of it. The strain is kept in memory and starts at comfortable on login and respawn.
 */
public final class BodyTemperature {
    /** Drinks that warm you from inside for {@link #INSIDE_TICKS} (hot cocoa, herb tea). */
    public static final TagKey<Item> WARMING_DRINKS = TagKey.create(Registries.ITEM, id("body/warming_drinks"));
    /** Drinks that cool you from inside for {@link #INSIDE_TICKS} (melon juice). */
    public static final TagKey<Item> COOLING_DRINKS = TagKey.create(Registries.ITEM, id("body/cooling_drinks"));
    static final int STEP_TICKS = 40;
    static final long INSIDE_TICKS = 3 * 60 * 20;
    /** Steps a soaking lasts after you leave the water or rain (a minute); three at a time dry beside a fire. */
    static final int WET_STEPS = 30;

    /** A player's body: strain, wet steps left, and until when a drink warms or cools them (game time). */
    static final class State {
        double strain;
        int wet;
        long warmUntil;
        long coolUntil;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    /** Other worn warmth, counted as layers at each step (Straw Stuffing, #3461). */
    private static final List<ToIntFunction<ServerPlayer>> LAYER_SOURCES = new CopyOnWriteArrayList<>();

    private BodyTemperature() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    /** Called once from Exile Core's constructor. */
    public static void init() {
        NeoForge.EVENT_BUS.addListener(BodyTemperature::onTick);
        NeoForge.EVENT_BUS.addListener(BodyTemperature::onDrink);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> STATES.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent e) -> STATES.remove(e.getEntity().getUUID()));
    }

    /** The player's strain now: -1 freezing to +1 heatstroke, 0 comfortable (for the Ledger, commands and tests). */
    public static double strain(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s == null ? 0 : s.strain;
    }

    private static void onDrink(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack used = e.getItem();
        long now = p.level().getGameTime();
        if (used.is(WARMING_DRINKS)) state(p).warmUntil = now + INSIDE_TICKS;
        else if (used.is(COOLING_DRINKS)) state(p).coolUntil = now + INSIDE_TICKS;
    }

    private static State state(ServerPlayer p) { return STATES.computeIfAbsent(p.getUUID(), k -> new State()); }

    /** Adds a source of worn warmth beyond armour and clothes: how many layers it counts for {@code p} now. */
    public static void layerSource(ToIntFunction<ServerPlayer> source) { LAYER_SOURCES.add(source); }

    /** Warms {@code p} from inside for {@code ticks}, as a warm drink does (Stamp Your Feet, Huddle; #3461). */
    public static void warmFor(ServerPlayer p, long ticks) {
        State s = state(p);
        s.warmUntil = Math.max(s.warmUntil, p.level().getGameTime() + ticks);
    }

    /** Cools {@code p} from inside for {@code ticks}, as a cool drink does (a Hearth Pebble that sat in snow). */
    public static void coolFor(ServerPlayer p, long ticks) {
        State s = state(p);
        s.coolUntil = Math.max(s.coolUntil, p.level().getGameTime() + ticks);
    }

    /** Whether something inside cools {@code p} now. */
    public static boolean cooledInside(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s != null && p.level().getGameTime() < s.coolUntil;
    }

    /** Whether something inside warms {@code p} now: a warm drink, a stamp of the feet, a huddle. */
    public static boolean warmedInside(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s != null && p.level().getGameTime() < s.warmUntil;
    }

    /** Whether {@code p} is still soaked from water or rain. */
    public static boolean wet(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s != null && s.wet > 0;
    }

    /** Dries {@code p} at once (Werewolf's Shake Dry). */
    public static void dry(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s != null) s.wet = 0;
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        if (p.isCreative() || p.isSpectator() || Needs.off(p)) {
            STATES.remove(p.getUUID());
            return;
        }
        State s = STATES.get(p.getUUID());
        if ((p.tickCount + p.getId()) % STEP_TICKS == 0) s = step(p, state(p));
        if (s == null) return;
        // Vanilla thaws two frozen ticks a tick out of powder snow; three back is a net gain of one, to the cap
        // (as the whiteout's chill does, WeatherHazards). Leather (vanilla's freeze-immune wearables) keeps it off.
        int cap = (int) Math.round(Exposure.FULLY_FROZEN * BodyHeat.frost(s.strain));
        if (cap > 0 && p.canFreeze() && p.getTicksFrozen() < cap) p.setTicksFrozen(Math.min(cap, p.getTicksFrozen() + 3));
    }

    private static boolean snowShelter(ServerPlayer player, BlockPos at) {
        if (!com.cybersicilian.exile_core.character.Characters.has(player, "snow_cave")) return false;
        var l = player.level();
        if (!l.getBlockState(at.above(2)).is(net.minecraft.tags.BlockTags.SNOW)
                && !l.getBlockState(at.above(3)).is(net.minecraft.tags.BlockTags.SNOW)) return false;
        int sides = 0;
        for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            for (int step = 1; step <= 3; step++) {
                var wall = at.relative(dir, step);
                if (!l.hasChunkAt(wall)) break;
                var block = l.getBlockState(wall);
                if (block.is(net.minecraft.tags.BlockTags.SNOW)) {
                    sides++;
                    break;
                }
                if (!block.isAir()) break;
            }
        }
        return sides >= 3;
    }

    static State step(ServerPlayer p, State s) {
        Level level = p.level();
        BlockPos at = p.blockPosition();
        long now = level.getGameTime();
        boolean fire = fireNear(level, at);
        if (p.isInWaterRainOrBubble() && (p.isInWaterOrBubble() || !com.cybersicilian.exile_core.skills.FieldCraft.waxed(p)
                && !com.cybersicilian.exile_core.skills.CampSkills.drained(p))) s.wet = WET_STEPS;
        else if (s.wet > 0) s.wet = Math.max(0, s.wet - com.cybersicilian.exile_core.homecraft.Homecraft.drying(level, at, fire));
        double air = RoomClimates.nearby(level, at, level.canSeeSky(at)).tempC();
        if (air < com.cybersicilian.exile.rules.RoomClimate.GROUND_C && snowShelter(p, at))
            air = com.cybersicilian.exile.rules.RoomClimate.GROUND_C;
        BodyHeat.Inputs in = new BodyHeat.Inputs(air, layers(p), fire,
                now < s.warmUntil || TableEffects.has(p, TableEffects.WARM_BELLY), now < s.coolUntil, s.wet > 0,
                Resistances.lands(p, Resist.COLD), Resistances.lands(p, Resist.FIRE));
        s.strain = BodyHeat.step(s.strain, in);
        tells(p, s.strain, air);
        return s;
    }

    /** Worn layers: each armour slot and each clothes or cloak place in use. */
    static int layers(ServerPlayer p) {
        int n = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.isArmor() && !p.getItemBySlot(slot).isEmpty()) n++;
        VanityItems vanity = p.getData(Vanity.ITEMS.get());
        for (VanityItems.Place place : VanityItems.Place.values()) {
            Item worn = vanity.get(place).getItem();
            if ((worn instanceof ClothesItem || worn instanceof CloakItem)
                    && com.cybersicilian.exile_core.skills.TextileWork.fits(p,vanity.get(place))) n++;
        }
        for (ToIntFunction<ServerPlayer> source : LAYER_SOURCES) n += source.applyAsInt(p);
        return n;
    }

    /** A lit room heater (fire, campfire, furnace, forge: {@code #exile_core:room_heat}) within three blocks. */
    public static boolean fireNear(Level level, BlockPos at) {
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-3, -1, -3), at.offset(3, 2, 3))) {
            BlockState b = level.getBlockState(q);
            if (b.is(RoomClimates.HEAT) && b.getOptionalValue(BlockStateProperties.LIT).orElse(true)) return true;
        }
        return false;
    }

    /** What others can see: breath in freezing air, sweat, heatstroke's slowness and its harm. */
    static void tells(ServerPlayer p, double strain, double airC) {
        Vec3 mouth = p.getEyePosition().add(p.getLookAngle().scale(0.4));
        if (airC <= 0 && p.getRandom().nextInt(2) == 0) {
            p.serverLevel().sendParticles(ParticleTypes.WHITE_SMOKE, mouth.x, mouth.y - 0.1, mouth.z, 2, 0.03, 0.02, 0.03, 0.005);
        }
        if (!BodyHeat.sweating(strain)) return;
        p.serverLevel().sendParticles(ParticleTypes.FALLING_WATER, p.getX(), p.getEyeY() + 0.1, p.getZ(), 2, 0.2, 0.1, 0.2, 0);
        p.causeFoodExhaustion((float) (0.2 * strain));
        if (BodyHeat.stroke(strain)) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STEP_TICKS + 20, 0, true, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, STEP_TICKS + 20, 0, true, false, false));
        }
        if (BodyHeat.harmedByHeat(strain)) p.hurt(p.damageSources().dryOut(), 1.0f);
    }
}
