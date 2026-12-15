package com.cybersicilian.exile_wilderness.world.motif;

import com.cybersicilian.exile_core.world.decor.WoodPieces;
import com.cybersicilian.exile_core.world.structure.PieceView;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WoolCarpetBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * A fence post on a floor capped by a shut trapdoor, a pressure plate or a carpet is a table: Handcrafted's table of
 * the cap's wood (else the post's) where the post stood, with a carpet's colour as its cloth. Posts side by side join
 * into one long table, shaped as Handcrafted shapes it. A capped post railed to a bare fence is a railing's newel, and
 * a cap with more post above it is part of a pillar; both stay. 1,213 caps in the pack's templates (2026-12-02 scan).
 */
final class Tables implements Motif {
    private static final List<String> TABLE = List.of("handcrafted:{wood}_table", "everycomp:hc/{ns}/{wood}_table",
            "mcwfurnitures:{wood}_table", "furniture:{wood}_desk");

    @Override
    public String id() {
        return "table";
    }

    @Override
    public boolean starts(BlockState template) {
        Block block = template.getBlock();
        return block instanceof TrapDoorBlock || block instanceof BasePressurePlateBlock || block instanceof CarpetBlock;
    }

    @Override
    public void apply(PieceView view, BlockPos top, BlockState cap) {
        BlockPos leg = top.below();
        if (!isLeg(view, leg)) {
            return;
        }
        Optional<Block> table = WoodPieces.find(cap.getBlock(), TABLE);
        if (table.isEmpty()) {
            table = WoodPieces.find(view.at(leg).getBlock(), TABLE);
        }
        table.ifPresent(block -> {
            BlockState state = PieceView.with(block.defaultBlockState(), "shape", shape(view, leg));
            if (cap.getBlock() instanceof WoolCarpetBlock carpet) {
                state = PieceView.with(state, "color", carpet.getColor().getSerializedName());
            }
            view.put(leg, state);
            view.put(top, Blocks.AIR.defaultBlockState());
        });
    }

    /** A capped fence post on a floor, whose fence neighbours are all capped posts too. */
    private static boolean isLeg(PieceView view, BlockPos leg) {
        if (!capped(view, leg) || !view.isSet(leg.below())) {
            return false;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState next = view.at(leg.relative(side));
            if (next != null && next.getBlock() instanceof FenceBlock && !capped(view, leg.relative(side))) {
                return false;
            }
        }
        return true;
    }

    /** A fence at {@code post} with a table-top cap on it and nothing post-like or solid above the cap. */
    private static boolean capped(PieceView view, BlockPos post) {
        BlockState fence = view.at(post);
        BlockState cap = view.at(post.above());
        if (fence == null || !(fence.getBlock() instanceof FenceBlock) || cap == null || !isCap(cap)) {
            return false;
        }
        BlockState over = view.at(post.above(2));
        return !view.isSolid(post.above(2)) && (over == null || !(over.getBlock() instanceof FenceBlock));
    }

    private static boolean isCap(BlockState cap) {
        Block block = cap.getBlock();
        if (block instanceof TrapDoorBlock) {
            return !cap.getValue(TrapDoorBlock.OPEN) && cap.getValue(TrapDoorBlock.HALF) == Half.BOTTOM;
        }
        return block instanceof BasePressurePlateBlock || block instanceof CarpetBlock;
    }

    /** Handcrafted 4.0.3's {@code TableBlock.getShape}, from which sides the leg has neighbouring legs. */
    private static String shape(PieceView view, BlockPos leg) {
        boolean n = isLeg(view, leg.north());
        boolean e = isLeg(view, leg.east());
        boolean s = isLeg(view, leg.south());
        boolean w = isLeg(view, leg.west());
        if (n && e && s && w) return "center";
        if (n && e && s) return "west_center";
        if (n && e && w) return "south_center";
        if (n && s && w) return "east_center";
        if (e && s && w) return "north_center";
        if (n && s) return "east_west_center";
        if (e && w) return "north_south_center";
        if (n && e) return "south_west_corner";
        if (e && s) return "north_west_corner";
        if (s && w) return "north_east_corner";
        if (w && n) return "south_east_corner";
        if (n) return "north_side";
        if (e) return "east_side";
        if (s) return "south_side";
        if (w) return "west_side";
        return "single";
    }
}
