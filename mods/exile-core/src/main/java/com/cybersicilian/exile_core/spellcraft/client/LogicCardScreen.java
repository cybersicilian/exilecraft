package com.cybersicilian.exile_core.spellcraft.client;

import com.cybersicilian.exile.rules.spellcraft.Check;
import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import com.cybersicilian.exile.rules.spellcraft.LogicCard.Kind;
import com.cybersicilian.exile_core.spellcraft.deck.DeckItems;
import com.cybersicilian.exile_core.spellcraft.deck.LogicChoice;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Pick a test in one click. Mode changes preview the result locally until a test is chosen. */
final class LogicCardScreen extends Screen {
    private final int slot, size;
    private final LogicCard before;
    private LogicCard draft;
    private final List<Choice> tests = new ArrayList<>();
    private int left, top, pitch, column, wide, high;

    static void open(InteractionHand hand) {
        var game = Minecraft.getInstance();
        var player = game.player;
        if (player == null || game.screen != null) return;
        var stack = player.getItemInHand(hand);
        var value = stack.get(DeckItems.LOGIC.get());
        if (value != null) game.setScreen(new LogicCardScreen(LogicChoice.heldSlot(player, hand), stack.getCount(), value));
    }

    private LogicCardScreen(int slot, int size, LogicCard card) {
        super(label("title"));
        this.slot = slot;
        this.size = size;
        this.before = this.draft = card;
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("spellcraft.exile_core.picker." + key, args);
    }

    private static String id(Enum<?> key) { return key.name().toLowerCase(Locale.ROOT); }

    private static Component test(Check c, String suffix) {
        return Component.translatable("spellcraft.exile_core.check." + id(c) + suffix);
    }

    private Component detail(Check check) {
        return test(check, draft.inverted() ? ".inverted" : ".desc");
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override protected void init() {
        tests.clear();
        column = Math.min(126, (width - 26) / 3);
        wide = 3 * column + 18;
        pitch = Math.clamp((height - 104) / 8, 17, 22);
        high = 8 * pitch + 92;
        left = (width - wide) / 2;
        top = (height - high) / 2;
        int x = left + 10;
        int right = left + wide - 10;
        int split = right - 112;
        if (draft.kind().family() == Kind.BRANCH) {
            int w = Math.min(68, (split - x - 9) / 2);
            for (Kind kind : List.of(Kind.BRANCH, Kind.WHEN)) {
                setting(x, w, label(id(kind)), () -> draft.kind() == kind,
                        () -> preview(new LogicCard(kind, draft.check(), draft.inverted(), 1)));
                x += w + 2;
            }
        } else if (draft.kind() == Kind.REPEAT) {
            x += 53;
            for (int n = 2; n <= LogicCard.MAX_REPEAT; n++) {
                int count = n;
                setting(x, 23, label("count", count), () -> draft.count() == count,
                        () -> preview(new LogicCard(Kind.REPEAT, draft.check(), draft.inverted(), count)));
                x += 24;
            }
        }
        setting(split, 34, label("is"), () -> !draft.inverted(), () -> invert(false));
        setting(split + 36, 50, label("not"), () -> draft.inverted(), () -> invert(true));
        setting(right - 18, 18, Component.translatable("gui.cancel"), () -> false, this::onClose).close = true;
        for (Check.Group group : Check.Group.values()) {
            int y = top + 54;
            for (Check c : Check.values()) {
                if (c.group() != group) continue;
                Choice choice = addRenderableWidget(new Choice(left + 10 + column * group.ordinal(), y, column - 2,
                        pitch - 1, test(c, ""), () -> draft.check() == c, () -> write(c)));
                choice.check = c;
                tests.add(choice);
                y += pitch;
            }
        }
        preview(draft);
    }

    private void invert(boolean inverted) {
        preview(new LogicCard(draft.kind(), draft.check(), inverted, draft.count()));
    }

    private Choice setting(int x, int width, Component text, BooleanSupplier active, Runnable choose) {
        return addRenderableWidget(new Choice(x, top + 9, width, 18, text, active, choose));
    }

    private void preview(LogicCard value) {
        draft = value;
        for (Choice row : tests) row.icon = DeckItems.logicCard(draft.withCheck(row.check));
    }

    private void write(Check check) {
        LogicCard after = draft.withCheck(check);
        if (!before.equals(after)) PacketDistributor.sendToServer(new LogicChoice(slot, size, before, after));
        onClose();
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        footer(g);
    }

    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        DuskArt.panel(g, left, top, wide, high, 252);
        if (draft.kind().family() != Kind.BRANCH)
            g.drawString(font, label(id(draft.kind())), left + 13, top + 14, Dusk.GILT_HI, false);
        g.drawString(font, label(id(draft.kind()) + ".desc"), left + 12, top + 31, Dusk.TEXT, false);
        for (Check.Group group : Check.Group.values())
            g.drawString(font, label(id(group)), left + 14 + column * group.ordinal(), top + 44, Dusk.HEADING, false);
    }

    private void footer(GuiGraphics g) {
        Choice focus = null;
        boolean keyboard = Minecraft.getInstance().getLastInputType().isKeyboard();
        for (Choice row : tests) {
            if (keyboard ? row.isFocused() : row.isHovered()) { focus = row; break; }
            if (row.check == draft.check()) focus = row;
        }
        if (focus == null) return;
        int y = top + high - 34;
        DuskArt.rule(g, left + 11, y, wide - 22);
        g.drawString(font, focus.icon.getHoverName(), left + 12, y + 6, Dusk.GILT_HI, false);
        Component help = label("choose", size);
        int width = font.width(help);
        if (font.width(focus.icon.getHoverName()) + width + 32 < wide)
            g.drawString(font, help, left + wide - 12 - width, y + 6, Dusk.TEXT, false);
        g.drawString(font, detail(focus.check), left + 12, y + 18, Dusk.TEXT, false);
    }

    private final class Choice extends AbstractButton {
        private final BooleanSupplier selected;
        private final Runnable choose;
        private ItemStack icon = ItemStack.EMPTY;
        private Check check;
        private boolean close;

        Choice(int x, int y, int w, int h, Component name, BooleanSupplier selected, Runnable choose) {
            super(x, y, w, h, name);
            this.selected = selected;
            this.choose = choose;
        }

        @Override public void onPress() { choose.run(); }

        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean hot = Minecraft.getInstance().getLastInputType().isKeyboard() ? isFocused() : isHovered();
            boolean active = selected.getAsBoolean();
            int panel = hot ? Dusk.BUTTON_LIT : active ? Dusk.SLOT_HI : check != null ? Dusk.SLOT : Dusk.BUTTON;
            g.fill(x, y, x + w, y + h, DuskArt.opaque(panel));
            if (active || hot) DuskArt.box(g, x, y, w, h, DuskArt.opaque(hot ? Dusk.GILT_HI : Dusk.LINE));
            if (active && check != null) DuskArt.diamond(g, x + w - 6, y + h / 2, 2, DuskArt.opaque(Dusk.GILT_HI));
            if (active && check == null) g.fill(x + 3, y + h - 3, x + w - 3, y + h - 1, DuskArt.opaque(Dusk.GILT_HI));
            var text = close ? Component.literal("×") : getMessage();
            int tx = check == null ? x + (w - font.width(text)) / 2 : x + 21;
            if (check != null) g.renderItem(icon, x + 2, y + (h - 16) / 2);
            g.drawString(font, text, tx, y + (h - 8) / 2, active || hot ? Dusk.GILT_HI : Dusk.TEXT, false);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }

        @Override protected net.minecraft.network.chat.MutableComponent createNarrationMessage() {
            var spoken = super.createNarrationMessage();
            if (selected.getAsBoolean()) spoken.append(". ").append(label("selected"));
            if (check != null) spoken.append(". ").append(icon.getHoverName()).append(". ").append(detail(check));
            return spoken;
        }
    }
}
