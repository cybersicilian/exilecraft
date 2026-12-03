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
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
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
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.joml.Vector3f;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolPartsHook;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.part.IToolPart;

/**
 * The grindstone takes Tinkers gear apart (design: vanilla-rework section 3, #413). Use a tool, weapon or armor piece
 * built from parts on it to set it on the wheel (another swaps it off); crank it with empty-hand uses, and after
 * {@link #CRANKS} it comes apart into its parts, each of its own material. Modifiers are lost, and a broken piece
 * loses its first part (the head, the part that broke). Trains Smithing. Sneaking with an empty hand takes the piece
 * back. The vanilla disenchanting screen never opens: enchanting is the Apothic-Tinkers bridge.
 *
 * <p>A townsperson works it through {@link #WORK} (docs/station-work.md, #692): a piece from its in crate onto the
 * wheel, cranks, and the parts off the wheel into its out crate.
 */
@EventBusSubscriber(modid = ExileTinkers.MODID)
public final class Grindstone {
    static final int CRANKS = 8;
    static final double XP_PER_SALVAGE = 5.0;
    static final String WHEEL = "wheel";

    private Grindstone() {
    }

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        BlockPos pos = event.getPos();
        if (!event.getLevel().getBlockState(pos).is(Blocks.GRINDSTONE)) {
            return;
        }
        // Never the vanilla screen, whatever is in hand; the item's own use (placing a block against it) still runs.
        event.setUseBlock(TriState.FALSE);
        ItemStack held = event.getItemStack();
        if (event.getHand() != InteractionHand.MAIN_HAND || !held.isEmpty() && !salvageable(held)) {
            return;
        }
        Bench.consume(event);
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Player player = event.getEntity();
        if (!held.isEmpty()) {
            Bench.handBack(player, Worktop.place(level, pos, WHEEL, held.split(1), new Vector3f()));
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8F, 0.8F);
        } else if (Bench.gatherOutput(level, pos, player)) {
            Cue.took(level, pos);
        } else if (Worktop.get(level, pos, WHEEL).isEmpty()) {
            if (player instanceof ServerPlayer server) Cue.no(server, pos);
        } else if (player.isSecondaryUseActive()) {
            Bench.handBack(player, Worktop.take(level, pos, WHEEL));
        } else if (player instanceof ServerPlayer server) {
            crank(level, pos, Worker.of(server));
        }
    }

    /** The grindstone's verbs for a worker: a piece onto the wheel, cranks, the parts off. */
    static final Workable WORK = new Workable() {
        @Override
        public Step next(ServerLevel level, BlockPos pos) {
            Optional<Worktop.Placed> out = Bench.output(level, pos);
            if (out.isPresent()) return new Step.Take(out.get().stack());
            if (Worktop.get(level, pos, WHEEL).isEmpty()) return Step.Load.of("piece", Grindstone::salvageable);
            return Step.Stroke.bareHanded();
        }

        @Override
        public boolean offer(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
            if (!salvageable(held) || !Worktop.get(level, pos, WHEEL).isEmpty()) return false;
            ItemStack one = held.copyWithCount(1);
            if (who.spends()) held.shrink(1);
            Worktop.place(level, pos, WHEEL, one, new Vector3f());
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8F, 0.8F);
            return true;
        }

        @Override
        public boolean stroke(ServerLevel level, BlockPos pos, ItemStack tool, Worker who) {
            return crank(level, pos, who);
        }

        @Override
        public ItemStack take(ServerLevel level, BlockPos pos, Worker who) {
            return Bench.takeOutput(level, pos);
        }

        @Override
        public Optional<Skill> skill() {
            return Optional.of(Skill.SMITHING);
        }
    };

    /** A single Tinkers piece built from parts: ammo and other stacking tools would come apart into more than went in. */
    static boolean salvageable(ItemStack stack) {
        return stack.getItem() instanceof IModifiable modifiable && stack.getMaxStackSize() == 1
                && !ToolPartsHook.parts(modifiable.getToolDefinition()).isEmpty();
    }

    /**
     * The parts a piece comes apart into: each part its definition lists, of the material at that index. A broken
     * piece loses its first part.
     */
    static List<ItemStack> salvage(ItemStack stack) {
        if (!salvageable(stack)) {
            return List.of();
        }
        ToolStack tool = ToolStack.from(stack);
        List<IToolPart> parts = ToolPartsHook.parts(tool.getDefinition());
        MaterialNBT materials = tool.getMaterials();
        List<ItemStack> out = new ArrayList<>();
        for (int i = tool.isBroken() ? 1 : 0; i < Math.min(parts.size(), materials.size()); i++) {
            out.add(parts.get(i).withMaterial(materials.get(i).getVariant()));
        }
        return out;
    }

    /** One turn of the wheel; false when there is nothing on it. */
    private static boolean crank(ServerLevel level, BlockPos pos, Worker who) {
        int done = Worktop.work(level, pos, WHEEL, 1);
        ItemStack piece = Worktop.get(level, pos, WHEEL);
        if (piece.isEmpty()) {
            return false;
        }
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 1.0;
        double z = pos.getZ() + 0.5;
        level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.7F,
                0.8F + 0.4F * done / CRANKS);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 6, 0.2, 0.05, 0.2, 0.15);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, piece), x, y, z, 3, 0.15, 0.05, 0.15, 0.05);
        if (done < CRANKS) {
            who.cue(p -> Cue.glance(p, pos, Cue.Gauge.PROGRESS, (double) done / CRANKS, piece));
            return true;
        }
        ItemStack taken = Worktop.take(level, pos, WHEEL);
        List<ItemStack> parts = salvage(taken);
        // the piece lifts off the wheel and bursts into its parts (Cue.made)
        Cue.made(level, pos, List.of(new Made.Piece(taken, Worktop.spot(pos, new Vector3f()))), parts);
        Bench.deliver(level, pos, who, parts);
        level.playSound(null, pos, SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 0.8F, 0.9F);
        Cue.done(level, pos);
        who.asPlayer().ifPresent(p -> ExileXp.award(p, Skill.SMITHING, XP_PER_SALVAGE));
        return true;
    }
}
