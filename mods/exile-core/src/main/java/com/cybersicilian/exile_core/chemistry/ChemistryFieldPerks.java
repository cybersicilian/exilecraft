package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.explosive.Defusing;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Chemistry's field tests (#3461), the ladder perks done with what is in the pack rather than at the bench:
 * <ul>
 *   <li><b>Litmus Paper</b> ({@code chemistry.litmus_paper}) and Corrosion's <b>Litmus</b> ({@code corrosion.litmus}):
 *       paper dipped in a liquid, in the world or in any tank or tub, comes up red for acid, blue for lye and plain
 *       for neither. The paper is spent.</li>
 *   <li><b>Scratch Test</b> ({@code chemistry.scratch_test}): a nugget drawn across stone or ore shows the pick in your
 *       pack that will cut it, or refuses when none will.</li>
 *   <li><b>Waft</b> ({@code chemistry.waft}): crouch by a tank or pipe end with an empty hand and use it: a sniff, and
 *       a ghost of each fluid it holds, without opening it.</li>
 *   <li><b>Sand Bucket</b> ({@code chemistry.sand_bucket}): sand thrown on a fire, a lit campfire, a lit charge or
 *       primed TNT smothers it at once, for one sand.</li>
 * </ul>
 * What counts as acid or lye is read from the fluid's id and tags ({@link #reaction}), so a new acid from any mod
 * colours the paper without a line here.
 */
public final class ChemistryFieldPerks {
    public static final String LITMUS_PAPER = "chemistry.litmus_paper", LITMUS = "corrosion.litmus",
            SCRATCH_TEST = "chemistry.scratch_test", WAFT = "chemistry.waft", SAND_BUCKET = "chemistry.sand_bucket";

    static final TagKey<Item> NUGGETS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "nuggets"));
    static final TagKey<Item> SANDS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "sands"));
    /** Words in a fluid's id or tags that make it an acid or a lye. */
    static final List<String> ACID_WORDS = List.of("acid", "vitriol", "aqua_regia"),
            LYE_WORDS = List.of("lye", "alkali", "hydroxide", "caustic", "ammonia", "bleach", "limewater", "soda");
    /** How far the paper reaches into a liquid, and how wide a throw of sand spreads. */
    static final double REACH = 5.0, SAND_SPREAD = 1.5;

    /** What litmus says about a liquid. */
    public enum Reaction {
        ACID(Items.RED_DYE), LYE(Items.BLUE_DYE), NEITHER(Items.PAPER);

        public final Item shows;

        Reaction(Item shows) { this.shows = shows; }
    }

    private ChemistryFieldPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ChemistryFieldPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(ChemistryFieldPerks::onItemUse);
    }

    /** Whether a fluid is an acid, a lye or neither, by the words in its id and its tags. */
    public static Reaction reaction(Fluid fluid) {
        List<String> names = new ArrayList<>();
        names.add(BuiltInRegistries.FLUID.getKey(fluid).getPath());
        fluid.builtInRegistryHolder().tags().forEach(t -> names.add(t.location().getPath()));
        for (String n : names) {
            String low = n.toLowerCase(Locale.ROOT);
            if (ACID_WORDS.stream().anyMatch(low::contains)) return Reaction.ACID;
        }
        for (String n : names) {
            String low = n.toLowerCase(Locale.ROOT);
            if (LYE_WORDS.stream().anyMatch(low::contains)) return Reaction.LYE;
        }
        return Reaction.NEITHER;
    }

    private static boolean plainPaper(ItemStack stack) {
        return stack.is(Items.PAPER) && !stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)
                && !stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
    }

    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (plainPaper(p.getMainHandItem()) && litmus(p)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        boolean done = false;
        if (plainPaper(held)) {
            done = litmus(p);
        } else if (held.is(NUGGETS) && state.is(BlockTags.MINEABLE_WITH_PICKAXE) && ExileSkills.has(p, SCRATCH_TEST)) {
            scratch(p, level, pos, state);
            done = true;
        } else if (held.isEmpty() && p.isSecondaryUseActive() && ExileSkills.has(p, WAFT)) {
            done = waft(p, level, pos, e.getFace());
        } else if ((held.is(SANDS) || held.is(ItemTags.SAND)) && ExileSkills.has(p, SAND_BUCKET)) {
            done = sand(p, level, pos, e.getFace(), held);
        }
        if (done) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Litmus: paper into the liquid the player looks at (or the tank they use), spent, and its colour shown. */
    private static boolean litmus(ServerPlayer p) {
        if (!ExileSkills.has(p, LITMUS_PAPER) && !ExileSkills.has(p, LITMUS)) return false;
        ServerLevel level = p.serverLevel();
        HitResult hit = p.level().clip(new ClipContext(p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(REACH)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, p));
        if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK) return false;
        BlockPos pos = bh.getBlockPos();
        Fluid fluid = fluidAt(level, pos, bh.getDirection());
        if (fluid == null) return false;
        Reaction r = reaction(fluid);
        if (!p.getAbilities().instabuild) p.getMainHandItem().shrink(1);
        Cue.show(p, pos, new ItemStack(r.shows));
        var label = switch (r) {
            case ACID -> "Acid";
            case LYE -> "Lye";
            case NEITHER -> "Neither acid nor lye";
        };
        p.displayClientMessage(Component.literal(label), true);
        level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 4, 0.1, 0.05, 0.1, 0.01);
        String skill = ExileSkills.has(p, LITMUS_PAPER) ? "chemistry" : "corrosion";
        ExileXp.awardFirst(p, Skill.named(skill), 3.0, "litmus:" + BuiltInRegistries.FLUID.getKey(fluid));
        return true;
    }

    /** The liquid in a block: its own fluid, or the first held by a tank, tub or pipe there. */
    private static @Nullable Fluid fluidAt(ServerLevel level, BlockPos pos, Direction side) {
        FluidState fs = level.getFluidState(pos);
        if (!fs.isEmpty()) return fs.getType();
        IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
        if (h == null) return null;
        for (int i = 0; i < h.getTanks(); i++) {
            FluidStack in = h.getFluidInTank(i);
            if (!in.isEmpty()) return in.getFluid();
        }
        return null;
    }

    /** Scratch Test: the first pick in the pack that cuts this block, or a refusal naming the wrong tool. */
    private static void scratch(ServerPlayer p, ServerLevel level, BlockPos pos, BlockState state) {
        ItemStack cuts = ItemStack.EMPTY;
        for (ItemStack s : p.getInventory().items) {
            if (!s.isEmpty() && !com.cybersicilian.exile_core.gear.BrokenGear.isBroken(s)
                    && s.canPerformAction(ItemAbilities.PICKAXE_DIG)
                    && (!state.requiresCorrectToolForDrops() || s.isCorrectToolForDrops(state))) {
                cuts = s;
                break;
            }
        }
        if (cuts.isEmpty()) {
            level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.4f, 0.6f);
            Cue.no(p, pos, Why.WRONG_TOOL);
        } else {
            level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.4f, 1.6f);
            Cue.show(p, pos, cuts);
        }
        ExileXp.awardFirst(p, Skill.named("chemistry"), 2.0, "scratch:" + BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    /** Waft: a sniff at a tank, and a ghost of each fluid in it (its bucket, or the tank's own glance when none). */
    private static boolean waft(ServerPlayer p, ServerLevel level, BlockPos pos, @Nullable Direction side) {
        IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
        if (h == null && side != null) h = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        if (h == null || h.getTanks() == 0) return false;
        var names = new java.util.LinkedHashSet<net.minecraft.network.chat.Component>();
        List<ItemStack> smells = new ArrayList<>();
        long held = 0, room = 0;
        for (int i = 0; i < h.getTanks(); i++) {
            FluidStack in = h.getFluidInTank(i);
            room += h.getTankCapacity(i);
            if (in.isEmpty()) continue;
            held += in.getAmount();
            names.add(in.getHoverName());
            ItemStack bucket = FluidUtil.getFilledBucket(in);
            if (!bucket.isEmpty()) smells.add(bucket);
        }
        level.playSound(null, pos, SoundEvents.FOX_SNIFF, SoundSource.PLAYERS, 0.6f, 1.2f);
        if (held == 0) {
            Cue.no(p, pos, Why.EMPTY);
        } else if (smells.isEmpty()) {
            Cue.glance(p, pos, Cue.Gauge.FILL, room == 0 ? 1 : (double) held / room);
        } else {
            Cue.show(p, pos, smells.toArray(ItemStack[]::new));
        }
        if (!names.isEmpty()) p.displayClientMessage(net.minecraft.network.chat.ComponentUtils.formatList(
                names, net.minecraft.network.chat.Component.literal(" · ")), true);
        ExileXp.awardFirst(p, Skill.named("chemistry"), 2.0, "waft:" + BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()));
        return true;
    }

    /** Sand Bucket: fire, a lit campfire, lit charges and primed TNT at the spot thrown on go out, for one sand. */
    public static boolean sand(ServerPlayer p, ServerLevel level, BlockPos pos, @Nullable Direction face, ItemStack held) {
        BlockPos front = face == null ? pos : pos.relative(face);
        int out = 0;
        for (BlockPos at : new BlockPos[] {pos, front, front.above()}) {
            BlockState s = level.getBlockState(at);
            if (s.is(BlockTags.FIRE)) {
                level.removeBlock(at, false);
                out++;
            } else if (CampfireBlock.isLitCampfire(s)) {
                CampfireBlock.dowse(p, level, at, s);
                level.setBlock(at, s.setValue(CampfireBlock.LIT, false), Block.UPDATE_ALL_IMMEDIATE);
                out++;
            }
        }
        out += Defusing.quench(p, new AABB(front).inflate(SAND_SPREAD));
        if (out == 0) return false;
        if (!p.getAbilities().instabuild) held.shrink(1);
        level.playSound(null, front, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.8f, 1.0f);
        level.playSound(null, front, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5f, 1.4f);
        level.sendParticles(ParticleTypes.SMOKE, front.getX() + 0.5, front.getY() + 0.4, front.getZ() + 0.5, 12, 0.3, 0.2, 0.3, 0.01);
        ExileXp.awardFirst(p, Skill.named("chemistry"), 3.0, "sand_bucket");
        return true;
    }
}
