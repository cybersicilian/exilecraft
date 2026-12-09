package com.cybersicilian.exile_core.compat;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Items another mod presses its own way under Create's mechanical press (#303), where no pressing recipe can say what
 * happens: the press of an item whose data decides the result (a forging blank, which only presses once its owner
 * forged that part by hand). A {@link Handler} claims a stack or passes it on; a claimed stack is pressed whole into
 * the handler's results, or refused (left alone: not pressed into anything by Create's own recipes either).
 *
 * <p>Asked from the press's tries in the world and on a belt or depot ({@code mixin.compat.create.PressWorkMixin});
 * a basin under the press is Create's alone. Server thread only.
 */
public final class PressWork {
    /** What a handler does with a stack it claims: pressed into {@code made}, or refused. */
    public record Outcome(boolean pressed, List<ItemStack> made) {
        public static final Outcome REFUSED = new Outcome(false, List.of());

        public static Outcome pressed(List<ItemStack> made) {
            return new Outcome(true, List.copyOf(made));
        }
    }

    /** One mod's pressing. */
    @FunctionalInterface
    public interface Handler {
        /**
         * {@code in} under the press at {@code press}, owned by {@code owner} (the character who placed it; null for
         * nobody). Null when the handler does not claim the stack. With {@code simulate}, only whether it would press:
         * no side effects, and {@code made} may be empty. Never changes {@code in}.
         */
        @Nullable Outcome press(ServerLevel level, BlockPos press, @Nullable UUID owner, ItemStack in, boolean simulate);
    }

    private static final List<Handler> HANDLERS = new CopyOnWriteArrayList<>();

    private PressWork() {}

    /** Adds a handler; the first to claim a stack decides it. Call during mod construction. */
    public static void register(Handler handler) {
        HANDLERS.add(handler);
    }

    /** What the handlers make of {@code in} under {@code press}; null when none claims it (Create presses it as usual). */
    @Nullable
    public static Outcome outcome(BlockEntity press, ItemStack in, boolean simulate) {
        if (HANDLERS.isEmpty() || in.isEmpty() || !(press.getLevel() instanceof ServerLevel level)) return null;
        UUID owner = press.hasData(CompatAttachments.MACHINE_OWNER) ? press.getData(CompatAttachments.MACHINE_OWNER) : null;
        for (Handler h : HANDLERS) {
            Outcome o = h.press(level, press.getBlockPos(), owner, in, simulate);
            if (o != null) return o;
        }
        return null;
    }
}
