package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.character.Garment;
import com.cybersicilian.exile_core.character.Wardrobe;
import com.cybersicilian.exile_core.character.client.ChoiceRows.Choice;
import com.cybersicilian.exile_core.character.client.ChoiceRows.Colour;
import com.cybersicilian.exile_core.character.client.ChoiceRows.Picture;
import com.cybersicilian.exile_core.vanity.CloakItem;
import com.cybersicilian.exile_core.vanity.Clothes;
import com.cybersicilian.exile_core.vanity.ClothesItem;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.vanity.client.CloakLayer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPattern;

/**
 * The Clothes page of the creation sheet (docs/characters.md): what the sleeper wakes wearing in its vanity places, a
 * place at a time, with its colour and, for a cloak, its cut (#2151) and design. The background fills it in first.
 */
final class ClothesPage {
    private static final int CELL = 22, DESIGN_W = 18, DESIGN_H = 30;
    /** The widest and longest cloth any cut hangs, which a cut's picture is drawn against. */
    private static final float WIDEST = max(c -> c.width), LONGEST = max(c -> c.length);
    private final Draft draft;
    final ChoiceRows rows = new ChoiceRows();
    private Place open = Place.HEAD;

    ClothesPage(Draft draft) { this.draft = draft; }

    void render(GuiGraphics g, Font font, int mx, int my) {
        rows.begin(g, font, mx, my);
        rows.words(List.of(new Choice(tr("roll"), false, draft::rollClothes)));
        if (draft.barred(open)) open = Place.TOP_DOWN.stream().filter(p -> !draft.barred(p)).findFirst().orElse(Place.CAPE);
        List<Choice> tabs = new ArrayList<>();
        for (Place p : Place.TOP_DOWN) if (!draft.barred(p)) tabs.add(new Choice(tr(Wardrobe.id(p)), p == open, () -> {
            open = p;
            rows.top();
        }));
        rows.words(tabs);
        rows.gap(2);
        Garment now = draft.garment(open);
        ItemStack worn = draft.worn().getOrDefault(open, ItemStack.EMPTY);
        rows.label(tr(Wardrobe.id(open)), worn.isEmpty() ? tr("none") : worn.getHoverName());
        items(now, worn);
        if (Wardrobe.dyeable(worn.getItem())) colours(now, worn);
        if (worn.getItem() instanceof ClothesItem c && c.piece().second()) seconds(now, c.piece());
        if (worn.getItem() instanceof CloakItem) {
            cuts(now, worn);
            designs(now, worn);
        }
        rows.end();
    }

    private void items(Garment now, ItemStack worn) {
        List<Item> choices = Wardrobe.choices(open);
        rows.pictures(CELL, CELL, choices.size() + 1, index -> {
            if (index == 0) return new Picture(pick(tr("none"), worn.isEmpty(), Garment.NONE), (g, x, y, w, h) -> {});
            Item item = choices.get(index - 1);
            Garment g0 = now.withItem(BuiltInRegistries.ITEM.getKey(item).toString());
            ItemStack shown = Wardrobe.stack(open, g0, Draft.registries()).orElse(ItemStack.EMPTY);
            return new Picture(pick(shown.getHoverName(), worn.is(item), g0),
                    (g, x, y, w, h) -> g.renderItem(shown, x + (w - 16) / 2, y + (h - 16) / 2));
        });
    }

    private void colours(Garment now, ItemStack worn) {
        List<Colour> colours = new ArrayList<>();
        if (worn.getItem() instanceof ClothesItem c) colours.add(new Colour(pick(tr("undyed"), now.colour().isEmpty(),
                now.withColour("")), c.piece().natural()));
        for (DyeColor d : DyeColor.values()) {
            boolean on = d.getName().equals(now.colour()) || now.colour().isEmpty() && worn.getItem() instanceof CloakItem && d == CloakItem.color(worn);
            colours.add(new Colour(pick(Component.translatable("color.minecraft." + d.getName()), on, now.withColour(d.getName())),
                    d.getTextureDiffuseColor() & 0xFFFFFF));
        }
        rows.label(tr("colour"), colours.stream().filter(c -> c.choice().on()).map(c -> c.choice().name()).findFirst().orElse(Component.empty()));
        rows.colours(colours);
    }

    /** The second cloth's colour (a pointed hat's stars): its own, or a dye. */
    private void seconds(Garment now, Clothes.Piece piece) {
        List<Colour> colours = new ArrayList<>();
        colours.add(new Colour(pick(tr("undyed"), now.second().isEmpty(), now.withSecond("")), piece.secondNatural()));
        for (DyeColor d : DyeColor.values()) {
            colours.add(new Colour(pick(Component.translatable("color.minecraft." + d.getName()), d.getName().equals(now.second()),
                    now.withSecond(d.getName())), d.getTextureDiffuseColor() & 0xFFFFFF));
        }
        rows.label(tr("second"), colours.stream().filter(c -> c.choice().on()).map(c -> c.choice().name()).findFirst().orElse(Component.empty()));
        rows.colours(colours);
    }

    /** A cloak's cut (#2151), the plain cape first: each drawn as the shape its cloth hangs in, in the cloak's colour. */
    private void cuts(Garment now, ItemStack worn) {
        int colour = 0xFF000000 | CloakItem.color(worn).getTextureDiffuseColor();
        CloakItem.Cut picked = Wardrobe.cut(now).orElse(CloakItem.Cut.CAPE);
        CloakItem.Cut[] cuts = CloakItem.Cut.values();
        rows.label(tr("cut"), tr("cut." + picked.getSerializedName()));
        rows.pictures(DESIGN_W, DESIGN_H, cuts.length, index -> {
            CloakItem.Cut c = cuts[index];
            Garment g0 = now.withCut(c == CloakItem.Cut.CAPE ? "" : c.getSerializedName());
            return new Picture(pick(tr("cut." + c.getSerializedName()), c == picked, g0), (g, x, y, w, h) -> {
                int cw = Math.max(3, Math.round((w - 2) * c.width / WIDEST)), ch = Math.max(3, Math.round((h - 4) * c.length / LONGEST));
                int left = x + (w - cw) / 2, top = y + 2;
                g.fill(left, top, left + cw, top + ch, 0xFF3A2A1A);
                g.fill(left + 1, top + 1, left + cw - 1, top + ch - 1, colour);
            });
        });
    }

    private static float max(java.util.function.ToDoubleFunction<CloakItem.Cut> of) {
        return (float) java.util.Arrays.stream(CloakItem.Cut.values()).mapToDouble(of).max().orElse(1);
    }

    private void designs(Garment now, ItemStack worn) {
        DyeColor ink = Wardrobe.contrast(CloakItem.color(worn));
        List<Holder<BannerPattern>> patterns = Wardrobe.designs(Draft.registries());
        Component plain = tr("plain");
        Component selected = now.design().isEmpty() ? plain : patterns.stream()
                .filter(pattern -> pattern.getRegisteredName().equals(now.design()))
                .findFirst().map(pattern -> designName(pattern, ink)).orElse(Component.empty());
        rows.label(tr("design"), selected);
        rows.pictures(DESIGN_W, DESIGN_H, patterns.size() + 1, index -> {
            if (index == 0) return design(now, "", plain);
            Holder<BannerPattern> pattern = patterns.get(index - 1);
            return design(now, pattern.getRegisteredName(), designName(pattern, ink));
        });
    }

    private static Component designName(Holder<BannerPattern> pattern, DyeColor ink) {
        return Component.translatable(pattern.value().translationKey() + "." + ink.getName());
    }

    private Picture design(Garment now, String id, Component name) {
        Garment g0 = now.withDesign(id);
        ItemStack shown = Wardrobe.stack(open, g0, Draft.registries()).orElse(ItemStack.EMPTY);
        return new Picture(pick(name, now.design().equals(id), g0),
                (g, x, y, w, h) -> CloakLayer.spread(g, x + w / 2, y + 2, h - 4, shown));
    }

    private Choice pick(Component name, boolean on, Garment g) { return new Choice(name, on, () -> draft.garment(open, g)); }

    private static Component tr(String key) { return Component.translatable("exile_core.creation.clothes." + key); }
}
