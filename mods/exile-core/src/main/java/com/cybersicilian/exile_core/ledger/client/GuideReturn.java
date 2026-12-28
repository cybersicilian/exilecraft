package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.ledger.Ledger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;

/** Some readers return to their parent, others simply close. Restore only a reader opened here.
 * Drop the reference on unrelated screens, disconnect, death, reload or an unanswered request. */
final class GuideReturn {
    private static GuideReturn pending;
    private final LedgerScreen ledger;
    private final LocalPlayer player;
    private final GuideIndex.Entry entry;
    private final net.minecraft.world.inventory.AbstractContainerMenu previousMenu;
    private int wait = 100;
    private String family;

    private GuideReturn(LedgerScreen ledger, LocalPlayer player, GuideIndex.Entry entry) {
        this.ledger = ledger;
        this.player = player;
        this.entry = entry;
        this.previousMenu = player.containerMenu;
    }

    static void clear() { pending = null; }

    static void open(LedgerCtx c, GuideIndex.Entry entry) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof LedgerScreen ledger) || mc.player == null || pending != null) return;
        boolean menu = entry.reader() == null;
        if (menu && (mc.player.containerMenu != mc.player.inventoryMenu || mc.player.isSpectator() || mc.player.isShiftKeyDown())) {
            mc.player.displayClientMessage(LedgerCtx.tr("guides.inventory"), false);
            return;
        }
        LedgerScreen.lastSpread = LedgerScreen.Spread.GUIDES;
        GuideReturn trip = new GuideReturn(ledger, mc.player, entry);
        pending = trip;
        try {
            if (menu) c.send().accept(Ledger.Action.OPEN_GUIDE, entry.id().toString());
            else entry.reader().read();
            if (pending == trip && mc.screen != null && mc.screen != ledger) trip.family = mc.screen.getClass().getPackageName();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            ExileCore.LOGGER.warn("Could not open guide {}", entry.id(), ex);
            if (mc.screen != ledger) mc.setScreen(ledger);
            trip.failed();
        }
    }

    private void failed() {
        clear();
        player.displayClientMessage(LedgerCtx.tr("guides.failed"), false);
    }

    static void tick(Minecraft mc) {
        if (pending != null) pending.follow(mc);
    }

    private void follow(Minecraft mc) {
        Screen current = mc.screen;
        if (mc.player != player || !player.isAlive() || player.level() != mc.level) {
            clear();
        } else if (family == null) {
            if (current == ledger) {
                if (--wait <= 0) failed();
            } else if (current != null && expected(current)) family = current.getClass().getPackageName();
            else clear();
        } else if (current == null) {
            clear();
            if (player.containerMenu == previousMenu) {
                if (LedgerClient.latest != null) ledger.update(LedgerClient.latest);
                mc.setScreen(ledger);
            }
        } else if (!current.getClass().getPackageName().startsWith(family)) {
            clear();
        }
    }

    private boolean expected(Screen current) {
        String name = current.getClass().getName();
        return switch (entry.id().getNamespace()) {
            case "aether" -> name.endsWith(".LoreBookScreen");
            case "wildernature" -> name.endsWith(".FieldGuideScreen");
            case "voltaic" -> name.endsWith(".ScreenGuidebook");
            default -> name.startsWith("guideme.") || name.startsWith("net.createmod.ponder.")
                    || name.startsWith("vazkii.patchouli.") || name.startsWith("com.klikli_dev.modonomicon.");
        };
    }
}
