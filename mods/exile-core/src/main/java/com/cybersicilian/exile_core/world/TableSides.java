package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Chipped's tables take the cut vanilla stations' work on their sides. The top of a table stays Chipped's carving
 * surface; a click on a side opens the vanilla menu whose station was cut: the mason table cuts stone (every
 * {@code minecraft:stonecutting} recipe, paying Masonry, #2411) and the loom table weaves banners (paying Tailoring,
 * #2413). Handcrafted's desks are the survey desk the same way: a click on a side opens the cartography menu (maps
 * copied, widened and locked, #2414). The menus' mixins ({@code MasonTableStonecutterMixin}, {@code LoomTableMixin},
 * {@code SurveyDeskMixin}) keep them open at the table,
 * and the pay is the vanilla menus' ({@code event.NicheMakes}, {@code mixin.LoomResultMixin}). Tables join by tag.
 */
public final class TableSides {
    /** Opens a cut station's menu at a table. */
    public interface Opens {
        AbstractContainerMenu open(int id, Inventory inv, ContainerLevelAccess at);
    }

    /** One kind of table: its block tag and the menu its sides open. */
    public record Side(TagKey<Block> tables, Opens menu) {
        /** Whether a menu of this side may stay open at this block (the mixins' question). */
        public boolean hosts(BlockState state) {
            return state.is(tables);
        }
    }

    public static final Side STONE = new Side(tag("mason_tables"), StonecutterMenu::new);
    public static final Side LOOM = new Side(tag("loom_tables"), LoomMenu::new);
    /** The survey desk (exile:survey_desk, #2414): a desk's sides open the cartography menu. */
    public static final Side MAP = new Side(tag("survey_desks"), CartographyTableMenu::new);
    private static final List<Side> ALL = List.of(STONE, LOOM, MAP);

    private TableSides() {}

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path));
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(TableSides::onUse);
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!e.getHitVec().getDirection().getAxis().isHorizontal()) return;
        BlockState state = e.getLevel().getBlockState(e.getPos());
        for (Side side : ALL) {
            if (!side.hosts(state)) continue;
            if (e.getEntity().isShiftKeyDown() && !e.getItemStack().isEmpty()) return; // placing a block against it
            if (!e.getLevel().isClientSide()) open(side, e.getLevel(), e.getPos(), state, e.getEntity());
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide()));
            return;
        }
    }

    private static void open(Side side, Level level, BlockPos pos, BlockState state, Player player) {
        Component title = Component.translatable(state.getBlock().getDescriptionId());
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> side.menu().open(id, inv, ContainerLevelAccess.create(level, pos)), title));
    }

    /** Whether the menu stays valid: the block at the menu's place is a table of {@code side}, within reach. */
    public static boolean valid(Side side, ContainerLevelAccess access, Player player) {
        return access.evaluate((level, pos) -> side.hosts(level.getBlockState(pos)) && player.canInteractWithBlock(pos, 4.0), false);
    }
}
