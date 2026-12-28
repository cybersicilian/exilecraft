package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.cybersicilian.exile_core.multiblock.BlueprintLabel;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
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
    record Offer(UUID token, UUID sender, String from, ResourceLocation design, String name) {}
    List<Offer> offers();
    boolean canShare();
    void requestRecipients();
    List<GameProfile> offlineRecipients();
    void share(ResourceLocation design, UUID recipient);
    void answer(UUID token, boolean accept);
    void paste();
    void capture();
    boolean confirm();
    BlockState state(ResourceLocation design, char symbol);
    boolean canFile();
    BlueprintLabel label(ResourceLocation design);
    void file(ResourceLocation design, BlueprintLabel label);
    void export(FrameGuide frame, Component name);
    Component status();
    void reset();
    interface Matcher { boolean matches(char symbol, BlockState state, Direction facing); }
    Matcher bind(ResourceLocation id);
}
