package com.cybersicilian.exile_wilderness.block.trap;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The pack's structure traps (#1878; Ian, 2026-12-11: "create new magical, electrical, or mechanical traps using other
 * systems"). Structures from other mods build their traps of vanilla redstone parts the pack cut; the structure rewrite
 * swaps each for a trap of the pack's own (data/exile_wilderness/exile/structure_rewrites/traps.json), so a temple's
 * arrow corridor still fires but nobody carries a dispenser home. A trap works as the part it replaces, drops nothing
 * of itself when broken, and has the pack's verb on it: it is <b>disarmed</b> with the tool of the system it is built on
 * (a mechanical trap with a wrench, a magical one with a wand), after which it never fires again.
 *
 * <p>The pattern for the rest (pistons and crushers, droppers, crafters): extend the vanilla part, add {@link #DISARMED},
 * give it a disarming tag, swap it in by the rewrite, and take the part off gen_ledger_swaps.py's DENY.
 */
public final class Traps {
    /** A disarmed trap stays where it is and never fires again. */
    public static final BooleanProperty DISARMED = BooleanProperty.create("disarmed");

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileWilderness.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileWilderness.MODID);

    /** Mechanical: a spring-loaded dart trap in place of a dispenser; shoots or pours what it holds on a pulse. */
    public static final DeferredBlock<DartTrapBlock> DART_TRAP = BLOCKS.register("dart_trap",
            () -> new DartTrapBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DISPENSER).noLootTable()));
    /** Magical: a carved warding eye in place of an observer; wakes and pulses when what it watches changes. */
    public static final DeferredBlock<WardingEyeBlock> WARDING_EYE = BLOCKS.register("warding_eye",
            () -> new WardingEyeBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OBSERVER).noLootTable()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DartTrapBlockEntity>> DART_TRAP_ENTITY =
            BLOCK_ENTITIES.register("dart_trap", () -> BlockEntityType.Builder.of(DartTrapBlockEntity::new, DART_TRAP.get()).build(null));

    /** What disarms a mechanical trap: a wrench (Create's, and any in {@code #c:tools/wrench}). */
    public static final TagKey<Item> DISARMS = TagKey.create(Registries.ITEM, ExileWilderness.id("disarms_traps"));
    /** What dispels a magical trap: a wand of the pack's magic (Botania's wand of the forest, Ars Nouveau's dominion wand). */
    public static final TagKey<Item> DISPELS = TagKey.create(Registries.ITEM, ExileWilderness.id("dispels_wards"));

    private Traps() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }

    /**
     * Disarms the trap at {@code pos} when {@code stack} is in {@code tool}, with {@code sound}; otherwise passes the use on.
     */
    static ItemInteractionResult disarm(ItemStack stack, BlockState state, Level level, BlockPos pos, TagKey<Item> tool, SoundEvent sound) {
        if (!stack.is(tool) || state.getValue(DISARMED)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(DISARMED, true), 3);
            level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.gameEvent(null, GameEvent.BLOCK_CHANGE, pos);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
