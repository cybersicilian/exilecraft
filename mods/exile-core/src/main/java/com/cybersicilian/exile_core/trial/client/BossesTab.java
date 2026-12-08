package com.cybersicilian.exile_core.trial.client;

import com.cybersicilian.exile_core.trial.TrialNet.Verb;
import com.cybersicilian.exile_core.trial.TrialView;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Every boss {@code /exile boss} can call, as a table (#2706): its icon, name and what its call needs (icons: the
 * dimension, night, a thunderstorm, open sky). One click on a row calls it where you stand, as
 * {@code /exile boss <id> trial}: the sky brought and held, immortal and recording on, and the screen closes so the
 * fight starts at once; a refusal (wrong dimension, no gel pool) shows on the action bar. Clear sends away every boss
 * called so.
 */
final class BossesTab implements TrialScreen.Tab {
    private static final int ICON = 10, NEEDS_AT = 150;

    private List<TrialView.BossRow> rows = List.of();
    private int called;
    private int from;

    @Override
    public String name() { return "Bosses"; }

    @Override
    public ItemStack icon() { return new ItemStack(Items.WITHER_SKELETON_SKULL); }

    @Override
    public void update(TrialView v) {
        rows = List.copyOf(v.bosses());
        called = v.called();
    }

    @Override
    public void draw(TrialUi.Ctx c, int x, int y, int w, int h) {
        TrialUi.clip(c, "Click a boss to call it here: its sky held, immortal and recording on.", x + 2, y + 1, w - 120, TrialUi.MUTED);
        String clear = called > 0 ? "Clear " + called : "Clear";
        TrialUi.button(c, x + w - c.font().width(clear) - 8, y - 1, clear, false,
                TrialUi.tip("Send away every boss called so", "and let the storms brought for them go."),
                () -> TrialScreen.act(Verb.BOSS_CLEAR));
        TrialUi.head(c, x, y + 14, w, new TrialUi.Col("Boss", 16), new TrialUi.Col("Needs", NEEDS_AT));
        int ty = y + 27, th = y + h - ty, fit = Math.max(1, th / TrialUi.ROW);
        from = Mth.clamp(from, 0, Math.max(0, rows.size() - fit));
        String here = here();
        for (int i = from; i < Math.min(rows.size(), from + fit); i++) {
            TrialView.BossRow r = rows.get(i);
            int ry = ty + (i - from) * TrialUi.ROW;
            boolean hover = TrialUi.row(c, x, ry, w - 4, i);
            boolean elsewhere = r.needs().stream().anyMatch(n -> n.startsWith("in:") && !n.substring(3).equals(here));
            icon(c, item(r.icon(), Items.SKELETON_SKULL), x + 2, ry + 1);
            TrialUi.clip(c, r.name(), x + 16, ry + 2, NEEDS_AT - 20, elsewhere ? TrialUi.MUTED : hover ? TrialUi.GILT_HI : TrialUi.TEXT);
            c.spots().add(x, ry, w - 4, TrialUi.ROW, () -> call(r.id()), null, TrialUi.tip("Call " + r.name() + " here",
                    elsewhere ? "Not in this dimension: the call will say where." : "/exile boss " + r.id() + " trial"));
            int nx = x + NEEDS_AT;
            for (String need : r.needs()) {
                icon(c, needIcon(need), nx, ry + 1);
                c.spots().add(nx, ry, ICON + 2, TrialUi.ROW, () -> call(r.id()), null, TrialUi.tip(needText(need)));
                nx += ICON + 4;
            }
            if (r.needs().isEmpty()) c.g().drawString(c.font(), "anywhere", nx, ry + 2, TrialUi.MUTED, false);
        }
        TrialUi.bar(c, x + w - 2, ty, th, from, fit, rows.size());
        if (rows.isEmpty()) c.g().drawString(c.font(), "No boss can be called: none is registered.", x + 2, ty + 4, TrialUi.MUTED, false);
    }

    private static void call(String id) {
        TrialScreen.act(Verb.BOSS, id, 0);
        Minecraft.getInstance().setScreen(null);
    }

    /** The dimension the client stands in, as an id. */
    private static String here() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? "" : mc.level.dimension().location().toString();
    }

    private static void icon(TrialUi.Ctx c, ItemStack stack, int x, int y) {
        c.g().pose().pushPose();
        c.g().pose().translate(x, y, 0);
        c.g().pose().scale(ICON / 16f, ICON / 16f, 1f);
        c.g().renderItem(stack, 0, 0);
        c.g().pose().popPose();
    }

    private static ItemStack item(String id, Item fallback) {
        if (id.isEmpty()) return new ItemStack(fallback);
        ResourceLocation rl = ResourceLocation.tryParse(id);
        Item item = rl == null ? null : BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
        return new ItemStack(item == null || item == Items.AIR ? fallback : item);
    }

    private static ItemStack needIcon(String need) {
        return new ItemStack(switch (need) {
            case "night" -> Items.CLOCK;
            case "thunder" -> Items.LIGHTNING_ROD;
            case "open_sky" -> Items.FEATHER;
            case "in:minecraft:the_nether" -> Items.NETHERRACK;
            case "in:minecraft:overworld" -> Items.GRASS_BLOCK;
            case "in:minecraft:the_end" -> Items.END_STONE;
            default -> Items.COMPASS;
        });
    }

    private static String needText(String need) {
        return switch (need) {
            case "night" -> "Night: brought, and held while it lives";
            case "thunder" -> "A thunderstorm: brought, and held while it lives";
            case "open_sky" -> "Open sky over you";
            default -> need.startsWith("in:") ? "Only in " + need.substring(need.indexOf(':', 3) + 1).replace('_', ' ') : need;
        };
    }

    @Override
    public boolean scrolled(double mx, double my, double dy) {
        from = Math.max(0, from - (int) Math.signum(dy));
        return true;
    }
}
