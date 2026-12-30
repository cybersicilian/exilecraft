package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.command.FieldSupplies;
import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.compat.CommonsBuilding;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import com.cybersicilian.exile_command.compat.CommonsRoles.Home;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Opening requirements. These are observations, never inventory, fulfilled orders or promises. */
public record CampNeeds(boolean camp, boolean knife, boolean axe, boolean pick, boolean hoe, boolean hard,
                        boolean hammer, boolean sticks, boolean fibre, int meals, boolean grain) {
    private static final CampNeeds NONE = new CampNeeds(false, false, false, false, false, false, false, false, false, 0, false);

    public static final String BARK = "exile_tinkers:bark_strip";
    public static final String BLADE = "tconstruct:small_blade", CORD = "exile_tinkers:cordage",
            FIBRE = "exile_tinkers:plant_fibre", BREAD = "exile_core:ash_flatbread";
    public static final java.util.List<String> EDGES = java.util.List.of("minecraft:flint", "exile_tinkers:loose_granite",
            "exile_tinkers:loose_andesite", "exile_tinkers:loose_basalt");

    public static Item item(String id) { return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)); }

    public static long count(Map<ResourceLocation, Long> stock, String id) {
        return stock.getOrDefault(ResourceLocation.parse(id), 0L);
    }

    /** Only a log the game's axe mapping can actually strip yields bark. The wood travels back too. */
    public static Item stripped(Item raw) {
        if (!(raw instanceof net.minecraft.world.item.BlockItem block)
                || !raw.builtInRegistryHolder().is(net.minecraft.tags.ItemTags.LOGS)) return Items.AIR;
        var state = block.getBlock().defaultBlockState();
        if (!state.is(net.minecraft.tags.BlockTags.LOGS)) return Items.AIR;
        var peeled = net.minecraft.world.item.AxeItem.getAxeStrippingState(state);
        return peeled == null || peeled.is(block.getBlock()) ? Items.AIR : peeled.getBlock().asItem();
    }

    public static FieldSupplies.Binding binding(Map<ResourceLocation, Long> stock) {
        long cord = count(stock, CORD), bark = count(stock, BARK), fibre = count(stock, FIBRE);
        long raw = cord >= 2 || bark >= 2 || fibre >= 3 || item(BARK) == Items.AIR ? 0 : stock.entrySet().stream()
                .filter(e -> e.getValue() > 0 && stripped(BuiltInRegistries.ITEM.get(e.getKey())) != Items.AIR)
                .mapToLong(Map.Entry::getValue).sum();
        return FieldSupplies.binding(cord, bark, fibre, raw);
    }

    public static boolean blade(ItemStack held) {
        return !held.isEmpty() && held.is(item(BLADE)) && !held.getComponentsPatch().isEmpty()
                && (!held.isDamageableItem() || held.getDamageValue() < held.getMaxDamage());
    }

    private static final net.minecraft.tags.TagKey<Item> CUTTERS = net.minecraft.tags.ItemTags.create(
            ResourceLocation.parse("exile_tinkers:fibre_cutters"));

    /** The camp may lend a cutting part or a sickle. Never borrow a guard's sword for mowing. */
    static boolean cutter(ItemStack stack) {
        return stack.is(CUTTERS) && (blade(stack)
                || stack.is(item("tconstruct:kama")) && WorkGoals.usable(stack, DistrictKind.FIELD));
    }

    /** Apply the pack's bare-blade wear to the actual borrowed part, preserving material and prior damage. */
    static ItemStack used(ItemStack original, int cuts) {
        var part = original.copyWithCount(1);
        if (!part.has(DataComponents.MAX_DAMAGE)) {
            part.set(DataComponents.MAX_STACK_SIZE, 1);
            part.set(DataComponents.MAX_DAMAGE, 96);
            part.set(DataComponents.DAMAGE, 0);
        }
        if (part.getDamageValue() + cuts >= part.getMaxDamage()) return ItemStack.EMPTY;
        part.setDamageValue(part.getDamageValue() + cuts);
        return part;
    }

    private static boolean needs(ServerLevel l, Home home, DistrictKind kind) {
        if (CommonsDistricts.all(l, home.hall(), kind).stream().noneMatch(d -> !d.paused())) return false;
        var wants = DistrictHand.tool(kind);
        return !CommonsBuilding.carrying(l, home.town(), wants) && CrewDepot.tool(l, home, wants).isEmpty();
    }

    public boolean gather() { return hard || hammer || sticks || fibre || grain; }
    public boolean tools() { return axe || pick || hoe; }

    static CampNeeds read(ServerLevel l, Home home, Map<ResourceLocation, Long> stock, Map<Item, Integer> wanted) {
        if (!CommonsBuilding.pioneering(l, home.town())) return NONE;
        boolean axe = needs(l, home, DistrictKind.WOODLOT);
        boolean pick = needs(l, home, DistrictKind.MINE);
        boolean hoe = needs(l, home, DistrictKind.FIELD);
        int meals = CommonsBuilding.mealsNeeded(l, home.town());
        boolean equipment = axe || pick || hoe;
        boolean knife = count(stock, BLADE) == 0 && !CommonsBuilding.carrying(l, home.town(), CampNeeds::blade);
        long edges = EDGES.stream().mapToLong(id -> count(stock, id)).sum();
        long stones = Hand.count(stock, "#exile_tinkers:hammerstones");
        boolean needsCord = equipment && binding(stock) == FieldSupplies.Binding.WAIT;
        boolean furnishing = wanted.getOrDefault(item("meadow:straw_bed"), 0) > 0
                || wanted.getOrDefault(item("exile_core:wattle_door"), 0) > 0;
        boolean gather = needsCord || furnishing || FibreCut.needed(wanted, stock);
        return new CampNeeds(true, knife, axe, pick, hoe,
                (knife || pick || axe) && edges == 0, (knife || equipment) && stones < (edges > 0 ? 2 : 1),
                (equipment || furnishing) && count(stock, "minecraft:stick") < 3,
                gather && count(stock, FIBRE) < (furnishing ? 12 : 6), meals,
                meals > 0 && count(stock, "minecraft:wheat_seeds") < 4 && count(stock, "minecraft:wheat") == 0);
    }
}
