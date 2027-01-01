package com.cybersicilian.exile_tinkers.vessel;

import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/**
 * The vessel materials' trait verbs (docs/progression/spellcraft.md § Vessels, #2401). Each is a data modifier with no
 * modules ({@code tinkering/modifiers/<name>.json}), given to one part by its material's traits file; this class does
 * the verb for the vessel in either hand.
 * <ul>
 *   <li>Conductive (copper shaft): a lightning spell's hit leaps once more, to the nearest other creature.</li>
 *   <li>Hallowed (silver binding): holy spells set the undead they hit alight.</li>
 *   <li>Heatsink (scorched stone shaft): your own fire never burns you.</li>
 *   <li>Bright (starglass crystal): bolts light the blocks they pass for a moment.</li>
 *   <li>Unstable (shardglass crystal): the deck plays in a new random order each time round ({@link Vessels#stats}).</li>
 *   <li>Blighted (born on Ice and Fire's lich and dread queen staffs, #2496): blood spells wither what they hit, one
 *   level of wither for each level of the trait.</li>
 * </ul>
 */
public final class VesselTraits {
    public static final ModifierId CONDUCTIVE = trait("conductive"), HALLOWED = trait("hallowed"),
            HEATSINK = trait("heatsink"), BRIGHT = trait("bright"), UNSTABLE = trait("unstable"),
            BLIGHTED = trait("blighted");
    static final TagKey<DamageType> LIGHTNING = spellTag("lightning_magic"), HOLY = spellTag("holy_magic"),
            BLOOD = spellTag("blood_magic");
    /** Blighted: how long a struck foe withers. */
    static final int BLIGHT_TICKS = 80;
    /** Conductive: how far the leap reaches. */
    static final double LEAP = 6;
    /** Hallowed: how long a struck undead burns. */
    static final float HOLY_BURN = 5;
    /** Bright: the light a bolt leaves, and how long each lit block stays lit. */
    static final int GLOW = 12, GLOW_TICKS = 30;

    /** Bolts from Bright vessels still in flight, and the blocks they lit with the tick each goes dark. */
    private static final Map<Projectile, Boolean> BOLTS = new WeakHashMap<>();
    private static final Map<ServerLevel, Map<BlockPos, Long>> LIT = new WeakHashMap<>();
    /** Set while a Conductive leap is dealt, so the leap doesn't leap again. */
    private static boolean leaping;

    private VesselTraits() {}

    private static ModifierId trait(String name) { return new ModifierId(ExileTinkers.id(name)); }

    private static TagKey<DamageType> spellTag(String school) {
        return TagKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath("irons_spellbooks", school));
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(VesselTraits::onHurt);
        NeoForge.EVENT_BUS.addListener(VesselTraits::onIncoming);
        NeoForge.EVENT_BUS.addListener(VesselTraits::onJoin);
        NeoForge.EVENT_BUS.addListener(VesselTraits::onLevelTick);
    }

    /** Whether a vessel in either of {@code who}'s hands carries {@code trait}. */
    static boolean holds(LivingEntity who, ModifierId trait) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack s = who.getItemInHand(hand);
            if (s.getItem() instanceof VesselItem && ModifierUtil.getModifierLevel(s, trait) > 0) return true;
        }
        return false;
    }

    /** The highest level of {@code trait} on a vessel in either of {@code who}'s hands (0 if none). */
    static int level(LivingEntity who, ModifierId trait) {
        int best = 0;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack s = who.getItemInHand(hand);
            if (s.getItem() instanceof VesselItem) best = Math.max(best, ModifierUtil.getModifierLevel(s, trait));
        }
        return best;
    }

    /** Whether a vessel stack carries {@code trait} itself. */
    public static boolean has(ItemStack vessel, ModifierId trait) {
        return !vessel.isEmpty() && ModifierUtil.getModifierLevel(vessel, trait) > 0;
    }

    /** Conductive, Hallowed and Blighted: they answer a spell's hit once its damage has landed. */
    private static void onHurt(LivingDamageEvent.Post e) {
        DamageSource src = e.getSource();
        if (!(src.getEntity() instanceof ServerPlayer p) || e.getNewDamage() <= 0) return;
        answer(p, e.getEntity(), src, e.getNewDamage(), src.is(LIGHTNING), src.is(HOLY));
    }

    /**
     * {@code p}'s spell hit {@code hit} for {@code amount}: Conductive leaps a lightning hit, Hallowed burns a holy one,
     * Blighted withers on a blood one.
     */
    static void answer(ServerPlayer p, LivingEntity hit, DamageSource src, float amount, boolean lightning, boolean holy) {
        if (lightning && !leaping) {
            if (hit.level() instanceof ServerLevel server)
                com.cybersicilian.exile_core.matter.Experiments.strike(server,hit.blockPosition().below());
            boolean socket=false;
            for (InteractionHand hand:InteractionHand.values()) {
                var stack=p.getItemInHand(hand);
                if (WandFittings.has(stack,com.cybersicilian.exile.rules.spellcraft.WandParts.Part.COPPER_SOCKET)
                        && !Vessels.readTool(stack).isBroken()) socket=true;
            }
            boolean nativeTrait=holds(p,CONDUCTIVE);
            if (nativeTrait || socket) leap(p,hit,src,amount,nativeTrait && socket?LEAP*1.5:LEAP);
        }
        if (holy && hit.getType().is(EntityTypeTags.UNDEAD) && holds(p, HALLOWED)) hit.igniteForSeconds(HOLY_BURN);
        int blight = src.is(BLOOD) ? level(p, BLIGHTED) : 0;
        if (blight > 0) hit.addEffect(new MobEffectInstance(MobEffects.WITHER, BLIGHT_TICKS, blight - 1), p);
    }

    /** Conductive: the same hit, once, on the nearest other living thing in reach (never the caster). */
    private static void leap(ServerPlayer p, LivingEntity from, DamageSource src, float amount,double reach) {
        LivingEntity next = null;
        double best = reach * reach;
        for (LivingEntity l : from.level().getEntitiesOfClass(LivingEntity.class, new AABB(from.blockPosition()).inflate(reach),
                l -> l != from && l != p && l.isAlive() && !l.isAlliedTo(p))) {
            double d = l.distanceToSqr(from);
            if (d < best) { best = d; next = l; }
        }
        if (next == null || !(from.level() instanceof ServerLevel level)) return;
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                (from.getX() + next.getX()) / 2, (from.getY(0.5) + next.getY(0.5)) / 2, (from.getZ() + next.getZ()) / 2,
                12, Math.abs(from.getX() - next.getX()) / 4, 0.2, Math.abs(from.getZ() - next.getZ()) / 4, 0.05);
        leaping = true;
        try {
            next.hurt(new DamageSource(src.typeHolder(), src.getDirectEntity(), p), amount);
        } finally {
            leaping = false;
        }
    }

    /** Heatsink: fire you made yourself doesn't hurt you. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && shields(p, e.getSource())) {
            e.setCanceled(true);
            p.clearFire();
        }
    }

    /** Heatsink: whether {@code p}'s vessel turns {@code src} away (fire whose author is {@code p}). */
    static boolean shields(ServerPlayer p, DamageSource src) {
        return src.is(DamageTypeTags.IS_FIRE) && src.getEntity() == p && holds(p, HEATSINK);
    }

    /** Bright: a projectile a Bright vessel's card spawns is followed while it flies. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getEntity() instanceof Projectile pr)) return;
        ServerPlayer p = DeckRuntime.casting();
        if (p != null && (pr.getOwner() == null || pr.getOwner() == p) && holds(p, BRIGHT)) follow(pr);
    }

    /** Bright: lights the way of {@code bolt} from now until it is gone. */
    static void follow(Projectile bolt) { BOLTS.put(bolt, Boolean.TRUE); }

    /** Bright: each bolt lights the air it is in; lit blocks go dark again after {@link #GLOW_TICKS}. */
    private static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (!BOLTS.isEmpty()) {
            Iterator<Projectile> it = BOLTS.keySet().iterator();
            while (it.hasNext()) {
                Projectile pr = it.next();
                if (pr.isRemoved()) { it.remove(); continue; }
                if (pr.level() != level) continue;
                BlockPos at = pr.blockPosition();
                if (level.getBlockState(at).isAir()) {
                    level.setBlock(at, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, GLOW), 3);
                    LIT.computeIfAbsent(level, k -> new HashMap<>()).put(at, now + GLOW_TICKS);
                } else if (level.getBlockState(at).is(Blocks.LIGHT)) {
                    Map<BlockPos, Long> lit = LIT.get(level);
                    if (lit != null && lit.containsKey(at)) lit.put(at, now + GLOW_TICKS);
                }
            }
        }
        Map<BlockPos, Long> lit = LIT.get(level);
        if (lit == null || lit.isEmpty()) return;
        List<BlockPos> dark = new ArrayList<>();
        lit.forEach((pos, until) -> { if (until <= now) dark.add(pos); });
        for (BlockPos pos : dark) {
            lit.remove(pos);
            if (level.isLoaded(pos) && level.getBlockState(pos).is(Blocks.LIGHT)) level.removeBlock(pos, false);
        }
    }
}
