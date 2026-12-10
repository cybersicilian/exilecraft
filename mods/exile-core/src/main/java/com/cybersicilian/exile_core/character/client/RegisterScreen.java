package com.cybersicilian.exile_core.character.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_SHADE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile_core.character.CharacterNet;
import com.cybersicilian.exile_core.character.CharacterNet.SleeperLine;
import com.cybersicilian.exile_core.client.perf.CoversWorld;
import com.cybersicilian.exile_core.geo.GeoText;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Wake Hall's register (docs/characters.md): the account's sleepers as a table (name, species, background, level,
 * where they lie, when last awake), each row with Wake and Retire, and a New sleeper button while a pod is free.
 * Retiring asks twice: the second click within the row deletes that character for good.
 */
final class RegisterScreen extends Screen implements CoversWorld {
    private static final int ROW = 22;
    private static final String[] HEADS = {"name", "species", "background", "level", "where", "last"};
    private static final float[] COLS = {0f, 0.22f, 0.36f, 0.52f, 0.60f, 0.80f};

    private final CharacterNet.RegisterView view;
    private final Set<UUID> confirming = new HashSet<>();

    RegisterScreen(CharacterNet.RegisterView view) {
        super(Component.translatable("exile_core.sleepers.title"));
        this.view = view;
    }

    private int tableW() { return width - 40 - 150; }

    @Override
    protected void init() {
        int y = 56;
        Component refusal = view.refusal().isEmpty() ? null
                : Component.translatable("exile_core.sleepers.refused." + view.refusal());
        for (SleeperLine s : view.sleepers()) {
            int bx = 20 + tableW() + 6;
            if (!s.id().equals(view.awake())) {
                Button wake = Button.builder(Component.translatable("exile_core.sleepers.wake"), b -> act(s.id(), false))
                        .bounds(bx, y, 68, 18).build();
                wake.active = refusal == null && s.created();
                if (refusal != null) wake.setTooltip(Tooltip.create(refusal));
                addRenderableWidget(wake);
                addRenderableWidget(Button.builder(Component.translatable("exile_core.sleepers.retire"), b -> retire(b, s))
                        .bounds(bx + 72, y, 68, 18).build());
            } else if (s.created()) {
                addRenderableWidget(Button.builder(Component.translatable("exile_core.sleepers.edit_look"),
                        b -> PacketDistributor.sendToServer(new CharacterNet.AskLook())).bounds(bx, y, 140, 18).build());
            }
            y += ROW;
        }
        if (view.sleepers().size() < view.slots()) {
            Button make = Button.builder(Component.translatable("exile_core.sleepers.new"),
                    b -> PacketDistributor.sendToServer(new CharacterNet.Ask(true))).bounds(20, height - 30, 120, 20).build();
            make.active = refusal == null;
            if (refusal != null) make.setTooltip(Tooltip.create(refusal));
            addRenderableWidget(make);
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(width - 100, height - 30, 80, 20).build());
    }

    private void act(UUID id, boolean retire) {
        PacketDistributor.sendToServer(new CharacterNet.Act(id, retire));
        if (!retire) onClose();
    }

    /** The first click arms the button; the second retires the sleeper. */
    private void retire(Button b, SleeperLine s) {
        if (confirming.add(s.id())) {
            b.setMessage(Component.translatable("exile_core.sleepers.retire_sure").withStyle(st -> st.withColor(RED_INK)));
            b.setTooltip(Tooltip.create(Component.translatable("exile_core.sleepers.retire_warning", s.name())));
            return;
        }
        act(s.id(), true);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, CreationScreen.LEATHER_DARK);
        g.fill(10, 10, width - 10, height - 10, PAPER_EDGE);
        g.fill(11, 11, width - 11, height - 11, PAPER);
        g.pose().pushPose();
        g.pose().translate(20, 16, 0);
        g.pose().scale(1.25f, 1.25f, 1f);
        g.drawString(font, title, 0, 0, INK, false);
        g.pose().popPose();
        String pods = Component.translatable("exile_core.sleepers.slots", view.sleepers().size(), view.slots()).getString();
        g.drawString(font, pods, width - 20 - font.width(pods), 18, FADED, false);
        int tw = tableW();
        for (int i = 0; i < HEADS.length; i++) {
            g.drawString(font, Component.translatable("exile_core.sleepers.col." + HEADS[i]), 20 + (int) (COLS[i] * tw), 40, INK, false);
        }
        g.fill(20, 50, 20 + tw, 51, PAPER_EDGE);
        int y = 56;
        for (SleeperLine s : view.sleepers()) {
            boolean awake = s.id().equals(view.awake());
            if (awake) g.fill(20, y - 2, 20 + tw, y + ROW - 4, PAPER_SHADE);
            String[] cells = {s.name() + (s.created() ? "" : " *"), s.species(), s.background(), String.valueOf(s.level()),
                    where(s), awake ? Component.translatable("exile_core.sleepers.awake").getString() : ago(s.lastAwake())};
            for (int i = 0; i < cells.length; i++) {
                int x = 20 + (int) (COLS[i] * tw), w = (int) (((i + 1 < COLS.length ? COLS[i + 1] : 1f) - COLS[i]) * tw) - 4;
                g.drawString(font, font.plainSubstrByWidth(cells[i], w), x, y + 4, i == 0 && awake ? GOLD : INK, false);
            }
            y += ROW;
        }
        if (!view.refusal().isEmpty()) {
            g.drawString(font, Component.translatable("exile_core.sleepers.refused." + view.refusal()), 150, height - 24, RED_INK, false);
        }
        super.render(g, mx, my, pt);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {}

    /** Where a sleeper lies, as the globe reads it (docs/globe.md § Coordinates); other worlds than the overworld named. */
    private static String where(SleeperLine s) {
        ResourceLocation dim = ResourceLocation.tryParse(s.dimension());
        String place = GeoText.clientPlace(s.dimension(), s.x(), s.y(), s.z());
        if (dim == null || dim.equals(Level.OVERWORLD.location())) return place;
        return dim.getPath().replace('_', ' ') + ": " + place;
    }

    static String ago(long when) {
        if (when <= 0) return "";
        long min = Math.max(0, (System.currentTimeMillis() - when) / 60000);
        if (min < 60) return Component.translatable("exile_core.sleepers.ago_min", min).getString();
        if (min < 60 * 48) return Component.translatable("exile_core.sleepers.ago_hours", min / 60).getString();
        return Component.translatable("exile_core.sleepers.ago_days", min / 1440).getString();
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
