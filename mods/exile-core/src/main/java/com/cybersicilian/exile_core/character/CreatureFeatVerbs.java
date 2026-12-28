package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.BlockSense;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Dolphin;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Feats of creatures and finding, written for the pool (#2232) and brought into play by #3461; each verb is the feat's
 * id, granted through {@code exile/characters/feats.json} and read with {@link Characters#has}:
 * <ul>
 *   <li><b>Purr</b>: untamed cats and ocelots near you follow you about.</li>
 *   <li><b>Pig Caller</b>, <b>Bleat</b>, <b>Tongue Click</b>: crouch (the call) and pigs from far off, sheep and goats,
 *       or bats, dolphins and allays come to you.</li>
 *   <li><b>Strider Friend</b>: stand at lava's edge and striders come to it.</li>
 *   <li><b>Dolphin Friend</b>: in deep water, dolphins come to you.</li>
 *   <li><b>Bee Beard</b>: bees never take you for a target.</li>
 *   <li><b>Honey Hand</b>: an empty hand on a full hive takes its comb, and the bees let you.</li>
 *   <li><b>Silk Hand</b>: a cobweb broken with a bare hand comes away whole.</li>
 *   <li><b>Nest Finder</b>, <b>Egg Finder</b>: a nest in the trees, or a laid egg on the ground, near you is marked.</li>
 *   <li><b>Finder's Eye</b>: dropped coins and keys near you glint, for you alone.</li>
 *   <li><b>Mason's Ear</b>: crouch and knock (punch) a block bare-handed: what lies behind it, air, water or lava,
 *       shows; solid rock gives a dull refusal.</li>
 *   <li><b>Coal Finger</b>: use a stone with another in the off hand: the nearest coal within reach is marked.</li>
 * </ul>
 */
public final class CreatureFeatVerbs {
    static final String PURR = "purr", PIG_CALLER = "pig_caller", BLEAT = "bleat", TONGUE_CLICK = "tongue_click",
            STRIDER_FRIEND = "strider_friend", DOLPHIN_FRIEND = "dolphin_friend", BEE_BEARD = "bee_beard",
            HONEY_HAND = "honey_hand", SILK_HAND = "silk_hand", NEST_FINDER = "nest_finder", EGG_FINDER = "egg_finder",
            FINDERS_EYE = "finder_s_eye", MASONS_EAR = "mason_s_ear", COAL_FINGER = "coal_finger";

    static final TagKey<Item> PEBBLES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("exile_core", "pebbles"));
    static final TagKey<Item> EGGS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "eggs"));
    /** How far each call carries; how near a called creature stops. */
    static final double PIG_CALL = 32, FLOCK_CALL = 16, CLICK_CALL = 16, PURR_REACH = 12, STRIDER_CALL = 24,
            DOLPHIN_CALL = 32, CLOSE_ENOUGH = 3;
    /** Reaches of the finding feats, how deep a knock is heard, how far a stone's rub feels coal. */
    /** Vanilla's top honey level: the hive is ready to harvest. */
    static final int FULL_HIVE = 5;
    static final int NEST_REACH = 16, EGG_REACH = 24, GLINT_REACH = 16, KNOCK_DEPTH = 3, COAL_REACH = 8, RESENSE = 200;

    /** Per player: the nest and egg last marked, and when. */
    private static final class Seen {
        long nest = Long.MIN_VALUE, nestAt, egg = Long.MIN_VALUE, eggAt;
    }

    private static final Map<UUID, Seen> SEEN = new ConcurrentHashMap<>();

    private CreatureFeatVerbs() {}

    public static void init() {
        CharacterVerbs.sight(CreatureFeatVerbs::scout);
        NeoForge.EVENT_BUS.addListener(CreatureFeatVerbs::onSpeed);
        NeoForge.EVENT_BUS.addListener(CreatureFeatVerbs::onTick);
        NeoForge.EVENT_BUS.addListener(CreatureFeatVerbs::onTarget);
        NeoForge.EVENT_BUS.addListener(CreatureFeatVerbs::onBlockUse);
        NeoForge.EVENT_BUS.addListener(CreatureFeatVerbs::onItemUse);
        NeoForge.EVENT_BUS.addListener(CreatureFeatVerbs::onKnock);
        NeoForge.EVENT_BUS.addListener(CreatureFeatVerbs::onBreak);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SEEN.remove(e.getEntity().getUUID()));
    }

    private static boolean has(ServerPlayer p, String verb) { return Characters.has(p, verb); }

    private static Seen seen(ServerPlayer p) { return SEEN.computeIfAbsent(p.getUUID(), k -> new Seen()); }

    // ---- Ticking: the calls, and what is found -------------------------------------------------------------------

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !p.isAlive() || p.tickCount % 20 != 0) return;
        ServerLevel level = p.serverLevel();
        if (has(p, BEE_BEARD) && p.getMainHandItem().is(ItemTags.FLOWERS)) {
            call(p, Bee.class, 24, b -> b.getTarget() == null && !b.hasStung(), 1.1);
        }
        if (has(p, PURR)) {
            call(p, Cat.class, PURR_REACH, c -> !c.isTame(), 1.0);
            call(p, Ocelot.class, PURR_REACH, o -> true, 1.0);
        }
        if (p.isShiftKeyDown()) {
            if (has(p, PIG_CALLER)) call(p, Pig.class, PIG_CALL, m -> true, 1.1);
            if (has(p, BLEAT)) {
                call(p, Sheep.class, FLOCK_CALL, m -> true, 1.0);
                call(p, Goat.class, FLOCK_CALL, m -> true, 1.0);
            }
            if (has(p, TONGUE_CLICK)) {
                call(p, Dolphin.class, CLICK_CALL, m -> true, 1.2);
                call(p, Allay.class, CLICK_CALL, m -> true, 1.0);
                for (Bat b : level.getEntitiesOfClass(Bat.class, p.getBoundingBox().inflate(CLICK_CALL), Bat::isAlive)) {
                    b.setResting(false);
                    b.setDeltaMovement(p.getEyePosition().subtract(b.position()).normalize().scale(0.3));
                }
            }
        }
        if (has(p, STRIDER_FRIEND) && !BlockSense.near(level, p.blockPosition(), 2, s -> s.getFluidState().is(FluidTags.LAVA), 1).isEmpty()) {
            call(p, Strider.class, STRIDER_CALL, m -> !m.isVehicle(), 1.0);
        }
        if (has(p, DOLPHIN_FRIEND) && p.isUnderWater()) {
            call(p, Dolphin.class, DOLPHIN_CALL, m -> true, 1.2);
            if (!level.getEntitiesOfClass(Dolphin.class, p.getBoundingBox().inflate(5),
                    m -> m.isAlive() && m.distanceToSqr(p) <= 25 && m.hasLineOfSight(p)).isEmpty()) {
                p.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 50, 0, true, false));
                p.setAirSupply(Math.min(p.getMaxAirSupply(), p.getAirSupply() + 30));
            }
        }
        if (has(p, FINDERS_EYE)) glint(p, level);
        if (p.tickCount % 40 != 0) return;
        if (has(p, NEST_FINDER)) nest(p, level);
        if (has(p, EGG_FINDER)) egg(p, level);
    }

    /** Each {@code type} within {@code reach} that {@code who} lets come walks (or swims) to the player. */
    static <T extends Mob> void call(ServerPlayer p, Class<T> type, double reach, Predicate<T> who, double speed) {
        for (T m : p.serverLevel().getEntitiesOfClass(type, p.getBoundingBox().inflate(reach),
                m -> m.isAlive() && !m.isVehicle() && !m.isPassenger() && m.distanceToSqr(p) <= reach * reach && who.test(m))) {
            if (m.distanceToSqr(p) > CLOSE_ENOUGH * CLOSE_ENOUGH && !m.isLeashed()) m.getNavigation().moveTo(p, speed);
        }
    }

    /** Private outlines use the same channel as Keen Nose. No bats means no echo. */
    private static List<Mob> scout(ServerPlayer p) {
        if (!p.isShiftKeyDown()) return List.of();
        boolean hens = has(p, EGG_FINDER);
        boolean echo = has(p, TONGUE_CLICK) && !p.serverLevel().getEntitiesOfClass(Bat.class,
                p.getBoundingBox().inflate(8), b -> b.isAlive() && b.distanceToSqr(p) <= 64).isEmpty();
        if (!hens && !echo) return List.of();
        return p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(hens ? EGG_REACH : 12),
                m -> m.isAlive() && (hens && m instanceof Chicken && m.distanceToSqr(p) <= EGG_REACH * EGG_REACH
                        || echo && m instanceof Enemy && m.distanceToSqr(p) <= 144));
    }

    private static void onSpeed(PlayerEvent.BreakSpeed e) {
        Player p = e.getEntity();
        if (p.getMainHandItem().isEmpty() && e.getState().is(Blocks.COBWEB) && Characters.has(p, SILK_HAND)) {
            e.setNewSpeed(Math.max(e.getNewSpeed(), 15f));
        }
    }

    /** Finder's Eye: a glint over each dropped coin or key near the player, sent to them alone. */
    private static void glint(ServerPlayer p, ServerLevel level) {
        ItemEntity nearest = null;
        for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(GLINT_REACH),
                i -> i.isAlive() && i.distanceToSqr(p) <= GLINT_REACH * GLINT_REACH && coinOrKey(i.getItem()))) {
            if (nearest == null || it.distanceToSqr(p) < nearest.distanceToSqr(p)) nearest = it;
            level.sendParticles(p, ParticleTypes.WAX_OFF, true, it.getX(), it.getY() + 0.4, it.getZ(), 2, 0.1, 0.1, 0.1, 0.0);
        }
        if (nearest != null && p.isShiftKeyDown()) BoonVerbs.pointTo(p, nearest.blockPosition(), ParticleTypes.WAX_OFF);
    }

    static boolean coinOrKey(ItemStack s) {
        String path = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        return Purse.value(s) > 0 || path.contains("coin") || path.equals("key") || path.endsWith("_key") || path.contains("_key_");
    }

    /** Nest Finder: the nearest nest in reach (a bee nest, or any block named a nest) is marked, once a while. */
    private static void nest(ServerPlayer p, ServerLevel level) {
        Predicate<BlockState> target = p.isShiftKeyDown()
                ? s -> s.getBlock() instanceof BeehiveBlock && s.getValue(BeehiveBlock.HONEY_LEVEL) == FULL_HIVE
                : CreatureFeatVerbs::isNest;
        List<BlockPos> nests = BlockSense.near(level, p.blockPosition(), NEST_REACH, target, 1);
        if (nests.isEmpty()) return;
        if (p.isShiftKeyDown()) BoonVerbs.pointTo(p, nests.getFirst(), ParticleTypes.WAX_ON);
        Seen s = seen(p);
        long now = level.getGameTime(), at = nests.get(0).asLong();
        if (at == s.nest && now - s.nestAt < RESENSE) return;
        s.nest = at;
        s.nestAt = now;
        Cue.mark(p, nests.get(0));
        p.playNotifySound(SoundEvents.BEEHIVE_WORK, SoundSource.PLAYERS, 0.3f, 1.4f);
    }

    static boolean isNest(BlockState s) {
        return s.getBlock() instanceof BeehiveBlock || BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().contains("nest");
    }

    /** Egg Finder: the nearest laid egg on the ground is marked, once a while. */
    private static void egg(ServerPlayer p, ServerLevel level) {
        ItemEntity best = null;
        for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(EGG_REACH),
                i -> i.getItem().is(Items.EGG) || i.getItem().is(EGGS))) {
            if (best == null || it.distanceToSqr(p) < best.distanceToSqr(p)) best = it;
        }
        if (best == null) return;
        Seen s = seen(p);
        long now = level.getGameTime();
        if (best.getId() == s.egg && now - s.eggAt < RESENSE) return;
        s.egg = best.getId();
        s.eggAt = now;
        Cue.mark(p, best.blockPosition());
        p.playNotifySound(SoundEvents.CHICKEN_EGG, SoundSource.PLAYERS, 0.3f, 1.2f);
    }

    // ---- Bees: Bee Beard, Honey Hand --------------------------------------------------------------------------------

    private static void onTarget(LivingChangeTargetEvent e) {
        if (e.getEntity() instanceof Bee bee && e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && has(p, BEE_BEARD)) {
            e.setCanceled(true);
            bee.stopBeingAngry();
        }
    }

    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)
                || !p.getMainHandItem().isEmpty() || !has(p, HONEY_HAND)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BeehiveBlock hive) || state.getValue(BeehiveBlock.HONEY_LEVEL) < FULL_HIVE) return;
        BeehiveBlock.dropHoneycomb(level, pos);
        hive.resetHoneyLevel(level, state, pos);   // the calm way: no bees let out angry
        level.playSound(null, pos, SoundEvents.BEEHIVE_SHEAR, SoundSource.BLOCKS, 0.8f, 1.1f);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    // ---- Coal Finger, Mason's Ear, Silk Hand --------------------------------------------------------------------------

    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)
                || !p.getMainHandItem().is(PEBBLES) || !p.getOffhandItem().is(PEBBLES) || !has(p, COAL_FINGER)) return;
        ServerLevel level = p.serverLevel();
        level.playSound(null, p.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.3f, 1.6f);
        List<BlockPos> coal = BlockSense.near(level, p.blockPosition(), COAL_REACH, s -> s.is(BlockTags.COAL_ORES), 1);
        if (coal.isEmpty()) Cue.no(p);
        else Cue.mark(p, coal.get(0));
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Mason's Ear: a crouched bare-handed knock reads what lies behind the block's face. */
    private static void onKnock(PlayerInteractEvent.LeftClickBlock e) {
        if (e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p) || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || !has(p, MASONS_EAR)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        Direction in = e.getFace() == null ? Direction.getNearest(p.getLookAngle()) : e.getFace().getOpposite();
        level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.PLAYERS, 0.6f, 0.7f);
        for (int i = 1; i <= KNOCK_DEPTH; i++) {
            BlockPos b = pos.relative(in, i);
            BlockState s = level.getBlockState(b);
            if (s.getFluidState().is(FluidTags.LAVA)) Cue.show(p, b, new ItemStack(Items.LAVA_BUCKET));
            else if (s.getFluidState().is(FluidTags.WATER)) Cue.show(p, b, new ItemStack(Items.WATER_BUCKET));
            else if (s.getCollisionShape(level, b).isEmpty()) Cue.show(p, b, new ItemStack(Items.GLASS_BOTTLE));
            else continue;
            e.setCanceled(true);
            return;
        }
        Cue.no(p, pos);
        e.setCanceled(true);
    }

    private static void onBreak(BlockEvent.BreakEvent e) {
        if (e.isCanceled() || !(e.getPlayer() instanceof ServerPlayer p) || !e.getState().is(Blocks.COBWEB) || !p.getMainHandItem().isEmpty()
                || p.isCreative() || !has(p, SILK_HAND)) return;
        Block.popResource(p.serverLevel(), e.getPos(), new ItemStack(Items.COBWEB));
    }
}
