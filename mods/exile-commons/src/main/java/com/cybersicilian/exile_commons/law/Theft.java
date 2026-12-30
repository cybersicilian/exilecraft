package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.crime.LawRules;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.crime.Stores;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.pickpocket.LiftedMark;
import com.cybersicilian.exile_core.shop.ShopValues;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Taking from someone else's container (#1427, docs/crime/law.md § Theft). Opening a container {@link Ownership}
 * gives to a townsperson or a town notes what it holds and who sees you; when the menu closes, whatever left it was
 * taken. Each stack taken gets its owner's mark ({@link LiftedMark}, which honest shops refuse and a fence cleans),
 * and one {@link CrimeKind#THEFT} is reported with the goods' worth and everyone who saw you at the opening or the
 * closing. Taken inside an owned room with no townsperson seeing, it trains Burglary ({@code exile_commons:burgle},
 * a level a garnet hundred), whose {@code detection_range_inside} bonus shortens how far you are seen from there.
 * Opening your own, or a container nobody owns, is nothing. Two checks a take, at opening and closing; no ticking.
 * {@link Burglar} holds Burglary's perks and unlocks read here: who counts as a witness inside, a larder's food, and
 * a take noticed late.
 */
final class Theft {
    /** The Burglary act ({@code act_xp/law.json}). */
    static final ResourceLocation BURGLE = ExileCommons.id("burgle");

    /** A container a player right-clicked this tick. */
    private record Opening(ResourceKey<Level> dim, BlockPos pos, long tick) {}

    /** An owned container open in a player's hands: what it held, whose it is, and who saw the opening. */
    private record Session(ResourceKey<Level> dim, BlockPos pos, UUID owner, String name, List<ItemStack> held,
                           Set<UUID> seen, boolean inside) {}

    private static final Map<UUID, Opening> OPENINGS = new HashMap<>();
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private Theft() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, Theft::onUse);
        NeoForge.EVENT_BUS.addListener(Theft::onOpen);
        NeoForge.EVENT_BUS.addListener(Theft::onClose);
        NeoForge.EVENT_BUS.addListener(Theft::onBlockDrops);
        Burglar.init();   // Burglary's Cat Burglar branch, Soft Soles, Clean Getaway; Grave Robbing's Fill It In (#1501)
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            OPENINGS.remove(e.getEntity().getUUID());
            SESSIONS.remove(e.getEntity().getUUID());
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            OPENINGS.clear();
            SESSIONS.clear();
        });
    }

    /** Handles plain single blocks broken out of an unowned town stockpile yard (piles handle themselves via CrimeAccess). */
    private static void onBlockDrops(net.neoforged.neoforge.event.level.BlockDropsEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !(e.getBreaker() instanceof ServerPlayer p)
                || !NicheActs.real(p) || p.isCreative() || e.getDrops().isEmpty()) return;
        if (e.getState().hasBlockEntity()) return;
        BlockPos pos = e.getPos();
        if (!ExileServices.stockpiles().isUnownedStockpile(level, pos)) return;
        Optional<UUID> owner = Ownership.ownerOf(level, pos).filter(o -> !Characters.is(p, o) && !p.getUUID().equals(o));
        if (owner.isEmpty()) return;
        String name = Ownership.name(level, owner.get()).map(Component::getString).orElse("");
        long value = 0;
        for (net.minecraft.world.entity.item.ItemEntity drop : e.getDrops()) {
            ItemStack stack = drop.getItem();
            if (stack.isEmpty()) continue;
            ItemStack clean = stack.copy();
            clean.remove(LiftedMark.TYPE.get());
            value += ShopValues.appraise(p, clean);
            if (!stack.has(LiftedMark.TYPE.get())) stack.set(LiftedMark.TYPE.get(), new LiftedMark(owner.get(), name));
        }
        boolean inside = Ownership.inRoom(level, pos);
        Set<UUID> witnesses = seen(level, p, inside);
        Witnesses.report(level, pos, Crime.of(CrimeKind.THEFT, Characters.id(p), owner.get(), value), List.copyOf(witnesses));
    }

    /**
     * Reports theft and stamps {@link LiftedMark} directly onto {@code stack} when {@code p} takes a block from a town
     * yard or another's stockpile (#3338). Taking from your own stockpile or unowned ground does nothing.
     */
    static void liftedFromBlock(ServerLevel level, BlockPos pos, ServerPlayer p, ItemStack stack) {
        if (!NicheActs.real(p) || p.isCreative() || stack.isEmpty()) return;
        Optional<UUID> owner = Ownership.ownerOf(level, pos).filter(o -> !Characters.is(p, o) && !p.getUUID().equals(o));
        if (owner.isEmpty()) return;
        ItemStack clean = stack.copy();
        clean.remove(LiftedMark.TYPE.get());
        long value = ShopValues.appraise(p, clean);
        String name = Ownership.name(level, owner.get()).map(Component::getString).orElse("");
        if (!stack.has(LiftedMark.TYPE.get())) stack.set(LiftedMark.TYPE.get(), new LiftedMark(owner.get(), name));
        boolean inside = Ownership.inRoom(level, pos);
        Set<UUID> witnesses = seen(level, p, inside);
        Witnesses.report(level, pos, Crime.of(CrimeKind.THEFT, Characters.id(p), owner.get(), value), List.copyOf(witnesses));
    }

    /** After the locks have had their say: a use that went through notes where. */
    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel level) || !NicheActs.real(e.getEntity())) return;
        if (level.getBlockEntity(e.getPos()) == null) return;
        OPENINGS.put(e.getEntity().getUUID(), new Opening(level.dimension(), e.getPos().immutable(), level.getGameTime()));
    }

    private static void onOpen(PlayerContainerEvent.Open e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = opened(p, level);
        if (pos == null) return;
        Optional<UUID> owner = Ownership.ownerOf(level, pos).filter(o -> !Characters.is(p, o));
        if (owner.isEmpty()) return;
        List<ItemStack> held = contents(e.getContainer(), p);
        if (held.isEmpty()) return;
        boolean inside = Ownership.inRoom(level, pos);
        String name = Ownership.name(level, owner.get()).map(Component::getString).orElse("");
        SESSIONS.put(p.getUUID(), new Session(level.dimension(), pos, owner.get(), name, held, seen(level, p, inside), inside));
        ExileHints.fire(p, Law.HINT, "owned");
    }

    private static void onClose(PlayerContainerEvent.Close e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Session s = SESSIONS.remove(p.getUUID());
        if (s == null || !p.serverLevel().dimension().equals(s.dim())) return;
        List<ItemStack> now = contents(e.getContainer(), p);
        // Compare backwards so positive counts are goods taken, negatives are decoys left behind.
        var change = Stores.difference(now, s.held());
        boolean decoy = s.inside() && change.lost() && !change.gained().isEmpty()
                && Stores.difference(s.held(), now).gained().stream()
                .anyMatch(com.cybersicilian.exile_core.skills.OddJobsWaveFivePerks::isWorthlessDecoy);
        taken(p, p.serverLevel(), s, change.gained(), decoy);
    }

    /**
     * {@code taken} left the container in {@code s}: mark it, report it, and train Burglary when nobody saw.
     * {@code decoy}: something was left in it that was not there before (Burglary's Swap, {@link Burglar}).
     */
    private static void taken(ServerPlayer p, ServerLevel level, Session s, List<ItemStack> taken, boolean decoy) {
        if (s.inside()) taken = Burglar.larder(p, taken);   // Make Yourself at Home: a bite from the larder is no theft
        if (taken.isEmpty()) return;
        long value = 0;
        for (ItemStack t : taken) {
            ItemStack clean = t.copy();
            clean.remove(LiftedMark.TYPE.get());
            value += ShopValues.appraise(p, clean);
        }
        Set<UUID> seen = new LinkedHashSet<>(s.seen());
        seen.addAll(seen(level, p, s.inside()));
        UUID thief = Characters.id(p);
        Crime crime = Crime.of(CrimeKind.THEFT, thief, s.owner(), value);
        boolean unseen = !Witnesses.seenByTownsfolk(level.getServer(), seen, thief);
        // Swap and Ghost: an unseen take from a room is noticed late, a day or at the next dawn.
        long wait = s.inside() && unseen ? Burglar.unnoticedFor(level, s.pos(), p, decoy) : 0;
        Optional<UUID> receipt = wait > 0 ? Optional.of(Burglar.later(level, s.pos(), crime, wait)) : Optional.empty();
        for (ItemStack t : taken) {
            if (!t.has(LiftedMark.TYPE.get())) mark(p, t, new LiftedMark(s.owner(), s.name()), receipt);
        }
        if (wait == 0) Witnesses.report(level, s.pos(), crime, List.copyOf(seen));
        Burglar.took(level, p, s.pos(), crime, unseen && wait == 0);   // Grave Robbing's Fill It In may yet cover it
        if (s.inside() && unseen) {
            NicheActs.credit(p, BURGLE, null, LawRules.burgleLevel(value));
            ExileHints.fire(p, Law.HINT, "unseen");
        }
    }

    // ---- what was where ---------------------------------------------------------------------------------------------

    /** The container the menu belongs to: the block used this tick, else the one the player looks at (a picked lock opens it). */
    @Nullable
    private static BlockPos opened(ServerPlayer p, ServerLevel level) {
        Opening o = OPENINGS.remove(p.getUUID());
        if (o != null && o.tick() == level.getGameTime() && o.dim().equals(level.dimension())) return o.pos();
        Vec3 eye = p.getEyePosition();
        Vec3 reach = eye.add(p.getViewVector(1).scale(p.blockInteractionRange()));
        BlockHitResult hit = level.clip(new ClipContext(eye, reach, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK || level.getBlockEntity(hit.getBlockPos()) == null) return null;
        return hit.getBlockPos().immutable();
    }

    /** A copy of each stack in the menu's own slots (not the player's inventory). */
    private static List<ItemStack> contents(AbstractContainerMenu menu, Player p) {
        Inventory inv = p.getInventory();
        List<ItemStack> out = new ArrayList<>();
        for (Slot slot : menu.slots) if (slot.container != inv && slot.hasItem()) out.add(slot.getItem().copy());
        return out;
    }

    /** Who sees the thief now: every non-player {@code Sight} names, nearer inside a room with Burglary's bonus. */
    static Set<UUID> seen(ServerLevel level, ServerPlayer p, boolean inside) {
        double radius = LawRules.THEFT_WITNESS_RADIUS
                * (inside ? 1 - Math.min(1, ExileSkills.bonus(p, "burglary.detection_range_inside")) : 1);
        Set<UUID> out = new LinkedHashSet<>();
        List<Entity> eyes = new ArrayList<>();
        for (Entity e : ExileServices.sight().witnesses(level, p, radius)) if (!(e instanceof Player)) eyes.add(e);
        if (inside) Burglar.insideWitnesses(level, p, out, eyes);   // Soft Soles and Clean Getaway thin them
        else for (Entity e : eyes) out.add(e.getUUID());
        return out;
    }

    /**
     * Puts the owner's mark on {@code like.getCount()} of the matching goods in the player's pack: whole stacks in
     * place, part of one split off and given back marked (dropped at their feet when the pack is full).
     */
    private static void mark(ServerPlayer p, ItemStack like, LiftedMark mark, Optional<UUID> receipt) {
        Inventory inv = p.getInventory();
        int left = like.getCount();
        List<ItemStack> split = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!ItemStack.isSameItemSameComponents(s, like)) continue;
            int k = Math.min(left, s.getCount());
            if (k == s.getCount()) {
                s.set(LiftedMark.TYPE.get(), mark);
                Burglar.mark(s, receipt);
            } else {
                s.shrink(k);
                ItemStack part = s.copyWithCount(k);
                part.set(LiftedMark.TYPE.get(), mark);
                Burglar.mark(part, receipt);
                split.add(part);
            }
            left -= k;
        }
        for (ItemStack part : split) if (!inv.add(part)) p.drop(part, false);
        inv.setChanged();
    }
}
