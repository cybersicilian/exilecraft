package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.multiblock.service.ServiceWork;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.form.KeptUse;
import com.google.gson.JsonObject;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * The formed great cauldron (#2302, {@code exile/multiblocks/great_cauldron.json}): the apothecary's tier 4, Act 6. An
 * iron Cauldron walled in brick over a brick firebox round a campfire, under a gantry with a chain ladle. The vat and the
 * hearth are kept cells, so the brew map, its steps and the heat are the cauldron's own; formed, the vat bottles
 * {@link #batch} times the vials ({@code properties.great_cauldron.batch}, 3), and the Alchemy bench against it stands at
 * tier 4 (apothecary.json's {@code "formed"}). An item on the firebox goes to the hearth; an empty hand on the ladle
 * ladles the vat, as the ladle does. Unformed, the vat is a plain iron Cauldron again.
 */
public final class GreatCauldron implements FormedBehaviour {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "great_cauldron");
    public static final String VAT = "vat", HEARTH = "hearth", FIREBOX = "firebox", LADLE = "ladle";
    static final GreatCauldron INSTANCE = new GreatCauldron();

    private GreatCauldron() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) { FormBehaviours.register(ID, INSTANCE); }
    }

    /**
     * How many batches the cauldron at {@code pos} bottles: the definition's batch when it is the vat of a formed great
     * cauldron (its master is a block away, corners too), else 1.
     */
    public static int batch(Level level, BlockPos pos) {
        return machineOf(level, pos).map(m -> batchSize() + Math.min(3,
                ServiceWork.stats(m).jobs() - 1)).orElse(1);
    }

    /** The definition's {@code properties.great_cauldron.batch}, 3 when unset; 1 at least. */
    static int batchSize() {
        return Math.max(1, MultiblockTable.INSTANCE.get(ID)
                .map(d -> GsonHelper.getAsJsonObject(d.properties(), "great_cauldron", new JsonObject()))
                .map(o -> GsonHelper.getAsInt(o, "batch", 3)).orElse(3));
    }

    /** The formed great cauldron whose vat is the cauldron at {@code pos}, if any. */
    static Optional<FormedMachine> machineOf(Level level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            Optional<FormedMachine> m = FormedParts.master(level, p).<FormedMachine>map(x -> x)
                    .filter(x -> ID.equals(x.definition()))
                    .filter(x -> KeptUse.pos(x, VAT).filter(pos::equals).isPresent());
            if (m.isPresent()) return m;
        }
        return Optional.empty();
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (FIREBOX.equals(part) && !stack.isEmpty()) return KeptUse.item(m, HEARTH, player, hand, stack, hit);
        if (!LADLE.equals(part) || !stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        Optional<BlockPos> vat = KeptUse.pos(m, VAT);
        if (vat.isEmpty() || !(m.level().getBlockEntity(vat.get()) instanceof AlchemistCauldronBlockEntity be))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(player instanceof ServerPlayer sp)) return ItemInteractionResult.SUCCESS;
        Component msg = be.ladle(sp);
        m.level().playSound(null, vat.get(), SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.6f, 1f);
        if (msg != null) AlchemistCauldronBlock.react(sp, vat.get(), msg);
        return ItemInteractionResult.CONSUME;
    }
}
