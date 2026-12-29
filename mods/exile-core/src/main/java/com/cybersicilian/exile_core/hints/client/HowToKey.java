package com.cybersicilian.exile_core.hints.client;

import com.cybersicilian.exile_core.hints.HowTo;
import com.cybersicilian.exile_core.process.Process;
import com.cybersicilian.exile_core.process.client.Processes;
import com.mojang.blaze3d.platform.InputConstants;
import javax.annotation.Nullable;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Tap H to dismiss the focused card locally, or to stand how-to cards again ({@link HowTo}): the looked-at block's, or else the last card you
 * were shown. Hold it while looking at a block to watch its process's scene (#2544, docs/diegetic-tells.md layer 5),
 * when one is there ({@link Watch}, given by compat/ponder). H because it was free in every situation and reads as
 * "how to" (docs/feedback.md, "How a process is taught"). The focused card names the key at its foot, so it can be found.
 * Sneaking, a tap turns the hint journal to its next view and a hold clears it ({@link HintJournal}).
 * A tap acts when the key comes up, so a hold is never also a tap.
 */
public final class HowToKey {
    static final KeyMapping KEY = new KeyMapping("key.exile_core.how_to", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.exile_core");
    /** Ticks the key is held before it opens a scene instead of standing the cards. */
    static final int HOLD_TICKS = 8;

    /** The scenes behind hold H; none until a scene source is there. */
    public interface Watch {
        /** Whether {@code process} has a scene to watch. */
        boolean has(String process);

        /** Opens the scene for {@code process}, or else for the block itself; false when there is none. */
        boolean open(@Nullable String process, BlockState at);

        /** Whether an item has scenes of its own (a station, a frame's block, a room's furniture). */
        boolean hasItem(net.minecraft.world.item.ItemStack stack);

        /** Opens every scene an item has; false when it has none. */
        boolean openItem(net.minecraft.world.item.ItemStack stack);

        /** The scene titled {@code title} (a frame, as the Works page names a machine), or null. */
        @Nullable String titled(String title);
    }

    @Nullable private static Watch watch;
    private static int held;
    private static boolean opened;
    @Nullable private static HintCards.Card pressed;

    private HowToKey() {}

    public static void watchWith(Watch scenes) { watch = scenes; }

    /** Whether a card for {@code process} can say "hold to watch". */
    static boolean canWatch(@Nullable Process process) {
        return process != null && watch != null && watch.has(process.id());
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(KEY));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick(Minecraft.getInstance()));
    }

    private static void tick(Minecraft mc) {
        boolean clicked = false;
        while (KEY.consumeClick()) clicked = true;  // a short tap may start and end between ticks
        if (mc.player == null || mc.screen != null) {
            held = 0;
            opened = false;
            pressed = null;
            return;
        }
        boolean down = KEY.isDown();
        if (held == 0 && (clicked || down)) pressed = HintCards.focused();
        if (down) {
            if (++held == HOLD_TICKS) opened = mc.player.isShiftKeyDown() ? HintJournal.clearAll() : watchLooked(mc);
            return;
        }
        if ((held > 0 || clicked) && !opened) {
            if (mc.player.isShiftKeyDown()) HintJournal.turn();   // sneaking, it turns the hint journal
            else if (pressed == null) PacketDistributor.sendToServer(new HowTo());
            else if (held < HOLD_TICKS) HintCards.dismiss(pressed);
        }
        held = 0;
        opened = false;
        pressed = null;
    }

    /** The looked-at block's scene; else the scene of the newest card still standing (#2631). */
    private static boolean watchLooked(Minecraft mc) {
        if (watch == null || mc.level == null) return false;
        if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockState state = mc.level.getBlockState(hit.getBlockPos());
            if (watch.open(Processes.forBlock(state).map(Process::id).orElse(null), state)) return true;
        }
        Process card = HintCards.standing();
        return card != null && openScene(card.id());
    }

    /** Whether {@code process} has a scene to watch (the Ledger's Processes page marks them). */
    public static boolean hasScene(String process) { return watch != null && watch.has(process); }

    /** Whether {@code stack} has scenes to watch (the Ledger's recipe pages mark the stations that do). */
    public static boolean hasItemScene(net.minecraft.world.item.ItemStack stack) { return watch != null && !stack.isEmpty() && watch.hasItem(stack); }

    /** Opens {@code stack}'s scenes; false when it has none. */
    public static boolean openItemScene(net.minecraft.world.item.ItemStack stack) { return hasItemScene(stack) && watch.openItem(stack); }

    /** The id of the scene titled {@code title}, or null (the Works page finds a machine's frame by its name). */
    @Nullable
    public static String sceneTitled(String title) { return watch == null ? null : watch.titled(title); }

    /** Opens {@code process}'s scene; false when it has none. */
    public static boolean openScene(String process) {
        return watch != null && watch.has(process) && watch.open(process, Blocks.AIR.defaultBlockState());
    }
}
