package com.cybersicilian.exile_core.compat.emi;

import static com.cybersicilian.exile_core.compat.emi.ExileEmi.*;

import com.cybersicilian.exile.rules.alchemy.AlchemyConfig;
import com.cybersicilian.exile.rules.alchemy.AlchemyFinish;
import com.cybersicilian.exile.rules.alchemy.AlchemyIngredient;
import com.cybersicilian.exile.rules.alchemy.AlchemyMap;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile.rules.alchemy.Vec2;
import com.cybersicilian.exile.rules.alchemy.Vec3;
import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlock;
import com.cybersicilian.exile_core.alchemy.AlchemyComponents;
import com.cybersicilian.exile_core.alchemy.AlchemyEffects;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.alchemy.AlchemyTables;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Alchemy (Alchemy tab): one page per effect on each base's map, drawn on the same chart paper the cauldron's
 * scheme uses, with the effect inked where it sits and the route its key ingredients take from the centre. The clay
 * cauldron reaches only the water map's middle (its {@link AlchemistCauldronBlock#CLAY} vessel), so a page names
 * which cauldrons can brew it. Finishes, added at the Alchemy bench, get a page each.
 */
final class AlchemyPages {
    private AlchemyPages() {}

    private static final String DIR = "textures/alchemy/";
    private static final ResourceLocation PAPER = id(DIR + "chart_paper.png");
    private static final ResourceLocation BLOT = id(DIR + "curdle.png");
    private static final ResourceLocation NIB = id(DIR + "nib.png");
    private static final int CHART = 64;

    /** A brewed effect on one map. */
    static final class Brew extends Page {
        private final AlchemyTables.MapEntry map;
        private final AlchemyMap.Node node;
        private final List<EmiIngredient> keys = new ArrayList<>();
        private final List<Vec2> route = new ArrayList<>();
        private final EmiIngredient base;
        private final EmiStack output;
        private final boolean clay;
        private final Component name, vessel;
        private static final int LINE = 150 - (CHART + 10) - 4;

        Brew(EmiRecipeCategory category, AlchemyTables.MapEntry map, AlchemyMap.Node node) {
            super(category, id("/alchemy/" + map.map().id() + "/" + node.id()), 150, CHART + 8);
            this.map = map;
            this.node = node;
            this.base = anyOf(map.fill());
            AlchemyTables.EffectSpec spec = AlchemyTables.effect(node.id());
            Vec2 at = Vec2.ZERO;
            route.add(at);
            if (spec != null) for (String ing : spec.ingredients()) {
                AlchemyTables.Ingredient entry = AlchemyTables.ingredientEntry(ing);
                if (entry == null) continue;
                EmiIngredient items = anyOf(entry.items());
                if (!items.isEmpty() && keys.size() < 4) keys.add(items);
                for (Vec3 leg : entry.rules().legs()) {   // drawn in plan: a reagent's rise or sink leaves no line
                    at = at.plus(leg.flat());
                    route.add(at);
                }
            }
            AlchemistCauldronBlock.Vessel v = AlchemistCauldronBlock.CLAY;
            this.clay = v.bases().contains(map.map().base()) && node.pos().flat().length() <= v.reach();
            this.output = brew(map.map().id(), node, spec);
            if (!base.isEmpty()) inputs.add(base);
            inputs.addAll(keys);
            if (clay) catalysts.add(EmiStack.of(AlchemyRegistry.CLAY_CAULDRON_ITEM.get()));
            catalysts.add(EmiStack.of(AlchemyRegistry.CAULDRON_ITEM.get()));
            if (!output.isEmpty()) outputs.add(output);
            this.name = Component.translatable("exile_core.alchemy.effect." + node.id());
            this.vessel = tr(clay ? "alchemy.clay_ok" : "alchemy.iron_only");
            this.height = Math.max(CHART + 8, 48 + textHeight(name, LINE) + textHeight(vessel, LINE) + 2);
        }

        /** No item fills the cauldron with this map's base yet (a later act's base): nothing to brew. */
        boolean brewable() { return !base.isEmpty(); }

        @Override
        protected void draw(WidgetHolder w) {
            w.addDrawable(4, 4, CHART, CHART, (g, mx, my, d) -> chart(g));
            w.addTooltipText(List.of(tr("alchemy.chart", Component.translatable("exile_core.alchemy.map." + map.map().id()))), 4, 4, CHART, CHART);
            int x = CHART + 10;
            w.addSlot(base, x, 4).appendTooltip(tr("alchemy.base"));
            for (int i = 0; i < keys.size(); i++) w.addSlot(keys.get(i), x + 20 + i * 18, 4).appendTooltip(tr("alchemy.key", i + 1));
            w.addTexture(EmiTexture.EMPTY_ARROW, x, 26);
            w.addSlot(output, x + 28, 25).recipeContext(this);
            int cx = x + 50;
            if (clay) w.addSlot(EmiStack.of(AlchemyRegistry.CLAY_CAULDRON_ITEM.get()), cx, 25).catalyst(true);
            w.addSlot(EmiStack.of(AlchemyRegistry.CAULDRON_ITEM.get()), clay ? cx + 18 : cx, 25).catalyst(true);
            int y = inkWrapped(w, name, x, 48, LINE, INK);
            inkWrapped(w, vessel, x, y, LINE, clay ? GREEN_INK : FADED);
        }

        private void chart(GuiGraphics g) {
            RenderSystem.enableBlend();
            g.blit(PAPER, 0, 0, CHART, CHART, 0f, 0f, 128, 128, 128, 128);
            ResourceLocation wash = id(DIR + "chart_wash_" + map.map().base() + ".png");
            if (Minecraft.getInstance().getResourceManager().getResource(wash).isPresent()) {
                g.blit(wash, 0, 0, CHART, CHART, 0f, 0f, 128, 128, 128, 128);
            }
            float r = CHART / 2f - 2, c = CHART / 2f;
            float scale = (float) (r / Math.max(1e-3, map.map().outerRadius()));
            for (AlchemyMap.Curdle cu : map.map().curdles()) {
                int size = Math.max(4, Math.round((float) cu.radius() * scale * 2));
                blit(g, BLOT, c + (float) cu.centre().x() * scale, c - (float) cu.centre().y() * scale, size);
            }
            // the clay cauldron's reach, pencilled in on the water map
            AlchemistCauldronBlock.Vessel v = AlchemistCauldronBlock.CLAY;
            if (v.bases().contains(map.map().base())) circle(g, c, c, (float) v.reach() * scale, 0x603B2414);
            // the route from the centre, in ink, with the nib at its end
            for (int i = 1; i < route.size(); i++) {
                Vec2 a = route.get(i - 1), b = route.get(i);
                line(g, c + (float) a.x() * scale, c - (float) a.y() * scale, c + (float) b.x() * scale, c - (float) b.y() * scale, 0xFF3B2414);
            }
            if (route.size() > 1) {
                Vec2 end = route.get(route.size() - 1);
                blit(g, NIB, c + (float) end.x() * scale, c - (float) end.y() * scale, 5);
                // where the keys stop short of the node, the rest is steering with herbs: pencilled in (#1219)
                Vec2 at = node.pos().flat();
                if (end.distance(at) > node.catchRadius()) {
                    dashed(g, c + (float) end.x() * scale, c - (float) end.y() * scale, c + (float) at.x() * scale,
                            c - (float) at.y() * scale, 0x803B2414);
                }
            }
            ResourceLocation icon = id(DIR + "effect/" + node.id() + ".png");
            if (Minecraft.getInstance().getResourceManager().getResource(icon).isEmpty()) {
                icon = id(DIR + "frame_" + node.kind().id() + ".png");
            }
            blit(g, icon, c + (float) node.pos().x() * scale, c - (float) node.pos().y() * scale, 8);
            RenderSystem.disableBlend();
        }
    }

    /** A finish, added at the Alchemy bench: the items that add it, and the brews it suits. */
    static final class Finish extends Page {
        private final AlchemyFinish finish;
        private final EmiIngredient items;

        Finish(EmiRecipeCategory category, AlchemyFinish finish, List<String> keys) {
            super(category, id("/alchemy_finish/" + finish.name().toLowerCase(Locale.ROOT)), 150, 34);
            this.finish = finish;
            this.items = anyOf(keys);
            inputs.add(items);
            catalysts.add(EmiStack.of(AlchemyRegistry.BENCH_ITEM.get()));
            String name = finish.name().toLowerCase(Locale.ROOT);
            this.height = Math.max(34, 14 + textHeight(Component.translatable("exile_core.emi.finish." + name), 98) + 2);
        }

        @Override
        public boolean supportsRecipeTree() { return false; }

        @Override
        protected void draw(WidgetHolder w) {
            String name = finish.name().toLowerCase(Locale.ROOT);
            w.addSlot(items, 4, 4);
            w.addSlot(EmiStack.of(AlchemyRegistry.BENCH_ITEM.get()), 24, 4).catalyst(true);
            ink(w, Component.translatable("exile_core.alchemy.finish." + name), 48, 4);
            inkWrapped(w, Component.translatable("exile_core.emi.finish." + name), 48, 14, 98, FADED);
        }
    }

    /**
     * A salt (#253): a pinch turns the brew's marker and its path around the map's centre by the salt's degrees
     * ({@code exile/alchemy_ingredients}, {@code salts}), clockwise when positive; a turn that sweeps a curdle blot
     * spoils the brew. Drawn as the turn on a small chart.
     */
    static final class Salt extends Page {
        private static final int R = 13, CX = 48 + R + 2, CY = 4 + R + 2;
        private final AlchemyTables.Salt salt;
        private final EmiIngredient items;
        private final Component how;

        Salt(EmiRecipeCategory category, AlchemyTables.Salt salt) {
            super(category, id("/alchemy_salt/" + salt.id()), 150, 2 * R + 12);
            this.salt = salt;
            this.items = anyOf(salt.items());
            inputs.add(items);
            catalysts.add(EmiStack.of(AlchemyRegistry.CAULDRON_ITEM.get()));
            double deg = salt.degrees();
            this.how = Component.translatable("exile_core.emi.alchemy_salt.how", String.format(Locale.ROOT, "%.0f", Math.abs(deg)),
                    Component.translatable(deg >= 0 ? "exile_core.emi.alchemy_salt.clockwise" : "exile_core.emi.alchemy_salt.counter"));
            this.height = Math.max(2 * R + 12, 4 + textHeight(how, 150 - 84) + 2);
        }

        @Override
        public boolean supportsRecipeTree() { return false; }

        @Override
        protected void draw(WidgetHolder w) {
            w.addSlot(items, 4, 4);
            w.addSlot(EmiStack.of(AlchemyRegistry.CAULDRON_ITEM.get()), 24, 4).catalyst(true);
            double turn = Math.toRadians(salt.degrees());
            w.addDrawable(0, 0, 150, 2 * R + 8, (g, mx, my, d) -> {
                circle(g, CX, CY, R, FADED);
                // the marker starts due north of the centre and ends turned by the salt
                line(g, CX, CY, CX, CY - R + 2, FADED);
                float ex = CX + (float) Math.sin(turn) * (R - 2), ey = CY - (float) Math.cos(turn) * (R - 2);
                line(g, CX, CY, ex, ey, INK);
                int steps = Math.max(2, (int) Math.abs(Math.toDegrees(turn) / 5));
                for (int i = 0; i <= steps; i++) {
                    double a = turn * i / steps;
                    dot(g, CX + (float) Math.sin(a) * (R - 5), CY - (float) Math.cos(a) * (R - 5), RED_INK);
                }
            });
            inkWrapped(w, how, 82, 4, 150 - 84, FADED);
        }
    }

    /**
     * The mortar and pestle (#253): with the mortar in one hand and an ingredient in the other, each use grinds it
     * finer, and a finer ingredient carries the marker further along its path ({@link AlchemyIngredient#scaleFor}).
     * Drawn as the unground step beside the whole path; the numbers come from {@link AlchemyEffects#CFG}.
     */
    static final class Grind extends Page {
        private static final int W = 40;
        private final EmiIngredient items;
        private final Component how;
        private final float unground;

        Grind(EmiRecipeCategory category) {
            super(category, id("/alchemy_grind"), 150, 34);
            List<String> keys = new ArrayList<>();
            for (AlchemyTables.Ingredient i : AlchemyTables.ingredients()) keys.addAll(i.items());
            this.items = anyOf(keys);
            inputs.add(items);
            catalysts.add(EmiStack.of(AlchemyRegistry.MORTAR.get()));
            AlchemyConfig cfg = AlchemyEffects.CFG;
            this.unground = (float) AlchemyIngredient.scaleFor(0, cfg);
            int turns = (int) Math.ceil(1 / Math.max(1e-3, cfg.grindStep()));
            this.how = tr("alchemy_grind.how", turns, Math.round(unground * 100));
            this.height = Math.max(34, 4 + textHeight(how, 150 - 48) + 2);
        }

        @Override
        public boolean supportsRecipeTree() { return false; }

        @Override
        protected void draw(WidgetHolder w) {
            w.addSlot(EmiStack.of(AlchemyRegistry.MORTAR.get()), 4, 4).catalyst(true);
            w.addSlot(items, 24, 4);
            // the unground step in red ink, the whole path below it in black
            w.addDrawable(4, 26, W, 6, (g, mx, my, d) -> {
                line(g, 0, 1, W * unground, 1, RED_INK);
                line(g, 0, 4, W, 4, INK);
                dot(g, W, 4, INK);
            });
            inkWrapped(w, how, 46, 4, 150 - 48, FADED);
        }
    }

    /** The brew a node gives: a flask, draught or coating carrying that one effect at its first grade. */
    static EmiStack brew(String mapId, AlchemyMap.Node node, AlchemyTables.EffectSpec spec) {
        BrewKind kind = node.kind();
        var item = switch (kind) {
            case FLASK -> AlchemyRegistry.FLASK.get();
            case DRAUGHT -> AlchemyRegistry.DRAUGHT.get();
            case COATING -> AlchemyRegistry.COATING_VIAL.get();
        };
        int charges = spec != null && kind == BrewKind.FLASK ? spec.charges() : 0;
        ItemStack stack = new ItemStack(item);
        stack.set(AlchemyRegistry.BREW.get(), new AlchemyComponents.Brew(kind.id(), mapId,
                List.of(new AlchemyComponents.BrewEffect(node.id(), 1, 1f)), false, false, List.of(), charges, charges, 0L));
        return EmiStack.of(stack);
    }

    private static void blit(GuiGraphics g, ResourceLocation tex, float x, float y, int size) {
        g.blit(tex, Math.round(x - size / 2f), Math.round(y - size / 2f), size, size, 0f, 0f, 16, 16, 16, 16);
    }

    private static void circle(GuiGraphics g, float cx, float cy, float r, int argb) {
        int steps = Math.max(24, Math.round(r * 2.2f));
        for (int i = 0; i < steps; i += 2) {
            double a = Math.PI * 2 * i / steps;
            dot(g, cx + (float) Math.sin(a) * r, cy - (float) Math.cos(a) * r, argb);
        }
    }

    private static void line(GuiGraphics g, float ax, float ay, float bx, float by, int argb) {
        int steps = Math.max(1, Math.round((float) Math.hypot(bx - ax, by - ay)));
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            dot(g, ax + (bx - ax) * t, ay + (by - ay) * t, argb);
        }
    }

    private static void dashed(GuiGraphics g, float ax, float ay, float bx, float by, int argb) {
        int steps = Math.max(1, Math.round((float) Math.hypot(bx - ax, by - ay)));
        for (int i = 0; i <= steps; i += 2) {
            float t = i / (float) steps;
            dot(g, ax + (bx - ax) * t, ay + (by - ay) * t, argb);
        }
    }

    private static void dot(GuiGraphics g, float x, float y, int argb) {
        int ix = Math.round(x), iy = Math.round(y);
        g.fill(ix, iy, ix + 1, iy + 1, argb);
    }
}
