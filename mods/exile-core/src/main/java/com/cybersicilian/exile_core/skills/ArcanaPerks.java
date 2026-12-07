package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.body.Sicknesses;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.power.ResonanceCoil;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Arcana's perks that work without a station of their own: Hum (a Resonance Coil shows its power store), Tingle (a warning before Resonance sickness), Grounding (a
 * lightning rod draws it off), Resonant Soul (Resonance machines refill mana), Charged Strike (a weapon charged at a
 * Resonance Coil) and Pick Early (a crystal bud broken early gives shards); Resonant Coupling ({@link CoilCoupling}: two coils
 * share) and, with Iron's Spells, Living Tome ({@code compat/irons/LivingTome}: a held spellbook answers a blow). The rest
 * wait in perk_status/deferred.json.
 */
public final class ArcanaPerks {
    public static final String TINGLE = "arcana.tingle", GROUNDING = "arcana.grounding", RESONANT_SOUL = "arcana.resonant_soul",
            CHARGED_STRIKE = "arcana.charged_strike", PICK_EARLY = "arcana.pick_early", HUM = "arcana.hum",
            RESONANT_COUPLING = "arcana.resonant_coupling", LIVING_TOME = "arcana.living_tome";
    /** The machines that give Resonance sickness: the same list the exposure table uses. */
    static final TagKey<Block> MACHINES = blockTag("exposure/arcana_machines");
    /** What Grounding discharges into: lightning rods by default. */
    static final TagKey<Block> GROUNDING_RODS = blockTag("grounding_rods");
    /** Tingle warns at this much exposure (sickness sets in at 1) and again only after it has fallen under the calm mark. */
    static final double WARN_AT = 0.75, CALM_AT = 0.5;
    /** Grounding, each second by a rod: exposure drawn off, and seconds taken off a sickness already set in. */
    static final double DRAIN = 0.05, EASE_SECONDS = 5;
    static final int ROD_REACH = 2, SOUL_REACH = 5, HUM_REACH = 5;
    /** Resonant Soul's refill each second, as a share of the mana pool. */
    static final float SOUL_SHARE = 0.02F;
    /** Charged Strike: FE a charge draws from a coil, and the damage it adds to the next blow. */
    static final int CHARGE_FE = 2000;
    static final float CHARGE_DAMAGE = 6F;
    static final String CHARGE = "exile_resonance_charge";
    /** A bud's stage and crystal, read from its id ("small_amethyst_bud"). */
    static final Pattern BUD = Pattern.compile("(small|medium|large)_(.+)_bud");

    private static final Set<UUID> WARNED = ConcurrentHashMap.newKeySet();

    private ArcanaPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ArcanaPerks::onTick);
        NeoForge.EVENT_BUS.addListener(ArcanaPerks::onUse);
        NeoForge.EVENT_BUS.addListener(ArcanaPerks::onHit);
        NeoForge.EVENT_BUS.addListener(ArcanaPerks::onDrops);
        CoilCoupling.init();
        if (net.neoforged.fml.ModList.get().isLoaded("irons_spellbooks")) com.cybersicilian.exile_core.compat.irons.LivingTome.init();
    }

    private static TagKey<Block> blockTag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path));
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 15 || !p.isAlive() || !NicheActs.real(p)) return;
        Sicknesses s = ExileBody.data(p).sicknesses();
        double exposure = s.exposure(Sickness.RESONANCE_SICKNESS);
        boolean sick = s.active(Sickness.RESONANCE_SICKNESS);
        if (exposure < CALM_AT) WARNED.remove(p.getUUID());
        else if (exposure >= WARN_AT && !sick && ExileSkills.has(p, TINGLE) && WARNED.add(p.getUUID())) {
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 0.6F);
            p.serverLevel().sendParticles(p, ParticleTypes.WITCH, true, p.getX(), p.getY() + 1.2, p.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
        }
        if ((exposure > 0 || sick) && ExileSkills.has(p, GROUNDING)) ground(p, s);
        if (ExileSkills.has(p, RESONANT_SOUL)) refill(p);
        if (ExileSkills.has(p, HUM)) hum(p);
    }

    /** Hum: each Resonance Coil near you shows how full its power store is, as a gauge over it. */
    private static void hum(ServerPlayer p) {
        BlockPos at = p.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-HUM_REACH, -2, -HUM_REACH), at.offset(HUM_REACH, 2, HUM_REACH))) {
            if (!p.serverLevel().getBlockState(pos).is(ResonanceCoil.BLOCK.get())) continue;
            IEnergyStorage coil = p.serverLevel().getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
            if (coil == null || coil.getMaxEnergyStored() <= 0) continue;
            Cue.glance(p, pos.immutable(), Cue.Gauge.FILL, (double) coil.getEnergyStored() / coil.getMaxEnergyStored());
        }
    }

    /** Grounding: by a lightning rod, Resonance sickness drains into it. */
    private static void ground(ServerPlayer p, Sicknesses s) {
        BlockPos rod = find(p, ROD_REACH, st -> st.is(GROUNDING_RODS));
        if (rod == null || !s.ease(Sickness.RESONANCE_SICKNESS, DRAIN, EASE_SECONDS)) return;
        p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, rod.getX() + 0.5, rod.getY() + 0.8, rod.getZ() + 0.5, 6, 0.1, 0.3, 0.1, 0.05);
        if (p.tickCount % 60 == 15) p.serverLevel().playSound(null, rod, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 0.15F, 1.8F);
    }

    /** Resonant Soul: near a Resonance machine, mana comes back. */
    private static void refill(ServerPlayer p) {
        float max = Spellcraft.body().maxMana(p);
        if (max <= 0 || Spellcraft.body().mana(p) >= max) return;
        if (find(p, SOUL_REACH, st -> st.is(MACHINES) || st.is(ResonanceCoil.BLOCK.get())) != null) {
            Spellcraft.body().addMana(p, max * SOUL_SHARE);
        }
    }

    private static BlockPos find(ServerPlayer p, int reach, java.util.function.Predicate<BlockState> what) {
        BlockPos at = p.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-reach, -1, -reach), at.offset(reach, 2, reach))) {
            if (what.test(p.serverLevel().getBlockState(pos))) return pos.immutable();
        }
        return null;
    }

    static boolean charged(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBoolean(CHARGE);
    }

    /** Charged Strike: use a Resonance Coil with a weapon in hand and the weapon draws a charge; it glints until spent. */
    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        if (!p.serverLevel().getBlockState(e.getPos()).is(ResonanceCoil.BLOCK.get()) || CombatEvents.meleeKind(held) == null
                || charged(held) || !ExileSkills.has(p, CHARGED_STRIKE)) return;
        IEnergyStorage coil = p.serverLevel().getCapability(Capabilities.EnergyStorage.BLOCK, e.getPos(), null);
        if (coil == null || coil.extractEnergy(CHARGE_FE, true) < CHARGE_FE) return;
        coil.extractEnergy(CHARGE_FE, false);
        CustomData.update(DataComponents.CUSTOM_DATA, held, t -> t.putBoolean(CHARGE, true));
        held.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        p.serverLevel().playSound(null, e.getPos(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.7F, 1.6F);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** The charged weapon's next blow lets the charge go. */
    private static void onHit(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p) return;
        ItemStack held = p.getMainHandItem();
        if (!charged(held)) return;
        CustomData.update(DataComponents.CUSTOM_DATA, held, t -> t.remove(CHARGE));
        held.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
        e.setAmount(e.getAmount() + CHARGE_DAMAGE);
        var target = e.getEntity();
        p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + target.getBbHeight() / 2,
                target.getZ(), 20, 0.3, 0.4, 0.3, 0.2);
        p.serverLevel().playSound(null, target.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.4F, 1.8F);
    }

    /** Pick Early: a crystal bud broken before it is grown gives a shard for each stage it has reached. */
    private static void onDrops(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof ServerPlayer p) || !e.getDrops().isEmpty() || !NicheActs.real(p)) return;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(e.getState().getBlock());
        Matcher m = BUD.matcher(id.getPath());
        if (!m.matches() || !ExileSkills.has(p, PICK_EARLY)) return;
        Item shard = BuiltInRegistries.ITEM.getOptional(id.withPath(m.group(2) + "_shard")).orElse(null);
        if (shard == null) return;
        int count = switch (m.group(1)) { case "small" -> 1; case "medium" -> 2; default -> 3; };
        ServerLevel level = e.getLevel();
        BlockPos pos = e.getPos();
        e.getDrops().add(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(shard, count)));
    }
}
