package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_frontier.boss.ArenaIndex;
import com.cybersicilian.exile_frontier.boss.ArenaSeal;
import com.cybersicilian.exile_frontier.boss.BossArena;
import com.cybersicilian.exile_frontier.boss.FightBlocks;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The Regent's island fights back against the ways a group would cheese it (docs/bosses/02-ooze-regent.md § Arena,
 * #2650). Its ground is the {@link BossArena}: within the leash (rim + 4), no more than {@link #BELOW} under the island
 * top nor {@link #ABOVE} over it.
 * <ul>
 *   <li><b>Pillaring.</b> A block a player places in it during the fight softens: a dripping crack from
 *   {@link #CRACK_AT} ticks, and at {@link #MELT_AT} it melts away (no drops). Each melted block's item goes back to
 *   whoever placed it when the fight ends (into their pack, or at their feet if it is full; at the pool's edge if they
 *   are not on).</li>
 *   <li><b>Digging in (the Seep).</b> A player whose feet stay {@link #DEEP} or more blocks under the island top inside
 *   the rim for {@link #SEEP_AFTER} ticks gets a Seep: gel drips from above them for {@link #DRIP} ticks, then the hole
 *   fills with {@link GelFillBlock} (at most {@link #FILL_MOST} blocks), swum up out of, no damage. The fight's own
 *   holes (the drained pit, the crater) are not digging in.</li>
 *   <li><b>Hollow's gel curtain.</b> The Hollow seal ({@link ArenaSeal}) stands at rim + 1 for the Regent, so it stops
 *   rim falls too, and is drawn as its own gel: a curtain {@link #CURTAIN_HIGH} blocks high on the stretch near each
 *   sealed player, rising with a slop when it forms.</li>
 * </ul>
 */
final class OozeGround {
    static final int CRACK_AT = 40, MELT_AT = 100, SEEP_AFTER = 60, DRIP = 40, FILL_MOST = 64, CURTAIN_HIGH = 4;
    static final double DEEP = 2.0, BELOW = 6.0, ABOVE = 12.0;
    /** How far the place event looks for a Regent whose ground a block is in. */
    private static final double LOOK = OozeRegentEntity.RIM_MOST + 8.0;

    /** A block a player put down in the fight: who, what it gives back, when. */
    private record Placed(UUID by, Item item, long at) {
    }

    /** A Seep under way: the hole, its player, when it fills. */
    private record Seep(BlockPos at, UUID who, long fillAt) {
    }

    private final OozeRegentEntity regent;
    private final Map<BlockPos, Placed> placed = new LinkedHashMap<>();
    private final List<Placed> owed = new ArrayList<>();
    private final Map<UUID, Integer> under = new HashMap<>();
    private final List<Seep> seeps = new ArrayList<>();
    private final FightBlocks.Laid fill = new FightBlocks.Laid((level, pos, early) -> {
        if (level.getBlockState(pos).is(OozeRegistry.GEL_FILL.get())) level.removeBlock(pos, false);
    });
    private boolean wasSealed;

    OozeGround(OozeRegentEntity regent) {
        this.regent = regent;
    }

    // ---- the ground ----

    private double top() {
        return regent.centre().y;
    }

    /** Whether {@code at} is in the fight's ground (the leash, and the island top's band). */
    boolean holds(Vec3 at) {
        return regent.arena().holds(at, top(), BELOW, ABOVE);
    }

    /** Whether any player who could fight is in its ground (none for {@code RESET} ticks and the fight resets). */
    boolean anyIn(ServerLevel level) {
        for (ServerPlayer p : level.players()) {
            if (p.isAlive() && !p.isSpectator() && !p.isCreative() && holds(p.position())) return true;
        }
        return false;
    }

    void tick(ServerLevel level) {
        long now = level.getGameTime();
        soften(level, now);
        seep(level, now);
        fill.tick(level);
        curtain(level);
    }

    // ---- pillaring ----

    /** A player set {@code state} at {@code pos} in its ground: it will soften. */
    void notePlaced(BlockPos pos, Player by, BlockState state, long now) {
        if (state.is(OozeRegistry.GEL_FILM.get()) || state.is(OozeRegistry.GEL_FILL.get())) return;
        Item item = state.getBlock().asItem();
        placed.put(pos.immutable(), new Placed(by.getUUID(), item, now));
    }

    private void soften(ServerLevel level, long now) {
        Iterator<Map.Entry<BlockPos, Placed>> it = placed.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Placed> e = it.next();
            BlockPos pos = e.getKey();
            Placed p = e.getValue();
            if (!level.isLoaded(pos)) continue;
            BlockState here = level.getBlockState(pos);
            if (here.isAir() || here.getBlock().asItem() != p.item()) { // mined or changed: theirs already
                level.destroyBlockProgress(crackId(pos), pos, -1);
                it.remove();
                continue;
            }
            long age = now - p.at();
            if (age >= MELT_AT) {
                level.destroyBlockProgress(crackId(pos), pos, -1);
                level.removeBlock(pos, false);
                level.sendParticles(OozeRig.fx(OozeRig.P_DRIP), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.02);
                OozeRig.sound(level, Vec3.atCenterOf(pos), "melt", 1.0F, 0.8F);
                if (p.item() != Items.AIR) owed.add(p);
                it.remove();
            } else if (age >= CRACK_AT && age % 10 == 0) {
                int stage = 2 + (int) ((age - CRACK_AT) * 7 / (MELT_AT - CRACK_AT));
                level.destroyBlockProgress(crackId(pos), pos, Math.min(9, stage));
                level.sendParticles(OozeRig.fx(OozeRig.P_DRIP), pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 2, 0.3, 0.0, 0.3, 0.0);
            }
        }
    }

    /** A crack overlay's breaker id of its own per block, apart from every entity id (those count up from 0). */
    private static int crackId(BlockPos pos) {
        return -1 - (int) (pos.asLong() & 0x3FFFFFFF);
    }

    /** The melted blocks' items, back to whoever placed them; the cracks taken off the blocks that still stand. */
    private void giveBack(ServerLevel level) {
        for (BlockPos pos : placed.keySet()) if (level.isLoaded(pos)) level.destroyBlockProgress(crackId(pos), pos, -1);
        placed.clear();
        Vec3 edge = regent.centre().add(4.0, 0.5, 0.0);
        for (Placed p : owed) {
            ItemStack stack = new ItemStack(p.item());
            ServerPlayer back = level.getServer().getPlayerList().getPlayer(p.by());
            if (back != null && back.isAlive()) {
                back.getInventory().placeItemBackInInventory(stack);
            } else {
                level.addFreshEntity(new ItemEntity(level, edge.x, edge.y, edge.z, stack));
            }
        }
        owed.clear();
    }

    // ---- digging in ----

    private void seep(ServerLevel level, long now) {
        double top = top();
        Set<UUID> seen = new HashSet<>();
        for (ServerPlayer p : level.players()) {
            if (!p.isAlive() || p.isSpectator() || p.isCreative() || p.isInWater() || regent.inside().holds(p)) continue;
            Vec3 at = p.position();
            if (!regent.arena().within(at, regent.arena().leash() - regent.rim()) || at.y > top - DEEP || at.y < top - BELOW) continue;
            if (regent.terrain().dug(p.blockPosition()) || seeping(p.getUUID())) continue;
            seen.add(p.getUUID());
            int t = under.merge(p.getUUID(), 1, Integer::sum);
            if (t >= SEEP_AFTER) {
                seeps.add(new Seep(p.blockPosition(), p.getUUID(), now + DRIP));
                under.remove(p.getUUID());
                OozeRig.sound(level, at, "drip", 1.0F, 0.9F);
            }
        }
        under.keySet().retainAll(seen);
        Iterator<Seep> it = seeps.iterator();
        while (it.hasNext()) {
            Seep s = it.next();
            if (!level.isLoaded(s.at())) continue;
            if (now >= s.fillAt()) {
                fillHole(level, s.at(), top);
                it.remove();
                continue;
            }
            long left = s.fillAt() - now;
            level.sendParticles(OozeRig.fx(OozeRig.P_DRIP), s.at().getX() + 0.5, s.at().getY() + 2.4, s.at().getZ() + 0.5,
                    1 + (int) ((DRIP - left) / 10), 0.4, 0.1, 0.4, 0.0);
            if (left % 10 == 0) OozeRig.sound(level, Vec3.atCenterOf(s.at()), "drip", 0.8F, 0.7F + (DRIP - left) / 80.0F);
        }
    }

    private boolean seeping(UUID who) {
        for (Seep s : seeps) if (s.who().equals(who)) return true;
        return false;
    }

    /** The open hole round {@code from}, below the island top and inside the leash, fills with gel. */
    private void fillHole(ServerLevel level, BlockPos from, double top) {
        BlockState gel = OozeRegistry.GEL_FILL.get().defaultBlockState();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>(List.of(from));
        Set<BlockPos> seen = new HashSet<>(List.of(from));
        int filled = 0;
        while (!todo.isEmpty() && filled < FILL_MOST) {
            BlockPos p = todo.poll();
            if (!level.isLoaded(p) || p.getY() >= top || regent.terrain().dug(p)) continue;
            BlockState here = level.getBlockState(p);
            if (!here.isAir() && !here.is(OozeRegistry.GEL_FILM.get())) continue;
            if (!regent.arena().within(Vec3.atCenterOf(p), 0.0)) continue;
            fill.place(level, p, gel, Long.MAX_VALUE); // it stands until the fight ends
            filled++;
            for (Direction d : Direction.values()) {
                BlockPos next = p.relative(d);
                if (seen.add(next)) todo.add(next);
            }
        }
        if (filled > 0) {
            OozeRig.sound(level, Vec3.atCenterOf(from), "gulp", 1.5F, 0.6F);
            level.sendParticles(OozeRig.fx(OozeRig.P_BUBBLE), from.getX() + 0.5, from.getY() + 1.0, from.getZ() + 0.5, 16, 0.5, 0.8, 0.5, 0.02);
        }
    }

    // ---- Hollow's curtain ----

    private void curtain(ServerLevel level) {
        ArenaSeal seal = regent.seal();
        Vec3 c = seal.centre();
        if (c == null) {
            wasSealed = false;
            return;
        }
        double r = seal.radius();
        if (!wasSealed) {
            wasSealed = true;
            OozeRig.sound(level, c, "curtain", 3.0F, 0.6F);
            for (double a = 0; a < Math.PI * 2; a += 2.0 / r) {
                level.sendParticles(OozeRig.fx(OozeRig.P_SPRAY), c.x + Math.cos(a) * r, top(), c.z + Math.sin(a) * r, 3, 0.1, 0.6, 0.1, 0.05);
            }
        }
        if (regent.tickCount % 5 != 0) return;
        for (ServerPlayer p : level.players()) {
            if (!seal.holds(p)) continue;
            double toward = Math.atan2(p.getZ() - c.z, p.getX() - c.x), span = 8.0 / r;
            for (double a = toward - span; a <= toward + span; a += 1.2 / r) {
                double x = c.x + Math.cos(a) * r, z = c.z + Math.sin(a) * r;
                for (int h = 0; h < CURTAIN_HIGH; h++) {
                    level.sendParticles(OozeRig.fx(h == CURTAIN_HIGH - 1 ? OozeRig.P_DRIP : OozeRig.P_MIST), x, top() + h + 0.5, z, 1, 0.1, 0.3, 0.1, 0.0);
                }
            }
        }
    }

    // ---- the fight's end ----

    /** A win, a reset or a discard: the Seep's gel is taken up, the melted blocks' items go back, the cracks go. */
    void end(ServerLevel level) {
        fill.undoAll(level);
        seeps.clear();
        under.clear();
        giveBack(level);
        wasSealed = false;
    }

    // ---- the place event, for every fighting Regent's ground ----

    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof Player by) || by.isCreative() || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos();
        Vec3 at = Vec3.atBottomCenterOf(pos);
        for (OozeRegentEntity e : ArenaIndex.nearby(level, OozeRegentEntity.class, new AABB(pos).inflate(LOOK, 16.0, LOOK),
                r -> r.fighting() && r.ground().holds(at))) {
            e.ground().notePlaced(pos, by, event.getPlacedBlock(), level.getGameTime());
        }
    }

    // ---- saved with the Regent ----

    void save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Map.Entry<BlockPos, Placed> e : placed.entrySet()) list.add(placedTag(e.getValue(), e.getKey()));
        tag.put("Softening", list);
        ListTag back = new ListTag();
        for (Placed p : owed) back.add(placedTag(p, BlockPos.ZERO));
        tag.put("Owed", back);
        fill.save(tag, "Seep");
    }

    void load(CompoundTag tag) {
        placed.clear();
        owed.clear();
        for (Tag t : tag.getList("Softening", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Placed p = readPlaced(c);
            if (p != null) placed.put(BlockPos.of(c.getLong("Pos")), p);
        }
        for (Tag t : tag.getList("Owed", Tag.TAG_COMPOUND)) {
            Placed p = readPlaced((CompoundTag) t);
            if (p != null) owed.add(p);
        }
        fill.load(tag, "Seep");
    }

    private static CompoundTag placedTag(Placed p, BlockPos pos) {
        CompoundTag c = new CompoundTag();
        c.putLong("Pos", pos.asLong());
        c.putUUID("By", p.by());
        c.putString("Item", BuiltInRegistries.ITEM.getKey(p.item()).toString());
        c.putLong("At", p.at());
        return c;
    }

    private static @Nullable Placed readPlaced(CompoundTag c) {
        if (!c.hasUUID("By")) return null;
        ResourceLocation id = ResourceLocation.tryParse(c.getString("Item"));
        Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
        return new Placed(c.getUUID("By"), item, c.getLong("At"));
    }
}
