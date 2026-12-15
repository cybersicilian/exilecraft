package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import com.cybersicilian.exile_core.cyber.StoreLedger;
import com.mojang.math.Transformation;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

/**
 * A store's goods as tiny blocks on its owner's floor in Cyberspace (#2375). The floor is nine cells by seven, two
 * blocks apart, north of the owner's anchor; a kind takes the next cell, and its stacks stand in it as tiny blocks,
 * a quarter of a block each, filling a layer of sixteen before the next: one tiny block a stack. The blocks are item
 * displays, so nothing can be taken from the floor by hand: goods move through the network.
 *
 * <p>{@link #draw} sets the floor to what the store holds, moving only the tiny blocks that differ. Each display
 * carries the owner's tag and its place ({@code cell_block}), which is how it is found again.
 */
public final class CyberFloor {
    private CyberFloor() {}

    static final int COLUMNS = 9, ROWS = 7, PITCH = 2;
    private static final float SCALE = 0.25F;
    private static final String MARK = "exile_cyber_store";

    /** The lower north-west corner of a cell: cells run east, then south, from the floor's corner. */
    static BlockPos cell(BlockPos anchor, int index) {
        int column = index % COLUMNS;
        int row = index / COLUMNS;
        return anchor.offset((column - COLUMNS / 2) * PITCH, 0, -3 - (ROWS - 1 - row) * PITCH);
    }

    private static String owned(UUID owner) {
        return "exile_cyber_owner_" + owner;
    }

    private static String place(int cell, int block) {
        return "exile_cyber_at_" + cell + "_" + block;
    }

    /** Everything on the floor, with room to spare, three blocks high. */
    private static AABB bounds(BlockPos anchor) {
        return new AABB(cell(anchor, 0)).minmax(new AABB(cell(anchor, COLUMNS * ROWS - 1))).inflate(2, 3, 2);
    }

    /** Sets the owner's floor to their goods. Returns how many displays were added or taken away. */
    public static int draw(ServerLevel level, UUID owner, BlockPos anchor, StoreLedger<AEKey> goods) {
        Map<String, ItemStack> want = new HashMap<>();
        Map<String, double[]> where = new HashMap<>();
        int cell = 0;
        for (AEKey kind : goods.held().keySet()) {
            if (cell >= COLUMNS * ROWS) break;
            if (kind instanceof AEItemKey item) {
                BlockPos corner = cell(anchor, cell);
                int blocks = goods.blocks(kind);
                for (int b = 0; b < blocks; b++) {
                    String at = place(cell, b);
                    want.put(at, item.toStack());
                    where.put(at, new double[] {
                            corner.getX() + (b % 4) * SCALE + SCALE / 2,
                            corner.getY() + (b / 16) * SCALE + SCALE / 2,
                            corner.getZ() + ((b / 4) % 4) * SCALE + SCALE / 2});
                }
            }
            cell++;
        }
        int changed = 0;
        Set<String> standing = new HashSet<>();
        String mine = owned(owner);
        for (Display.ItemDisplay d : level.getEntitiesOfClass(Display.ItemDisplay.class, bounds(anchor),
                e -> e.getTags().contains(MARK) && e.getTags().contains(mine))) {
            String at = d.getTags().stream().filter(t -> t.startsWith("exile_cyber_at_")).findFirst().orElse("");
            ItemStack wanted = want.get(at);
            if (wanted == null || !ItemStack.isSameItemSameComponents(wanted, d.getSlot(0).get()) || !standing.add(at)) {
                d.discard();
                changed++;
            }
        }
        for (Map.Entry<String, ItemStack> e : want.entrySet()) {
            if (standing.contains(e.getKey())) continue;
            double[] at = where.get(e.getKey());
            if (spawn(level, at[0], at[1], at[2], e.getValue(), mine, e.getKey())) changed++;
        }
        return changed;
    }

    private static boolean spawn(ServerLevel level, double x, double y, double z, ItemStack stack, String owner, String place) {
        Display.ItemDisplay display = EntityType.ITEM_DISPLAY.create(level);
        if (display == null) return false;
        display.moveTo(x, y, z, 0F, 0F);
        // The display's setters are private: its own save format is the public way in (as Worktop does).
        CompoundTag nbt = display.saveWithoutId(new CompoundTag());
        nbt.putString("item_display", "none");
        Transformation.EXTENDED_CODEC.encodeStart(NbtOps.INSTANCE, new Transformation(null, null, new Vector3f(SCALE), null))
                .ifSuccess(t -> nbt.put("transformation", t));
        display.load(nbt);
        display.getSlot(0).set(stack.copyWithCount(1));
        display.addTag(MARK);
        display.addTag(owner);
        display.addTag(place);
        return level.addFreshEntity(display);
    }
}
