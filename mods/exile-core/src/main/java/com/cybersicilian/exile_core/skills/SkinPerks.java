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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What lands on your skin and head (#2421):
 * <ul>
 *   <li><b>Corrosion's Wash Off</b>: in water or rain, acid can't keep eating you: lingering acid harm (with no one
 *       behind it) is washed away, and any acid effect ends.</li>
 *   <li><b>Resilience's Hard Head</b>: a blow can't daze you: no nausea or blindness lands in the moment a blow does.</li>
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
    static final int GLOW_LEVEL = 11, DARK = 8, READ_TICKS = 20, BLOW_WINDOW = 1;

    /** Hard Head: the game time of each player's last blow. */
    private static final Map<UUID, Long> STRUCK = new ConcurrentHashMap<>();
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
        NeoForge.EVENT_BUS.addListener(SkinPerks::onEffect);
        NeoForge.EVENT_BUS.addListener(SkinPerks::onTick);
        NeoForge.EVENT_BUS.addListener(SkinPerks::onEtch);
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
        if (e.getSource().getDirectEntity() instanceof LivingEntity) STRUCK.put(p.getUUID(), p.level().getGameTime());
        if (e.getSource().getEntity() == null && Resistances.against(e.getSource()) == Resist.ACID && wet(p) && ExileSkills.has(p, WASH_OFF)) {
            e.setCanceled(true);
        }
    }

    /** Hard Head. */
    private static void onEffect(MobEffectEvent.Applicable e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Holder<MobEffect> fx = e.getEffectInstance().getEffect();
        if (!fx.is(MobEffects.CONFUSION) && !fx.is(MobEffects.BLINDNESS)) return;
        Long at = STRUCK.get(p.getUUID());
        if (at != null && p.level().getGameTime() - at <= BLOW_WINDOW && ExileSkills.has(p, HARD_HEAD)) {
            e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    private static boolean dosed(ServerPlayer p) {
        var s = ExileBody.data(p).sicknesses();
        return s.active(Sickness.RADIATION_SICKNESS) || s.exposure(Sickness.RADIATION_SICKNESS) > 0;
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        hear(p);
        if (p.tickCount % 10 != 0) return;
        if (!p.isAlive() || !NicheActs.real(p)) {
            douse(p);
            return;
        }
        if (wet(p) && ExileSkills.has(p, WASH_OFF)) washOff(p);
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
        if (level.getRawBrightness(head, 0) >= DARK || !level.getBlockState(head).isAir()) return;
        level.setBlock(head, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, GLOW_LEVEL), 3);
        LIGHTS.put(p.getUUID(), new Lit(level.dimension(), head));
        level.sendParticles(ParticleTypes.GLOW, p.getX(), p.getY(0.7), p.getZ(), 2, 0.3, 0.4, 0.3, 0);
    }

    /** Takes a player's light away, if it still stands. */
    private static void douse(ServerPlayer p) {
        Lit lit = LIGHTS.remove(p.getUUID());
        if (lit == null) return;
        ServerLevel level = p.server.getLevel(lit.level());
        if (level != null && level.isLoaded(lit.at()) && level.getBlockState(lit.at()).is(Blocks.LIGHT)) {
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

    /** Etch: use a vial/bucket of acid on an iron door or trapdoor to etch the lock open. */
    private static void onEtch(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND
                || !NicheActs.real(p) || !isAcid(e.getItemStack()) || !ExileSkills.has(p, ETCH)) return;
        BlockPos pos = e.getPos();
        var state = p.level().getBlockState(pos);
        if (!state.is(Blocks.IRON_DOOR) && !state.is(Blocks.IRON_TRAPDOOR)) return;
        if (!state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN)) return;
        boolean next = !state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN);
        p.level().setBlock(pos, state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN, next), 3);
        if (!p.isCreative()) e.getItemStack().shrink(1);
        p.serverLevel().sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.25, 0.25, 0.25, 0.02);
        p.level().playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.4F);
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
    }

    static boolean isAcid(net.minecraft.world.item.ItemStack stack) {
        if (stack.isEmpty()) return false;
        String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("acid") || path.equals("hydrogen_fluoride_bucket");
    }
}
