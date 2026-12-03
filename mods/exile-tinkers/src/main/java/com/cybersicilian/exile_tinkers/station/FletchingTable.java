package com.cybersicilian.exile_tinkers.station;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Made;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.worktop.Worktop;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.joml.Vector3f;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolPartsHook;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;
import slimeknights.tconstruct.library.tools.part.IToolPart;

/**
 * The fletching table makes arrows, on the table (design: vanilla-rework section 3, #412). Use a part of
 * {@code tconstruct:arrow} on it (head, shaft, fletching: the parts its tool definition lists) to set it down; set one
 * of the same kind again to swap it. An empty-hand use with every part down fletches a stack of arrows of those
 * materials, which pops out of the table and trains Archery. With a part missing, an empty hand takes back the last
 * part set; sneaking with an empty hand takes back all of them. Other items get the table's vanilla use (none).
 *
 * <p>With every part down, the arrow they make floats over the table (a {@link Worktop#preview}), as a stump floats what
 * its grid makes. Fletching lifts the parts from where they lay and draws them together over the table, and the arrows
 * pop up there before they drop ({@link Cue#made}; Ian, 2026-12-02: "Crafting tables like fletching tables should show
 * animations and popups").
 *
 * <p>This is the one way arrows are made: the Tinker Station's arrow recipes are off
 * ({@code datapacks/exile-progression/data/tconstruct/recipe/tools/building/arrow*.json}).
 *
 * <p>A townsperson works it through {@link #WORK} (docs/station-work.md, #692): each missing part from its in crate,
 * one fletch, the arrows into its out crate.
 */
@EventBusSubscriber(modid = ExileTinkers.MODID)
public final class FletchingTable {
    /** Tinkers' own yield, kept from the station recipe this replaces ({@code tools/building/arrow.json}). */
    static final int ARROWS_PER_SET = 4;
    static final double XP_PER_SET = 3.0;
    static final ResourceLocation ARROW = ResourceLocation.fromNamespaceAndPath("tconstruct", "arrow");
    /** Parts lie side by side across the table top, this far apart. */
    private static final float SPACING = 0.28F;

    private FletchingTable() {
    }

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        BlockPos pos = event.getPos();
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getLevel().getBlockState(pos).is(Blocks.FLETCHING_TABLE)) {
            return;
        }
        Optional<IModifiable> arrow = arrow();
        if (arrow.isEmpty()) {
            return;
        }
        List<IToolPart> parts = ToolPartsHook.parts(arrow.get().getToolDefinition());
        ItemStack held = event.getItemStack();
        int index = indexOf(parts, held);
        if (!held.isEmpty() && index < 0) {
            return;
        }
        Bench.consume(event);
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (index >= 0) {
            set(level, pos, Worker.of(player), held, parts, index);
        } else if (player.isSecondaryUseActive()) {
            Worktop.clear(level, pos).forEach(stack -> Bench.handBack(player, stack));
        } else if (Bench.gatherOutput(level, pos, player)) {
            Cue.took(level, pos);
        } else {
            fletchOrTakeLast(level, pos, player, arrow.get(), parts);
        }
        preview(level, pos, arrow.get(), parts);
    }

    /** The table's verbs for a worker: each missing part, then one fletch, then the arrows off the table. */
    static final Workable WORK = new Workable() {
        @Override
        public Step next(ServerLevel level, BlockPos pos) {
            Optional<Worktop.Placed> out = Bench.output(level, pos);
            if (out.isPresent()) return new Step.Take(out.get().stack());
            Optional<IModifiable> arrow = arrow();
            if (arrow.isEmpty()) return new Step.Blocked(List.of());
            List<IToolPart> parts = ToolPartsHook.parts(arrow.get().getToolDefinition());
            Step.Load wants = null;
            for (IToolPart part : parts.reversed()) {
                if (!Worktop.get(level, pos, slot(part)).isEmpty()) continue;
                Step.Load load = Step.Load.of(slot(part), s -> fits(part, s), new ItemStack(part.asItem()));
                wants = wants == null ? load : load.orElse(wants);
            }
            return wants != null ? wants : Step.Stroke.bareHanded();
        }

        @Override
        public boolean offer(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
            Optional<IModifiable> arrow = arrow();
            if (arrow.isEmpty()) return false;
            List<IToolPart> parts = ToolPartsHook.parts(arrow.get().getToolDefinition());
            int index = indexOf(parts, held);
            if (index < 0 || !Worktop.get(level, pos, slot(parts.get(index))).isEmpty()) return false;
            boolean set = set(level, pos, who, held, parts, index);
            preview(level, pos, arrow.get(), parts);
            return set;
        }

        @Override
        public boolean stroke(ServerLevel level, BlockPos pos, ItemStack tool, Worker who) {
            return arrow().map(a -> {
                List<IToolPart> parts = ToolPartsHook.parts(a.getToolDefinition());
                boolean done = fletch(level, pos, who, a, parts);
                preview(level, pos, a, parts);
                return done;
            }).orElse(false);
        }

        @Override
        public ItemStack take(ServerLevel level, BlockPos pos, Worker who) {
            return Bench.takeOutput(level, pos);
        }

        @Override
        public Optional<Skill> skill() {
            return Optional.of(Skill.ARCHERY);
        }
    };

    /** Whether a stack is this part, of a material the part can be made of. */
    private static boolean fits(IToolPart part, ItemStack stack) {
        return stack.is(part.asItem()) && part.canUseMaterial(IMaterialItem.getMaterialFromStack(stack).getId());
    }

    static Optional<IModifiable> arrow() {
        return BuiltInRegistries.ITEM.get(ARROW) instanceof IModifiable modifiable ? Optional.of(modifiable) : Optional.empty();
    }

    /** The slot a part sits in: its item id's path ({@code arrow_head}). */
    static String slot(IToolPart part) {
        return BuiltInRegistries.ITEM.getKey(part.asItem()).getPath();
    }

    private static int indexOf(List<IToolPart> parts, ItemStack held) {
        for (int i = 0; i < parts.size(); i++) {
            if (!held.isEmpty() && held.is(parts.get(i).asItem())) {
                return i;
            }
        }
        return -1;
    }

    private static boolean set(ServerLevel level, BlockPos pos, Worker who, ItemStack held, List<IToolPart> parts,
            int index) {
        if (!fits(parts.get(index), held)) {
            who.cue(p -> Cue.no(p, pos));
            return false;
        }
        ItemStack one = held.copyWithCount(1);
        if (who.spends()) held.shrink(1);
        Bench.handBack(who, Worktop.place(level, pos, slot(parts.get(index)), one, offset(parts, index)));
        level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.6F, 1.4F);
        return true;
    }

    private static void fletchOrTakeLast(ServerLevel level, BlockPos pos, ServerPlayer player, IModifiable arrow,
            List<IToolPart> parts) {
        List<Worktop.Placed> on = Worktop.items(level, pos);
        if (on.isEmpty()) {
            Cue.no(player, pos);
        } else if (!fletch(level, pos, Worker.of(player), arrow, parts)) {
            ItemStack last = Worktop.take(level, pos, on.getLast().slot());
            Cue.took(level, pos);
            Bench.handBack(player, last);
        }
    }

    /** Where part {@code index} lies across the table top. */
    private static Vector3f offset(List<IToolPart> parts, int index) {
        return new Vector3f((index - (parts.size() - 1) / 2F) * SPACING, 0F, 0F);
    }

    /** The materials of the parts on the table, in the arrow's part order; empty while one is missing. */
    private static List<MaterialVariant> materials(ServerLevel level, BlockPos pos, List<IToolPart> parts) {
        List<MaterialVariant> materials = new ArrayList<>();
        for (IToolPart part : parts) {
            ItemStack placed = Worktop.get(level, pos, slot(part));
            if (placed.isEmpty()) {
                return List.of();
            }
            materials.add(MaterialVariant.of(IMaterialItem.getMaterialFromStack(placed)));
        }
        return materials;
    }

    private static ItemStack arrows(IModifiable arrow, List<MaterialVariant> materials) {
        ItemStack arrows = ToolBuildHandler.buildItemFromMaterials(arrow, new MaterialNBT(materials));
        arrows.setCount(ARROWS_PER_SET);
        return arrows;
    }

    /** Floats the arrow the parts on the table make over it, or takes it down while a part is missing. */
    static void preview(ServerLevel level, BlockPos pos, IModifiable arrow, List<IToolPart> parts) {
        List<MaterialVariant> materials = materials(level, pos, parts);
        Worktop.preview(level, pos, materials.isEmpty() ? ItemStack.EMPTY : arrows(arrow, materials));
    }

    /** Fletches a set of arrows from the parts on the table; false when one is missing. */
    private static boolean fletch(ServerLevel level, BlockPos pos, Worker who, IModifiable arrow, List<IToolPart> parts) {
        List<MaterialVariant> materials = materials(level, pos, parts);
        if (materials.isEmpty()) {
            return false;
        }
        List<Made.Piece> laid = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            laid.add(new Made.Piece(Worktop.take(level, pos, slot(parts.get(i))), Worktop.spot(pos, offset(parts, i))));
        }
        ItemStack arrows = arrows(arrow, materials);
        Worktop.preview(level, pos, ItemStack.EMPTY);
        Cue.made(level, pos, laid, List.of(arrows));
        Bench.deliver(level, pos, who, List.of(arrows));
        level.playSound(null, pos, SoundEvents.VILLAGER_WORK_FLETCHER, SoundSource.BLOCKS, 1.0F, 1.0F);
        String first = "fletch:" + materials.getFirst().getVariant();
        who.asPlayer().ifPresent(p -> ExileXp.awardFirst(p, Skill.ARCHERY, XP_PER_SET, first));
        return true;
    }
}
