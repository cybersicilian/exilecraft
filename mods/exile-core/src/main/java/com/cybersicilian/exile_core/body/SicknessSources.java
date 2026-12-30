package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile_core.cue.Cue;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Items;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.HitLocator;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExposureTable.Source;
import com.cybersicilian.exile_core.body.ExposureTable.Trigger;
import com.cybersicilian.exile_core.food.FoodPoisoningEvent;
import com.cybersicilian.exile_core.food.StarvingEvent;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Wires the systems that make people sick to the body (Design tab: Sickness; #80 callers): a poisoned meal sets in
 * food poisoning, starving hurts the torso, and the {@link ExposureTable} sources build lung sickness (smoke, mining
 * dust, ash air), Resonance sickness (working Arcana machines), radiation sickness (a dose from fission,
 * {@link RadiationDose}) and pressure sickness (the Deep, #1170); {@code area} sources dose by place, a band at a time
 * ({@link AreaExposure}); {@code effect} sources stand in for another mod's status effect ({@link EffectExposure}).
 * Exposure fades in clean air. Infection is the body's own
 * ({@link BodyEvents}).
 */
public final class SicknessSources {
    /** Worn armour that cuts Resonance exposure; Tinkers lead lining counts through {@link #shielding}. */
    public static final TagKey<Item> RESONANCE_SHIELDING = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "resonance_shielding"));
    /** Worn armour that cuts a radiation dose (#875); Tinkers lead lining counts through {@link #shielding}. */
    public static final TagKey<Item> RADIATION_SHIELDING = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "radiation_shielding"));
    /** Worn masks that cut lung exposure (smoke, dust, soot). */
    public static final TagKey<Item> RESPIRATORS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "respirators"));
    /** Worn air that cuts thin air (#1608): sealed helmets; Create's diving helmet counts on a charged backtank. */
    public static final TagKey<Item> AIR_SUPPLIES = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "air_supplies"));

    @SubscribeEvent
    public void onFoodPoisoning(FoodPoisoningEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ExileBody.sicken(player, Sickness.FOOD_POISONING);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onStarving(StarvingEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ExileBody.present()) {
            ExileBody.hurt(player, BodyPart.TORSO, event.getDamage(), HitLocator.Kind.STARVATION);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.isCreative()) return;
        BlockPos pos = event.getPos();
        for (Source s : ExposureTable.INSTANCE.sources(Trigger.BREAKING)) {
            if (!event.getState().is(s.blocks())) continue;
            if (s.underground() && player.level().canSeeSky(pos.above())) continue;
            expose(player, s);
        }
    }

    @SubscribeEvent
    public void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative()) return;
        BlockState state = player.level().getBlockState(event.getPos());
        for (Source s : ExposureTable.INSTANCE.sources(Trigger.USING)) {
            if (state.is(s.blocks())) expose(player, s);
        }
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 10) return;
        if (!player.isAlive() || player.isCreative() || player.isSpectator()) return;
        Set<Sickness> topped = EnumSet.noneOf(Sickness.class);
        for (Source s : near(player)) {
            expose(player, s);
            topped.add(s.sickness());
        }
        for (Source s : ExposureTable.INSTANCE.sources(Trigger.RADIATING)) {
            double dose = RadiationDose.at(player, s);
            if (dose <= 0) continue;
            expose(player, s, dose);
            topped.add(s.sickness());
        }
        boolean fathomPressure = false;
        int hullWarning = 0, hullRating = 0;
        for (Source s : ExposureTable.INSTANCE.sources(Trigger.AREA)) {
            if (player.tickCount % 200 == 10) {
                int warning = AreaExposure.hullWarning(player, s.where());
                if (warning > hullWarning) {
                    hullWarning = warning;
                    hullRating = s.where().hullRating();
                }
            }
            int bands = AreaExposure.bands(player, s);
            if (bands == 0) continue;
            if (s.where().pressureCurve()) fathomPressure = true;
            expose(player, s, s.amount() * bands);
            AreaExposure.breathe(player, s, bands);
            topped.add(s.sickness());
        }
        // Repeat sparingly, without persistent player state: reconnects and dimension crossings need no migration.
        if (player.tickCount % 200 == 10) {
            if (hullWarning > 0) {
                int depth = player.serverLevel().getSeaLevel() - player.blockPosition().getY();
                Cue.glance(player, Cue.hands(player), Cue.Gauge.WEAR, depth / (double) Math.max(1, hullRating),
                        new ItemStack(Items.OAK_BOAT));
                player.playNotifySound(SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.7F, hullWarning == 2 ? 0.5F : 1.2F);
            } else if (fathomPressure) {
                Cue.glance(player, Cue.hands(player), Cue.Gauge.LIFE,
                        player.getAirSupply() / (double) Math.max(1, player.getMaxAirSupply()), new ItemStack(Items.TURTLE_HELMET));
            }
        }
        for (Source s : ExposureTable.INSTANCE.sources(Trigger.CARRIED)) {
            double n = carried(player, s);
            if (n <= 0) continue;
            expose(player, s, s.amount() * n);
            topped.add(s.sickness());
        }
        for (Source s : ExposureTable.INSTANCE.sources(Trigger.EFFECT)) {
            int levels = EffectExposure.levels(player, s);
            if (levels == 0) continue;
            expose(player, s, s.amount() * levels);
            topped.add(s.sickness());
        }
        ExileBody.data(player).sicknesses.airOut(1, ExileBody.cfg(), topped);
    }

    /**
     * How many items of a {@code carried} source's tag the player carries (inventory, armour and offhand), counted to a
     * stack (#2523), each weighed by the source's {@code state} when it names one (#2821).
     */
    static double carried(ServerPlayer player, Source s) {
        ToDoubleFunction<ItemStack> weigh = s.state() == null ? null : STATES.get(s.state());
        if (s.state() != null && weigh == null) return 0;
        var inv = player.getInventory();
        double n = 0;
        int counted = 0;
        for (int i = 0; i < inv.getContainerSize() && counted < 64; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.is(s.items())) continue;
            int take = Math.min(stack.getCount(), 64 - counted);
            counted += take;
            n += weigh == null ? take : take * Math.max(0, Math.min(1, weigh.applyAsDouble(stack)));
        }
        return n;
    }

    /**
     * The carried dose of {@code sickness} a second, before worn protection: every {@code carried} source's amount times
     * what the player carries of it (public for the RBMK spent-rod GameTest, #2821).
     */
    public static double carriedDose(ServerPlayer player, Sickness sickness) {
        double dose = 0;
        for (Source s : ExposureTable.INSTANCE.sources(Trigger.CARRIED))
            if (s.sickness() == sickness) dose += s.amount() * carried(player, s);
        return dose;
    }

    private static final Map<ResourceLocation, ToDoubleFunction<ItemStack>> STATES = new ConcurrentHashMap<>();

    /**
     * Registers a {@code carried} source's {@code state} (#2821): a measure of a stack's own state, 0 to 1 (clamped),
     * by which each of its items counts, such as how far an RBMK rod has burnt. A mod's compat registers its own.
     */
    public static void carriedState(ResourceLocation id, ToDoubleFunction<ItemStack> share) {
        STATES.put(id, share);
    }

    /** The {@code near} sources with a matching block entity in reach (each counts once a second, however many). */
    static List<Source> near(ServerPlayer player) {
        return near(player, player.blockPosition());
    }

    /** Probe the same ambient sources as an unprotected traveller at the sampled spot. */
    public static boolean badAir(ServerPlayer p, BlockPos head) {
        var feet=BlockPos.containing(head.getX()+.5,head.getY()+.5-p.getEyeHeight(),head.getZ()+.5);
        if (!p.level().getFluidState(head).isEmpty()) return true;
        for (Source s:near(p,feet)) if (s.sickness()==Sickness.LUNG_SICKNESS) return true;
        for (Source s:ExposureTable.INSTANCE.sources(Trigger.AREA)) {
            if (s.sickness()!=Sickness.LUNG_SICKNESS && (s.where()==null || s.where().breath()<=0)) continue;
            if (AreaExposure.bandsAt(p,s,feet,head,true)>0) return true;
        }
        return false;
    }

    private static List<Source> near(ServerPlayer player, BlockPos at) {
        List<Source> sources = ExposureTable.INSTANCE.sources(Trigger.NEAR);
        if (sources.isEmpty()) return sources;
        List<Source> found = new java.util.ArrayList<>();
        blockEntitiesNear(player.serverLevel(), at, ExposureTable.INSTANCE.maxRadius(), be -> {
            for (Source s : sources) {
                if (found.contains(s) || !be.getBlockState().is(s.blocks())) continue;
                if (be.getBlockPos().distSqr(at) <= (double) s.radius() * s.radius()) found.add(s);
            }
        });
        return found;
    }

    /** Every loaded block entity in the chunks within {@code reach} blocks of {@code at} (callers check distance). */
    static void blockEntitiesNear(ServerLevel level, BlockPos at, int reach, Consumer<BlockEntity> each) {
        int cx = at.getX() >> 4;
        int cz = at.getZ() >> 4;
        int span = (reach >> 4) + 1;
        for (int x = cx - span; x <= cx + span; x++) {
            for (int z = cz - span; z <= cz + span; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) chunk.getBlockEntities().values().forEach(each);
            }
        }
    }

    /** Adds one source's exposure, cut by worn protection; none while a ward against its sickness holds. */
    static void expose(ServerPlayer player, Source s) { expose(player, s, s.amount()); }

    /** Adds {@code amount} of a source's sickness, cut by worn protection (public for the lead lining GameTest, #938). */
    public static void expose(ServerPlayer player, Source s, double amount) {
        if (warded(player, s.sickness())) return;
        if (s.protectedBy() != null && shield(player, s.protectedBy())) amount *= 1 - s.protection();
        for (Damper d : DAMPERS) {
            if (d.sickness() == s.sickness()) amount *= Math.max(0, Math.min(1, d.factor().applyAsDouble(player)));
        }
        var resist = com.cybersicilian.exile.rules.resist.Resist.against(s.sickness());
        if (amount > 0 && resist.isPresent()) amount *= com.cybersicilian.exile_core.resist.Resistances.lands(player, resist.get());
        if (amount <= 0) return;
        resist.ifPresent(r -> com.cybersicilian.exile_core.skills.Affinities.dosed(player, r));
        ExileBody.expose(player, s.sickness(), amount);
    }

    /** Whether the player wears armour of {@code tag}, or protection registered to count as it ({@link #shielding}). */
    public static boolean shielded(ServerPlayer player, TagKey<Item> tag) {
        if (wearing(player, tag)) return true;
        for (Shield shield : SHIELDS) {
            if (shield.counts().equals(tag) && shield.worn().test(player)) return true;
        }
        return false;
    }

    /**
     * {@link #shielded}, spending what a registered shield uses up (backtank air, #1608) when it is the one that counts.
     * Public for a test run about once a second outside an exposure source (Cosmonautics' vacuum, #942).
     */
    public static boolean shield(ServerPlayer player, TagKey<Item> tag) {
        if (wearing(player, tag)) return true;
        for (Shield shield : SHIELDS) {
            if (!shield.counts().equals(tag) || !shield.worn().test(player)) continue;
            shield.spend().accept(player);
            return true;
        }
        return false;
    }

    /**
     * Something drinks worn protection that runs out (an Airleech at a suit's air, #2654): the first registered shield
     * of {@code tag} the player wears spends {@code times} over, as if it had cut that many doses. False when none is
     * worn; armour that merely carries the tag has nothing to drink.
     */
    public static boolean drain(ServerPlayer player, TagKey<Item> tag, int times) {
        for (Shield shield : SHIELDS) {
            if (!shield.counts().equals(tag) || !shield.worn().test(player)) continue;
            for (int i = 0; i < times && shield.worn().test(player); i++) shield.spend().accept(player);
            return true;
        }
        return false;
    }

    private static boolean wearing(ServerPlayer player, TagKey<Item> tag) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor() && player.getItemBySlot(slot).is(tag)) return true;
        }
        return false;
    }

    private record Shield(TagKey<Item> counts, Predicate<ServerPlayer> worn, Consumer<ServerPlayer> spend) {}

    private static final List<Shield> SHIELDS = new CopyOnWriteArrayList<>();

    private record Ward(Sickness sickness, Predicate<ServerPlayer> holds) {}

    private static final List<Ward> WARDS = new CopyOnWriteArrayList<>();

    private record Damper(Sickness sickness, ToDoubleFunction<ServerPlayer> factor) {}

    private static final List<Damper> DAMPERS = new CopyOnWriteArrayList<>();

    static boolean warded(ServerPlayer player, Sickness sickness) {
        for (Ward w : WARDS) if (w.sickness() == sickness && w.holds().test(player)) return true;
        return false;
    }

    /** While {@code holds}, exposure builds none of {@code sickness} (the clearbreath and earthing draughts, #718). */
    public static void ward(Sickness sickness, Predicate<ServerPlayer> holds) {
        WARDS.add(new Ward(sickness, holds));
    }

    /** Multiplies incoming {@code sickness} exposure gain by {@code factor} (0..1; e.g. potassium iodide, #2889). */
    public static void damping(Sickness sickness, ToDoubleFunction<ServerPlayer> factor) {
        DAMPERS.add(new Damper(sickness, factor));
    }

    /**
     * Protection no item tag can see (a Tinkers modifier such as lead lining, #828): while {@code worn} holds, the
     * player counts as wearing an item of {@code counts}, the tag an exposure source's {@code protected_by} names.
     */
    public static void shielding(TagKey<Item> counts, Predicate<ServerPlayer> worn) {
        shielding(counts, worn, p -> {});
    }

    /**
     * {@link #shielding(TagKey, Predicate)} for protection that runs out: {@code spend} runs each time this shield cuts a
     * dose, about once a second per source (a diving helmet drawing backtank air against thin air, #1608).
     */
    public static void shielding(TagKey<Item> counts, Predicate<ServerPlayer> worn, Consumer<ServerPlayer> spend) {
        SHIELDS.add(new Shield(counts, worn, spend));
    }
}
