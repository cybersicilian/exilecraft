package com.cybersicilian.exile_genomics;

import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * A holder's tooltip lines, read through the loupe (docs/holders.md): with a Breeder's Loupe carried, each seed line
 * says what its genes show ("Bountiful, Brisk", "Wild type"; "Unbred" for a landrace not yet planted), so look-alike
 * lines read apart. Only the client's own player is asked; on a server it says nothing.
 */
public final class SeedLines {
    private SeedLines() {}

    public static Component note(ItemStack seed) {
        if (!FMLEnvironment.dist.isClient()) return null;
        Player player = Client.player();
        if (player == null || !BreedersLoupe.carried(player) || !seed.is(net.minecraft.tags.ItemTags.create(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ExileGenomics.MODID, "packetable")))) return null;
        return GenomeKind.get(player.level().registryAccess(), GenomeKind.CROP).map(kind -> {
            Optional<com.cybersicilian.exile.rules.genome.Genome> g = CropGenetics.seedGenome(seed);
            return g.isPresent() ? GenomeText.summary(kind.set(), g.get()) : (Component) Component.translatable("exile_genomics.unbred");
        }).orElse(null);
    }

    /** Kept apart so a server never loads the client class. */
    private static final class Client {
        static Player player() {
            return net.minecraft.client.Minecraft.getInstance().player;
        }
    }
}
