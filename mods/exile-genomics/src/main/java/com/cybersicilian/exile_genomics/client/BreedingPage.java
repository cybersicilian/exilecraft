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
import com.cybersicilian.exile.rules.genome.Mutation;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CropBlock;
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
 * of a true-bred child at 60. Two lines of different crops don't cross: for them the page lists what the pair may
 * mutate into, and with no pair picked, every cross whose two parents you carry seed of ({@link Mutation#visible},
 * #3033), each with its conditions and chance; a child you have no seed of stays "a new crop" until you do. The
 * page shows once you carry a seed with genes or the parents of a cross.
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
        if (p == null) return false;
        Optional<GenomeKind> kind = kind(p);
        if (kind.isEmpty()) return false;
        if (!carried(p).isEmpty()) return true;
        Set<String> seen = seen(p);
        boolean sense = com.cybersicilian.exile_core.skills.FightSync.clientHas(
                com.cybersicilian.exile_core.skills.FarmPerks.MUTATION_SENSE);
        return kind.get().mutations().stream().anyMatch(m -> visible(m, seen, sense));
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
        odds(c, kind.get(), seen(p), farming);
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

    private static boolean visible(Mutation m, Set<String> seen, boolean sense) {
        return m.visible(seen) || sense && (seen.contains(m.parentA()) || seen.contains(m.parentB()));
    }

    private void odds(LedgerCtx c, GenomeKind kind, Set<String> seen, int farming) {
        GeneSet set = kind.set();
        int x = c.rx();
        c.header(Component.translatable("exile_genomics.breeding.children"), x);
        int y = c.top() + 18;
        if (first == null || second == null) {
            y = c.wrap(Component.translatable("exile_genomics.breeding.pick"), x, y, FADED) + 6;
            boolean sense = com.cybersicilian.exile_core.skills.FightSync.clientHas(
                    com.cybersicilian.exile_core.skills.FarmPerks.MUTATION_SENSE);
            crosses(c, kind.mutations().stream()
                    .filter(m -> visible(m, seen, sense))
                    .sorted(java.util.Comparator.comparing(m -> sense && m.visible(seen)))
                    .toList(), seen, y);
            return;
        }
        if (!first.species().equals(second.species())) {
            y = c.wrap(Component.translatable("exile_genomics.breeding.no_cross"), x, y, FADED) + 6;
            String a = first.species(), b = second.species();
            crosses(c, kind.mutations().stream().filter(m -> m.matches(a, b)).toList(), seen, y);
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

    // ---- Crosses that make a new crop (#3033) ---------------------------------------------------------------------

    /** The crosses in {@code list}: the child's seed, both parents, the conditions and the base chance. */
    private static void crosses(LedgerCtx c, List<Mutation> list, Set<String> seen, int y) {
        int x = c.rx(), w = LedgerCtx.w();
        c.text(Component.translatable("exile_genomics.breeding.crosses"), x, y, INK);
        y += 12;
        if (list.isEmpty()) {
            c.wrap(Component.translatable("exile_genomics.breeding.no_crosses"), x, y, FADED);
            return;
        }
        for (Mutation m : list) {
            if (y + ROW > c.bottom()) return;
            boolean known = seen.contains(m.child());
            ItemStack icon = seedOf(m.child());
            if (known && !icon.isEmpty()) c.g().renderItem(icon, x, y + 1);
            else c.text(Component.literal("?"), x + 5, y + 5, FADED);
            Component child = known ? GenomeText.crop(m.child()) : Component.translatable("exile_genomics.breeding.new_crop");
            Component cross = Component.translatable("exile_genomics.breeding.cross", GenomeText.crop(m.parentA()),
                    GenomeText.crop(m.parentB()), child);
            Component when = when(m);
            c.text(Component.literal(c.font().plainSubstrByWidth(cross.getString(), w - ICON - 4)), x + ICON + 4, y + 1, INK);
            c.text(Component.literal(c.font().plainSubstrByWidth(when.getString(), w - ICON - 4)), x + ICON + 4, y + 10, FADED);
            c.hot().add(x, y, w, ROW - 2, null, List.of(cross, when,
                    Component.translatable("exile_genomics.breeding.chance", pct(m.chance()))));
            y += ROW;
        }
    }

    /** {@code Hot, Dry · 10%}: a cross's conditions in plain words, then its base chance. */
    private static Component when(Mutation m) {
        MutableComponent out = Component.empty();
        if (m.conditions().isEmpty()) out.append(Component.translatable("exile_genomics.condition.anywhere"));
        for (int i = 0; i < m.conditions().size(); i++) {
            if (i > 0) out.append(", ");
            out.append(GenomeText.condition(m.conditions().get(i)));
        }
        return out.append(" · " + pct(m.chance()));
    }

    private static ItemStack seedOf(String species) {
        ResourceLocation id = ResourceLocation.tryParse(species);
        return id == null ? ItemStack.EMPTY
                : BuiltInRegistries.BLOCK.getOptional(id).map(b -> new ItemStack(b.asItem())).orElse(ItemStack.EMPTY);
    }

    // ---- What the player has -----------------------------------------------------------------------------------

    private static Optional<GenomeKind> kind(Player p) {
        return GenomeKind.get(p.level().registryAccess(), GenomeKind.CROP);
    }

    private static int farming(LedgerView view) {
        LedgerView.SkillPage page = view == null ? null : view.skill(Skill.FARMING);
        return page == null ? 0 : page.level();
    }

    /** Everything the player carries, a holder's lines one by one (a seed packet's seeds). */
    private static List<ItemStack> stacks(Player p) {
        List<ItemStack> out = new ArrayList<>();
        List<ItemStack> held = new ArrayList<>(p.getInventory().items);
        held.addAll(p.getInventory().offhand);
        for (ItemStack s : held) {
            if (HolderItem.is(s)) {
                for (HolderLines.Line line : HolderItem.lines(s).lines()) out.add(line.item());
            } else if (!s.isEmpty()) {
                out.add(s);
            }
        }
        return out;
    }

    /** Every distinct seed line the player carries, loose in the inventory or a line of a seed packet there. */
    static List<Carried> carried(Player p) {
        List<Carried> out = new ArrayList<>();
        Set<Genome> seen = new HashSet<>();
        for (ItemStack s : stacks(p)) add(out, seen, s);
        return out;
    }

    /** The crops the player carries seed of, by species (block id): a seed with genes by its genome, any other by its crop. */
    static Set<String> seen(Player p) {
        Set<String> out = new HashSet<>();
        for (ItemStack s : stacks(p)) {
            Optional<Genome> g = CropGenetics.seedGenome(s);
            if (g.isPresent()) out.add(g.get().species());
            else if (s.getItem() instanceof BlockItem bi && bi.getBlock() instanceof CropBlock) {
                out.add(BuiltInRegistries.BLOCK.getKey(bi.getBlock()).toString());
            }
        }
        return out;
    }

    private static void add(List<Carried> out, Set<Genome> seen, ItemStack s) {
        CropGenetics.seedGenome(s).filter(seen::add).ifPresent(g -> out.add(new Carried(s.copyWithCount(1), g)));
    }
}
