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
 * of that colour, the high six the sides wired to a block ({@link Direction#get3DDataValue} order). {@code sockets}
 * packs 2 bits per colour and side (index colour times 6 plus side): the {@link WireMode} of each side wired to a block,
 * zero ({@link WireMode#BOTH}) elsewhere, so the socket plate shows its mode at rest (#1301).
 */
public record WireLook(int colours, long links, long sockets, @Nullable BlockState facade, @Nullable FacadeKind kind) {
    public static final WireLook EMPTY = new WireLook(0, 0, 0, null, null);

    public boolean has(WireColour c) { return (colours & (1 << c.ordinal())) != 0; }

    public boolean toWire(WireColour c, Direction d) { return bit(c, d.get3DDataValue()); }

    public boolean toBlock(WireColour c, Direction d) { return bit(c, 6 + d.get3DDataValue()); }

    public boolean linked(WireColour c, Direction d) { return toWire(c, d) || toBlock(c, d); }

    /** The mode of the socket where colour {@code c} meets a block on side {@code d} ({@link WireMode#BOTH} if none). */
    public WireMode socket(WireColour c, Direction d) {
        return WireMode.of((int) (sockets >>> 2 * (c.ordinal() * 6 + d.get3DDataValue()) & 3L));
    }

    private boolean bit(WireColour c, int i) { return (links >>> (c.ordinal() * 12 + i) & 1L) != 0; }

    /** The key shapes and baked strands are cached by: the look without its facade (which only swaps in a full cube). */
    public WireLook strands() { return facade == null && kind == null ? this : new WireLook(colours, links, sockets, null, null); }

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

    /** Packs {@code modes} (a byte per colour and side, as the block entity keeps them) for the sides {@code links} wires to a block. */
    static long sockets(long links, byte[] modes) {
        long out = 0;
        for (int i = 0; i < 24; i++) {
            if ((links >>> (i / 6 * 12 + 6 + i % 6) & 1L) != 0) out |= (long) (modes[i] & 3) << 2 * i;
        }
        return out;
    }

    static long pack(WireColour c, int wireMask, int blockMask) {
        return ((long) (wireMask & 63) | (long) (blockMask & 63) << 6) << (c.ordinal() * 12);
    }
}
