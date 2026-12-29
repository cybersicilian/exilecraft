package com.cybersicilian.exile_legends.emporium;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;

/** Structure-only fittings. The archive owns the interactions, so no inventories or borrowed boss triggers. */
enum HouseFitting {
    STACK(SoundType.WOOD, Shapes.block(), 0),
    DIRECTORY(SoundType.WOOD, Block.box(1, 0, 1, 15, 16, 15), 5),
    DESK(SoundType.WOOD, Shapes.block(), 0),
    SCALES(SoundType.METAL, Block.box(1, 0, 3, 15, 15, 13), 4),
    BELL(SoundType.METAL, Block.box(1, 0, 3, 15, 16, 13), 0),
    HEADSTONE(SoundType.STONE, Block.box(1, 0, 5, 15, 16, 11), 0),
    SEAL(SoundType.WOOD, Block.box(1, 0, 1, 15, 4, 15), 0),
    LAMP(SoundType.GLASS, Shapes.block(), 14),
    PENDULUM(SoundType.AMETHYST, Block.box(5, 1, 5, 11, 16, 11), 10),
    SCREEN(SoundType.GLASS, Shapes.block(), 0);

    private final SoundType sound;
    private final VoxelShape shape;
    private final int light;
    private DeferredBlock<Block> block;

    HouseFitting(SoundType sound, VoxelShape shape, int light) {
        this.sound = sound;
        this.shape = shape;
        this.light = light;
    }

    private void define() {
        boolean invisible = this == SCREEN;
        var props = BlockBehaviour.Properties.of().strength(-1F, 3600000F).noLootTable()
                .pushReaction(PushReaction.BLOCK).sound(sound).lightLevel(s -> light);
        if (invisible || this == STACK || shape != Shapes.block()) props.noOcclusion();
        block = EmporiumInit.BLOCKS.registerBlock("boul_" + name().toLowerCase(Locale.ROOT),
                properties -> new Block(properties) {
                    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                                                           CollisionContext context) {
                        return HouseFitting.this.shape;
                    }
                    @Override protected RenderShape getRenderShape(BlockState state) {
                        return invisible ? RenderShape.INVISIBLE : RenderShape.MODEL;
                    }
                }, props);
    }

    Block block() { return block.get(); }

    static void register() {
        for (var fitting : values()) fitting.define();
    }
}
