package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.gear.BrokenGear;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Enchanting's table, library, and curse perks (#2421, #1819):
 * <ul>
 *   <li><b>Eterna Sense</b> ({@code enchanting.eterna_sense}): sneak-use the Arcana bench bare-handed to read its
 *       surrounding shelf ring (bookshelf count, total enchant power, and active shelf particles).</li>
 *   <li><b>Lift</b>: sneak-use with an enchanted item or book in the off hand to move its first non-curse enchantment
 *       to the main-hand item. Lift preserves its level even on worn gear.</li>
 *   <li><b>Runesmith</b> ({@code enchanting.runesmith}): sneak-use with an enchanted item in the main hand and a
 *       second enchanted item/book in the off hand to fuse a matching or compatible enchantment onto the main item at
 *       +1 bonus level for a matching enchantment or a practiced hand, once per item.</li>
 *   <li><b>Break Curse</b>: sneak-use with a cursed item to strip every curse and one other enchantment.</li>
 *   <li><b>Reroll</b>: sneak-use with any enchantable item to reroll the table's offers, once per item.</li>
 *   <li><b>Turn Curse</b> ({@code enchanting.turn_curse}): hitting a foe with a cursed weapon causes Weakness and
 *       either Slowness for Binding or Wither otherwise. The wielder keeps the curse.</li>
 *   <li><b>Curse Forge</b> ({@code enchanting.curse_forge}): sneak-use the Arcana bench holding an enchanted item
 *       with a Wither Rose, Fermented Spider Eye, or Echo Shard in the off hand to boost its first enchantment by +1
 *       in exchange for a curse drawback.</li>
 *   <li><b>Mirror Shelf</b> ({@code enchanting.mirror_shelf}): a chiseled bookshelf beside a stronger shelf
 *       mirrors that neighbour's enchant power bonus.</li>
 *   <li><b>Index</b> ({@code enchanting.index}): sneak-use a Lectern near chiseled bookshelves to pull the first
 *       stored enchanted book straight into your hand.</li>
 * </ul>
 */
public final class EnchantingPerks {
    public static final String LIFT = "enchanting.lift", BREAK_CURSE = "enchanting.break_curse", REROLL = "enchanting.reroll";
    public static final String ETERNA_SENSE = "enchanting.eterna_sense", RUNESMITH = "enchanting.runesmith",
            TURN_CURSE = "enchanting.turn_curse", CURSE_FORGE = "enchanting.curse_forge",
            MIRROR_SHELF = "enchanting.mirror_shelf", INDEX = "enchanting.index",
            BRIDGEWORK = "enchanting.bridgework", CATALOGUE = "enchanting.catalogue",
            GRAND_LIBRARY = "enchanting.grand_library";
    /** Custom-data flags for once-per-item table verbs. */
    static final String REROLLED = "exile_rerolled", RUNEFUSED = "exile_runefused", CURSE_FORGED = "exile_curse_forged",
            BRIDGE_TRAIT = "exile_bridge_trait", CATALOGUE_KEY = "exile_enchant_catalogue";
    private static final List<String> BRIDGE_MODES = List.of("edge", "ward", "reach", "haste");

    private EnchantingPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, EnchantingPerks::onTable);
        NeoForge.EVENT_BUS.addListener(EnchantingPerks::onTurnCurse);
    }

    private static net.minecraft.nbt.CompoundTag catalogue(ServerPlayer p) {
        var current = PerkAction.state(p);
        var legacy = p.getPersistentData();
        if (!current.contains(CATALOGUE_KEY) && legacy.contains(CATALOGUE_KEY)) {
            current.putString(CATALOGUE_KEY, legacy.getString(CATALOGUE_KEY));
            legacy.remove(CATALOGUE_KEY);
        }
        return current;
    }

    /** Records every enchantment on {@code stack} into the player's Enchanting Catalogue ({@link #CATALOGUE}). */
    public static int recordCatalogue(ServerPlayer p, ItemStack stack) {
        boolean studying = p.getMainHandItem().isEmpty() && p.getOffhandItem() == stack;
        if (!HandCosts.stock(stack) || !FieldObjects.mayStrip(p, stack)
                || (!studying && !ExileSkills.has(p, CATALOGUE))) return 0;
        ItemEnchantments enchs = EnchantmentHelper.getEnchantmentsForCrafting(stack);
        if (enchs.isEmpty()) return 0;
        String seen = catalogue(p).getString(CATALOGUE_KEY);
        java.util.LinkedHashSet<String> ids = new java.util.LinkedHashSet<>();
        if (!seen.isEmpty()) for (String s : seen.split(",")) if (!s.isEmpty()) ids.add(s);
        int added = 0;
        for (Holder<Enchantment> h : enchs.keySet()) {
            String key = h.unwrapKey().map(k -> k.location().toString()).orElse("");
            if (!key.isEmpty() && ids.add(key)) added++;
        }
        if (studying) {
            var choice = BookWork.selected(stack, ItemStack.EMPTY);
            if (choice != null) {
                String id = choice.getRegisteredName();
                ids.remove(id);
                ids.addFirst(id);
                p.displayClientMessage(Component.literal("Catalogue · ").append(Enchantment.getFullname(
                        choice, enchs.getLevel(choice))), true);
            }
        }
        catalogue(p).putString(CATALOGUE_KEY, String.join(",", ids));
        if (added > 0) {
            ExileXp.awardFirst(p, Skill.ENCHANTING, 3.0, "catalogue:" + ids.size());
        }
        return added;
    }

    /** All enchantment ids seen by {@code p} in their Enchanting Catalogue ({@link #CATALOGUE}). */
    public static List<String> seenEnchantments(ServerPlayer p) {
        String raw = catalogue(p).getString(CATALOGUE_KEY);
        if (raw.isEmpty()) return List.of();
        return List.of(raw.split(","));
    }

    /** Returns the Bridgework modifier trait bound onto {@code stack} ("edge", "ward", "reach", "haste", or empty). */
    public static String bridgeTrait(ItemStack stack) {
        if (stack.isEmpty()) return "";
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(BRIDGE_TRAIT);
    }

    /** Cycles the Bridgework modifier trait on an enchanted item ({@link #BRIDGEWORK}). */
    static String cycleBridgeTrait(ItemStack stack) {
        String cur = bridgeTrait(stack);
        int idx = BRIDGE_MODES.indexOf(cur);
        String next = BRIDGE_MODES.get((idx + 1) % BRIDGE_MODES.size());
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(BRIDGE_TRAIT, next));
        return next;
    }

    /**
     * Grand Library ({@link #GRAND_LIBRARY}): true when the Arcana bench has regular bookshelves, at least one
     * chiseled bookshelf, a lectern within 4 blocks, and at least 15 total enchant power.
     */
    public static boolean isGrandLibrary(ServerLevel level, BlockPos table) {
        return isGrandLibrary(level, table, false);
    }

    static boolean isGrandLibrary(ServerLevel level, BlockPos table, boolean mirror) {
        boolean hasShelf = false, hasChiseled = false, hasLectern = false;
        for (BlockPos probe : BlockPos.betweenClosed(table.offset(-4, -1, -4), table.offset(4, 2, 4))) {
            if (!level.hasChunkAt(probe)) continue;
            BlockState s = level.getBlockState(probe);
            if (s.is(Blocks.BOOKSHELF)) hasShelf = true;
            else if (s.is(Blocks.CHISELED_BOOKSHELF)) hasChiseled = true;
            else if (s.is(Blocks.LECTERN)) hasLectern = true;
        }
        return hasShelf && hasChiseled && hasLectern && scanPower(level, table, true, mirror) >= 15.0F;
    }

    /** Spending a real curse slot gives direct hits a hex. The weapon keeps its drawback. */
    private static void onTurnCurse(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p
                || !NicheActs.real(p)) return;
        ItemStack weapon = p.getMainHandItem();
        if (weapon.isEmpty() || !weapon.isEnchanted() || BrokenGear.isBroken(weapon)) return;
        if ("edge".equals(bridgeTrait(weapon))) {
            e.setAmount(e.getAmount() + 1.0F);
        }
        if (!EnchantmentHelper.hasTag(weapon, EnchantmentTags.CURSE) || !ExileSkills.has(p, TURN_CURSE)) return;
        LivingEntity target = e.getEntity();
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0));
        boolean binding = weapon.getEnchantments().keySet().stream().anyMatch(h -> h.is(Enchantments.BINDING_CURSE));
        target.addEffect(new MobEffectInstance(binding ? MobEffects.MOVEMENT_SLOWDOWN : MobEffects.WITHER, 60, binding ? 2 : 0));
        p.serverLevel().sendParticles(ParticleTypes.WITCH, target.getX(), target.getY() + 1.0, target.getZ(),
                8, 0.3, 0.4, 0.3, 0.02);
    }

    static boolean arcanaBench(BlockState state) {
        return com.cybersicilian.exile_core.crafting.CraftingStumpBlock.kind(state)
                == com.cybersicilian.exile_core.crafting.StationKind.ARCANA_BENCH;
    }

    /** At a complete library offer three lapis to inscribe. One lapis always means a ward. */
    static boolean libraryOffer(ItemStack target, ItemStack lapis) {
        return lapis.getCount() >= 3 && lapis.is(Tags.Items.GEMS_LAPIS)
                && target.getCount() == 1 && !target.isEnchanted() && target.isEnchantable();
    }

    private static void onTable(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !p.isSecondaryUseActive()
                || e.getHand() != InteractionHand.MAIN_HAND) return;
        BlockPos at = e.getPos();
        BlockState clicked = p.level().getBlockState(at);

        // Index: sneak-use a Lectern to pull a stored enchanted book from nearby chiseled bookshelves
        if (clicked.is(Blocks.LECTERN) && p.getMainHandItem().isEmpty() && BuilderPlans.mayEdit(p, at)
                && ExileSkills.has(p, INDEX)) {
            if (pullIndexedBook(p, at)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
            }
            return;
        }

        if (!arcanaBench(clicked) || !BuilderPlans.mayEdit(p, at)) return;
        ItemStack held = p.getMainHandItem(), source = p.getOffhandItem();

        // Keep the top free for the crafting grid. Study off-hand gear deliberately or catalogue as you work.
        if (!source.isEmpty() && (e.getFace() == null || !e.getFace().getAxis().isHorizontal()
                || !HandCosts.stock(source))) return;
        if (!held.isEmpty() && !HandCosts.stock(held)) return;
        if (!FieldObjects.mayStrip(p, held) || !FieldObjects.mayStrip(p, source)) return;
        recordCatalogue(p, held);
        recordCatalogue(p, source);

        // Eterna Sense: bare-hand sneak-use on table reads surrounding shelf enchanting power
        if (held.isEmpty()) {
            if (!source.isEmpty() || !ExileSkills.has(p, ETERNA_SENSE)) return;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            senseEterna(p, at);
            return;
        }

        boolean done;
        if (held.getCount() != 1) return;
        if (held.isEnchanted() && source.is(Items.AMETHYST_SHARD)) {
            var mode = cycleBridgeTrait(held);
            p.displayClientMessage(Component.literal(switch (mode) {
                case "ward" -> "Ward · +2 armour";
                case "reach" -> "Reach · +0.75 m";
                case "haste" -> "Haste · +25% digging speed";
                default -> "Edge · +1 melee damage";
            }), true);
            HandCosts.reagent(p, source, BRIDGEWORK);
            ExileXp.awardFirst(p, Skill.ENCHANTING, 4.0, "bridgework:" + bridgeTrait(held));
            done = true;
        } else if (libraryOffer(held, source)) {
            done = isGrandLibrary(p.serverLevel(), at, ExileSkills.has(p, MIRROR_SHELF)) && inscribeFromCatalogue(p, held, source);
        } else if (held.isEnchanted() && isCurseReagent(source)) {
            done = curseForge(p, held, source);
        } else if (source.isEnchanted() || source.is(Items.ENCHANTED_BOOK)) {
            if (source.getCount() != 1) return;
            done = held.isEnchanted() && !isRunefused(held)
                    ? runesmithFuse(p, source, held) : lift(p, source, held);
        } else if (source.isEmpty() && EnchantmentHelper.hasTag(held, EnchantmentTags.CURSE)) {
            if (!ExileSkills.has(p, BREAK_CURSE)) return;
            done = breakCurse(p, held);
        } else if (source.isEmpty() && held.isEnchantable() && ExileSkills.has(p, REROLL)) {
            done = reroll(p, held);
        } else return;

        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (done) {
            p.level().playSound(null, at, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 0.8f, 1.1f);
            Cue.done(p.serverLevel(), at);
        } else {
            Cue.no(p, at, Why.MISSING);
        }
    }

    /** Grand Library: inscribes the first compatible enchantment from the player's Catalogue. Offer three lapis, save one with practice. */
    private static boolean inscribeFromCatalogue(ServerPlayer p, ItemStack target, ItemStack lapis) {
        var reg = p.serverLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        for (String idStr : seenEnchantments(p)) {
            net.minecraft.resources.ResourceLocation rl = net.minecraft.resources.ResourceLocation.tryParse(idStr);
            if (rl == null) continue;
            var key = net.minecraft.resources.ResourceKey.create(Registries.ENCHANTMENT, rl);
            Holder<Enchantment> h = reg.get(key).orElse(null);
            if (h == null || h.is(EnchantmentTags.CURSE) || !h.value().canEnchant(target)) continue;
            EnchantmentHelper.updateEnchantments(target, m -> m.set(h, 1));
            lapis.consume(ExileSkills.has(p, GRAND_LIBRARY) ? 2 : 3, p);
            ExileXp.awardFirst(p, Skill.ENCHANTING, 6.0, "grand_library:" + idStr);
            return true;
        }
        return false;
    }

    static boolean isCurseReagent(ItemStack s) {
        return !s.isEmpty() && (s.is(Items.WITHER_ROSE) || s.is(Items.FERMENTED_SPIDER_EYE) || s.is(Items.ECHO_SHARD));
    }

    /** Curse Forge: boosts the item's first non-curse enchantment by +1 and binds a curse drawback. */
    static boolean curseForge(ServerPlayer p, ItemStack target, ItemStack reagent) {
        if (HexWard.warded(target) || target.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(CURSE_FORGED)) return false;
        ItemEnchantments current = EnchantmentHelper.getEnchantmentsForCrafting(target);
        Holder<Enchantment> picked = null;
        for (Holder<Enchantment> h : current.keySet()) {
            if (!h.is(EnchantmentTags.CURSE)) { picked = h; break; }
        }
        if (picked == null) return false;
        var reg = p.serverLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> curse = reg.getOrThrow(target.getItem() instanceof ArmorItem
                ? Enchantments.BINDING_CURSE : Enchantments.VANISHING_CURSE);
        Holder<Enchantment> chosen = picked;
        int nextLvl = current.getLevel(chosen) + 1;
        EnchantmentHelper.updateEnchantments(target, m -> {
            m.set(chosen, nextLvl);
            m.set(curse, 1);
        });
        CustomData.update(DataComponents.CUSTOM_DATA, target, tag -> tag.putBoolean(CURSE_FORGED, true));
        HandCosts.reagent(p, reagent, CURSE_FORGE);
        ExileXp.awardFirst(p, Skill.ENCHANTING, 6.0, "curse_forge:" + chosen.getRegisteredName());
        return true;
    }

    /** Index: pulls the first stored enchanted book from any chiseled bookshelf within 5 blocks of {@code lectern}. */
    static boolean pullIndexedBook(ServerPlayer p, BlockPos lectern) {
        ServerLevel level = p.serverLevel();
        for (BlockPos q : BlockPos.betweenClosed(lectern.offset(-5, -5, -5), lectern.offset(5, 5, 5))) {
            if (!q.closerThan(lectern, 5.01) || !level.hasChunkAt(q)
                    || !(level.getBlockEntity(q) instanceof ChiseledBookShelfBlockEntity shelf)
                    || !BuilderPlans.mayEdit(p, q)) continue;
            for (int i = 0; i < shelf.getContainerSize(); i++) {
                ItemStack book = shelf.getItem(i);
                if (!book.is(Items.ENCHANTED_BOOK) || !p.getOffhandItem().isEmpty()
                        && BookWork.selected(book, p.getOffhandItem()) == null) continue;
                ItemStack pulled = shelf.removeItem(i, 1);
                if (!pulled.isEmpty()) {
                    if (!p.getInventory().add(pulled)) p.drop(pulled, false);
                    level.playSound(null, lectern, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8f, 1.2f);
                    Cue.done(level, lectern);
                    return true;
                }
            }
        }
        Cue.no(p, lectern, Why.EMPTY);
        return false;
    }

    /** Eterna Sense: scans the 5x3x5 bookshelf ring around {@code table}, lights active shelves, and reports power. */
    public static float scanPower(ServerLevel level, BlockPos table, boolean particles) {
        return scanPower(level, table, particles, false);
    }

    /** Scans the bookshelf ring; with {@code mirrorShelf}, chiseled shelves copy their strongest neighbour's power. */
    public static float scanPower(ServerLevel level, BlockPos table, boolean particles, boolean mirrorShelf) {
        float total = 0f;
        for (BlockPos offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
            BlockPos shelf = table.offset(offset);
            if (!level.hasChunkAt(shelf)) continue;
            BlockState state = level.getBlockState(shelf);
            boolean mirror = mirrorShelf && state.is(Blocks.CHISELED_BOOKSHELF);
            boolean normal = EnchantingTableBlock.isValidBookShelf(level, table, offset);
            if (!normal && (!mirror || !level.getBlockState(table.offset(offset.getX() / 2, offset.getY(), offset.getZ() / 2))
                    .is(net.minecraft.tags.BlockTags.ENCHANTMENT_POWER_TRANSMITTER))) continue;
            float bonus = normal ? state.getEnchantPowerBonus(level, shelf) : 0;
            if (mirror) {
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    BlockPos n = shelf.relative(d);
                    if (level.hasChunkAt(n) && level.getBlockState(n).is(net.minecraft.tags.BlockTags.ENCHANTMENT_POWER_PROVIDER))
                        bonus = Math.max(bonus, level.getBlockState(n).getEnchantPowerBonus(level, n));
                }
            }
            if (bonus > 0f) {
                total += bonus;
                if (particles) {
                    level.sendParticles(ParticleTypes.ENCHANT,
                            shelf.getX() + 0.5, shelf.getY() + 0.8, shelf.getZ() + 0.5,
                            4, 0.25, 0.25, 0.25, 0.05);
                }
            }
        }
        return total;
    }

    private static void senseEterna(ServerPlayer p, BlockPos table) {
        ServerLevel level = p.serverLevel();
        float power = scanPower(level, table, true, ExileSkills.has(p, MIRROR_SHELF));
        String rating = String.format(java.util.Locale.ROOT, "%.1f / 15", power);
        Cue.read(p, List.of(
                Component.translatable("exile_core.enchanting.eterna_header"),
                Component.literal("Grand Library · " + rating)));
        level.playSound(null, table, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6f, 1.25f);
    }

    /** Whether {@code item} already carries a Runesmith fusion. */
    public static boolean isRunefused(ItemStack item) {
        return !item.isEmpty() && item.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(RUNEFUSED);
    }

    /** Matching inscriptions earn the fusion bonus. Runesmith also earns it across compatible inscriptions. */
    static boolean runesmithFuse(ServerPlayer p, ItemStack source, ItemStack target) {
        ItemEnchantments from = EnchantmentHelper.getEnchantmentsForCrafting(source);
        ItemEnchantments onTarget = EnchantmentHelper.getEnchantmentsForCrafting(target);
        for (Holder<Enchantment> ench : from.keySet()) {
            if (ench.is(EnchantmentTags.CURSE) || !ench.value().canEnchant(target)) continue;
            int bonus = onTarget.getLevel(ench) > 0 || ExileSkills.has(p, RUNESMITH) ? 1 : 0;
            int fusedLevel = Math.min(ench.value().getMaxLevel() + 1,
                    Math.max(from.getLevel(ench), onTarget.getLevel(ench)) + bonus);
            if (onTarget.getLevel(ench) >= fusedLevel) continue;
            List<Holder<Enchantment>> others = new ArrayList<>(onTarget.keySet());
            others.remove(ench);
            if (!EnchantmentHelper.isEnchantmentCompatible(others, ench)) continue;
            EnchantmentHelper.updateEnchantments(target, m -> m.set(ench, fusedLevel));
            CustomData.update(DataComponents.CUSTOM_DATA, target, tag -> tag.putBoolean(RUNEFUSED, true));
            ItemEnchantments left = EnchantmentHelper.updateEnchantments(source, m -> m.removeIf(h -> h.equals(ench)));
            if (left.isEmpty() && source.is(Items.ENCHANTED_BOOK)) {
                p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BOOK));
            }
            return true;
        }
        return false;
    }

    /** Repair the target before transfer to keep full strength even without Lift. */
    static boolean lift(ServerPlayer p, ItemStack source, ItemStack target) {
        ItemEnchantments from = EnchantmentHelper.getEnchantmentsForCrafting(source);
        ItemEnchantments onTarget = EnchantmentHelper.getEnchantmentsForCrafting(target);
        for (Holder<Enchantment> ench : from.keySet()) {
            int loss = target.isDamaged() && !ExileSkills.has(p, LIFT) ? 1 : 0;
            int level = Math.max(1, from.getLevel(ench) - loss);
            if (ench.is(EnchantmentTags.CURSE) || !ench.value().canEnchant(target)) continue;
            if (onTarget.getLevel(ench) >= level) continue;
            List<Holder<Enchantment>> others = new ArrayList<>(onTarget.keySet());
            others.remove(ench);
            if (!EnchantmentHelper.isEnchantmentCompatible(others, ench)) continue;
            EnchantmentHelper.updateEnchantments(target, m -> m.set(ench, level));
            ItemEnchantments left = EnchantmentHelper.updateEnchantments(source, m -> m.removeIf(h -> h.equals(ench)));
            if (left.isEmpty() && source.is(Items.ENCHANTED_BOOK)) p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BOOK));
            return true;
        }
        return false;
    }

    /** Strips every curse from {@code item}, and one other enchantment at random. */
    static boolean breakCurse(ServerPlayer p, ItemStack item) {
        List<Holder<Enchantment>> kept = new ArrayList<>();
        for (Holder<Enchantment> h : EnchantmentHelper.getEnchantmentsForCrafting(item).keySet()) {
            if (!h.is(EnchantmentTags.CURSE)) kept.add(h);
        }
        Holder<Enchantment> lost = kept.isEmpty() ? null : kept.get(p.getRandom().nextInt(kept.size()));
        EnchantmentHelper.updateEnchantments(item, m -> m.removeIf(h -> h.is(EnchantmentTags.CURSE) || h.equals(lost)));
        return true;
    }

    /** New offers at the table for this item, once. */
    static boolean reroll(ServerPlayer p, ItemStack item) {
        if (item.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(REROLLED)) return false;
        p.onEnchantmentPerformed(item, 0);   // costs nothing; only draws a new enchanting seed
        CustomData.update(DataComponents.CUSTOM_DATA, item, tag -> tag.putBoolean(REROLLED, true));
        return true;
    }
}
