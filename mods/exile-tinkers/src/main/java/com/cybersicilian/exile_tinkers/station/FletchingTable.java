package com.cybersicilian.exile_tinkers.station;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.cue.Cue;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.joml.Vector3f;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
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
 * <p>This is the one way arrows are made: the Tinker Station's arrow recipes are off
 * ({@code datapacks/exile-progression/data/tconstruct/recipe/tools/building/arrow*.json}).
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
        Player player = event.getEntity();
        if (index >= 0) {
            set(level, pos, player, held, parts, index);
        } else if (player.isSecondaryUseActive()) {
            Worktop.clear(level, pos).forEach(stack -> Bench.handBack(player, stack));
        } else {
            fletchOrTakeLast(level, pos, player, arrow.get(), parts);
        }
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

    private static void set(ServerLevel level, BlockPos pos, Player player, ItemStack held, List<IToolPart> parts,
            int index) {
        MaterialVariantId material = IMaterialItem.getMaterialFromStack(held);
        if (!parts.get(index).canUseMaterial(material.getId())) {
            if (player instanceof ServerPlayer server) Cue.no(server, pos);
            return;
        }
        ItemStack one = held.copyWithCount(1);
        held.consume(1, player);
        Vector3f offset = new Vector3f((index - (parts.size() - 1) / 2F) * SPACING, 0F, 0F);
        Bench.handBack(player, Worktop.place(level, pos, slot(parts.get(index)), one, offset));
        level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.6F, 1.4F);
    }

    private static void fletchOrTakeLast(ServerLevel level, BlockPos pos, Player player, IModifiable arrow,
            List<IToolPart> parts) {
        List<Worktop.Placed> on = Worktop.items(level, pos);
        if (on.isEmpty()) {
            if (player instanceof ServerPlayer server) Cue.no(server, pos);
            return;
        }
        List<MaterialVariant> materials = new ArrayList<>();
        for (IToolPart part : parts) {
            ItemStack placed = Worktop.get(level, pos, slot(part));
            if (placed.isEmpty()) {
                ItemStack last = Worktop.take(level, pos, on.getLast().slot());
                Cue.took(level, pos);
                Bench.handBack(player, last);
                return;
            }
            materials.add(MaterialVariant.of(IMaterialItem.getMaterialFromStack(placed)));
        }
        Worktop.clear(level, pos);
        ItemStack arrows = ToolBuildHandler.buildItemFromMaterials(arrow, new MaterialNBT(materials));
        arrows.setCount(ARROWS_PER_SET);
        Bench.pop(level, pos, arrows);
        level.playSound(null, pos, SoundEvents.VILLAGER_WORK_FLETCHER, SoundSource.BLOCKS, 1.0F, 1.0F);
        if (player instanceof ServerPlayer server) {
            ExileXp.awardFirst(server, Skill.ARCHERY, XP_PER_SET, "fletch:" + materials.getFirst().getVariant());
        }
    }
}
