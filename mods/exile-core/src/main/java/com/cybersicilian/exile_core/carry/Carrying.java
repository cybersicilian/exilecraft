package com.cybersicilian.exile_core.carry;

import com.cybersicilian.exile.rules.CarryWeight;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Lifting a block and carrying it whole (#298), independent of the mod that does the carrying (Carry On, in
 * {@code compat/CarryOnCompat}). A block's {@link CarryWeight} comes from its {@code exile:carry/light|medium|heavy}
 * tag, else its hardness, raised by the stacks it holds; Construction unlocks each class.
 *
 * <p>While a carry mod handles a right-click (a lift or a set-down) it marks the player {@link #moving}: the break and
 * place events it posts for claim mods are a move, not work, so mining XP, calories, creative drops and machine-build
 * XP skip them.
 */
public final class Carrying {
    private Carrying() {}

    public static final Map<CarryWeight, TagKey<Block>> TAGS = new EnumMap<>(CarryWeight.class);
    static {
        for (CarryWeight w : CarryWeight.values()) {
            TAGS.put(w, TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("exile", "carry/" + w.id())));
        }
    }

    /** The class of the block at {@code pos}: its heaviest carry tag, else its hardness; contents only add weight. */
    public static CarryWeight weigh(Level level, BlockPos pos, BlockState state) {
        return weigh(state, state.getDestroySpeed(level, pos), stacks(level, pos));
    }

    /** Also used to estimate a packed block before placement. */
    public static CarryWeight weigh(BlockState state, float hardness, int stacks) {
        CarryWeight tagged = null;
        for (CarryWeight w : CarryWeight.values()) if (state.is(TAGS.get(w))) tagged = w; // ascending: heaviest wins
        return CarryWeight.of(tagged, hardness, stacks);
    }

    /** Non-empty slots of the block's item handler (or vanilla container); 0 when it holds nothing. */
    static int stacks(Level level, BlockPos pos) {
        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        int n = 0;
        if (items != null) {
            for (int i = 0; i < items.getSlots(); i++) if (!items.getStackInSlot(i).isEmpty()) n++;
        } else if (level.getBlockEntity(pos) instanceof Container c) {
            for (int i = 0; i < c.getContainerSize(); i++) if (!c.getItem(i).isEmpty()) n++;
        }
        return n;
    }

    private static UUID moving;

    /** Marks {@code player}'s current right-click as a carry move (server thread; cleared by {@link #endMove}). */
    public static void beginMove(Player player) { moving = player.getUUID(); }

    public static void endMove() { moving = null; }

    /** Whether {@code player}'s break or place event right now is a carry mod lifting or setting down a block. */
    public static boolean moving(Player player) { return moving != null && moving.equals(player.getUUID()); }
}
