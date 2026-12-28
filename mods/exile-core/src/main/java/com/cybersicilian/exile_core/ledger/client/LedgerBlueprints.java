package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.multiblock.FrameGuide;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/** Optional drafting provider. The guide and its private hologram work without a robotics mod. */
public interface LedgerBlueprints {
    void refresh();
    List<FrameGuide> designs();
    boolean personal(ResourceLocation id);
    boolean atBench();
    void draft(ResourceLocation id);
    FrameGuide resolve(ResourceLocation id);
    void paste();
    void capture();
    boolean confirm();
    boolean preview(LedgerCtx ctx, FrameGuide frame, int top, int bottom);
    void export(FrameGuide frame, Component name);
    Component status();
    void reset();
    interface Matcher { boolean matches(char symbol, BlockState state, Direction facing); }
    Matcher bind(ResourceLocation id);
}
