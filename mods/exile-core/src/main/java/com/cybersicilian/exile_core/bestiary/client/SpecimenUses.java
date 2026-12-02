package com.cybersicilian.exile_core.bestiary.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile.rules.bestiary.Specimen.Kind;
import com.cybersicilian.exile_core.bestiary.GemStacks;
import com.cybersicilian.exile_core.bestiary.SpecimenView.Page;
import com.cybersicilian.exile_core.bestiary.client.BestiaryPage.Hot;
import com.cybersicilian.exile_core.bestiary.client.BestiaryPage.Links;
import com.cybersicilian.exile_core.bestiary.client.BestiaryUses.Mark;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.ComposterBlock;

/**
 * What a plant or a mineral is good for, read off its items: eaten, composted or burned, what it does set as a gem and how
 * it is grown; then the skills you have trained that it feeds.
 */
final class SpecimenUses {
    /** A use any of a page's items can have. */
    private record Use(String key, ItemLike icon, Predicate<ItemStack> has) {}

    private static final List<Use> USES = List.of(
            new Use("eat", Items.BREAD, s -> s.has(DataComponents.FOOD)),
            new Use("compost", Items.COMPOSTER, s -> ComposterBlock.getValue(s) > 0),
            new Use("burn", Items.FURNACE, s -> s.getBurnTime(RecipeType.SMELTING) > 0));

    private String of = "";
    private List<Mark> uses = List.of();

    /** The row of icons: uses once the habits are known, then what to train. */
    void row(GuiGraphics g, Page p, Links links, int x, int y, int x1, Hot hot) {
        if (!p.id().equals(of)) {
            of = p.id();
            uses = uses(p);
        }
        int at = p.shows(Field.BEHAVIOUR) ? BestiaryUses.marks(g, uses, x, y, x1, hot) : x;
        List<Mark> train = new ArrayList<>();
        for (Skill s : feeds(p.kind())) {
            if (links.trained().contains(s)) train.add(new Mark(links.icon().apply(s), List.of(Component.translatable("exile_core.skill." + s.id())), () -> links.open().accept(s)));
        }
        if (at > x && !train.isEmpty()) {
            g.vLine(at + 1, y, y + 16, PAPER_EDGE);
            at += 5;
        }
        BestiaryUses.marks(g, train, at, y, x1, hot);
    }

    private static List<Mark> uses(Page p) {
        List<Mark> out = new ArrayList<>();
        List<ItemStack> stacks = p.look().stream().map(i -> new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(i)))).toList();
        for (Use u : USES) {
            List<ItemStack> can = stacks.stream().filter(u.has).toList();
            if (can.isEmpty()) continue;
            List<Component> tip = new ArrayList<>(List.of(Component.translatable("exile_core.ledger.cabinet.use." + u.key)));
            can.forEach(s -> tip.add(s.getHoverName().copy().withStyle(ChatFormatting.GRAY)));
            out.add(new Mark(new ItemStack(u.icon), tip, null));
        }
        if (!p.gem().isEmpty()) told(out, "use", p, GemStacks.stack(p.gem()));
        told(out, "grown", p, new ItemStack(Items.AMETHYST_CLUSTER));
        return out;
    }

    /** A use the page has a line for. */
    private static void told(List<Mark> out, String key, Page p, ItemStack icon) {
        String line = SpecimenPage.line(key, p);
        if (Language.getInstance().has(line)) out.add(new Mark(icon, List.of(Component.translatable(line)), null));
    }

    private static Set<Skill> feeds(Kind kind) {
        return switch (kind) {
            case TREE -> Set.of(Skill.LOGGING);
            case CROP -> Set.of(Skill.FARMING);
            case SHRUB, FLOWER, WILD, FUNGUS, WATER -> Set.of(Skill.FORAGING);
            case GEM -> Set.of(Skill.GEMCUTTING);
            case ORE, MINERAL, ROCK -> Set.of(Skill.MINING);
        };
    }
}
