package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.AlchemyCauldron;
import com.cybersicilian.exile.rules.alchemy.AlchemyMemory;
import com.cybersicilian.exile.rules.alchemy.AlchemyRecipeCard;
import com.cybersicilian.exile.rules.alchemy.AlchemySolver;
import com.cybersicilian.exile.rules.alchemy.AlchemyStep;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Remembered brews (#1220): every brew a player bottles is remembered on them ({@link AlchemyMemory} in
 * {@link AlchemyData}), so a discovery is never steered twice. Bookmarked ones are repeated with an empty hand on a
 * fresh cauldron of their base; any one can be repeated, bookmarked or written out to a card (for paper) from the
 * Ledger's Alchemy page. Repeating is the recipe card's own repeat ({@link AlchemistCauldronBlockEntity#repeat}):
 * ingredients from the inventory, the card's small hand XP. Memory is per player; a card is how you share one.
 */
public final class RememberedBrews {
    private RememberedBrews() {}

    /** How far from the player the Ledger looks for a fresh cauldron when they aren't looking at one. */
    static final int REACH = 4;

    /** Client: the player's own memory, as last sent. The Ledger page and the scheme read it. */
    public static volatile AlchemyMemory latest = new AlchemyMemory();

    /** Server to client: the player's remembered brews. */
    public record Sync(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "alchemy_memory"));
        public static final StreamCodec<FriendlyByteBuf, Sync> CODEC = ByteBufCodecs.COMPOUND_TAG.map(Sync::new, Sync::data).cast();

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(Sync.TYPE, Sync.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> {
                    AlchemyMemory m = new AlchemyMemory();
                    read(msg.data().getList("r", Tag.TAG_COMPOUND), m);
                    latest = m;
                })));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                resolve(p);
                sync(p);
            }
        });
    }

    public static AlchemyMemory of(ServerPlayer p) { return AlchemyEffects.data(p).memory(); }

    public static void sync(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        t.put("r", write(of(p)));
        ToClient.send(p, new Sync(t));
    }

    /**
     * Re-solves, once on login, each remembered recipe that no longer makes what it says (#1219, design call 7: paths
     * changed when reagents began to move the brew up or down). The recipe keeps its key and bookmark; its accuracy is
     * what the new steps land at. Returns how many were re-solved.
     */
    static int resolve(ServerPlayer p) {
        AlchemyMemory m = of(p);
        var brewer = AlchemyPlayers.brewer(p);
        var ingredients = AlchemyTables.ingredientRules();
        int changed = 0;
        for (AlchemyMemory.Recipe r : m.all()) {
            AlchemyTables.MapEntry entry = AlchemyTables.map(r.mapId());
            if (entry == null) continue;
            AlchemyRecipeCard card = AlchemySolver.resolve(r.card(), entry.map(), AlchemyEffects.CFG, brewer, ingredients);
            if (card == r.card()) continue;
            double acc = card.repeat(entry.map(), AlchemyEffects.CFG, brewer, ingredients::get).result()
                    .map(AlchemyMemory::accuracy).orElse(r.accuracy());
            m.restore(new AlchemyMemory.Recipe(card, acc, r.bookmarked()));
            changed++;
        }
        return changed;
    }

    /** The first vial of a brew was bottled: remember it, or keep the better of the two. Trains nothing. */
    static void brewed(ServerPlayer p, AlchemyCauldron c) {
        AlchemyMemory.Outcome o = of(p).remember(c);
        if (o == AlchemyMemory.Outcome.NEW || o == AlchemyMemory.Outcome.BETTER) sync(p);
    }

    /**
     * An empty hand on a fresh cauldron: repeats the first bookmark of its base whose makings the player carries (the
     * first bookmark's refusal when none). Null when the player has no bookmark for this base, so the pot is only
     * looked into.
     */
    static Component fromBookmark(ServerPlayer p, AlchemistCauldronBlockEntity be) {
        AlchemyMemory m = of(p);
        List<AlchemyMemory.Recipe> marks = m.bookmarks(be.mapId());
        if (marks.isEmpty() || !be.fresh()) return null;
        AlchemyMemory.Recipe r = m.firstMakeable(be.mapId(), card -> AlchemyPlayers.carries(p, card)).orElse(marks.get(0));
        Component msg = be.repeat(p, r.card());
        return msg != null ? msg : Component.translatable("exile_core.alchemy.card_repeated");
    }

    // ---- The Ledger's Alchemy page ----------------------------------------------------------------------------

    public enum Act { BOOKMARK, REPEAT, CARD }

    /** A choice on the Ledger's Alchemy page for the recipe {@code key}; true when it was done. */
    public static boolean act(ServerPlayer p, Act act, String key) {
        AlchemyMemory m = of(p);
        AlchemyMemory.Recipe r = m.get(key).orElse(null);
        if (r == null) return false;
        boolean ok = switch (act) {
            case BOOKMARK -> m.bookmark(key, !r.bookmarked());
            case REPEAT -> repeatNear(p, r.card());
            case CARD -> writeCard(p, r.card());
        };
        if (ok && act == Act.BOOKMARK) sync(p);
        return ok;
    }

    /** Repeats at the cauldron the player looks at, else the nearest fresh one of the recipe's base within reach. */
    private static boolean repeatNear(ServerPlayer p, AlchemyRecipeCard card) {
        AlchemistCauldronBlockEntity be = cauldronFor(p, card.mapId());
        if (be == null) return false;
        Component msg = be.repeat(p, card);
        AlchemistCauldronBlock.react(p, be.getBlockPos(), msg != null ? msg : Component.translatable("exile_core.alchemy.card_repeated"));
        return msg == null;
    }

    static AlchemistCauldronBlockEntity cauldronFor(ServerPlayer p, String mapId) {
        HitResult hit = p.pick(p.blockInteractionRange(), 0, false);
        if (hit instanceof BlockHitResult bh && hit.getType() == HitResult.Type.BLOCK
                && p.level().getBlockEntity(bh.getBlockPos()) instanceof AlchemistCauldronBlockEntity be && be.hasLiquid()) return be;
        AlchemistCauldronBlockEntity best = null;
        double bestD = Double.MAX_VALUE;
        BlockPos at = p.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-REACH, -REACH, -REACH), at.offset(REACH, REACH, REACH))) {
            if (!(p.level().getBlockEntity(pos) instanceof AlchemistCauldronBlockEntity be)) continue;
            if (!mapId.equals(be.mapId()) || !be.fresh()) continue;
            double d = pos.distToCenterSqr(p.position());
            if (d < bestD) {
                bestD = d;
                best = be;
            }
        }
        return best;
    }

    /** Writes a remembered recipe out to a card, for a sheet of paper from the inventory (free in creative). */
    private static boolean writeCard(ServerPlayer p, AlchemyRecipeCard card) {
        boolean creative = p.getAbilities().instabuild;
        var craft = p.inventoryMenu.getCraftSlots();
        if (!creative && p.getInventory().clearOrCountMatchingItems(s -> s.is(Items.PAPER), 0, craft) < 1) return false;
        if (!creative) p.getInventory().clearOrCountMatchingItems(s -> s.is(Items.PAPER), 1, craft);
        ItemStack out = RecipeCardItem.stack(card);
        if (!p.getInventory().add(out)) p.drop(out, false);
        return true;
    }

    // ---- Saving -------------------------------------------------------------------------------------------------

    static ListTag write(AlchemyMemory m) {
        ListTag list = new ListTag();
        for (AlchemyMemory.Recipe r : m.all()) {
            CompoundTag t = new CompoundTag();
            t.putString("map", r.mapId());
            t.put("steps", strings(AlchemyStep.encodeAll(r.card().steps())));
            t.putString("kind", r.card().kind().id());
            t.put("effects", strings(r.card().effectIds()));
            t.putDouble("acc", r.accuracy());
            t.putBoolean("mark", r.bookmarked());
            list.add(t);
        }
        return list;
    }

    /** Reads saved recipes into {@code into}, replacing what it held; a recipe whose steps don't parse is dropped. */
    static void read(ListTag list, AlchemyMemory into) {
        into.clear();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            try {
                AlchemyRecipeCard card = new AlchemyRecipeCard(t.getString("map"), AlchemyStep.decodeAll(strings(t, "steps")),
                        BrewKind.byId(t.getString("kind")).orElse(BrewKind.DRAUGHT), strings(t, "effects"));
                into.restore(new AlchemyMemory.Recipe(card, t.getDouble("acc"), t.getBoolean("mark")));
            } catch (IllegalArgumentException e) {
                // a step this version can't read: forget that one recipe, keep the rest
            }
        }
    }

    private static ListTag strings(List<String> in) {
        ListTag l = new ListTag();
        for (String s : in) l.add(StringTag.valueOf(s));
        return l;
    }

    private static List<String> strings(CompoundTag t, String key) {
        ListTag l = t.getList(key, Tag.TAG_STRING);
        List<String> out = new ArrayList<>(l.size());
        for (int i = 0; i < l.size(); i++) out.add(l.getString(i));
        return out;
    }
}
