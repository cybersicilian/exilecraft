package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.gear.BrokenGear;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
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
 *       by up to 10% and spends each treated piece’s temper to prevent one break.</li>
 *   <li><b>Maker's Mark</b> ({@code smithing.maker_s_mark}): sneak-use an anvil with a piece of gear in hand to sign
 *       it with your maker's mark (shown on tooltip and cushions wear when carried by its maker).</li>
 *   <li><b>Articulation</b> ({@code smithing.articulation}): fitted armour joints remove armour's parkour stamina
 *       penalty ({@link com.cybersicilian.exile_core.agility.Agility#staminaCost}).</li>
 *   <li><b>Forge Welding</b> ({@code smithing.forge_welding}): right-click a metal ingot onto a weapon or tool in
 *       inventory to forge-weld an edge (+1 melee damage and 25% wear cushion).</li>
 *   <li><b>Slag Glass</b> ({@code smithing.slag_glass}): right-click slag onto a lit furnace or campfire to vitrify it
 *       into Tinted Glass (or Smooth Basalt when sneaking).</li>
 * </ul>
 */
public final class SmithingMakePerks {
    public static final String FIELD_RIVETS = "smithing.field_rivets", LAYERING = "smithing.layering",
            TEMPERED_SHELL = "smithing.tempered_shell", MAKER_S_MARK = "smithing.maker_s_mark",
            ARTICULATION = "smithing.articulation", FORGE_WELDING = "smithing.forge_welding",
            SLAG_GLASS = "smithing.slag_glass", SPARK_TEST = "smithing.spark_test",
            RINGMAKER = "smithing.ringmaker", REMELT = "smithing.remelt",
            LOST_WAX = "smithing.lost_wax_casting", ALLOY_LORE = "smithing.alloy_lore",
            BELL_FOUNDING = "smithing.bell_founding";
    public static final TagKey<Item> NUGGETS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "nuggets"));
    public static final TagKey<Item> INGOTS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "ingots"));
    public static final TagKey<Item> SLAG = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "slag"));
    static final String LAYERED_KEY = "exile_layered", MAKER_NAME_KEY = "exile_maker_name", MAKER_UUID_KEY = "exile_maker_uuid",
            FORGE_WELDED_KEY = "exile_forge_welded";

    private static final String TEMPERED = "exile_tempered_shell";

    public static boolean tempered(ItemStack item) {
        return item.getItem() instanceof ArmorItem && PerkAction.tag(item).getBoolean(TEMPERED);
    }

    /** Spend this piece's temper at the breaking point, leaving one last serviceable point. */
    public static boolean saveShell(ItemStack item) {
        if (!tempered(item) || !item.isDamageableItem() || BrokenGear.isBroken(item)) return false;
        CustomData.update(DataComponents.CUSTOM_DATA, item, tag -> tag.remove(TEMPERED));
        item.setDamageValue(item.getMaxDamage() - 1);
        return true;
    }

    /** Spark Test ({@link #SPARK_TEST}): classifies a metal scrap by its grindstone spark signature. */
    public static String sparkClass(ItemStack stack) {
        if (stack.isEmpty()) return "";
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (path.contains("steel") || path.contains("netherite") || path.contains("carbide") || path.contains("titanium")) return "high_carbon";
        if (path.contains("gold") || path.contains("silver") || path.contains("platinum") || path.contains("electrum")) return "precious";
        if (path.contains("brass") || path.contains("bronze") || path.contains("manyullyn") || path.contains("alloy")) return "alloy";
        if (stack.is(INGOTS) || stack.is(NUGGETS) || path.contains("iron") || path.contains("copper") || path.contains("tin") || path.contains("zinc")) return "base";
        return "";
    }

    /** Remelt ({@link #REMELT}): determines the recovered ingot stack when remelting a flawed/damaged metal tool or armour piece. */
    public static ItemStack remeltYield(ItemStack gear) {
        if (gear.isEmpty() || !gear.isDamageableItem()) return ItemStack.EMPTY;
        String path = BuiltInRegistries.ITEM.getKey(gear.getItem()).getPath();
        if (!BuiltInRegistries.ITEM.getKey(gear.getItem()).getNamespace().equals("minecraft")) return ItemStack.EMPTY;
        if (!path.matches("(iron|golden|chainmail)_(sword|shovel|pickaxe|hoe|axe|boots|leggings|chestplate|helmet)")) return ItemStack.EMPTY;
        Item metal = path.startsWith("golden_") ? Items.GOLD_INGOT : Items.IRON_INGOT;
        return new ItemStack(metal, path.endsWith("_shovel") || path.startsWith("chainmail_") ? 1 : 2);
    }

    private SmithingMakePerks() {}

    public static void init() {
        OffhandUse.register("exile_core.ledger.offhand.shears",
                stack -> stack.is(Items.SHEARS) && HandCosts.stock(stack) && !BrokenGear.isBroken(stack));
        NeoForge.EVENT_BUS.addListener(SmithingMakePerks::onStacked);
        NeoForge.EVENT_BUS.addListener(SmithingMakePerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(SmithingMakePerks::onDamage);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            NeoForge.EVENT_BUS.addListener(SmithingMakePerks::onTooltip);
        }
    }

    /** Whether {@code stack} carries layered mail under plate. */
    public static boolean layered(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(LAYERED_KEY);
    }

    /** Whether {@code stack} carries a forge-welded edge ({@link #FORGE_WELDING}). */
    public static boolean forgeWelded(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(FORGE_WELDED_KEY);
    }

    /** The maker's name stamped on {@code stack}, or empty if unmarked. */
    public static String makerName(ItemStack stack) {
        if (stack.isEmpty()) return "";
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(MAKER_NAME_KEY);
    }

    /** Field Rivets, Layering, and Forge Welding: right-click metal onto gear in inventory. */
    private static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !NicheActs.real(p) || !e.getSlot().allowModification(p)) return;
        ItemStack target = e.getStackedOnItem();
        ItemStack carried = e.getCarriedItem();
        if (target.getCount() != 1 || !HandCosts.stock(target) || !HandCosts.stock(carried)) return;

        // Forge Welding: metal ingot onto a damageable weapon/tool -> welded edge (+1 melee damage, wear cushion)
        if (!(target.getItem() instanceof ArmorItem) && target.isDamageableItem()
                && SmithingFieldWork.weldable(target, carried)) {
            e.setCanceled(true);
            if (forgeWelded(target)) {
                Cue.no(p, Why.DONE);
                return;
            }
            CustomData.update(DataComponents.CUSTOM_DATA, target, tag -> {
                tag.putBoolean(FORGE_WELDED_KEY, true);
                tag.putString("exile_weld_metal", BuiltInRegistries.ITEM.getKey(carried.getItem()).toString());
            });
            HandCosts.reagent(p, carried, FORGE_WELDING);
            e.getSlot().setChanged();
            ExileXp.awardFirst(p, Skill.SMITHING, 5.0, "weld:" + BuiltInRegistries.ITEM.getKey(target.getItem()));
            p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.7F, 1.15F);
            return;
        }

        if (!(target.getItem() instanceof ArmorItem) || BrokenGear.isBroken(target) || !BrokenGear.managed(target)) return;

        if (carried.is(INGOTS) && BrokenGear.fits(target, carried)
                && target.isDamageableItem() && !tempered(target) && !target.isDamaged()) {
            e.setCanceled(true);
            CustomData.update(DataComponents.CUSTOM_DATA, target, tag -> tag.putBoolean(TEMPERED, true));
            HandCosts.reagent(p, carried, TEMPERED_SHELL);
            e.getSlot().setChanged();
            return;
        }

        // Field Rivets: metal nugget repairs 25% of damaged armour in the field
        if (carried.is(NUGGETS) && ExileSkills.has(p, FIELD_RIVETS)) {
            e.setCanceled(true);
            if (!target.isDamaged()) {
                Cue.no(p, Why.DONE);
                return;
            }
            int repair = Math.max(1, target.getMaxDamage() / 4);
            target.setDamageValue(Math.max(0, target.getDamageValue() - repair));
            if (!p.getAbilities().instabuild) carried.shrink(1);
            e.getSlot().setChanged();
            ExileXp.awardFirst(p, Skill.SMITHING, 3.0, "rivets:" + BuiltInRegistries.ITEM.getKey(target.getItem()));
            p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.5F, 1.5F);
            return;
        }

        // Layering: chain layered beneath armour stacks physical protection
        if (carried.is(Items.CHAIN)) {
            e.setCanceled(true);
            if (layered(target)) {
                Cue.no(p, Why.DONE);
                return;
            }
            CustomData.update(DataComponents.CUSTOM_DATA, target, tag -> tag.putBoolean(LAYERED_KEY, true));
            HandCosts.reagent(p, carried, LAYERING);
            e.getSlot().setChanged();
            ExileXp.awardFirst(p, Skill.SMITHING, 5.0, "layering:" + BuiltInRegistries.ITEM.getKey(target.getItem()));
            p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.PLAYERS, 0.8F, 1.0F);
        }
    }

    /** Maker's Mark (sneak-use anvil) and Slag Glass (use slag on a lit furnace or campfire). */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        if (!HandCosts.stock(held) || !BuilderPlans.mayEdit(p, e.getPos())) return;
        BlockState state = e.getLevel().getBlockState(e.getPos());

        // 1. Maker's Mark: sneak-use an anvil with damageable gear to stamp your mark
        if (p.isSecondaryUseActive() && HandStations.anvil(state)
                && held.isDamageableItem() && ExileSkills.has(p, MAKER_S_MARK)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!makerName(held).isEmpty()) {
                Cue.no(p, e.getPos(), Why.DONE);
                return;
            }
            String name = p.getGameProfile().getName();
            String uuid = Characters.id(p).toString();
            CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> {
                tag.putString(MAKER_NAME_KEY, name);
                tag.putString(MAKER_UUID_KEY, uuid);
            });
            ExileXp.awardFirst(p, Skill.SMITHING, 6.0, "mark:" + BuiltInRegistries.ITEM.getKey(held.getItem()));
            p.level().playSound(null, e.getPos(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.7F, 1.3F);
            Cue.done(p.serverLevel(), e.getPos());
            return;
        }

        // 2. Slag Glass: use slag on a lit furnace or campfire -> vitrify into Tinted Glass (or Smooth Basalt when sneaking)
        if (isSlag(held) && isLitForge(state)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            int n = HandCosts.batch(p, held, SLAG_GLASS, 4);
            ItemStack out = new ItemStack(p.isSecondaryUseActive() ? Items.SMOOTH_BASALT : Items.TINTED_GLASS, n);
            held.consume(n, p);
            var glass = BuiltInRegistries.ITEM.getKey(out.getItem());
            p.getInventory().placeItemBackInInventory(out);
            ExileXp.awardFirst(p, Skill.SMITHING, 5.0, "slag_glass:" + glass);
            Cue.burst(p.serverLevel(), e.getPos().getCenter().add(0, 0.6, 0), SoundEvents.LAVA_EXTINGUISH,
                    0.5f, 1.4f, ParticleTypes.FLAME, 6);
            return;
        }

        if (!p.isSecondaryUseActive()) return;

        // 3. Spark Test: sneak-grind metal on a Grindstone to read its spark signature
        if (HandStations.grinder(state) && ExileSkills.has(p, SPARK_TEST)) {
            String sig = sparkClass(held);
            if (SmithingFieldWork.identify(p,held)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                float fill = switch (sig) {
                    case "high_carbon" -> 1.0F;
                    case "precious" -> 0.8F;
                    case "alloy" -> 0.6F;
                    default -> 0.35F;
                };
                Cue.glance(p, e.getPos(), Cue.Gauge.PROGRESS, fill, held.copyWithCount(1));
                p.serverLevel().sendParticles("high_carbon".equals(sig) ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.CRIT,
                        e.getPos().getX() + 0.5, e.getPos().getY() + 0.8, e.getPos().getZ() + 0.5, 10, 0.2, 0.2, 0.2, 0.08);
                p.level().playSound(null, e.getPos(), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.8F, 1.2F);
                ExileXp.awardFirst(p, Skill.SMITHING, 3.0, "spark_test:" + BuiltInRegistries.ITEM.getKey(held.getItem()));
                return;
            }
        }

        // 4. Ringmaker: sneak-use 4 metal nuggets on an Anvil with shears in off-hand -> knit 2 Chains
        if (HandStations.anvil(state) && held.is(NUGGETS) && held.getCount() >= 4
                && p.getOffhandItem().is(Items.SHEARS) && HandCosts.stock(p.getOffhandItem())
                && !BrokenGear.isBroken(p.getOffhandItem())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            held.consume(4, p);
            Beats.beat(p, WorkBeat.SHEAR, "smithy");
            if (!ExileSkills.has(p, RINGMAKER)) p.getOffhandItem().hurtAndBreak(1, p, EquipmentSlot.OFFHAND);
            ItemStack mail = new ItemStack(Items.CHAIN, 2);
            if (!p.getInventory().add(mail)) p.drop(mail, false);
            p.level().playSound(null, e.getPos(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.7F, 1.35F);
            Cue.done(p.serverLevel(), e.getPos());
            ExileXp.awardFirst(p, Skill.SMITHING, 4.0, "ringmaker");
            return;
        }

        // Broken plain gear yields capped scrap. Full casting recovery happens before opening a mould.
        if (isLitForge(state) && BrokenGear.isBroken(held) && !held.isEnchanted()
                && !held.has(DataComponents.CUSTOM_NAME) && !held.has(DataComponents.CONTAINER)
                && p.getOffhandItem().is(Items.SHEARS)
                && HandCosts.stock(p.getOffhandItem()) && !BrokenGear.isBroken(p.getOffhandItem())) {
            ItemStack recovered = remeltYield(held);
            if (!recovered.isEmpty()) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                if (!p.getAbilities().instabuild) held.shrink(1);
                Beats.beat(p, WorkBeat.SHEAR, "smithy");
                if (!ExileSkills.has(p, REMELT)) p.getOffhandItem().hurtAndBreak(1, p, EquipmentSlot.OFFHAND);
                var ingot = BuiltInRegistries.ITEM.getKey(recovered.getItem());
                p.getInventory().placeItemBackInInventory(recovered);
                Cue.burst(p.serverLevel(), e.getPos().getCenter().add(0, 0.5, 0), SoundEvents.LAVA_EXTINGUISH,
                        0.6F, 1.1F, ParticleTypes.FLAME, 8);
                ExileXp.awardFirst(p, Skill.SMITHING, 4.0, "remelt:" + ingot);
                return;
            }
        }

        // Bell Founding uses a full block of bell metal.
        if ((HandStations.anvil(state) || (isLitForge(state) && ExileSkills.has(p, BELL_FOUNDING)))
                && (held.is(Items.GOLD_BLOCK) || held.is(TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/bronze")))
                        || held.is(TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/brass"))))) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!p.getAbilities().instabuild) held.shrink(1);
            ItemStack bell = new ItemStack(Items.BELL);
            if (!p.getInventory().add(bell)) p.drop(bell, false);
            p.level().playSound(null, e.getPos(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.0F, 1.0F);
            Cue.done(p.serverLevel(), e.getPos());
            ExileXp.awardFirst(p, Skill.SMITHING, 6.0, "bell_founding");
        }
    }

    static boolean isSlag(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(SLAG)) return true;
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().contains("slag");
    }

    static boolean isLitForge(BlockState state) {
        if (state.getBlock() instanceof AbstractFurnaceBlock && state.hasProperty(AbstractFurnaceBlock.LIT)) {
            return state.getValue(AbstractFurnaceBlock.LIT);
        }
        if (state.getBlock() instanceof CampfireBlock && state.hasProperty(CampfireBlock.LIT)) {
            return state.getValue(CampfireBlock.LIT);
        }
        return false;
    }

    /** Layering, Tempered Shell, Maker's Mark defence, plus Forge Welding offensive edge bonus. */
    private static void onDamage(LivingDamageEvent.Pre e) {
        // Offensive: Forge Welding adds +1 melee damage and 25% wear cushion on hit
        if (e.getSource().getEntity() instanceof ServerPlayer attacker && NicheActs.real(attacker)) {
            ItemStack weapon = attacker.getMainHandItem();
            if (e.getSource().getDirectEntity() == attacker && !BrokenGear.isBroken(weapon) && forgeWelded(weapon) && e.getNewDamage() > 0) {
                e.setNewDamage(e.getNewDamage() + 1.0F);
                if (weapon.isDamaged() && attacker.getRandom().nextFloat() < 0.25F) {
                    weapon.setDamageValue(Math.max(0, weapon.getDamageValue() - 1));
                }
            }
        }
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        float dmg = e.getNewDamage();
        if (dmg <= 0) return;
        int layeredPieces = 0;
        int temperedPieces = 0;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack piece = p.getItemBySlot(slot);
            if (!(piece.getItem() instanceof ArmorItem) || BrokenGear.isBroken(piece)) continue;
            if (tempered(piece)) temperedPieces++;
            if (layered(piece)) layeredPieces++;
            // Maker's Mark & Tempered Shell cushion 1 point of wear back on worn pieces
            if (piece.isDamaged() && SmithingFieldWork.signed(p,piece) && p.getRandom().nextFloat() < 0.25F) {
                piece.setDamageValue(Math.max(0, piece.getDamageValue() - 1));
            }
        }
        if (layeredPieces > 0 && !e.getSource().is(DamageTypeTags.BYPASSES_ARMOR)) {
            dmg *= (1.0F - Math.min(0.10F, layeredPieces * 0.025F));
        }
        if (temperedPieces > 0 && e.getSource().is(DamageTypeTags.BYPASSES_ARMOR)
                && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            dmg *= 1.0F - Math.min(0.10F, temperedPieces * 0.025F);
        }
        if (dmg != e.getNewDamage()) e.setNewDamage(dmg);
    }

    private static void onTooltip(ItemTooltipEvent e) {
        ItemStack stack = e.getItemStack();
        if (tempered(stack)) e.getToolTip().add(Component.literal("Tempered Shell · 1").withStyle(ChatFormatting.GOLD));
        if (layered(stack)) {
            e.getToolTip().add(Component.translatable("exile_core.smithing.layered").withStyle(ChatFormatting.GRAY));
        }
        if (forgeWelded(stack)) {
            e.getToolTip().add(Component.translatable("exile_core.smithing.forge_welded").withStyle(ChatFormatting.AQUA));
        }
        String maker = makerName(stack);
        if (!maker.isEmpty()) {
            e.getToolTip().add(Component.translatable("exile_core.smithing.makers_mark", maker).withStyle(ChatFormatting.GOLD));
        }
    }
}
