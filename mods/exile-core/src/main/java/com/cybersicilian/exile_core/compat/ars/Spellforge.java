package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.spellcraft.Weave;
import com.cybersicilian.exile.rules.spellcraft.Flight;
import com.cybersicilian.exile.rules.spellcraft.FlightProgram;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.compat.client.ForgeBook;
import com.cybersicilian.exile_core.spellcraft.CircleGate;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.hollingsworth.arsnouveau.api.ArsNouveauAPI;
import com.hollingsworth.arsnouveau.common.spell.validation.GlyphKnownValidator;
import com.hollingsworth.arsnouveau.api.spell.*;
import com.hollingsworth.arsnouveau.common.items.SpellBook;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import java.util.*;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One removable enchantment per book. Only the server reads prices and spells for execution. */
public final class Spellforge {
    private Spellforge() {}
    static final String KEY = "exile_core:spellforge";
    public static final int PREVIEW = 0, BIND = 1, REMOVE = 2, QUOTE = 3, SAVED = 4, FAILED = 5, MISSING = 6;
    private record Offer(ItemStack book, String pattern, int price, long expires) {}
    private static final Map<ServerPlayer, Offer> offers = new WeakHashMap<>();
    private static final Map<ServerPlayer, Long> lastRequest = new WeakHashMap<>();
    private static final Map<ServerPlayer, Long> cooldown = new WeakHashMap<>();

    /** Only a bind names supplies, at most one thread and one setting for each of three strands.
     * The client can decline a substitution. Only the server can choose and consume inventory slots. */
    public record Message(int action, String pattern, int stamp, int price, List<ResourceLocation> shown)
            implements CustomPacketPayload {
        public Message { shown = List.copyOf(shown); }
        static final Type<Message> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("exile_core", "spellforge"));
        static final StreamCodec<FriendlyByteBuf, Message> CODEC = StreamCodec.of((b,m) -> {
            b.writeByte(m.action); b.writeUtf(m.pattern, 24); b.writeInt(m.stamp); b.writeByte(m.price);
            b.writeCollection(m.shown, (buf, id) -> buf.writeUtf(id.toString(), 256));
        }, b -> new Message(b.readByte(), b.readUtf(24), b.readInt(), b.readByte(),
                b.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, 6), buf -> ResourceLocation.parse(buf.readUtf(256)))));
        public Type<Message> type() { return TYPE; }
    }

    public static void init(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("2").playBidirectional(
                Message.TYPE, Message.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) handle(p, m);
                    else if (FMLEnvironment.dist.isClient()) ForgeBook.receive(m);
                })));
        if (FMLEnvironment.dist.isClient()) ForgeBook.install();
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> { offers.clear(); cooldown.clear(); lastRequest.clear(); });
        ForgeImpact.init();
        FlightBook.init(bus);
    }

    public static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(KEY);
    }

    public static int stamp(AbstractCaster<?> caster) {
        int h = 1;
        for (int i = 0; i < Math.min(10, caster.getMaxSlots()); i++)
            h = 31 * h + Objects.hash(caster.getSpell(i).name(), ids(caster.getSpell(i)));
        return h;
    }

    /** An offer is about the actual saved Flight as well as the recipe. Keep the durable
     * glyph stamp separate so loading an older bound book never detaches its weave. */
    public static int requestStamp(ItemStack book, AbstractCaster<?> caster) {
        int h = FlightBook.stamp(book, caster);
        for (int slot = 0; slot < FlightPages.slots(caster); slot++)
            h = 31 * h + saved(book, slot, caster.getSpell(slot)).encode().hashCode();
        return h;
    }

    static Flight saved(ItemStack book, int slot, Spell spell) {
        if (spell.size() < 2 || !(spell.getCastMethod() instanceof MethodProjectile)) return Flight.DEFAULT;
        var page = FlightPages.page(spell).orElse(null);
        if (page == null) return Flight.DEFAULT;
        var flight = FlightPages.saved(book, slot, page);
        return FlightPages.compatible(new FlightProgram(page, flight), spell) ? flight : Flight.DEFAULT;
    }

    /** Add the Flight surcharge once to the carrier. The weaving premium still uses native
     * glyph values. Gear changes only the native share at the point of casting. */
    public record Carrier(int base, int nativeCircle, Flight flight) {
        public int circle() { return flight.circle(nativeCircle); }
        public int cost() { return cost(1f); }
        public int cost(float burn) {
            return Math.clamp((long)Vessel.burned(burn,base) + flight.fee(base), 0, Integer.MAX_VALUE);
        }
        public long total(long each, int count) { return cost() + each * count; }
    }

    static Carrier carrier(Spell spell, Flight flight) {
        return new Carrier(spell.getCost(), ArsCards.circle(spell), flight);
    }

    public static Carrier carrier(ItemStack book, AbstractCaster<?> caster, int slot) {
        var spell = caster.getSpell(slot);
        return carrier(spell, saved(book, slot, spell));
    }

    public static int circle(Carrier bolt, AbstractCaster<?> caster, Weave weave) {
        int circle = bolt.circle();
        for (var row : weave.strands())
            circle = Math.max(circle, ArsCards.circle(caster.getSpell(row.seal())) + row.limit() - 1);
        return circle;
    }

    private static List<String> ids(Spell spell) {
        return spell.unsafeList().stream().map(p -> p.getRegistryName().toString()).toList();
    }

    public static boolean fits(Spell spell, boolean source) {
        if (spell.size() < 2 || spell.size() > 32 ||
                !(source ? spell.getCastMethod() instanceof MethodProjectile : spell.getCastMethod() instanceof MethodTouch))
            return false;
        return valid(spell);
    }

    static boolean valid(Spell spell) {
        if (spell.size()<2 || spell.size()>32 || spell.getCastMethod()==null) return false;
        var api = ArsNouveauAPI.getInstance();
        return spell.unsafeList().stream().anyMatch(p -> p instanceof AbstractEffect && !(p instanceof IFilter))
            && api.getSpellCraftingSpellValidator().validate(new ArrayList<>(spell.unsafeList())).isEmpty()
            && api.getSpellCastingSpellValidator().validate(new ArrayList<>(spell.unsafeList())).isEmpty();
    }

    static boolean allowed(ServerPlayer p, ItemStack book, Spell spell, boolean source) {
        return fits(spell, source) && learned(p, book, spell)
                && ArsSpellcraft.schools(spell).stream().allMatch(s -> CircleGate.mayBind(p, s));
    }

    static boolean learned(ServerPlayer p, ItemStack book, Spell spell) {
        if (!(book.getItem() instanceof SpellBook item)) return false;
        if (!p.isCreative()) {
            var cap = CapabilityRegistry.getPlayerDataCap(p);
            // Ars grants the starter set independently from individually learned glyphs.
            if (cap == null || !new GlyphKnownValidator(cap).validate(new ArrayList<>(spell.unsafeList())).isEmpty())
                return false;
        }
        for (var part : spell.recipe()) {
            if (!part.isEnabled() || !p.isCreative() && part.getConfigTier().value > item.getTier().value) return false;
        }
        return true;
    }

    public static int fee(AbstractCaster<?> caster, Weave weave, int index, int price) {
        Spell bolt = caster.getSpell(weave.source());
        Spell spell = caster.getSpell(weave.strands().get(index).seal());
        return weave.fee(index, price, bolt.getCost(), spell.getCost(), Math.max(ArsCards.circle(bolt), ArsCards.circle(spell)));
    }

    public static long maximum(Carrier bolt, AbstractCaster<?> caster, Weave weave, int price) {
        long max = 0;
        for (int i = 0; i < weave.strands().size(); i++) {
            var row = weave.strands().get(i);
            long each = Math.max(0, caster.getSpell(row.seal()).getCost()) + (long)fee(caster, weave, i, price);
            max = Math.max(max, row.limit() * each);
        }
        return bolt.cost() + max;
    }

    private static String summary(Carrier bolt, AbstractCaster<?> caster, Weave weave) {
        var question = new JsonObject();
        question.addProperty("rule", "Balance Resonance per echo. Native costs always apply. Lower or raise the extra fee by one only for unusually weak or strong synergy. First matching path only.");
        question.addProperty("carrier", String.join(",", ids(caster.getSpell(weave.source()))));
        question.addProperty("carrierCost", bolt.cost());
        question.addProperty("carrierCircle", bolt.circle());
        var rows = new JsonArray();
        for (var row : weave.strands()) {
            Spell spell = caster.getSpell(row.seal());
            var detail = new JsonObject();
            detail.addProperty("wards", row.wards().toString());
            detail.addProperty("vessel", row.vessel().name());
            detail.addProperty("max", row.limit());
            detail.addProperty("glyphs", String.join(",", ids(spell)));
            detail.addProperty("base", spell.getCost());
            detail.addProperty("fee", fee(caster, weave, rows.size(), 0));
            rows.add(detail);
        }
        question.add("strands", rows);
        return question.toString();
    }

    private static ItemStack withoutDrops(ItemStack stack) {
        ItemStack copy = stack.copy();
        if (!data(copy).isEmpty()) CustomData.update(DataComponents.CUSTOM_DATA, copy, t -> t.getCompound(KEY).remove("drops"));
        return copy;
    }

    private static boolean sameBook(ItemStack a, ItemStack b) {
        return a.getItem() == b.getItem() && ItemStack.isSameItemSameComponents(withoutDrops(a), withoutDrops(b))
                && data(a).getString("pattern").equals(data(b).getString("pattern"));
    }

    private static void handle(ServerPlayer p, Message m) {
        if (m.action < PREVIEW || m.action > REMOVE) return;
        var stack = p.getMainHandItem();
        if (!p.isAlive() || p.isSpectator() || !(stack.getItem() instanceof SpellBook)) return;
        long tick = p.serverLevel().getGameTime();
        if (tick < lastRequest.getOrDefault(p, 0L)) return;
        lastRequest.put(p, tick + 2);
        var caster = FlightPages.open(stack).orElse(null);
        if (caster == null || requestStamp(stack, caster) != m.stamp) { fail(p, m); return; }
        if (m.action == REMOVE) {
            if (!data(stack).getString("pattern").equals(m.pattern)) { fail(p, m); return; }
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(KEY));
            offers.remove(p);
            reply(p, m, SAVED, 0);
            return;
        }
        var weave = Weave.decode(m.pattern).orElse(null);
        if (weave == null || weave.source() >= caster.getMaxSlots()
                || !allowed(p, stack, caster.getSpell(weave.source()), true)) { fail(p, m); return; }
        var bolt = carrier(stack, caster, weave.source());
        for (int i = 0; i < weave.strands().size(); i++) {
            var row = weave.strands().get(i);
            if (row.seal() >= caster.getMaxSlots() || row.impossible() || weave.shadowed(i)
                    || !allowed(p, stack, caster.getSpell(row.seal()), false)) { fail(p, m); return; }
        }
        if (!CircleGate.mayWrite(p, circle(bolt, caster, weave))) { fail(p, m); return; }
        var offer = offers.get(p);
        if (offer != null && tick <= offer.expires && offer.pattern.equals(m.pattern)
                && sameBook(stack, offer.book)) {
            if (m.action == PREVIEW || m.price != offer.price) { reply(p, m, QUOTE, offer.price); return; }
            var saved = new CompoundTag();
            saved.putString("pattern", m.pattern);
            saved.putInt("stamp", stamp(caster));
            saved.putInt("price", offer.price);
            saved.putInt("drops", Math.clamp(data(stack).getInt("drops"), 0, 3));
            if (!ForgeStock.pay(p, weave, stack, m.shown)) { reply(p, m, MISSING, offer.price); return; }
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(KEY, saved));
            offers.remove(p);
            reply(p, m, SAVED, offer.price);
            return;
        }
        if (tick < cooldown.getOrDefault(p, 0L)) { fail(p, m); return; }
        cooldown.put(p, tick + 40);
        offers.remove(p);
        var snapshot = stack.copy();
        var server = p.serverLevel().getServer();
        Weave.appraise(ExileServices.judge(), summary(bolt, caster, weave)).completeOnTimeout(Optional.empty(), 6, TimeUnit.SECONDS)
            .thenAccept(result -> server.execute(() -> {
                if (server.getPlayerList().getPlayer(p.getUUID()) != p) return;
                if (!sameBook(snapshot, p.getMainHandItem())
                        || cooldown.getOrDefault(p, 0L) != tick + 40) { fail(p, m); return; }
                int price = result.orElse(0);
                offers.put(p, new Offer(snapshot, m.pattern, price, tick + 1200));
                reply(p, m, QUOTE, price);
            }));
    }

    private static void fail(ServerPlayer p, Message m) { reply(p, m, FAILED, 0); }
    private static void reply(ServerPlayer p, Message m, int action, int price) {
        PacketDistributor.sendToPlayer(p, new Message(action, m.pattern, m.stamp, price, List.of()));
    }
}
