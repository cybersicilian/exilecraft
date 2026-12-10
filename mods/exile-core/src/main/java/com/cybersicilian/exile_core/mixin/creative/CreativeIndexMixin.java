package com.cybersicilian.exile_core.mixin.creative;

import com.cybersicilian.exile_core.ui.client.creative.CreativeIndex;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.Util;
import net.minecraft.client.multiplayer.SessionSearchTrees;
import net.minecraft.client.searchtree.SearchTree;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.CreativeModeTabSearchRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Creative search tabs get a {@link CreativeIndex} instead of vanilla's tooltip suffix arrays. They go into NeoForge's
 * per-tab registry under the same keys, so the creative screen (and anything else that asks) searches them unchanged,
 * and they are registered as reloaders, so a language change rebuilds them as it did vanilla's. The two-argument
 * overloads call these, so every tab comes through here.
 */
@Mixin(SessionSearchTrees.class)
public abstract class CreativeIndexMixin {
    @Shadow
    private void register(SessionSearchTrees.Key key, Runnable reloader) {
        throw new AssertionError();
    }

    @Inject(method = "updateCreativeTooltips(Lnet/minecraft/core/HolderLookup$Provider;Ljava/util/List;Lnet/minecraft/client/multiplayer/SessionSearchTrees$Key;)V",
            at = @At("HEAD"), cancellable = true)
    private void exile$names(HolderLookup.Provider registries, List<ItemStack> items, SessionSearchTrees.Key key, CallbackInfo ci) {
        register(key, () -> swap(CreativeModeTabSearchRegistry.getNameSearchTree(key), build(items, CreativeIndex::names),
                f -> CreativeModeTabSearchRegistry.putNameSearchTree(key, f)));
        ci.cancel();
    }

    @Inject(method = "updateCreativeTags(Ljava/util/List;Lnet/minecraft/client/multiplayer/SessionSearchTrees$Key;)V",
            at = @At("HEAD"), cancellable = true)
    private void exile$tags(List<ItemStack> items, SessionSearchTrees.Key key, CallbackInfo ci) {
        register(key, () -> swap(CreativeModeTabSearchRegistry.getTagSearchTree(key), build(items, CreativeIndex::tags),
                f -> CreativeModeTabSearchRegistry.putTagSearchTree(key, f)));
        ci.cancel();
    }

    private static CompletableFuture<SearchTree<ItemStack>> build(List<ItemStack> items, Function<List<ItemStack>, CreativeIndex> make) {
        return CompletableFuture.<SearchTree<ItemStack>>supplyAsync(() -> make.apply(items), Util.backgroundExecutor());
    }

    /** Puts the new build in and drops the one it replaces, as vanilla does. */
    private static void swap(CompletableFuture<SearchTree<ItemStack>> old, CompletableFuture<SearchTree<ItemStack>> next,
                             Consumer<CompletableFuture<SearchTree<ItemStack>>> put) {
        put.accept(next);
        old.cancel(true);
    }
}
