package com.cybersicilian.exile_core.bestiary.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile_core.bestiary.BestiaryView;
import com.cybersicilian.exile_core.bestiary.BestiaryView.Page;
import com.cybersicilian.exile_core.bestiary.client.BestiaryPage.Hot;
import com.cybersicilian.exile_core.bestiary.client.BestiaryPage.Links;
import com.cybersicilian.exile_core.body.continence.LivestockNightSoil;
import com.cybersicilian.exile_core.critters.Gilding;
import com.cybersicilian.exile_core.hunt.HuntTrophies;
import com.cybersicilian.exile_core.hunt.pelt.Pelts;
import com.cybersicilian.exile_core.ledger.LibraryPage.Book;
import com.cybersicilian.exile_core.ledger.client.LedgerInk;
import com.cybersicilian.exile_core.ledger.client.LedgerScreen;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Bucketable;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.IShearable;

/**
 * What a creature is good for and what else the Ledger holds about it, read off the creature itself, so no page needs a
 * list: whether it is tamed, ridden, shorn, milked or carried in a bucket, its pelt and its trophy;
 * then your books about it, the skills you have trained that it feeds, and the creatures you know from the same grounds.
 */
final class BestiaryUses {
    private static final int STEP = 18, FOODS = 4, LISTED = 12, NEIGHBOURS = 4;

    /** One icon of a row of uses; a click, where it leads anywhere. */
    record Mark(Icon icon, List<Component> tip, Runnable click) {
        Mark(ItemStack item, List<Component> tip, Runnable click) { this((g, x, y) -> g.renderItem(item, x, y), tip, click); }

        /** A skill it feeds, opening the skill's page. */
        Mark(Skill skill, Links links) {
            this((g, x, y) -> LedgerInk.skill(g, skill, x, y), List.of(Component.translatable("exile_core.skill." + skill.id())), () -> links.open().accept(skill));
        }
    }

    interface Icon {
        void draw(GuiGraphics g, int x, int y);
    }

    private String of = "";
    private List<Mark> uses = List.of();

    /** The row of icons: uses once the habits are known, then what to read and train. */
    void row(GuiGraphics g, Page p, LivingEntity model, Links links, int x, int y, int x1, Hot hot) {
        if (!p.entity().equals(of)) {
            of = p.entity();
            uses = model == null ? List.of() : uses(model);
        }
        int at = marks(g, foods(p), x, y, x1, hot);
        if (p.shows(Field.BEHAVIOUR)) at = marks(g, uses, at, y, x1, hot);
        List<Mark> also = also(p, model, links);
        if (at > x && !also.isEmpty()) {
            g.vLine(at + 1, y, y + 16, PAPER_EDGE);
            at += 5;
        }
        marks(g, also, at, y, x1, hot);
    }

    static int marks(GuiGraphics g, List<Mark> marks, int x, int y, int x1, Hot hot) {
        for (Mark m : marks) {
            if (x + 16 > x1) return x;
            m.icon.draw(g, x, y);
            hot.add(x, y, 16, 17, m.click, m.tip);
            x += STEP;
        }
        return x;
    }

    private static List<Mark> uses(LivingEntity who) {
        List<Mark> out = new ArrayList<>();
        if (who instanceof AbstractHorse) use(out, Items.LEAD, "tame_horse");
        else if (who instanceof TamableAnimal) use(out, Items.BONE, "tame");
        if (who instanceof Saddleable) use(out, Items.SADDLE, "ride");
        if (who instanceof IShearable) use(out, Items.SHEARS, "shear");
        if (who instanceof Cow || who instanceof Goat) use(out, Items.MILK_BUCKET, "milk");
        if (who instanceof Bucketable b) out.add(new Mark(b.getBucketItemStack(), List.of(tr("bucket")), null));
        if (who.getType().is(LivestockNightSoil.LIVESTOCK)) use(out, Items.BONE_MEAL, "dung");
        if (who.getType().is(Pelts.PELTED)) use(out, Pelts.PELT.get(), "pelt");
        if (who.getType().is(Gilding.GILDABLE)) use(out, Items.GOLD_NUGGET, "gilded");
        if (!who.getType().is(HuntTrophies.NO_TROPHY)) use(out, Items.SKELETON_SKULL, "trophy");
        return out;
    }

    private static void use(List<Mark> out, ItemLike icon, String key) { out.add(new Mark(new ItemStack(icon), List.of(tr(key)), null)); }

    /** The foods the player has seen it like, then a question mark for those still to find. */
    private static List<Mark> foods(Page p) {
        List<Mark> out = new ArrayList<>();
        List<Item> known = known(p);
        known.stream().limit(FOODS).forEach(i -> out.add(new Mark(new ItemStack(i), foodTip(p), null)));
        if (p.unfed() > 0) {
            Component mark = Component.literal("?");
            Font font = Minecraft.getInstance().font;
            out.add(new Mark((g, x, y) -> {
                g.renderOutline(x, y, 16, 16, PAPER_EDGE);
                LedgerInk.text(g, font, mark, x + 5, y + 4, LedgerScreen.FADED);
            }, foodTip(p), null));
        }
        return out;
    }

    private static List<Item> known(Page p) {
        return p.foods().stream().map(id -> BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))).filter(i -> i != Items.AIR).toList();
    }

    /** Every food the player knows it likes, and how to find the rest. */
    static List<Component> foodTip(Page p) {
        List<Component> tip = new ArrayList<>(List.of(tr("eats")));
        List<Item> known = known(p);
        known.stream().limit(LISTED).forEach(i -> tip.add(i.getDescription().copy().withStyle(ChatFormatting.GRAY)));
        if (known.size() > LISTED) tip.add(Component.literal("+" + (known.size() - LISTED)).withStyle(ChatFormatting.GRAY));
        if (p.unfed() > 0) tip.add(Component.translatable("exile_core.ledger.bestiary.use.unfed", p.unfed()).withStyle(ChatFormatting.DARK_GRAY));
        return tip;
    }

    /** Your books about it, then the skills you have trained that it feeds. */
    private static List<Mark> also(Page p, LivingEntity model, Links links) {
        List<Mark> out = new ArrayList<>();
        for (Book b : links.books()) {
            if (b.entity().equals(p.entity())) out.add(new Mark(new ItemStack(Items.WRITTEN_BOOK), List.of(Component.literal(b.title())), () -> links.read().accept(b.id())));
        }
        List<Skill> feeds = new ArrayList<>();
        if (model instanceof Animal) feeds.add(Skill.HUSBANDRY);
        if (model instanceof WaterAnimal) feeds.add(Skill.FISHING);
        feeds.add(Skill.HUNTING);
        for (Skill s : feeds) {
            if (links.trained().contains(s)) out.add(new Mark(s, links));
        }
        return out;
    }

    /** The known creatures that share its grounds, closest first, one click away. */
    static void neighbours(GuiGraphics g, Font font, BestiaryView view, Page p, int x, int y, int x1, Consumer<Page> open, Hot hot) {
        if (!p.shows(Field.HABITAT)) return;
        Set<String> here = Set.copyOf(p.habitat());
        List<Page> near = view.pages().stream().filter(o -> !o.entity().equals(p.entity()) && o.shows(Field.HABITAT) && shared(here, o) > 0)
                .sorted(Comparator.comparingDouble((Page o) -> -shared(here, o) / (double) (here.size() + o.habitat().size()))).limit(NEIGHBOURS).toList();
        StudyInk.beside(g, font, tr("beside"), near.stream().map(o -> new StudyInk.Kin(BestiaryPage.name(o), () -> open.accept(o))).toList(), x, y, x1, hot);
    }

    private static long shared(Set<String> here, Page o) { return o.habitat().stream().filter(here::contains).count(); }

    private static Component tr(String key) { return Component.translatable("exile_core.ledger.bestiary.use." + key); }
}
