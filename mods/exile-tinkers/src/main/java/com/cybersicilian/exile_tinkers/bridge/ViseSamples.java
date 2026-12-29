package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile_core.demo.DemoStates;
import com.cybersicilian.exile_core.demo.DemoStates.Result;
import com.cybersicilian.exile_tinkers.lapidary.GemCut;
import com.cybersicilian.exile_tinkers.registry.TinkersItems;
import com.cybersicilian.exile_tinkers.vise.Vise;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;

/** Operator-only process kits. Build real tools, and leave both the socket and stone for the player to set. */
public final class ViseSamples {
    private ViseSamples() {}

    public static void register() {
        DemoStates.register("filing_tool", player -> {
            give(player, file());
            return Result.ok("Use the file on a clamped rod.");
        });
        DemoStates.register("socket_stock", player -> {
            ItemStack sword = sword();
            ItemStack gem = matchingStone(sword);
            if (gem.isEmpty()) return Result.no("No cut stone fits the practice sword in this pack.");
            give(player, sword);
            give(player, gem);
            return Result.ok("Clamp the sword. Strike in a Sigil of Socketing before setting the stone.");
        });
    }

    static ItemStack file() {
        MaterialVariant iron = material("iron");
        return ToolBuildHandler.buildItemFromMaterials(TinkersItems.FILE.get(),
                new MaterialNBT(List.of(iron, iron, material("wood"))));
    }

    static ItemStack sword() {
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tconstruct", "sword"));
        if (!(item instanceof IModifiable tool)) return ItemStack.EMPTY;
        MaterialVariant wood = material("wood");
        return ToolBuildHandler.buildItemFromMaterials(tool, new MaterialNBT(List.of(material("iron"), wood, wood)));
    }

    static ItemStack matchingStone(ItemStack sword) {
        if (sword.isEmpty()) return ItemStack.EMPTY;
        ItemStack slotted = sword.copy();
        SocketHelper.setSockets(slotted, 1);
        return GemRegistry.INSTANCE.getValues().stream()
                .map(g -> GemCut.stamp(GemRegistry.createGemStack(g, Purity.max(g.getMinPurity(), Purity.NORMAL))))
                .filter(gem -> Vise.fitter(slotted, gem).isPresent()).findFirst().orElse(ItemStack.EMPTY);
    }

    private static MaterialVariant material(String name) {
        return MaterialVariant.of(MaterialVariantId.parse("tconstruct:" + name));
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }
}
