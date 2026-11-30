package io.github.stainlessstasis.manifold.port;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.jetbrains.annotations.Nullable;

/**
 * 1.21.1 port (FORK.md): 26.1's {@code IMenuProviderExtension.writeClientSideData}. NeoForge 21.1 takes the extra
 * data as a writer passed to {@code openMenu}, so open such menus through {@link #open}.
 */
public interface MenuDataProvider extends MenuProvider {
    void writeClientSideData(@Nullable AbstractContainerMenu menu, RegistryFriendlyByteBuf buf);

    static void open(Player player, MenuDataProvider provider) {
        player.openMenu(provider, buf -> provider.writeClientSideData(null, buf));
    }
}
