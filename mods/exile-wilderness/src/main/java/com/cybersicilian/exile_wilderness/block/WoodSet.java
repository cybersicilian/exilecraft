package com.cybersicilian.exile_wilderness.block;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SignItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A whole wood family, every member a vanilla wood has (logical completion): log, wood and their stripped forms,
 * planks, stairs, slab, fence and gate, door, trapdoor, pressure plate, button, sign, hanging sign, boat and chest
 * boat. Each member copies its vanilla twin's properties ({@code base}: "spruce", "oak", "cherry" ...), recoloured on
 * the map. Every Compat builds the other mods' wood blocks from these, so a set needs no per-mod work.
 *
 * <p>General: it knows nothing of any wood but the names it is given. The boat type comes from a Boat.Type enum
 * extension (META-INF/enumextensions.json, {@link WildBoats}); sign block entities and the sign atlas are told of
 * every set by {@link #addSignBlocks} and the client's setup. Its data and art are generated
 * (tools/wood/gen_woods.py, tools/textures).
 */
public final class WoodSet {
    private static final List<WoodSet> ALL = new ArrayList<>();

    public final String name;
    public final BlockSetType setType;
    public final WoodType type;
    public final DeferredBlock<StrippableLogBlock> strippedLog;
    public final DeferredBlock<StrippableLogBlock> log;
    public final DeferredBlock<StrippableLogBlock> strippedWood;
    public final DeferredBlock<StrippableLogBlock> wood;
    public final DeferredBlock<Block> planks;
    public final DeferredBlock<StairBlock> stairs;
    public final DeferredBlock<SlabBlock> slab;
    public final DeferredBlock<FenceBlock> fence;
    public final DeferredBlock<FenceGateBlock> fenceGate;
    public final DeferredBlock<DoorBlock> door;
    public final DeferredItem<DoubleHighBlockItem> doorItem;
    public final DeferredBlock<TrapDoorBlock> trapdoor;
    public final DeferredBlock<PressurePlateBlock> pressurePlate;
    public final DeferredBlock<ButtonBlock> button;
    public final DeferredBlock<StandingSignBlock> sign;
    public final DeferredBlock<WallSignBlock> wallSign;
    public final DeferredItem<SignItem> signItem;
    public final DeferredBlock<CeilingHangingSignBlock> hangingSign;
    public final DeferredBlock<WallHangingSignBlock> wallHangingSign;
    public final DeferredItem<HangingSignItem> hangingSignItem;
    public final DeferredItem<BoatItem> boat;
    public final DeferredItem<BoatItem> chestBoat;

    /**
     * Registers the family {@code <namespace>:<name>_*} on the given registers.
     *
     * @param base     the vanilla wood whose members' properties each member copies (sounds, strength, flammability)
     * @param bark     the map colour of the log's and wood's bark, or null for the base's
     * @param timber   the map colour of everything cut from it, or null for the base's
     * @param boatType the boat type from the enum extension, read when the boat items are built
     */
    public WoodSet(DeferredRegister.Blocks blocks, DeferredRegister.Items items, String namespace, String name, String base,
                   @Nullable MapColor bark, @Nullable MapColor timber,
                   Supplier<Boat.Type> boatType) {
        this.name = name;
        this.setType = BlockSetType.register(new BlockSetType(namespace + ":" + name));
        this.type = WoodType.register(new WoodType(namespace + ":" + name, setType));
        Members m = new Members(blocks, items, base);

        strippedLog = m.block("stripped_" + name + "_log", () -> new StrippableLogBlock(m.copy("stripped_%s_log", timber), null));
        log = m.block(name + "_log", () -> new StrippableLogBlock(m.copy("%s_log", bark), strippedLog));
        strippedWood = m.block("stripped_" + name + "_wood", () -> new StrippableLogBlock(m.copy("stripped_%s_wood", timber), null));
        wood = m.block(name + "_wood", () -> new StrippableLogBlock(m.copy("%s_wood", bark), strippedWood));
        planks = m.block(name + "_planks", () -> new Block(m.copy("%s_planks", timber)));
        stairs = m.block(name + "_stairs", () -> new StairBlock(planks.get().defaultBlockState(), m.copy("%s_stairs", timber)));
        slab = m.block(name + "_slab", () -> new SlabBlock(m.copy("%s_slab", timber)));
        fence = m.block(name + "_fence", () -> new FenceBlock(m.copy("%s_fence", timber)));
        fenceGate = m.block(name + "_fence_gate", () -> new FenceGateBlock(type, m.copy("%s_fence_gate", timber)));
        door = blocks.register(name + "_door", () -> new DoorBlock(setType, m.copy("%s_door", timber)));
        doorItem = items.register(name + "_door", () -> new DoubleHighBlockItem(door.get(), new Item.Properties()));
        trapdoor = m.block(name + "_trapdoor", () -> new TrapDoorBlock(setType, m.copy("%s_trapdoor", timber)));
        pressurePlate = m.block(name + "_pressure_plate", () -> new PressurePlateBlock(setType, m.copy("%s_pressure_plate", timber)));
        button = m.block(name + "_button", () -> new ButtonBlock(setType, 30, m.copy("%s_button", timber)));

        sign = blocks.register(name + "_sign", () -> new StandingSignBlock(type, m.copy("%s_sign", timber)));
        wallSign = blocks.register(name + "_wall_sign", () -> new WallSignBlock(type, m.copy("%s_wall_sign", timber)));
        signItem = items.register(name + "_sign",
                () -> new SignItem(new Item.Properties().stacksTo(16), sign.get(), wallSign.get()));
        hangingSign = blocks.register(name + "_hanging_sign",
                () -> new CeilingHangingSignBlock(type, m.copy("%s_hanging_sign", timber)));
        wallHangingSign = blocks.register(name + "_wall_hanging_sign",
                () -> new WallHangingSignBlock(type, m.copy("%s_wall_hanging_sign", timber)));
        hangingSignItem = items.register(name + "_hanging_sign",
                () -> new HangingSignItem(hangingSign.get(), wallHangingSign.get(), new Item.Properties().stacksTo(16)));

        boat = items.register(name + "_boat", () -> new BoatItem(false, boatType.get(), new Item.Properties().stacksTo(1)));
        chestBoat = items.register(name + "_chest_boat", () -> new BoatItem(true, boatType.get(), new Item.Properties().stacksTo(1)));
        ALL.add(this);
    }

    /** Every set made so far, in order. */
    public static List<WoodSet> all() {
        return Collections.unmodifiableList(ALL);
    }

    /** Lets the vanilla sign and hanging sign block entities (and so their renderers) accept every set's signs. */
    public static void addSignBlocks() {
        List<Block> signs = new ArrayList<>(), hanging = new ArrayList<>();
        for (WoodSet s : ALL) {
            signs.add(s.sign.get());
            signs.add(s.wallSign.get());
            hanging.add(s.hangingSign.get());
            hanging.add(s.wallHangingSign.get());
        }
        BlockEntityType.SIGN.validBlocks =
                with(BlockEntityType.SIGN.validBlocks, signs);
        BlockEntityType.HANGING_SIGN.validBlocks =
                with(BlockEntityType.HANGING_SIGN.validBlocks, hanging);
    }

    private static Set<Block> with(Set<Block> blocks, List<Block> more) {
        Set<Block> out = new HashSet<>(blocks);
        out.addAll(more);
        return Set.copyOf(out);
    }

    /** The registers and the vanilla base a set's members copy from. */
    private record Members(DeferredRegister.Blocks blocks, DeferredRegister.Items items, String base) {
        BlockBehaviour.Properties copy(String pattern, @Nullable MapColor colour) {
            Block twin = BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(String.format(pattern, base)));
            BlockBehaviour.Properties p = BlockBehaviour.Properties.ofFullCopy(twin);
            return colour == null ? p : p.mapColor(colour);
        }

        <B extends Block> DeferredBlock<B> block(String id, Supplier<B> factory) {
            DeferredBlock<B> b = blocks.register(id, factory);
            items.registerSimpleBlockItem(b);
            return b;
        }
    }
}
