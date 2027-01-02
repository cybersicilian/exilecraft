package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Breeder's Loupe (#54, Act 1, from the sketching kit): reads genes with no analyzer and no cost. Carried anywhere
 * in the inventory, it shows what a seed shows on the seed's tooltip. Used on a planted crop, or with seed in the
 * other hand, or on a farm animal, it reads the whole genome as far as the player's Farming allows ({@link GenomeText}), on a parchment page; a Complicated Bees
 * bee in the other hand reads the same way ({@link BeeGenes}, #804).
 */
public final class BreedersLoupe extends Item {
    public BreedersLoupe(Properties properties) {
        super(properties.stacksTo(1));
    }

    /** Geneweaver (#3037): crouch and use the loupe on a planted crop to lock one gene, the next each time. */
    static final String GENEWEAVER = "farming.geneweaver";

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        BlockState state = ctx.getLevel().getBlockState(ctx.getClickedPos());
        if (!CropGenetics.bred(ctx.getLevel(), state)) return InteractionResult.PASS;
        if (ctx.getLevel() instanceof ServerLevel level && ctx.getPlayer() instanceof ServerPlayer p) {
            Optional<Genome> g = CropGenetics.genomeAt(level, ctx.getClickedPos(), state);
            if (canLock(p, ctx.getClickedPos())) {
                CropGenetics.set(level).ifPresent(set -> g.ifPresent(genome -> PlantedGenes.put(level, ctx.getClickedPos(), lockNext(p, set, genome))));
                return InteractionResult.SUCCESS;
            }
            CropGenetics.set(level).ifPresent(set -> g.ifPresent(genome -> tell(p, set, genome, state.getBlock().getName())));
        }
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack loupe = player.getItemInHand(hand);
        ItemStack other = com.cybersicilian.exile_core.holder.HolderItem.itemOf(   // a holder reads as its selected seed or bee
                player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND));
        if (BeeGenes.isBee(other)) {   // a Complicated Bees bee (#804)
            if (player instanceof ServerPlayer p) BeeGenes.lines(other, ExileSkills.level(p, Skill.FARMING))
                    .ifPresent(lines -> tell(p, other.getHoverName(), lines));
            return InteractionResultHolder.sidedSuccess(loupe, level.isClientSide);
        }
        Optional<Genome> g = CropGenetics.seedGenome(other);
        if (g.isEmpty()) return InteractionResultHolder.pass(loupe);
        if (other.is(net.minecraft.tags.ItemTags.WOOL)) {
            if (player instanceof ServerPlayer p) LivestockGenetics.set(level.registryAccess()).ifPresent(set ->
                    tell(p, other.getHoverName(), GenomeText.lines(set, g.get(), ExileSkills.level(p, Skill.HUSBANDRY))));
            return InteractionResultHolder.sidedSuccess(loupe, level.isClientSide);
        }
        if (player instanceof ServerPlayer p)
            CropGenetics.set(level).ifPresent(set -> tell(p, set, g.get(), other.getHoverName()));
        return InteractionResultHolder.sidedSuccess(loupe, level.isClientSide);
    }

    /** Used on a farm animal, the loupe reads its genome and any pedigree card (#316, #1818). */
    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!LivestockGenetics.bred(target)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p && target.level() instanceof ServerLevel level)
            LivestockGenetics.set(level.registryAccess()).ifPresent(set ->
                    LivestockGenetics.genome(level, target).ifPresent(genome -> {   // an animal reads by Husbandry, not Farming
                        if (canLock(p, target.blockPosition()) && (!(target instanceof net.minecraft.world.entity.OwnableEntity owner)
                                || owner.getOwnerUUID() == null || p.getUUID().equals(owner.getOwnerUUID()))) {
                            LivestockGenetics.put(target, lockNext(p, set, genome));
                            return;
                        }
                        List<Component> lines = new ArrayList<>(GenomeText.lines(set, genome, ExileSkills.level(p, Skill.HUSBANDRY)));
                        ItemStack other = p.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
                        if (other.is(net.minecraft.tags.ItemTags.WOOL)) {
                            CropGenetics.seedGenome(other).filter(wool -> wool.species().equals(genome.species()))
                                    .ifPresent(wool -> set.gene("fleece").filter(g -> g.appliesTo(genome.species())).ifPresent(g -> {
                                        double chance = com.cybersicilian.exile.rules.genome.Breeding.chanceShowing(set, genome, wool, g, "clasp");
                                        lines.add(Component.translatable("exile_genomics.biotic.odds", Math.round(chance * 100)));
                                    }));
                        }
                        lines.addAll(LivestockPerks.pedigreeLines(target));
                        tell(p, target.getName(), lines);
                    }));
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    private static boolean canLock(ServerPlayer p, net.minecraft.core.BlockPos pos) {
        return p.isShiftKeyDown() && p.mayBuild() && p.level().mayInteract(p, pos)
                && ExileSkills.has(p, GENEWEAVER) && com.cybersicilian.exile_core.event.NicheActs.real(p);
    }

    /** Locks the gene after the one locked now, in the set's order; past the last, the line is unlocked. */
    private static Genome lockNext(ServerPlayer p, GeneSet set, Genome genome) {
        List<String> ids = set.genesFor(genome.species()).stream().map(com.cybersicilian.exile.rules.genome.Gene::id).toList();
        int at = genome.locked().map(ids::indexOf).orElse(-1);
        String next = at + 1 < ids.size() ? ids.get(at + 1) : null;
        Cue.read(p, List.of(next == null ? Component.translatable("exile_genomics.loupe.unlocked")
                : Component.translatable("exile_genomics.loupe.locked", Component.translatable("exile_genomics.gene." + next))));
        return genome.lock(next);
    }

    static void tell(ServerPlayer p, GeneSet set, Genome genome, Component what) {
        tell(p, what, GenomeText.lines(set, genome, ExileSkills.level(p, Skill.FARMING)));
    }

    /** The reading opens as a parchment page (lists and figures go on a page, docs/feedback.md), headed by what it is. */
    static void tell(ServerPlayer p, Component what, List<Component> lines) {
        List<Component> page = new ArrayList<>();
        page.add(Component.translatable("exile_genomics.loupe.reading", what));
        page.addAll(lines);
        Cue.read(p, page);
    }

    /** Whether the player carries a loupe anywhere in the inventory (the tooltip reads with it). */
    public static boolean carried(Player player) {
        return player.getInventory().hasAnyMatching(s -> s.getItem() instanceof BreedersLoupe);
    }
}
