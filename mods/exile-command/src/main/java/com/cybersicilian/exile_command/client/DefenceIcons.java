package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile.rules.defence.Readiness;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;

/**
 * The pictures the weak points layer and the prep list draw for raid roles, their answers and the post's own needs
 * (icons before words: the words wait on hover). A turret or strongbox is the pack's own block when a raid mod tags one.
 */
final class DefenceIcons {
    private static final TagKey<Block> TURRETS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("exile_legends", "defence_turrets"));
    private static final TagKey<Block> STRONGBOXES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("exile_legends", "strongboxes"));

    private DefenceIcons() {
    }

    static ItemStack role(RaidRole r) {
        return new ItemStack(switch (r) {
            case FIGHTER -> Items.IRON_SWORD;
            case RANGED -> Items.BOW;
            case SHIELD -> Items.SHIELD;
            case BREACHER -> Items.IRON_AXE;
            case CLIMBER -> Items.LADDER;
            case SAPPER -> Items.IRON_SHOVEL;
            case FLIER -> Items.PHANTOM_MEMBRANE;
            case THIEF -> Items.BUNDLE;
            case ARSONIST -> Items.FIRE_CHARGE;
            case LANDER -> Items.OAK_BOAT;
            case ERUPTER -> Items.ROOTED_DIRT;
            case BOMBARD -> Items.TNT;
        });
    }

    static ItemStack answer(Readiness.Answer a) {
        return switch (a) {
            case GUNS -> tagged(TURRETS, Items.DISPENSER);
            case HARD_WALL -> new ItemStack(Items.STONE_BRICKS);
            case LIP -> new ItemStack(Items.STONE_BRICK_STAIRS);
            case FOOTING -> new ItemStack(Items.DEEPSLATE_BRICKS);
            case STRONGBOX -> tagged(STRONGBOXES, Items.CHEST);
            case STONE_ROOF -> new ItemStack(Items.DEEPSLATE_TILE_STAIRS);
            case SEA_WALL -> new ItemStack(Items.STONE_BRICK_WALL);
            case FLOOR -> new ItemStack(Items.SMOOTH_STONE_SLAB);
            case SORTIE -> new ItemStack(Items.CROSSBOW);
        };
    }

    /** A turret: the pack's own when a raid mod tags one. */
    static ItemStack turret() {
        return tagged(TURRETS, Items.DISPENSER);
    }

    /** A prep line's picture: its answer, or the need's own. */
    static ItemStack line(Readiness.Line l) {
        return switch (l.need()) {
            case ANSWER -> answer(l.answer());
            case DRY_TURRETS -> tagged(TURRETS, Items.DISPENSER);
            case REPAIRS -> new ItemStack(Items.BRICKS);
            case GUARDS -> new ItemStack(Items.IRON_HELMET);
            case POSTS -> new ItemStack(Items.ARMOR_STAND);
            case RALLY -> new ItemStack(Items.RED_BANNER);
        };
    }

    /** The first block in a tag, as an item, else {@code fallback}. */
    private static ItemStack tagged(TagKey<Block> tag, ItemLike fallback) {
        for (Holder<Block> b : BuiltInRegistries.BLOCK.getTagOrEmpty(tag)) {
            if (b.value().asItem() != Items.AIR) return new ItemStack(b.value());
        }
        return new ItemStack(fallback);
    }

    /** An item drawn at half size (8 px) with its top-left at (x, y). */
    static void small(GuiGraphics g, ItemStack stack, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.5F, 0.5F, 1);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }
}
