package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.body.ExposureTable;
import com.cybersicilian.exile_core.body.GeigerCounterItem;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.resist.Resistances;
import com.cybersicilian.exile.rules.resist.Resist;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What lands on your skin and head (#2421):
 * <ul>
 *   <li><b>Corrosion's Wash Off</b>: in water or rain, acid damage stops and lingering acid effects end on contact.</li>
 *   <li><b>Resilience's Hard Head</b>: a head blow cannot deflect your aim. See CombatBalance.</li>
 *   <li><b>Afterglow's Glow</b>: while you carry a radiation dose, you light the dark round you (a light that moves
 *       with you, and a faint green shimmer). Others light a player the same way through {@link #lightsWhile}
 *       (alchemy's lantern draught, #86).</li>
 *   <li><b>Afterglow's Hear It Tick</b>: you hear a radiation hot spot as a counter would, softly, without holding
 *       one.</li>
 * </ul>
 */
public final class SkinPerks {
    public static final String WASH_OFF = "corrosion.wash_off", ETCH = "corrosion.etch",
            HARD_HEAD = "resilience.hard_head", GLOW = "afterglow.glow",
            HEAR_IT_TICK = "afterglow.hear_it_tick";
    static final int GLOW_LEVEL = 11, DARK = 8, READ_TICKS = 20;

    /** Glow: where each player's light stands. */
    private record Lit(ResourceKey<Level> level, BlockPos at) {}
    private static final Map<UUID, Lit> LIGHTS = new ConcurrentHashMap<>();
    /** Hear It Tick: each player's last reading, in clicks a second. */
    private static final Map<UUID, Double> RATE = new ConcurrentHashMap<>();

    /** Other reasons a player lights the dark round them, as Glow does (alchemy's lantern draught). */
    private static final List<Predicate<ServerPlayer>> LIGHTERS = new CopyOnWriteArrayList<>();

    private SkinPerks() {}

    /** Lights the dark round a player while {@code when} holds, with Glow's moving light. */
    public static void lightsWhile(Predicate<ServerPlayer> when) { LIGHTERS.add(when); }

    private static boolean lit(ServerPlayer p) {
        for (Predicate<ServerPlayer> l : LIGHTERS) if (l.test(p)) return true;
        return false;
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, SkinPerks::onHarm);
        NeoForge.EVENT_BUS.addListener(SkinPerks::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) douse(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) douse(p);
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> {
            for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) douse(p);
        });
    }

    private static boolean wet(ServerPlayer p) { return p.isInWaterRainOrBubble(); }

    private static void onHarm(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (wet(p) && Resistances.against(e.getSource()) == Resist.ACID && ExileSkills.has(p, WASH_OFF)) {
            e.setCanceled(true);
        }
    }

    private static boolean dosed(ServerPlayer p) {
        var s = ExileBody.data(p).sicknesses();
        return s.active(Sickness.RADIATION_SICKNESS) || s.exposure(Sickness.RADIATION_SICKNESS) > 0;
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        hear(p);
        if (p.isAlive() && wet(p) && !p.getActiveEffects().isEmpty() && NicheActs.real(p)
                && ExileSkills.has(p, WASH_OFF)) washOff(p);
        if (p.tickCount % 10 != 0) return;
        if (!p.isAlive() || !NicheActs.real(p)) {
            douse(p);
            return;
        }
        if ((ExileSkills.has(p, GLOW) && dosed(p)) || lit(p)) glow(p);
        else douse(p);
    }

    private static void washOff(ServerPlayer p) {
        List<Holder<MobEffect>> acid = new ArrayList<>();
        for (MobEffectInstance fx : p.getActiveEffects()) {
            String path = fx.getEffect().unwrapKey().map(k -> k.location().getPath()).orElse("");
            if (path.contains("acid") || path.contains("corros")) acid.add(fx.getEffect());
        }
        if (acid.isEmpty()) return;
        for (Holder<MobEffect> fx : acid) p.removeEffect(fx);
        p.serverLevel().sendParticles(ParticleTypes.SPLASH, p.getX(), p.getY(0.5), p.getZ(), 12, 0.3, 0.5, 0.3, 0.1);
        p.level().playSound(null, p.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5F, 1.4F);
    }

    /** Glow: a light block at the head, moved as the player moves, only where it is dark and the air is clear. */
    private static void glow(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos head = BlockPos.containing(p.getEyePosition());
        Lit was = LIGHTS.get(p.getUUID());
        if (was != null && was.at().equals(head) && was.level() == level.dimension()) return;
        douse(p);
        if (level.getMaxLocalRawBrightness(head) >= DARK || !level.getBlockState(head).isAir()) return;
        level.setBlock(head, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, GLOW_LEVEL), 3);
        LIGHTS.put(p.getUUID(), new Lit(level.dimension(), head));
        level.sendParticles(ParticleTypes.GLOW, p.getX(), p.getY(0.7), p.getZ(), 2, 0.3, 0.4, 0.3, 0);
    }

    /** Takes a player's light away, if it still stands. */
    private static void douse(ServerPlayer p) {
        Lit lit = LIGHTS.remove(p.getUUID());
        if (lit == null) return;
        ServerLevel level = p.server.getLevel(lit.level());
        if (level != null && level.isLoaded(lit.at()) && level.getBlockState(lit.at()).is(Blocks.LIGHT)
                && level.getBlockState(lit.at()).getValue(LightBlock.LEVEL) == GLOW_LEVEL) {
            level.setBlock(lit.at(), Blocks.AIR.defaultBlockState(), 3);
        }
    }

    /** Hear It Tick: the counter's clicks, heard by the player alone and more softly, when no counter is in hand. */
    private static void hear(ServerPlayer p) {
        if (p.getMainHandItem().getItem() instanceof GeigerCounterItem || p.getOffhandItem().getItem() instanceof GeigerCounterItem) return;
        if (p.tickCount % READ_TICKS == 0) {
            double rate = ExileSkills.has(p, HEAR_IT_TICK) && NicheActs.real(p)
                    ? GeigerCounterItem.clicksPerSecond(p, ExposureTable.INSTANCE.sources(ExposureTable.Trigger.RADIATING)) : 0;
            if (rate > 0) RATE.put(p.getUUID(), rate);
            else RATE.remove(p.getUUID());
        }
        Double rate = RATE.get(p.getUUID());
        if (rate != null && p.getRandom().nextDouble() < rate / 20) {
            p.playNotifySound(SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.2F, 1.8F + p.getRandom().nextFloat() * 0.4F);
        }
    }

    /** Called only at the locked, non-player, unfrozen branch of LockEvents. */
    public static boolean etch(ServerPlayer p, BlockPos pos) {
        var held = p.getMainHandItem();
        if (!NicheActs.real(p) || !ExileSkills.has(p, ETCH) || !PerkAction.allowed(p, pos) || !isAcid(held)) return false;
        if (!p.isCreative()) {
            var empty = held.getItem() instanceof net.minecraft.world.item.BucketItem
                    ? new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BUCKET) : held.getCraftingRemainingItem();
            held.shrink(1);
            if (!empty.isEmpty()) PerkAction.give(p,empty);
        }
        p.serverLevel().sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.25, 0.25, 0.25, 0.02);
        p.level().playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.4F);
        return true;
    }

    static boolean isAcid(net.minecraft.world.item.ItemStack stack) {
        if (stack.isEmpty()) return false;
        var fluid = net.neoforged.neoforge.fluids.FluidUtil.getFluidContained(stack);
        if (fluid.isPresent()) return stack.getCount() == 1 && fluid.get().getAmount() == 1000
                && com.cybersicilian.exile_core.chemistry.ChemistryFieldPerks.reaction(fluid.get().getFluid())
                    == com.cybersicilian.exile_core.chemistry.ChemistryFieldPerks.Reaction.ACID
                && (stack.getItem() instanceof net.minecraft.world.item.BucketItem || stack.hasCraftingRemainingItem());
        return PerkAction.is(stack,"(?:.*_)?(?:acid|vitriol|hydrogen_fluoride)_(?:vial|bottle|bucket)");
    }
}
