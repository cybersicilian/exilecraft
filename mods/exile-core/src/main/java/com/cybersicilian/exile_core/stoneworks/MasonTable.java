package com.cybersicilian.exile_core.stoneworks;

import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.work.Stone;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Tells;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.event.NicheMakes;
import com.cybersicilian.exile_core.stoneworks.StoneDressing.Face;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Workables;
import com.cybersicilian.exile_core.work.Swing;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.world.TableSides;
import com.cybersicilian.exile_core.worktop.Worktop;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The stone ladder's hand rung (docs/progression/processing-ladders.md § Stone, #2335, #2490 M17): the chisel on the
 * mason table. There is no banker block: the pack's mason table ({@link TableSides#STONE}'s tag) keeps its top as
 * Chipped's carving surface and its sides as the cutting menu, and takes the chisel on top as well.
 * <ul>
 *   <li>A stone block used on the top is laid there (one at a time), set to the first {@link Face} it dresses to.</li>
 *   <li>A chisel ({@link #CHISELS}) on the top is a stroke. After {@link Stone#MASON_TABLE}'s strokes the block is
 *   dressed into that face, the chisel wears by one, and the work trains Masonry. Rubble (cobblestone) is dressed
 *   too, by the yard's map ({@link StoneDressing#rough}): the one thing the cutting menu can't do.</li>
 *   <li>Sneaking with the chisel turns the face to the next one the block dresses to (ashlar, brick, carved); the
 *   strokes start over. An empty hand lifts the block back off.</li>
 * </ul>
 * Anything else on the top is Chipped's, as before. No block entity: the block is a {@link Worktop} item, its face
 * is in the item's custom data, and its stroke count is the worktop's work counter. A townsperson dresses through
 * {@link #WORK}, to the block's first face.
 */
public final class MasonTable {
    /** The chisels: {@code #exile_core:tools/chisels} (the Tinkers chisel joins it, #2333). */
    public static final TagKey<Item> CHISELS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "tools/chisels"));
    static final String STONE = "stone";
    /** The face the laid block is dressed to, in its custom data. */
    private static final String FACE = "exile_core.mason_face";
    /** Calories a dressed block costs a player: as a sawn log. */
    static final double CALORIES = 3;
    private static final Vector3f ON_TOP = new Vector3f(0, 0.25f, 0);

    private MasonTable() {}

    /** Registers the top's use and the townsfolk's station (ExileCore, once). */
    public static void init() {
        NeoForge.EVENT_BUS.addListener(MasonTable::onUse);
        Workables.register(TableSides.STONE.tables(), WORK);
        Tells.source(TableSides.STONE.tables(), MasonTable::tellAt);
    }

    /**
     * Read at rest while a player looks (#2681): with a block laid, the dressing dial and what it becomes, as each
     * stroke's glance shows; the next step (chisel it, or lay a block) comes from the table's station.
     */
    static @Nullable Tell tellAt(ServerLevel level, BlockPos pos) {
        ItemStack made = product(level, pos);
        if (made.isEmpty()) return null;
        int done = Worktop.worked(level, pos, STONE);
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.PROGRESS, Stone.MASON_TABLE.progress(done), made));
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHitVec().getDirection() != Direction.UP || !TableSides.STONE.hosts(e.getLevel().getBlockState(e.getPos()))) return;
        ItemStack held = e.getItemStack();
        boolean chisel = held.is(CHISELS);
        boolean block = !chisel && !e.getEntity().isShiftKeyDown() && held.getItem() instanceof BlockItem;
        if (!(e.getLevel() instanceof ServerLevel level)) {
            // Client: claim the chisel, and any block the stonecutter cuts at all (the recipes are synced, the yard's
            // rubble map may not be, #2681), so a laid block never shows as a ghost placed block. A stone block the
            // server then won't lay is placed by the server and arrives a moment later. An empty hand is the
            // server's to judge: the worktop is server-side.
            if (chisel || block && StoneDressing.hasCuts(e.getLevel(), held)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
            }
            return;
        }
        boolean stone = block && StoneDressing.face(level, held, null) != null;   // a block it can't dress places as a block
        boolean laid = !Worktop.get(level, e.getPos(), STONE).isEmpty();
        if (!chisel && !stone && !(held.isEmpty() && laid)) return;   // Chipped's carving surface, as before
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        BlockPos pos = e.getPos();
        Worker who = Worker.of(sp);
        if (stone) {
            if (!lay(level, pos, held, who)) Cue.no(sp, pos, Why.FULL);
        } else if (chisel && sp.isShiftKeyDown()) {
            if (!turn(level, pos)) Cue.want(sp, pos, new ItemStack(Items.COBBLESTONE));
        } else if (chisel) {
            if (!chisel(level, pos, held, who)) Cue.want(sp, pos, new ItemStack(Items.COBBLESTONE));
        } else {
            ItemStack back = plain(Worktop.take(level, pos, STONE, sp));
            who.receive(back);
            Cue.took(level, pos);
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Lays one block from {@code held} on the top; false when one is there already or it dresses to nothing. */
    static boolean lay(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
        if (!Worktop.get(level, pos, STONE).isEmpty()) return false;
        Face face = StoneDressing.face(level, held, null);
        if (face == null) return false;
        ItemStack one = withFace(held.copyWithCount(1), face);
        if (who.spends()) held.shrink(1);
        Worktop.place(level, pos, STONE, one, ON_TOP, Worktop.flat(), 0.5f);
        level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.8f, 0.9f);
        return true;
    }

    /** Turns the laid block to its next face; the strokes start over. False when nothing is laid. */
    static boolean turn(ServerLevel level, BlockPos pos) {
        ItemStack laid = Worktop.get(level, pos, STONE);
        if (laid.isEmpty()) return false;
        Face next = StoneDressing.face(level, laid, face(laid));
        if (next == null) return false;
        Worktop.place(level, pos, STONE, withFace(plain(laid), next), ON_TOP, Worktop.flat(), 0.5f);
        level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.5f, 1.4f);
        return true;
    }

    /** What the laid block becomes, or empty when nothing is laid. */
    static ItemStack product(ServerLevel level, BlockPos pos) {
        ItemStack laid = Worktop.get(level, pos, STONE);
        Face face = face(laid);
        return laid.isEmpty() || face == null ? ItemStack.EMPTY : StoneDressing.cut(level, StoneDressing.rough(plain(laid)), face.word);
    }

    /** One stroke of {@code chisel}; false when there is no block on the top. */
    static boolean chisel(ServerLevel level, BlockPos pos, ItemStack chisel, Worker who) {
        ItemStack laid = Worktop.get(level, pos, STONE);
        ItemStack made = product(level, pos);
        if (made.isEmpty()) return false;
        int done = Math.min(Stone.MASON_TABLE.strokes(), Worktop.work(level, pos, STONE,
                Swing.stroke(who, pos, WORK.strokeTicks(), null, WorkBeat.TAP, "masonry")));
        level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.8f, 0.8f + 0.4f * done / Stone.MASON_TABLE.strokes());
        if (laid.getItem() instanceof BlockItem block) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, block.getBlock().defaultBlockState()),
                    pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5, 6, 0.15, 0.05, 0.15, 0.05);
        }
        if (done < Stone.MASON_TABLE.strokes()) {
            who.cue(p -> Cue.glance(p, pos, Cue.Gauge.PROGRESS, Stone.MASON_TABLE.progress(done), made));
            return true;
        }
        Optional<ServerPlayer> player = who.asPlayer();
        if (player.isPresent() && who.spends() && !ExileXp.of(player.get()).calories().trySpend(CALORIES)) {
            Cue.spent(player.get());
            return true;   // the last stroke waits for a meal; the count stays where it is
        }
        Worktop.take(level, pos, STONE);
        who.use(chisel);
        Cue.made(level, pos, List.of(made));
        Cue.done(level, pos);
        if (player.isPresent()) {
            Block.popResource(level, pos.above(), made.copy());
            NicheActs.credit(player.get(), NicheMakes.MASONRY, BuiltInRegistries.ITEM.getKey(made.getItem()), made.getCount());
        } else {
            who.receive(made.copy());
        }
        return true;
    }

    private static @Nullable Face face(ItemStack laid) {
        CustomData data = laid.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        int i = data.copyTag().getInt(FACE) - 1;   // stored one up, so a missing tag reads as none
        return i >= 0 && i < Face.values().length ? Face.values()[i] : null;
    }

    private static ItemStack withFace(ItemStack stone, Face face) {
        CustomData.update(DataComponents.CUSTOM_DATA, stone, tag -> tag.putInt(FACE, face.ordinal() + 1));
        return stone;
    }

    /** The block as the player laid it, without the face mark. */
    private static ItemStack plain(ItemStack laid) {
        if (laid.isEmpty()) return laid;
        CustomData data = laid.get(DataComponents.CUSTOM_DATA);
        if (data == null) return laid;
        CompoundTag tag = data.copyTag();
        tag.remove(FACE);
        if (tag.isEmpty()) laid.remove(DataComponents.CUSTOM_DATA);
        else laid.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return laid;
    }

    /** The table's verbs for a worker: a block on, chisel strokes; the dressed block goes straight to the worker. */
    public static final Workable WORK = new Workable() {
        @Override
        public Step next(ServerLevel level, BlockPos pos) {
            if (Worktop.get(level, pos, STONE).isEmpty()) {
                return Step.Load.batchOf("stone", s -> s.getItem() instanceof BlockItem && StoneDressing.face(level, s, null) != null,
                        Step.Load.ARMLOAD, new ItemStack(Items.COBBLESTONE));   // an armload a haul (#2818)
            }
            return new Step.Stroke(s -> s.is(CHISELS), List.of());
        }

        @Override
        public boolean offer(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
            return lay(level, pos, held, who);
        }

        @Override
        public boolean stroke(ServerLevel level, BlockPos pos, ItemStack tool, Worker who) {
            return tool.is(CHISELS) && chisel(level, pos, tool, who);
        }

        @Override
        public ItemStack take(ServerLevel level, BlockPos pos, Worker who) {
            return ItemStack.EMPTY;
        }

        @Override
        public int strokeTicks() {
            return 15;
        }
    };
}
