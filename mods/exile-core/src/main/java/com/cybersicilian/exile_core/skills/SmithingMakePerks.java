package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.AnvilBlock;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Smithing's Make perks (#1819), following {@link ArmourPadding}'s inventory-work and anvil patterns:
 * <ul>
 *   <li><b>Field Rivets</b> ({@code smithing.field_rivets}): right-click any metal nugget onto damaged armour in
 *       inventory to rivet-repair 25% of its durability in the field.</li>
 *   <li><b>Layering</b> ({@code smithing.layering}): right-click chains onto an armour piece to layer mail beneath
 *       it; each layered piece reduces incoming physical damage by 2.5% (up to 10% for a full suit).</li>
 *   <li><b>Tempered Shell</b> ({@code smithing.tempered_shell}): while wearing armour, reduces armour-piercing damage
 *       by 10% and cushions armour wear on heavy hits.</li>
 *   <li><b>Maker's Mark</b> ({@code smithing.maker_s_mark}): sneak-use an anvil with a piece of gear in hand to sign
 *       it with your maker's mark (shown on tooltip and cushions wear when carried by its maker).</li>
 * </ul>
 */
public final class SmithingMakePerks {
    public static final String FIELD_RIVETS = "smithing.field_rivets", LAYERING = "smithing.layering",
            TEMPERED_SHELL = "smithing.tempered_shell", MAKER_S_MARK = "smithing.maker_s_mark";
    public static final TagKey<Item> NUGGETS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "nuggets"));
    static final String LAYERED_KEY = "exile_layered", MAKER_NAME_KEY = "exile_maker_name", MAKER_UUID_KEY = "exile_maker_uuid";

    private SmithingMakePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(SmithingMakePerks::onStacked);
        NeoForge.EVENT_BUS.addListener(SmithingMakePerks::onAnvilMark);
        NeoForge.EVENT_BUS.addListener(SmithingMakePerks::onDamage);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            NeoForge.EVENT_BUS.addListener(SmithingMakePerks::onTooltip);
        }
    }

    /** Whether {@code stack} carries layered mail under plate. */
    public static boolean layered(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(LAYERED_KEY);
    }

    /** The maker's name stamped on {@code stack}, or empty if unmarked. */
    public static String makerName(ItemStack stack) {
        if (stack.isEmpty()) return "";
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(MAKER_NAME_KEY);
    }

    /** Field Rivets and Layering: right-click nuggets or chain onto armour in inventory. */
    private static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !NicheActs.real(p) || !e.getSlot().allowModification(p)) return;
        ItemStack armour = e.getStackedOnItem();
        ItemStack carried = e.getCarriedItem();
        if (!(armour.getItem() instanceof ArmorItem) || armour.getCount() != 1 || carried.isEmpty()) return;

        // Field Rivets: metal nugget repairs 25% of damaged armour in the field
        if (carried.is(NUGGETS) && ExileSkills.has(p, FIELD_RIVETS)) {
            e.setCanceled(true);
            if (!armour.isDamaged()) {
                Cue.no(p, Why.DONE);
                return;
            }
            int repair = Math.max(1, armour.getMaxDamage() / 4);
            armour.setDamageValue(Math.max(0, armour.getDamageValue() - repair));
            if (!p.getAbilities().instabuild) carried.shrink(1);
            e.getSlot().setChanged();
            ExileXp.awardFirst(p, Skill.SMITHING, 3.0, "rivets:" + BuiltInRegistries.ITEM.getKey(armour.getItem()));
            p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.5F, 1.5F);
            return;
        }

        // Layering: chain layered beneath armour stacks physical protection
        if (carried.is(Items.CHAIN) && ExileSkills.has(p, LAYERING)) {
            e.setCanceled(true);
            if (layered(armour)) {
                Cue.no(p, Why.DONE);
                return;
            }
            CustomData.update(DataComponents.CUSTOM_DATA, armour, tag -> tag.putBoolean(LAYERED_KEY, true));
            if (!p.getAbilities().instabuild) carried.shrink(1);
            e.getSlot().setChanged();
            ExileXp.awardFirst(p, Skill.SMITHING, 5.0, "layering:" + BuiltInRegistries.ITEM.getKey(armour.getItem()));
            p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.PLAYERS, 0.8F, 1.0F);
        }
    }

    /** Maker's Mark: sneak-use an anvil with a piece of gear to stamp your maker's mark on it. */
    private static void onAnvilMark(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)
                || !(e.getLevel().getBlockState(e.getPos()).getBlock() instanceof AnvilBlock)) return;
        ItemStack held = p.getMainHandItem();
        if (held.isEmpty() || !held.isDamageableItem() || !ExileSkills.has(p, MAKER_S_MARK)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!makerName(held).isEmpty()) {
            Cue.no(p, e.getPos(), Why.DONE);
            return;
        }
        String name = p.getGameProfile().getName();
        String uuid = p.getUUID().toString();
        CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> {
            tag.putString(MAKER_NAME_KEY, name);
            tag.putString(MAKER_UUID_KEY, uuid);
        });
        ExileXp.awardFirst(p, Skill.SMITHING, 6.0, "mark:" + BuiltInRegistries.ITEM.getKey(held.getItem()));
        p.level().playSound(null, e.getPos(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.7F, 1.3F);
        Cue.done(p.serverLevel(), e.getPos());
    }

    /** Layering, Tempered Shell, and Maker's Mark combat mitigation & wear cushioning. */
    private static void onDamage(LivingDamageEvent.Pre e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        float dmg = e.getNewDamage();
        if (dmg <= 0) return;
        int layeredPieces = 0;
        int wornPieces = 0;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack piece = p.getItemBySlot(slot);
            if (piece.isEmpty()) continue;
            wornPieces++;
            if (layered(piece)) layeredPieces++;
            // Maker's Mark & Tempered Shell cushion 1 point of wear back on worn pieces
            if (piece.isDamaged() && (ExileSkills.has(p, TEMPERED_SHELL)
                    || p.getUUID().toString().equals(piece.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                    .copyTag().getString(MAKER_UUID_KEY))) && p.getRandom().nextFloat() < 0.25F) {
                piece.setDamageValue(Math.max(0, piece.getDamageValue() - 1));
            }
        }
        if (layeredPieces > 0 && !e.getSource().is(DamageTypeTags.BYPASSES_ARMOR)) {
            dmg *= (1.0F - Math.min(0.10F, layeredPieces * 0.025F));
        }
        if (wornPieces > 0 && e.getSource().is(DamageTypeTags.BYPASSES_ARMOR) && ExileSkills.has(p, TEMPERED_SHELL)) {
            dmg *= 0.90F;
        }
        if (dmg != e.getNewDamage()) e.setNewDamage(dmg);
    }

    private static void onTooltip(ItemTooltipEvent e) {
        ItemStack stack = e.getItemStack();
        if (layered(stack)) {
            e.getToolTip().add(Component.translatable("exile_core.smithing.layered").withStyle(ChatFormatting.GRAY));
        }
        String maker = makerName(stack);
        if (!maker.isEmpty()) {
            e.getToolTip().add(Component.translatable("exile_core.smithing.makers_mark", maker).withStyle(ChatFormatting.GOLD));
        }
    }
}
