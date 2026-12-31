package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.Accessories;
import com.cybersicilian.exile.rules.SingleKind;
import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_core.inventory.AccessorySlots;
import com.cybersicilian.exile_core.inventory.BackSlot;
import com.cybersicilian.exile_core.spellcraft.Concentrating;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.SlotResult;
import top.theillusivec4.curios.api.type.ISlotType;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;
import top.theillusivec4.curios.common.inventory.CurioSlot;

/**
 * Curios (9.6.1) as the pack's accessories: its {@code back} slot is the {@link BackSlot} (where a pack is worn, and
 * where right-clicking the elytra puts it), a worn {@link Concentrating#SPELLGUARD} charm holds concentration (#550),
 * and its slots are the inventory's accessory column: the back slot, the
 * {@code curio} pool shown at its full size ({@link Accessories#POOL_MAX}, the places not open yet blocked), then any
 * other visible slot types, with unlocked material slots first and ties in Curios' order.
 * The only common class that names Curios; loaded only with it.
 */
public final class CuriosAccessories implements AccessorySlots.Source {
    static final String BACK = "back", POOL = "curio";

    private CuriosAccessories() {}

    public static void init() {
        BackSlot.provide(CuriosAccessories::back);
        BackSlot.provideWear(CuriosAccessories::wear);
        AccessorySlots.provide(new CuriosAccessories());
        Concentrating.spellguard(p -> worn(p, Concentrating.SPELLGUARD));
        com.cybersicilian.exile_core.event.NicheActs.provideWornAccessory(CuriosAccessories::worn);   // Disguise, Improvised Armour
        com.cybersicilian.exile_core.survey.Survey.provideWorn((e, test) ->
                CuriosApi.getCuriosInventory(e).flatMap(h -> h.findFirstCurio(test)).isPresent());   // the F3 roll, the compass bar
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((top.theillusivec4.curios.api.event.CurioChangeEvent e) -> {
            if (e.getEntity() instanceof net.minecraft.world.entity.player.Player p) com.cybersicilian.exile_core.event.NicheMods.hatOn(p, e.getTo());
        });   // Hats
    }

    /** Whether {@code entity} wears an item of {@code tag} in any Curios slot. */
    static boolean worn(LivingEntity entity, TagKey<Item> tag) {
        return CuriosApi.getCuriosInventory(entity).flatMap(h -> h.findFirstCurio(s -> s.is(tag))).isPresent();
    }

    private static ItemStack back(LivingEntity entity) {
        return CuriosApi.getCuriosInventory(entity).flatMap(h -> h.getStacksHandler(BACK))
                .filter(s -> s.getSlots() > 0).map(s -> s.getStacks().getStackInSlot(0)).orElse(ItemStack.EMPTY);
    }

    /**
     * Curios treats a match for the generic curio kind as a match for every slot. Ask a dedicated slot's
     * own validators directly, so a flask cannot occupy the back, shield or ammunition place.
     */
    public static boolean accepts(SlotContext context, ItemStack stack) {
        String kind = context.identifier();
        if (stack.isEmpty() || AccessoryPool.FUSED.equals(kind)) return false;
        if (POOL.equals(kind)) return AccessoryPool.fits(stack) && CuriosApi.isStackValid(context, stack);
        return CuriosApi.getSlot(kind, context.entity().level())
                .map(type -> CuriosApi.testCurioPredicates(type.getValidators(), new SlotResult(context, stack)))
                .orElse(false);
    }

    /** One of the stack into the empty back slot, if Curios lets it go there (moved on the server only). */
    private static boolean wear(Player player, ItemStack stack) {
        return CuriosApi.getCuriosInventory(player).flatMap(h -> h.getStacksHandler(BACK)).map(handler -> {
            IDynamicStackHandler stacks = handler.getStacks();
            if (stacks.getSlots() == 0 || !stacks.getStackInSlot(0).isEmpty()) return false;
            if (!accepts(new SlotContext(BACK, player, 0, false, true), stack)) return false;
            if (!player.level().isClientSide) stacks.setStackInSlot(0, stack.split(1));
            return true;
        }).orElse(false);
    }

    @Override
    public List<AccessorySlots.Place> column(Player player) {
        Map<String, ICurioStacksHandler> curios = CuriosApi.getCuriosInventory(player).map(h -> h.getCurios()).orElse(Map.of());
        List<AccessorySlots.Place> out = new ArrayList<>();
        ICurioStacksHandler back = curios.get(BACK);
        for (int i = 0; back != null && i < back.getSlots(); i++) out.add(new AccessorySlots.Place(BACK, i, true));
        ICurioStacksHandler pool = curios.get(POOL);
        int open = pool == null ? 0 : pool.getSlots();
        for (int i = 0; i < Accessories.poolShown(open); i++) out.add(new AccessorySlots.Place(POOL, i, i < open));
        curios.values().stream()
                .filter(s -> s.isVisible() && !s.getIdentifier().equals(BACK) && !s.getIdentifier().equals(POOL)
                        && !s.getIdentifier().equals(AccessoryPool.FUSED))
                // Cobblestone doubles as sling ammunition. Both inventory menus should fill an open hod first.
                .sorted(Comparator.comparing((ICurioStacksHandler s) -> !SingleKind.SLOTS.contains(s.getIdentifier()))
                        .thenComparingInt(s -> order(player, s.getIdentifier()))
                        .thenComparing(ICurioStacksHandler::getIdentifier))
                .forEach(s -> {
                    for (int i = 0; i < s.getSlots(); i++) out.add(new AccessorySlots.Place(s.getIdentifier(), i, true));
                });
        return out;
    }

    private static int order(Player player, String type) {
        return CuriosApi.getSlot(type, player.level()).map(ISlotType::getOrder).orElse(Integer.MAX_VALUE);
    }

    @Override
    public Slot slot(Player player, AccessorySlots.Place place, int x, int y) {
        if (AccessoryPool.FUSED.equals(place.type())) return null;
        ICurioStacksHandler stacks = CuriosApi.getCuriosInventory(player).flatMap(h -> h.getStacksHandler(place.type())).orElse(null);
        if (stacks == null || place.index() >= stacks.getSlots()) return null;
        // The constructor Curios' own menu uses: the shorter one leaves the slot's active states null, and
        // CurioSlot.set reads them, so a shift-click into the column crashed (#1094).
        return new CurioSlot(player, stacks.getStacks(), place.index(), place.type(), x, y, stacks.getRenders(),
                stacks.getActiveStates(), stacks.canToggleRendering(), false, false) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return accepts(getSlotContext(), stack) && super.mayPlace(stack);
            }
        };
    }
}
