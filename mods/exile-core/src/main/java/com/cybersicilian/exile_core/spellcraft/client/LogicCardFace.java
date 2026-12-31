package com.cybersicilian.exile_core.spellcraft.client;

import com.cybersicilian.exile.rules.spellcraft.Check;
import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.spellcraft.deck.DeckItems;
import com.cybersicilian.exile_core.spellcraft.deck.LogicCardItem;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * A logic card's face (#1499): the {@code exile_core:logic} item property picks one of the models
 * {@code tools/art/gen_logic_card_faces.py} writes, stacking the card, its kind's mark, its test's sigil and, when it
 * is written inverted, the red strike. The property is the model's index: kind, then test, then setting.
 */
public final class LogicCardFace {
    private static final int CHECKS = Check.values().length;

    private LogicCardFace() {}

    public static final ResourceLocation PROPERTY = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "logic");

    /** The face model's index for a card, as the generator orders them. */
    public static int index(LogicCard c) {
        return (c.kind().ordinal() * CHECKS + c.check().ordinal()) * 2 + (c.inverted() ? 1 : 0);
    }

    public static void init(IEventBus modBus) {
        LogicCardItem.openPicker = LogicCardScreen::open;
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> ItemProperties.register(
                DeckItems.LOGIC_CARD.get(), PROPERTY, (stack, level, entity, seed) -> {
                    LogicCard c = stack.get(DeckItems.LOGIC.get());
                    return c == null ? 0 : index(c);
                })));
    }
}
