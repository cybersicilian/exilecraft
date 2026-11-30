package com.cybersicilian.exile_core.compat.weathering;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Mortar mends the cracked blocks the pack's weave added (#648). Immersive Weathering's own mortar only knows its
 * {@code Crackable} blocks (vanilla's and its own), so for every other block in {@code #immersive_weathering:cracked}
 * named {@code cracked_X} the plain twin is found by the weave's own naming rule (X, Xs, X without its s, vanilla's X;
 * {@code gen_weave.py}) and placed with the cracked block's shape. One mortar per mend.
 */
public final class WovenMends {
    static final TagKey<Block> CRACKED = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("immersive_weathering", "cracked"));
    static final ResourceLocation MORTAR = ResourceLocation.fromNamespaceAndPath("immersive_weathering", "mortar");
    private static final String PREFIX = "cracked_";
    /** Namespaces whose cracked blocks Immersive Weathering mends itself. */
    private static final List<String> IW_OWN = List.of("minecraft", "immersive_weathering");

    private WovenMends() {}

    public static void init(IEventBus game) {
        game.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            ItemStack held = e.getItemStack();
            if (!BuiltInRegistries.ITEM.getKey(held.getItem()).equals(MORTAR)) return;
            Level level = e.getLevel();
            BlockPos pos = e.getPos();
            BlockState cracked = level.getBlockState(pos);
            Optional<Block> plain = plainTwin(cracked);
            if (plain.isEmpty()) return;
            BlockState mended = plain.get().withPropertiesOf(cracked);
            if (!level.isClientSide()) {
                level.setBlockAndUpdate(pos, mended);
                if (!e.getEntity().getAbilities().instabuild) held.shrink(1);
            }
            level.playSound(e.getEntity(), pos, mended.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1, 1);
            e.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));
            e.setCanceled(true);
        });
    }

    /** The uncracked block a woven cracked block mends into, or empty when it isn't one. */
    public static Optional<Block> plainTwin(BlockState state) {
        if (!state.is(CRACKED)) return Optional.empty();
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (IW_OWN.contains(id.getNamespace()) || !id.getPath().startsWith(PREFIX)) return Optional.empty();
        String base = id.getPath().substring(PREFIX.length());
        String ns = id.getNamespace();
        for (ResourceLocation c : List.of(ResourceLocation.fromNamespaceAndPath(ns, base),
                ResourceLocation.fromNamespaceAndPath(ns, base + "s"),
                ResourceLocation.fromNamespaceAndPath(ns, base.replaceAll("s+$", "")),
                ResourceLocation.withDefaultNamespace(base))) {
            Optional<Block> b = BuiltInRegistries.BLOCK.getOptional(c);
            if (b.isPresent()) return b;
        }
        return Optional.empty();
    }
}
