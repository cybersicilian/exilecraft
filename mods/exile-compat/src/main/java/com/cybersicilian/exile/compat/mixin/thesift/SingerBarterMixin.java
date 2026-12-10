package com.cybersicilian.exile.compat.mixin.thesift;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Singer's barter (#3069): the Sift sits at Act 6, so its rewards that belong to later acts (netherite, ancient
 * debris, the netherite template, end stone, chorus) become Sift goods of its own act. The rest of its table stands.
 */
@Pseudo
@Mixin(targets = "mielon.thesift.entity.SingerBarter", remap = false)
public abstract class SingerBarterMixin {
    /**
     * A later-act reward, and the Sift good that takes its place as "id min max". Plain strings, since a class nested
     * in a mixin's package can't be loaded on its own.
     */
    @Unique
    private static final Map<Item, String> exile_compat$SWAPS = Map.of(
            Items.NETHERITE_INGOT, "the_sift:charoite 2 4",
            Items.ANCIENT_DEBRIS, "the_sift:siftite_nugget 3 6",
            Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, "the_sift:siftite_nugget 4 8",
            Items.END_STONE, "the_sift:sculkflower_seeds 2 5",
            Items.CHORUS_FLOWER, "minecraft:echo_shard 1 2");

    @Inject(method = "chooseReward", at = @At("RETURN"), cancellable = true, remap = false, require = 0, expect = 0)
    private static void exile_compat$actSix(int roll, RandomSource random, ServerLevel level, BlockPos pos,
                                            CallbackInfoReturnable<ItemStack> cir) {
        ItemStack reward = cir.getReturnValue();
        if (reward == null || reward.isEmpty()) return;
        String swap = exile_compat$SWAPS.get(reward.getItem());
        if (swap == null) return;
        String[] part = swap.split(" ");
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(part[0]));
        if (item == Items.AIR) return;
        int min = Integer.parseInt(part[1]), max = Integer.parseInt(part[2]);
        cir.setReturnValue(new ItemStack(item, min + random.nextInt(max - min + 1)));
    }
}
