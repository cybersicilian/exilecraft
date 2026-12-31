package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.LawEnds;
import com.cybersicilian.exile.rules.crime.LawRules;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.CrimeActs;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Burglary's Cat Burglar branch and unlocks, and Grave Robbing's Fill It In, where a take is judged
 * ({@link Theft}; #1501, docs/progression/skills-niche-6.md § Burglary).
 * <ul>
 *   <li><b>Soft Landing</b> (15): a drop of four blocks does no harm and makes no sound.</li>
 *   <li><b>Make Yourself at Home</b> (30): food taken from a stranger's larder, up to {@link #LARDER} pieces a visit,
 *       is not a theft (no mark, no report); and a stranger's bed, used in their room with nobody seeing, gives a
 *       nap once a day (a few hearts back).</li>
 *   <li><b>Swap</b> (50): leave something in the container you take from, with nobody seeing, and the owner notices
 *       a day late: the unseen theft is reported {@link #SWAP_TICKS} later.</li>
 *   <li><b>Ghost</b> (90): any take from an owned room with nobody seeing shows nothing missing until the next
 *       dawn.</li>
 *   <li><b>Soft Soles</b> (level 45): inside an owned room your steps send no vibration, and a sleeper is no
 *       witness.</li>
 *   <li><b>Clean Getaway</b> (level 70): a take inside an owned room can be pinned on you only by someone who was
 *       in a room too; those out in the street saw nobody leave.</li>
 *   <li><b>Fill It In</b> (Grave Robbing 50): sneak-use a grave you took from with dirt in hand, within
 *       {@link #FILL_TICKS}: the take looks untouched. Witnesses still on their way drop it, a late notice never
 *       comes, and the grudge an unseen take left against "a thief" is taken back.</li>
 * </ul>
 * A take noticed late waits in memory; when the server stops, what still waits is noticed at once.
 */
final class Burglar {
    static final String SOFT_LANDING = "burglary.soft_landing", MAKE_YOURSELF_AT_HOME = "burglary.make_yourself_at_home",
            SWAP = "burglary.swap", GHOST = "burglary.ghost", FILL_IT_IN = "grave_robbing.fill_it_in";
    static final int SOFT_SOLES = 45, CLEAN_GETAWAY = 70;
    /** The drop Soft Landing takes, pieces of food a visit Make Yourself at Home eats, and a nap's healing. */
    static final float SOFT_DROP = 4.5F, NAP_HEAL = 6F;
    static final int LARDER = 4;
    /** A swapped item is missed a day late; a filled grave must be filled within five minutes of the take. */
    static final long SWAP_TICKS = 24_000, FILL_TICKS = 6_000;
    private static final String NAP_DAY = "exile_commons:nap_day";

    /** A theft nobody saw, to be noticed at {@code due} (overworld game time). */
    private record Late(ResourceKey<Level> dim, BlockPos pos, Crime crime, long due, UUID receipt) {}
    private static final String RECEIPT = "exile_burglary_receipt";

    /** A take a character made lately: where, what the law calls it, when, and whether the victim already grudges it. */
    private record Take(ResourceKey<Level> dim, BlockPos pos, Crime crime, long at, boolean grudged) {}

    private static final List<Late> LATE = new ArrayList<>();
    private static final Map<UUID, List<Take>> TAKES = new HashMap<>();

    private Burglar() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(Burglar::onFall);
        NeoForge.EVENT_BUS.addListener(Burglar::onVibration);
        NeoForge.EVENT_BUS.addListener(Burglar::onUse);
        NeoForge.EVENT_BUS.addListener(Burglar::onTick);
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> noticeAll(e.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            LATE.clear();
            TAKES.clear();
        });
    }

    static int level(ServerPlayer p) {
        return Skill.byId("burglary").map(s -> ExileSkills.level(p, s)).orElse(0);
    }

    // ---- At the take ({@link Theft}) ---------------------------------------------------------------------------------

    /**
     * Make Yourself at Home: {@code taken} with the food eaten from the larder left out, up to {@link #LARDER} pieces.
     * Without the perk, {@code taken} as it is.
     */
    static List<ItemStack> larder(ServerPlayer p, List<ItemStack> taken) {
        if (!ExileSkills.has(p, MAKE_YOURSELF_AT_HOME)) return taken;
        int free = LARDER;
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack t : taken) {
            if (free > 0 && t.has(DataComponents.FOOD)) {
                int eaten = Math.min(free, t.getCount());
                free -= eaten;
                if (t.getCount() > eaten) out.add(t.copyWithCount(t.getCount() - eaten));
            } else {
                out.add(t);
            }
        }
        return out;
    }

    /** Soft Soles and Clean Getaway: who of {@code seen} can tell of a take {@code p} made inside an owned room. */
    static void insideWitnesses(ServerLevel level, ServerPlayer p, Set<UUID> seen, List<Entity> eyes) {
        int skill = level(p);
        for (Entity e : eyes) {
            if (skill >= SOFT_SOLES && e instanceof LivingEntity l && l.isSleeping()) continue;
            if (skill >= CLEAN_GETAWAY && !Ownership.inRoom(level, e.blockPosition())) continue;
            seen.add(e.getUUID());
        }
    }

    /**
     * How long an unseen take from an owned room goes unnoticed, in ticks: until the next dawn with Ghost, a day
     * with Swap when something was left in its place ({@code decoy}); 0 when it is noticed at once.
     */
    static long unnoticedFor(ServerLevel level, BlockPos at, ServerPlayer p, boolean decoy) {
        long wait = 0;
        if (decoy && ExileSkills.has(p, SWAP)) wait = SWAP_TICKS;
        if (ExileSkills.has(p, GHOST)) {
            wait = Math.max(wait, LocalSky.ticksToMorningAt(level, at));
        }
        return wait;
    }

    /** An unseen theft is noticed {@code wait} ticks from now, not at once. */
    static UUID later(ServerLevel level, BlockPos pos, Crime crime, long wait) {
        UUID receipt = UUID.randomUUID();
        LATE.add(new Late(level.dimension(), pos.immutable(), crime, Law.now(level) + wait, receipt));
        return receipt;
    }

    static void mark(ItemStack stack, Optional<UUID> receipt) {
        receipt.ifPresent(id -> CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putUUID(RECEIPT, id)));
    }

    static void clearMark(ItemStack stack) {
        if (stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(RECEIPT))
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(RECEIPT));
    }

    /** A tag alone is never worth a discount. Require the still-pending case, owner and original taker. */
    static boolean fresh(ServerPlayer p, ItemStack stack) {
        if (LATE.isEmpty()) return false;
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (!data.contains(RECEIPT)) return false;
        var tag = data.copyTag();
        if (!tag.hasUUID(RECEIPT)) return false;
        UUID id = tag.getUUID(RECEIPT);
        for (Late take : LATE) {
            if (take.receipt().equals(id) && take.due() > Law.now(p.serverLevel())
                    && Characters.is(p, take.crime().offender()) && take.crime().victim().equals(Law.stolenFrom(stack))) return true;
        }
        return false;
    }

    /** {@code p} took from the container at {@code pos}: remembered a while, for Fill It In. */
    static void took(ServerLevel level, ServerPlayer p, BlockPos pos, Crime crime, boolean grudged) {
        if (!ExileSkills.has(p, FILL_IT_IN) || !grave(level, pos)) return;
        TAKES.computeIfAbsent(Characters.id(p), k -> new ArrayList<>())
                .add(new Take(level.dimension(), pos.immutable(), crime, Law.now(level), grudged));
    }

    // ---- Noticing late -----------------------------------------------------------------------------------------------

    private static void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % 20 != 0 || LATE.isEmpty() && TAKES.isEmpty()) return;
        long now = server.overworld().getGameTime();
        for (Iterator<Late> it = LATE.iterator(); it.hasNext(); ) {
            Late late = it.next();
            if (late.due() > now) continue;
            it.remove();
            notice(server, late);
        }
        TAKES.values().forEach(list -> list.removeIf(t -> now - t.at() > FILL_TICKS));
        TAKES.values().removeIf(List::isEmpty);
    }

    private static void noticeAll(MinecraftServer server) {
        for (Late late : List.copyOf(LATE)) notice(server, late);
        LATE.clear();
    }

    /** The owner finds it gone: the unseen theft is reported now, as it would have been at the take. */
    private static void notice(MinecraftServer server, Late late) {
        ServerLevel level = server.getLevel(late.dim());
        if (level != null) Witnesses.report(level, late.pos(), late.crime(), List.of());
    }

    // ---- Fill It In --------------------------------------------------------------------------------------------------

    /** A grave: a container in a crypt, tomb or graveyard, or a coffin wherever it stands. */
    static boolean grave(ServerLevel level, BlockPos pos) {
        if (CrimeActs.inCrypt(level, pos)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).getPath();
        return path.endsWith("coffin") || path.endsWith("sarcophagus");
    }

    /**
     * {@code p} fills in the grave at {@code pos}: every take of theirs from it still remembered looks untouched.
     * Returns how many takes were covered.
     */
    static int fillIn(ServerLevel level, ServerPlayer p, BlockPos pos) {
        UUID who = Characters.id(p);
        List<Take> takes = TAKES.get(who);
        if (takes == null) return 0;
        int covered = 0;
        for (Iterator<Take> it = takes.iterator(); it.hasNext(); ) {
            Take t = it.next();
            if (!t.pos().equals(pos) || !t.dim().equals(level.dimension())) continue;
            if (Law.now(level) - t.at() > FILL_TICKS) { it.remove(); continue; }
            it.remove();
            covered++;
            LATE.removeIf(l -> l.crime().equals(t.crime()));
            for (Law.Pending pending : Law.pendingAgainst(level, who)) {
                if (pending.crime().equals(t.crime())) Law.silence(level, pending.witness(), who, LawEnds.Silence.TALKED_ROUND);
            }
            if (t.grudged()) forgive(level, t.crime());
        }
        return covered;
    }

    /** Takes back the grudge an unseen theft left its victim holding against "a thief". */
    private static void forgive(ServerLevel level, Crime crime) {
        if (crime.victim().isEmpty()) return;
        SettlementData data = SettlementData.get(level.getServer());
        for (SettlementData.Town town : data.towns()) {
            Optional<Townsperson> victim = town.settlement.person(crime.victim().get());
            if (victim.isEmpty()) continue;
            Townsperson v = victim.get();
            v.relationships.put(LawRules.A_THIEF,
                    Relationship.clamp(v.relationship(LawRules.A_THIEF) - Relationship.Event.THEFT.delta));
            data.setDirty();
            return;
        }
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)
                || !(e.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = e.getItemStack();
        if (p.isSecondaryUseActive() && held.is(ItemTags.DIRT) && ExileSkills.has(p, FILL_IT_IN) && grave(level, pos)) {
            if (fillIn(level, p, pos) > 0) {
                if (!p.getAbilities().instabuild) held.shrink(1);
                level.playSound(null, pos, SoundEvents.ROOTED_DIRT_PLACE, SoundSource.BLOCKS, 0.9F, 0.8F);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()),
                        pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 10, 0.3, 0.1, 0.3, 0);
            } else {
                Cue.no(p, pos, Why.DONE);
            }
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        if (state.is(BlockTags.BEDS) && ExileSkills.has(p, MAKE_YOURSELF_AT_HOME) && nap(level, p, pos)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /**
     * Make Yourself at Home: a nap in a stranger's bed, in their room, with nobody seeing, once a day. True when
     * taken (the bed is not slept in, and sets no spawn).
     */
    static boolean nap(ServerLevel level, ServerPlayer p, BlockPos bed) {
        if (!Ownership.inRoom(level, bed) || Ownership.ownerOf(level, bed).filter(o -> !Characters.is(p, o)).isEmpty()) return false;
        if (!Theft.seen(level, p, true).isEmpty()) return false;
        if (!NicheActs.oncePerDay(p, NAP_DAY)) {
            Cue.no(p, bed, Why.TIME);
            return true;
        }
        p.heal(NAP_HEAL);
        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
        level.playSound(null, bed, SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 0.6F, 0.7F);
        return true;
    }

    // ---- Soft Landing and Soft Soles ---------------------------------------------------------------------------------

    private static void onFall(LivingFallEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && NicheActs.real(p) && e.getDistance() <= SOFT_DROP
                && ExileSkills.has(p, SOFT_LANDING)) e.setCanceled(true);
    }

    /** Soft Soles: a step or a landing inside an owned room sends no vibration; Soft Landing's drop sends none anywhere. */
    private static void onVibration(VanillaGameEvent e) {
        if (!(e.getCause() instanceof ServerPlayer p) || !(e.getLevel() instanceof ServerLevel level)) return;
        Holder<GameEvent> ev = e.getVanillaEvent();
        if (ev.is(GameEvent.BLOCK_PLACE.key()) && p.isShiftKeyDown() && ExileSkills.has(p, "burglary.window_work")
                && level.getBlockState(BlockPos.containing(e.getEventPosition())).is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_PANES)) {
            e.setCanceled(true);
            return;
        }
        if (ev.is(GameEvent.STEP.key()) && p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET).isEmpty()
                && !level.canSeeSky(p.blockPosition()) && ExileSkills.has(p, "burglary.shoes_off")) {
            e.setCanceled(true);
            return;
        }
        boolean landing = ev.is(GameEvent.HIT_GROUND.key());
        if (!landing && !ev.is(GameEvent.STEP.key())) return;
        if (landing && ExileSkills.has(p, SOFT_LANDING) && p.fallDistance <= SOFT_DROP) {
            e.setCanceled(true);
            return;
        }
        if (level(p) >= SOFT_SOLES && Ownership.inRoom(level, BlockPos.containing(e.getEventPosition()))) e.setCanceled(true);
    }
}
