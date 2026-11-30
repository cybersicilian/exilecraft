package com.cybersicilian.exile_core.inventory;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;

/**
 * The accessory column of the inventory: the back slot first, then the accessory pool, then any other accessory
 * slots the player has. The accessory mod provides it ({@code compat/CuriosAccessories}); without one the column is
 * empty. The server lists the column when the inventory opens and sends it, so both sides build the same slots.
 */
public final class AccessorySlots {
    /** One place in the column: a slot type and index, open (a real slot) or blocked (shown, not usable yet). */
    public record Place(String type, int index, boolean open) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Place> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Place::type, ByteBufCodecs.VAR_INT, Place::index, ByteBufCodecs.BOOL, Place::open,
                Place::new);
        public static final StreamCodec<RegistryFriendlyByteBuf, List<Place>> LIST = CODEC.apply(ByteBufCodecs.list());
    }

    /** What the accessory mod answers. */
    public interface Source {
        /** The column for this player, top to bottom. */
        List<Place> column(Player player);

        /** The slot for an open place, at x, y in the inventory's texture. */
        Slot slot(Player player, Place place, int x, int y);
    }

    private static volatile Source source;

    private AccessorySlots() {}

    public static void provide(Source accessories) { source = accessories; }

    public static List<Place> column(Player player) {
        Source s = source;
        return s == null ? List.of() : s.column(player);
    }

    @Nullable
    public static Slot slot(Player player, Place place, int x, int y) {
        Source s = source;
        return s == null || !place.open() ? null : s.slot(player, place, x, y);
    }
}
