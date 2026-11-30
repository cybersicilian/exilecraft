package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.WireColour;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * What a wire tile shows and how it is shaped: which colours it holds, where each colour's arms run (to another wire
 * or to a block), and its facade. Immutable, so the client's model and the shape cache can key on it.
 *
 * <p>{@code links} packs 12 bits per colour (colour ordinal times 12): the low six are the sides wired to another tile
 * of that colour, the high six the sides wired to a block ({@link Direction#get3DDataValue} order).
 */
public record WireLook(int colours, long links, @Nullable BlockState facade, @Nullable FacadeKind kind) {
    public static final WireLook EMPTY = new WireLook(0, 0, null, null);

    public boolean has(WireColour c) { return (colours & (1 << c.ordinal())) != 0; }

    public boolean toWire(WireColour c, Direction d) { return bit(c, d.get3DDataValue()); }

    public boolean toBlock(WireColour c, Direction d) { return bit(c, 6 + d.get3DDataValue()); }

    public boolean linked(WireColour c, Direction d) { return toWire(c, d) || toBlock(c, d); }

    private boolean bit(WireColour c, int i) { return (links >>> (c.ordinal() * 12 + i) & 1L) != 0; }

    /** The key shapes are cached by: colours and links (the facade only swaps in a full cube). */
    public long shapeKey() { return links << 4 | colours; }

    public boolean hasFacade() { return facade != null && kind != null; }

    /**
     * Whether the wires are drawn. {@code revealed}: the viewer holds a wrench or wears goggles, which hides the facade
     * and shows the wires. Otherwise a plain facade shows them only through a paint that doesn't hide what's inside.
     */
    public boolean showsWires(boolean revealed) {
        if (!hasFacade() || revealed) return true;
        return !kind.hidesWires && !facade.canOcclude();
    }

    /** Whether the painted facade is drawn. */
    public boolean showsFacade(boolean revealed) { return hasFacade() && !revealed; }

    static long pack(WireColour c, int wireMask, int blockMask) {
        return ((long) (wireMask & 63) | (long) (blockMask & 63) << 6) << (c.ordinal() * 12);
    }
}
