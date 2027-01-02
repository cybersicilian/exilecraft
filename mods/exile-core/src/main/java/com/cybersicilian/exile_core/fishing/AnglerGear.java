package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;

/**
 * Fishing accessories (Ian, 2026-12-18: "I'd like fishing related content and accessories too"; docs/progression/
 * families/fishing.md § Accessories). There is one rod, so what an angler adds to it is worn, in the accessory pool,
 * one verb a piece:
 * <ul>
 *   <li>the tackle belt ({@link #KEEPS_BAIT}): a fish leaves the bait on the hook {@value #THRIFT} of the time;</li>
 *   <li>the casting glove ({@link #CASTS_FAR}): the cast leaves {@value #CAST} times as fast, so about that much
 *       farther, to water the bare hand cannot reach;</li>
 *   <li>the tandem rig ({@link #SECOND_CATCH}): a fish on the line brings a second roll of the same water, which
 *       uses the rod's bait again and wears the rod once more. No bait left, no second fish; crates bring none.</li>
 * </ul>
 * Each is read by its tag, so another mod's piece can do the same job. They act through the Tide fork's gates
 * ({@code "bait_kept"}, {@code "cast_power"}, its roller; FORK.md change 22), sent from {@code skills/Fishing}.
 * None adds Fishing power: a stat-only piece is a collision (the Angler Earring was cut for it).
 */
public final class AnglerGear {
    public static final TagKey<Item> KEEPS_BAIT = tag("keeps_bait"), CASTS_FAR = tag("casts_far"), SECOND_CATCH = tag("second_catch");
    /** The chance a fish leaves the bait on a tackle belt wearer's hook. */
    public static final double THRIFT = 0.5;
    /** A casting glove's factor on cast speed. */
    public static final double CAST = 1.6;
    /** The pieces, in the order the creative tab and the docs list them. */
    public static final List<String> PIECES = List.of("tackle_belt", "casting_glove", "tandem_rig");

    /** What an angler wears, by tag; GameTests swap it. */
    static BiPredicate<LivingEntity, TagKey<Item>> worn = NicheActs::wears;
    /** The roller a tandem rig asks for its second catch; GameTests swap it. */
    static Function<LootParams, List<ItemStack>> roller = NightLines::roll;
    /** Set while the second catch is posted, so it does not bring a third. */
    private static boolean second;

    private AnglerGear() {}

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "angling/" + path));
    }

    public static void init() {
        OffhandUse.register("exile_core.ledger.offhand.rod", NightLines::isRod);
        NeoForge.EVENT_BUS.addListener(AnglerGear::onFished);
    }

    /** The chance a fish leaves the bait on this angler's hook, from what they wear (Tide's {@code "bait_kept"}). */
    public static double keep(Player angler) {
        return angler != null && worn.test(angler, KEEPS_BAIT) ? THRIFT : 0.0;
    }

    /** The factor on this angler's cast speed, from what they wear (Tide's {@code "cast_power"}). */
    public static double castPower(Player angler) {
        return angler != null && worn.test(angler, CASTS_FAR) ? CAST : 1.0;
    }

    /**
     * The tandem rig's second hook: when a fish comes in for a wearer, Tide rolls the same water once more for them
     * (its hookless roll, so their gates, the bait's draws and the spot's tables hold). The roll needs bait still on
     * the rod and uses it; the rod wears by one more. The second catch is posted as a catch of its own, so it trains
     * Fishing and is recorded like the first.
     */
    static void onFished(ItemFishedEvent event) {
        if (second || !(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) return;
        if (!worn.test(player, SECOND_CATCH) || event.getDrops().stream().noneMatch(s -> s.is(ItemTags.FISHES))) return;
        InteractionHand hand = NightLines.isRod(player.getMainHandItem()) ? InteractionHand.MAIN_HAND
                : NightLines.isRod(player.getOffhandItem()) ? InteractionHand.OFF_HAND : null;
        if (hand == null) return;
        ItemStack rod = player.getItemInHand(hand);
        Vec3 at = event.getHookEntity() != null ? event.getHookEntity().position() : player.position();
        List<ItemStack> more = roller.apply(new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, at)
                .withParameter(LootContextParams.TOOL, rod)
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .create(LootContextParamSets.FISHING));
        if (more.isEmpty()) return;
        rod.hurtAndBreak(1, level, player, item -> {});
        second = true;
        try {
            NeoForge.EVENT_BUS.post(new ItemFishedEvent(List.copyOf(more), 0, event.getHookEntity()));
        } finally {
            second = false;
        }
        for (ItemStack stack : more) if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    /** A worn fishing piece: one to a stack, and its tooltip says what it does. */
    public static final class Piece extends Item {
        public Piece(Properties props) { super(props.stacksTo(1)); }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GOLD));
        }
    }
}
