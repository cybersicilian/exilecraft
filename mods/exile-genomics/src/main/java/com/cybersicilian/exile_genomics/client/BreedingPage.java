package com.cybersicilian.exile_genomics.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.genome.AllelePair;
import com.cybersicilian.exile.rules.genome.BreedingSheet;
import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile_core.holder.HolderItem;
import com.cybersicilian.exile_core.holder.HolderLines;
import com.cybersicilian.exile_core.ledger.LedgerView;
import com.cybersicilian.exile_core.ledger.client.LedgerCtx;
import com.cybersicilian.exile_core.ledger.client.LedgerPages;
import com.cybersicilian.exile_genomics.CropGenetics;
import com.cybersicilian.exile_genomics.ExileGenomics;
import com.cybersicilian.exile_genomics.GenomeKind;
import com.cybersicilian.exile_genomics.GenomeText;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * The Ledger's Breeding page (#1012; design rule 2 of "Bees and genetics", #54), in Nature after Fishing: pick two seed
 * lines you carry (loose or in a seed packet) and see, before you plant, what their children show. On the left the
 * lines you carry, each with what it shows; click one for the first parent, another for the second (the same one twice
 * is selfing), a third click starts over. On the right, per gene, the chance each allele shows in a child; the numbers
 * are {@link BreedingSheet}'s, the same {@code Breeding.odds} the field rolls. What a breeder knows more comes with
 * Farming, as on the loupe ({@link GenomeText}): the parents' pairs and the children's hybrid vigor at 30, the chance
 * of a true-bred child at 60. Two lines of different crops don't cross. The page shows once you carry a seed with genes.
 */
@EventBusSubscriber(modid = ExileGenomics.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BreedingPage implements LedgerPages.Page {
    private static final int ROW = 20, ICON = 16;

    /** One seed line the player carries: a seed to draw and its genome. */
    record Carried(ItemStack seed, Genome genome) {}

    @Nullable
    private Genome first, second;

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> LedgerPages.add(LedgerPages.Slot.NATURE, new BreedingPage()));
    }

    @Override
    public Component label() { return Component.translatable("exile_genomics.breeding.tab"); }

    @Override
    public boolean shown() {
        Player p = Minecraft.getInstance().player;
        return p != null && kind(p).isPresent() && !carried(p).isEmpty();
    }

    @Override
    public void draw(LedgerCtx c) {
        Player p = Minecraft.getInstance().player;
        Optional<GenomeKind> kind = p == null ? Optional.empty() : kind(p);
        if (kind.isEmpty()) return;
        GeneSet set = kind.get().set();
        int farming = farming(c.view());
        List<Carried> lines = carried(p);
        if (first != null && lines.stream().noneMatch(l -> l.genome.equals(first))) first = null;   // planted or put away
        if (second != null && lines.stream().noneMatch(l -> l.genome.equals(second))) second = null;
        if (first == null) second = null;
        lines(c, set, lines, farming);
        odds(c, set, farming);
    }

    // ---- Left: the lines you carry -------------------------------------------------------------------------------

    private void lines(LedgerCtx c, GeneSet set, List<Carried> lines, int farming) {
        int x = c.lx(), w = LedgerCtx.w();
        c.header(label(), x);
        int y = c.wrap(Component.translatable("exile_genomics.breeding.how"), x, c.top() + 18, FADED) + 4;
        for (Carried l : lines) {
            if (y + ROW > c.bottom()) break;
            boolean isFirst = l.genome.equals(first), isSecond = l.genome.equals(second);
            c.g().renderItem(l.seed, x, y + 1);
            String name = c.font().plainSubstrByWidth(l.seed.getHoverName().getString(), w - ICON - 22);
            String shows = c.font().plainSubstrByWidth(GenomeText.summary(set, l.genome).getString(), w - ICON - 22);
            c.text(Component.literal(name), x + ICON + 4, y + 1, isFirst || isSecond ? GOLD : INK);
            c.text(Component.literal(shows), x + ICON + 4, y + 10, FADED);
            String mark = (isFirst ? "A" : "") + (isSecond ? "B" : "");
            if (!mark.isEmpty()) c.right(mark, x + w, y + 5, RED_INK);
            List<Component> tip = new ArrayList<>();
            tip.add(l.seed.getHoverName());
            tip.addAll(GenomeText.lines(set, l.genome, farming));
            c.hot().add(x, y, w, ROW - 2, () -> pick(l.genome), tip);
            y += ROW;
        }
    }

    /** A click on a line: the first parent, then the second (the same line again is selfing), then over again. */
    private void pick(Genome g) {
        if (first == null) first = g;
        else if (second == null) second = g;
        else {
            first = g;
            second = null;
        }
    }

    // ---- Right: what the children show -----------------------------------------------------------------------------

    private void odds(LedgerCtx c, GeneSet set, int farming) {
        int x = c.rx();
        c.header(Component.translatable("exile_genomics.breeding.children"), x);
        int y = c.top() + 18;
        if (first == null || second == null) {
            c.wrap(Component.translatable("exile_genomics.breeding.pick"), x, y, FADED);
            return;
        }
        if (!first.species().equals(second.species())) {
            c.wrap(Component.translatable("exile_genomics.breeding.no_cross"), x, y, FADED);
            return;
        }
        if (first.equals(second)) y = c.wrap(Component.translatable("exile_genomics.breeding.selfed"), x, y, FADED) + 4;
        BreedingSheet sheet = BreedingSheet.of(set, first, second);
        for (BreedingSheet.Row row : sheet.rows()) {
            if (y + 20 > c.bottom()) return;
            int top = y;
            c.text(GenomeText.gene(row.gene()), x, y, INK);
            y = shows(c, row, x + 6, y + 10);
            c.hot().add(x, top, LedgerCtx.w(), y - top, null, rowTip(row, farming));
            y += 3;
        }
        y += 2;
        if (farming >= GenomeText.CARRIED_LEVEL && !set.vigor().isEmpty()) {
            y = c.wrap(Component.translatable("exile_genomics.breeding.vigor", vigor(set, sheet)), x, y, INK);
        }
        if (farming >= GenomeText.TRUE_BRED_LEVEL) {
            y = c.wrap(Component.translatable("exile_genomics.breeding.true_bred", pct(sheet.trueBredChance())), x, y, INK);
        }
        if (farming < GenomeText.CARRIED_LEVEL) {
            c.wrap(Component.translatable("exile_genomics.breeding.more_at", GenomeText.CARRIED_LEVEL), x, y + 2, FADED);
        }
    }

    /** Each allele that can show and its chance, {@code Bountiful 75%  Fair 25%}, folded to the column; the y under it. */
    private static int shows(LedgerCtx c, BreedingSheet.Row row, int x0, int y) {
        int x = x0, right = c.rx() + LedgerCtx.w();
        for (Map.Entry<String, Double> e : row.showing().entrySet()) {
            Component part = Component.empty().append(GenomeText.allele(row.gene(), e.getKey())).append(" " + pct(e.getValue()));
            int pw = c.font().width(part);
            if (x > x0 && x + pw > right) {
                x = x0;
                y += 10;
            }
            c.text(part, x, y, e.getValue() >= 0.5 ? INK : FADED);
            x += pw + 8;
        }
        return y + 10;
    }

    /** A gene's hover: at Farming 30, both parents' pairs and every genotype's chance. */
    private List<Component> rowTip(BreedingSheet.Row row, int farming) {
        List<Component> tip = new ArrayList<>();
        tip.add(GenomeText.gene(row.gene()));
        if (farming < GenomeText.CARRIED_LEVEL) return tip;
        tip.add(Component.translatable("exile_genomics.breeding.parent", "A", pair(row, row.mother())));
        tip.add(Component.translatable("exile_genomics.breeding.parent", "B", pair(row, row.father())));
        for (Map.Entry<AllelePair, Double> e : row.genotypes().entrySet()) {
            tip.add(Component.empty().append(pair(row, e.getKey())).append(" " + pct(e.getValue())));
        }
        return tip;
    }

    private static Component pair(BreedingSheet.Row row, AllelePair p) {
        return Component.empty().append(GenomeText.allele(row.gene(), p.first())).append(" / ").append(GenomeText.allele(row.gene(), p.second()));
    }

    /** {@code +12% yield, +8% growth}: the children's expected hybrid vigor on each stat the set gives it. */
    private static Component vigor(GeneSet set, BreedingSheet sheet) {
        MutableComponent out = Component.empty();
        boolean any = false;
        for (String stat : set.vigor().keySet().stream().sorted().toList()) {
            if (any) out.append(", ");
            out.append(String.format(Locale.ROOT, "+%.0f%% ", (sheet.vigor(set, stat) - 1) * 100))
                    .append(Component.translatable("exile_genomics.stat." + stat));
            any = true;
        }
        return out;
    }

    private static String pct(double p) {
        return String.format(Locale.ROOT, "%.0f%%", p * 100);
    }

    // ---- What the player has -----------------------------------------------------------------------------------

    private static Optional<GenomeKind> kind(Player p) {
        return GenomeKind.get(p.level().registryAccess(), GenomeKind.CROP);
    }

    private static int farming(LedgerView view) {
        LedgerView.SkillPage page = view == null ? null : view.skill(Skill.FARMING);
        return page == null ? 0 : page.level();
    }

    /** Every distinct seed line the player carries, loose in the inventory or a line of a seed packet there. */
    static List<Carried> carried(Player p) {
        List<Carried> out = new ArrayList<>();
        Set<Genome> seen = new HashSet<>();
        List<ItemStack> stacks = new ArrayList<>(p.getInventory().items);
        stacks.addAll(p.getInventory().offhand);
        for (ItemStack s : stacks) {
            if (HolderItem.is(s)) {
                for (HolderLines.Line line : HolderItem.lines(s).lines()) add(out, seen, line.item());
            } else {
                add(out, seen, s);
            }
        }
        return out;
    }

    private static void add(List<Carried> out, Set<Genome> seen, ItemStack s) {
        CropGenetics.seedGenome(s).filter(seen::add).ifPresent(g -> out.add(new Carried(s.copyWithCount(1), g)));
    }
}
