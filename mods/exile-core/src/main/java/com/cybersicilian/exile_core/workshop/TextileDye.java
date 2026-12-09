package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.Pos;
import com.mojang.authlib.GameProfile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/**
 * The textile hub's dye road (#2740, docs/progression/DESIGN-CALLS.md § "Textile hub: which vat dyes a pick"): a dyed
 * pick names its colour, one card per colour a vat of the room holds, and the courier carries the good to a vat holding
 * that dye. The vat dyes it through its own use, as a hand holding the good would use it (a courier's hand, a
 * {@link FakePlayer}), so the result is the vat's; the picker is paid by {@link TextileRoom#dyed}, the hand's own hook,
 * which pays the courier's hand nothing. Dyeing is a hand verb with no time: the only time it adds is the carry. Then
 * the courier sets the dyed good on the shelf by the loom.
 *
 * <p>What can be dyed is what a dye on a crafting grid dyes (the vat's own rule: Amendments crafts with its dye as the
 * dye item): the room's rack products, after their drying, and dyeable goods on the shelves (leather armour). A vat's
 * colour is read from its saved dye (Core does not compile against Amendments) and named by the nearest of the sixteen
 * dyes; a mixed colour counts as its nearest.
 */
final class TextileDye {
    /** The carry to the vat (the "dye" chip), the stage after it, and why a dyed job waits. */
    static final String DYE = "dye", DYED = "dyed", NO_VAT = "no_vat";
    /** A dyed pick from the shelf has no drying recipe: its job's recipe is this. */
    static final ResourceLocation SHELF = TextileRoom.DYE;
    private static final GameProfile HAND = new GameProfile(
            UUID.nameUUIDFromBytes("exile_core:textile_courier".getBytes(StandardCharsets.UTF_8)), "[Exile Textile Courier]");

    private TextileDye() {}

    /** A vat of the room and the dye it holds. */
    record Vat(BlockPos at, DyeColor colour) {}

    /** The courier's own hand: what it dyes pays nobody through the hand's hook ({@link TextileRoom#dyed}). */
    static boolean courier(Player p) {
        return p instanceof FakePlayer && HAND.getId().equals(p.getUUID());
    }

    /** The vats of the room holding a dye. */
    static List<Vat> vats(ServerLevel level, BlockPos loom) {
        List<Vat> out = new ArrayList<>();
        for (Map.Entry<Pos, Set<String>> e : TextileRoom.room(level, loom).blocks().entrySet()) {
            if (!e.getValue().contains(TextileRoom.VAT)) continue;
            BlockPos p = new BlockPos(e.getKey().x(), e.getKey().y(), e.getKey().z());
            colour(level, p).ifPresent(c -> out.add(new Vat(p, c)));
        }
        return out;
    }

    /** A vat of the room holding {@code dye} (a dye colour's name). */
    static Optional<Vat> vat(ServerLevel level, BlockPos loom, String dye) {
        return vats(level, loom).stream().filter(v -> v.colour().getSerializedName().equals(dye)).findFirst();
    }

    /** The dye a vat holds, as the nearest of the sixteen; empty when it holds none (or is no vat). */
    static Optional<DyeColor> colour(ServerLevel level, BlockPos at) {
        if (!level.getBlockState(at).is(TextileRoom.VATS)) return Optional.empty();
        BlockEntity be = level.getBlockEntity(at);
        return be == null ? Optional.empty() : rgb(be.saveWithoutMetadata(level.registryAccess())).map(TextileDye::nearest);
    }

    /** The colour of the first {@code fluid} with a {@code minecraft:dyed_color} (Moonlight's saved soft fluid), at any depth. */
    private static Optional<Integer> rgb(CompoundTag tag) {
        if (tag.contains("fluid", Tag.TAG_COMPOUND)) {
            CompoundTag fluid = tag.getCompound("fluid");
            Tag c = fluid.getCompound("components").get("minecraft:dyed_color");
            boolean some = !fluid.contains("count") || fluid.getInt("count") > 0;
            if (some && c instanceof NumericTag n) return Optional.of(n.getAsInt());
            if (some && c instanceof CompoundTag ct && ct.contains("rgb")) return Optional.of(ct.getInt("rgb"));
        }
        for (String k : tag.getAllKeys()) {
            if (tag.get(k) instanceof CompoundTag sub) {
                Optional<Integer> found = rgb(sub);
                if (found.isPresent()) return found;
            }
        }
        return Optional.empty();
    }

    private static DyeColor nearest(int rgb) {
        DyeColor best = DyeColor.WHITE;
        long d = Long.MAX_VALUE;
        for (DyeColor c : DyeColor.values()) {
            int o = c.getTextureDiffuseColor();
            long dr = ((o >> 16) & 255) - ((rgb >> 16) & 255), dg = ((o >> 8) & 255) - ((rgb >> 8) & 255), db = (o & 255) - (rgb & 255);
            long e = dr * dr + dg * dg + db * db;
            if (e < d) {
                d = e;
                best = c;
            }
        }
        return best;
    }

    /** What {@code item} dyed {@code colour} becomes by a dye's crafting rule; empty when the dye does nothing to it. */
    static ItemStack dyed(ServerLevel level, ItemStack item, DyeColor colour) {
        ItemStack one = item.copyWithCount(1);
        CraftingInput in = CraftingInput.of(2, 1, List.of(one, new ItemStack(DyeItem.byColor(colour))));
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, in, level)
                .map(h -> h.value().assemble(in, level.registryAccess()))
                .filter(r -> !r.isEmpty() && !ItemStack.isSameItemSameComponents(r, one))
                .orElse(ItemStack.EMPTY);
    }

    /** {@code plain} and, after them, a dyed card per colour the room's vats hold: each rack product, each dyeable good on a shelf. */
    static List<TextileHub.Pick> picks(ServerLevel level, BlockPos loom, List<TextileHub.Pick> plain, List<TextileHub.Store> stores) {
        List<DyeColor> colours = vats(level, loom).stream().map(Vat::colour).distinct().toList();
        if (colours.isEmpty()) return plain;
        Map<Item, ItemStack> goods = new LinkedHashMap<>();
        Map<Item, Integer> counts = new LinkedHashMap<>();
        for (TextileHub.Store s : stores) {
            for (int i = 0; i < s.items().getSlots(); i++) {
                ItemStack st = s.items().getStackInSlot(i);
                if (st.isEmpty() || !st.is(ItemTags.DYEABLE)) continue;
                goods.putIfAbsent(st.getItem(), st.copyWithCount(1));
                counts.merge(st.getItem(), st.getCount(), Integer::sum);
            }
        }
        List<TextileHub.Pick> out = new ArrayList<>(plain);
        for (DyeColor c : colours) {
            String dye = c.getSerializedName();
            for (TextileHub.Pick p : plain) {
                ItemStack d = dyed(level, p.product(), c);
                if (!d.isEmpty()) out.add(new TextileHub.Pick(card(d, p.can()), p.recipe(), p.can(), dye, ItemStack.EMPTY));
            }
            for (ItemStack g : goods.values()) {
                ItemStack d = dyed(level, g, c);
                int n = counts.get(g.getItem());
                if (!d.isEmpty()) out.add(new TextileHub.Pick(card(d, n), SHELF, n, dye, g));
            }
        }
        return List.copyOf(out);
    }

    private static ItemStack card(ItemStack d, int can) {
        return d.copyWithCount(Math.max(1, Math.min(can, d.getMaxStackSize())));
    }

    /**
     * Starts the dye road's next carry, if it has one: a dyed good from its vat to the shelf by the loom, else a queued
     * shelf good to a vat holding its dye. True when a carry started.
     */
    static boolean plan(ServerLevel level, BlockPos loom, CompoundTag hub, List<TextileHub.Job> jobs, List<TextileHub.Store> stores) {
        HolderLookup.Provider reg = level.registryAccess();
        for (int i = 0; i < jobs.size(); i++) {
            TextileHub.Job j = jobs.get(i);
            if (!DYED.equals(j.stage())) continue;
            BlockPos shelf = TextileHub.shelf(stores, loom);
            jobs.set(i, j.moved(TextileHub.OUT, j.input(), shelf));
            TextileHub.Carry.start(j.id(), TextileHub.OUT, j.input(), j.at(), shelf).write(hub, reg);
            return true;
        }
        for (int i = 0; i < jobs.size(); i++) {
            TextileHub.Job j = jobs.get(i);
            if (!j.shelf() || !TextileHub.QUEUED.equals(j.stage())) continue;
            Optional<Vat> vat = vat(level, loom, j.dye());
            if (vat.isEmpty()) {
                jobs.set(i, j.waiting(NO_VAT));
                continue;
            }
            Optional<Taken> got = take(stores, j.input());
            if (got.isEmpty()) {
                jobs.set(i, j.waiting(TextileHub.MISSING));
                continue;
            }
            jobs.set(i, j.moved(TextileHub.QUEUED, got.get().item(), vat.get().at()));
            TextileHub.Carry.start(j.id(), DYE, got.get().item(), got.get().from(), vat.get().at()).write(hub, reg);
            return true;
        }
        return false;
    }

    private record Taken(ItemStack item, BlockPos from) {}

    /** One of {@code like} off the shelves (the same good, else the same item) and the shelf it came off. */
    private static Optional<Taken> take(List<TextileHub.Store> stores, ItemStack like) {
        for (boolean exact : new boolean[] {true, false}) {
            for (TextileHub.Store s : stores) {
                for (int i = 0; i < s.items().getSlots(); i++) {
                    ItemStack st = s.items().getStackInSlot(i);
                    if (st.isEmpty() || !(exact ? ItemStack.isSameItemSameComponents(st, like) : ItemStack.isSameItem(st, like))) continue;
                    ItemStack got = s.items().extractItem(i, 1, false);
                    if (!got.isEmpty()) return Optional.of(new Taken(got, s.at()));
                }
            }
        }
        return Optional.empty();
    }

    /**
     * The good is set down at the vat: if the vat still holds the job's dye, the vat dyes it through its own use and the
     * picker is paid as a hand is; the job then waits for the carry to the shelf. A vat that changed its dye meanwhile:
     * the good goes on a shelf and the job waits there for a vat of its colour. A vat of the colour that will not dye
     * it: the good goes back on the shelf as it was and the job ends.
     */
    static TextileHub.Job arrive(ServerLevel level, BlockPos loom, List<TextileHub.Store> stores, TextileHub.Job j, TextileHub.Carry c) {
        BlockState before = level.getBlockState(c.to());
        boolean right = colour(level, c.to()).map(col -> col.getSerializedName().equals(j.dye())).orElse(false);
        List<ItemStack> made = right ? use(level, c.to(), c.item()) : List.of();
        if (made.isEmpty()) {
            TextileHub.store(level, stores, loom, c.item().copy());
            if (right) return j.moved(TextileHub.DONE, c.item(), TextileHub.shelf(stores, loom));   // the vat will not dye it: no carrying round
            return new TextileHub.Job(j.id(), SHELF, j.product(), c.item().copyWithCount(1), TextileHub.QUEUED, false, loom, j.picker(), NO_VAT, j.dye());
        }
        ServerPlayer p = j.picker() == null ? null : level.getServer().getPlayerList().getPlayer(j.picker());
        if (p != null) TextileRoom.dyed(p, level, c.to(), before);
        for (int k = 1; k < made.size(); k++) TextileHub.store(level, stores, loom, made.get(k));
        return j.moved(DYED, made.get(0), c.to());
    }

    /**
     * Uses one {@code item} on the vat at {@code vat} as a hand holding it would (the game's own use of an item on a
     * block: the use event, then the vat's own use), and returns what the hand holds after, the dyed good first; empty
     * when the vat did not dye it.
     */
    private static List<ItemStack> use(ServerLevel level, BlockPos vat, ItemStack item) {
        FakePlayer hand = FakePlayerFactory.get(level, HAND);
        Inventory inv = hand.getInventory();
        inv.clearContent();
        hand.setPos(Vec3.atCenterOf(vat.above()));
        ItemStack held = item.copyWithCount(1);
        hand.setItemInHand(InteractionHand.MAIN_HAND, held);
        InteractionResult r = hand.gameMode.useItemOn(hand, level, held, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(vat), Direction.UP, vat, false));
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.removeItemNoUpdate(i);
            if (!s.isEmpty()) out.add(s);
        }
        boolean dyed = r.consumesAction() && !out.isEmpty() && out.stream().noneMatch(s -> ItemStack.isSameItemSameComponents(s, item));
        if (!dyed) return List.of();
        out.sort((a, b) -> Boolean.compare(!a.is(item.getItem()), !b.is(item.getItem())));   // the dyed good first
        return out;
    }

    /** The "dye" chip's icon: the dye of the job's colour. */
    static ItemStack icon(String dye) {
        return new ItemStack(DyeItem.byColor(DyeColor.byName(dye, DyeColor.WHITE)));
    }
}
