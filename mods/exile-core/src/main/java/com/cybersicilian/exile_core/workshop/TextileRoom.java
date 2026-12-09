package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.station.StationLadder;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The textile room (#1188, docs/workshops.md): Tailoring's room, with Chipped's loom table as its hub (#2413: the
 * vanilla loom is cut). The table's sides weave banners (each pattern woven pays Tailoring, {@code world/TableSides},
 * {@code mixin/LoomResultMixin}); the room is what touches it, or touches a block that does, by the workshop tags
 * {@code exile_core:workshop/textile/*}: Amendments' dye cauldron ({@value #VAT}), Let's Do's sewing kit, and storage. The room's one help: an item
 * dyed by hand at a dye vat in a room with a loom pays Tailoring XP ({@code mixin/DyeVatMixin}, the act
 * {@code exile_core:dye_vat}). Mixing dye into the water pays nothing; only dyeing a thing does.
 *
 * <p>Twilight Forest's drying racks join too ({@value #RACK}, #2676), and the loom table is the room's process hub
 * ({@link TextilePanel}, {@link TextileHub}): a pick of leather, rawhide or a rug sends a courier to hang the hide on a
 * rack near the loom, take it when the rack has dried it in its own time, and set it on the shelf by the loom. A dyed
 * pick (#2740, {@link TextileDye}) is carried to a vat holding its dye and dyed there through the vat's own use first.
 */
public final class TextileRoom {
    public static final String DOMAIN = "textile";
    public static final String LOOM = "loom", VAT = "vat", RACK = "rack";
    public static final TagKey<Block> VATS =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "workshop/textile/" + VAT));
    /** The act_xp row a dyeing in the room pays. */
    public static final ResourceLocation DYE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "dye_vat");

    private TextileRoom() {}

    /** The room around {@code at}, a loom or any block of the room. */
    public static Workshop.Layout room(Level level, BlockPos at) {
        return WorkshopScanner.room(level, at, DOMAIN);
    }

    /**
     * {@code p} dyed something by hand at {@code vat} (a block in {@code state}): a dye vat in a room with a loom pays
     * the {@link #DYE} act. Returns whether it paid.
     */
    public static boolean dyed(ServerPlayer p, Level level, BlockPos vat, BlockState state) {
        if (TextileDye.courier(p) || !state.is(VATS) || !room(level, vat).has(LOOM)) return false;   // the hub pays its picker itself (#2740)
        return ActXpTable.award(p, DYE, null, 0) > 0;
    }

    /**
     * The grade work {@code p} does at the loom table at {@code loom} comes out at (#2135, exile/station_ladders/textile.json):
     * the tier its room carries, no higher than their act allows, one grade lower per ten Tailoring levels short. Plain
     * off the ladder.
     */
    public static ForgeQuality grade(ServerLevel level, BlockPos loom, ServerPlayer p) {
        ResourceLocation station = BuiltInRegistries.BLOCK.getKey(level.getBlockState(loom).getBlock());
        return StationTiers.at(level, loom, station)
                .map(s -> s.ladder().grade(s.built(), s.usable(p), s.skillLevel(p)))
                .orElse(ForgeQuality.PLAIN);
    }

    /**
     * One more of a pick the loom's room finished for {@code picker}, by the chance its grade gives (finer work wastes
     * less: Fine 10%, Superior 20%, Masterwork 30%); empty when none, or when the picker is away.
     */
    static ItemStack spare(ServerLevel level, BlockPos loom, @Nullable UUID picker, ItemStack made) {
        ServerPlayer p = picker == null ? null : level.getServer().getPlayerList().getPlayer(picker);
        if (p == null || made.isEmpty() || made.getMaxStackSize() <= 1) return ItemStack.EMPTY;
        return level.random.nextDouble() < StationLadder.extraChance(grade(level, loom, p)) ? made.copyWithCount(1) : ItemStack.EMPTY;
    }
}
