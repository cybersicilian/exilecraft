package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.Naming;
import com.cybersicilian.exile.rules.RescueWindow;
import com.cybersicilian.exile.rules.character.Appearance;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.common.util.LogicalSidedProvider;
import org.jetbrains.annotations.Nullable;

/**
 * Who this body is (docs/characters.md): the character's id, name, species and the flaws taken as traits. It is a
 * player attachment, so it is saved in the character's snapshot with everything else on the body and swaps with it;
 * the background and the boons live in the character's Progress. Name, species, look and verbs are synced to every
 * client that sees the player: the nameplate, the built look drawn in place of the account skin (SleeperSkins), and the
 * verbs both sides act on (a glide, digging bare-handed, a slot armour doesn't fit).
 */
public final class CharacterData implements INBTSerializable<CompoundTag> {
    /** The character's id; null until the account's roster gives one (the first character's is the account's UUID). */
    @Nullable UUID id;
    String name = "";
    String species = "";
    /** The origin picked on the sheet's Background page; "" for a character made before it. */
    String origin = "";
    /** The actual class price at selection. Older saves use their original class table. */
    String classFlaw = "";
    public String classFlaw(Background b) { return classFlaw.isEmpty() ? CharacterTable.legacyFlaw(b) : classFlaw; }

    final List<String> flaws = new ArrayList<>();
    /** Made: creation finished (or the character predates creation). Until then the body waits in the pod. */
    boolean created;
    /** How the character looks: the account's own skin (players from before characters) or a built look. */
    Appearance look = Appearance.OWN;
    /** Ticks since a Tidekin was last wet ({@link CharacterVerbs}); saved so a relog doesn't dry them for free. */
    int dryTicks;
    /** Unspent healing earned by a Revenari with Idle Mending. */
    float deathReserve;
    /** Deaths a Grimalkin's nine lives have taken back ({@link BodyVerbs}); saved. */
    int livesSpent;
    final RescueWindow rescue = new RescueWindow();
    /** How often a Fellborn's blood has turned ({@link CharacterVerbs}); saved, and synced so its horns grow (#1744). */
    int turnings;
    /** One pattern only, from the sheet: the first death is final ({@link OnePattern}); saved. */
    boolean onePattern;
    /** A one-pattern sleeper has died and waits for the respawn that ends it ({@link OnePattern}); saved, kept through death. */
    boolean patternLost;
    /** The named verbs the character carries now, from {@link Characters#effects}; synced, never saved. */
    Set<String> verbs = Set.of();

    public @Nullable UUID id() { return id; }

    public String name() { return name; }

    public String species() { return species; }

    public String origin() { return origin; }

    public List<String> flaws() { return List.copyOf(flaws); }

    public boolean created() { return created; }

    /** How often the blood has turned (a Fellborn's horns grow with it, #1744); synced. */
    public int turnings() { return turnings; }

    public Appearance look() { return look; }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag t = new CompoundTag();
        if (id != null) t.putUUID("id", id);
        t.putString("name", name);
        t.putString("species", species);
        if (!origin.isEmpty()) t.putString("origin", origin);
        if (!classFlaw.isEmpty()) t.putString("class_flaw", classFlaw);
        ListTag fl = new ListTag();
        for (String f : flaws) fl.add(StringTag.valueOf(f));
        t.put("flaws", fl);
        t.putBoolean("created", created);
        if (dryTicks > 0) t.putInt("dry", dryTicks);
        if (deathReserve > 0) t.putFloat("death_reserve", deathReserve);
        if (rescue.until() > 0) t.putLong("rescue_until", rescue.until());
        if (livesSpent > 0) t.putInt("lives_spent", livesSpent);
        if (turnings > 0) t.putInt("turnings", turnings);
        if (onePattern) t.putBoolean("one_pattern", true);
        if (patternLost) t.putBoolean("pattern_lost", true);
        if (!look.own()) t.put("look", lookTag(look));
        return t;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag t) {
        id = t.hasUUID("id") ? t.getUUID("id") : null;
        name = Naming.clean(t.getString("name")).orElse("");
        species = t.getString("species");
        origin = t.getString("origin");
        classFlaw = t.getString("class_flaw");
        flaws.clear();
        for (Tag f : t.getList("flaws", Tag.TAG_STRING)) flaws.add(f.getAsString());
        created = t.getBoolean("created");
        dryTicks = t.getInt("dry");
        deathReserve = t.getFloat("death_reserve");
        livesSpent = t.getInt("lives_spent");
        rescue.restore(t.getLong("rescue_until"));
        turnings = t.getInt("turnings");
        onePattern = t.getBoolean("one_pattern");
        patternLost = t.getBoolean("pattern_lost");
        look = lookIn(t);
    }

    /** The look a saved character has. */
    static Appearance lookIn(CompoundTag t) {
        return t.contains("look", Tag.TAG_COMPOUND) ? lookOf(t.getCompound("look")) : Appearance.OWN;
    }

    /** Takes on another account's public side, for a body drawn before (or without) a sync of its own. */
    public void show(CharacterNet.Face face) {
        name = face.name();
        species = face.species();
        created = true;
        look = face.look();
    }

    static CompoundTag lookTag(Appearance a) {
        CompoundTag t = new CompoundTag();
        t.putBoolean("slender", a.slender());
        t.putString("tone", a.tone());
        t.putString("eyes", a.eyes());
        CompoundTag picks = new CompoundTag();
        a.picks().forEach((slot, pick) -> {
            CompoundTag p = new CompoundTag();
            p.putString("part", pick.part());
            p.putString("colour", pick.colour());
            picks.put(slot, p);
        });
        t.put("picks", picks);
        return t;
    }

    private static Appearance lookOf(CompoundTag t) {
        boolean slender = t.getBoolean("slender");
        String tone = t.getString("tone"), eyes = t.getString("eyes");
        Appearance a;
        if (t.contains("picks", Tag.TAG_COMPOUND)) {
            CompoundTag saved = t.getCompound("picks");
            Map<String, Appearance.Pick> picks = new HashMap<>();
            for (String slot : saved.getAllKeys()) {
                CompoundTag p = saved.getCompound(slot);
                picks.put(slot, new Appearance.Pick(p.getString("part"), p.getString("colour")));
            }
            a = new Appearance(false, slender, tone, eyes, picks);
        } else {
            a = Appearance.beforeSlots(slender, tone, eyes, t.getString("hair"), t.getString("hair_colour"), t.getString("outfit"));
        }
        return a.wellFormed() ? a : Appearance.OWN;
    }

    /** A look on the wire: the own-skin flag, then a built look's body and what fills its slots. */
    static void writeLook(FriendlyByteBuf buf, Appearance a) {
        buf.writeBoolean(a.own());
        if (a.own()) return;
        buf.writeBoolean(a.slender());
        buf.writeUtf(a.tone(), Appearance.MAX_ID).writeUtf(a.eyes(), Appearance.MAX_ID);
        buf.writeMap(a.picks(), (b, slot) -> b.writeUtf(slot, Appearance.MAX_ID),
                (b, pick) -> b.writeUtf(pick.part(), Appearance.MAX_ID).writeUtf(pick.colour(), Appearance.MAX_ID));
    }

    static Appearance readLook(FriendlyByteBuf buf) {
        if (buf.readBoolean()) return Appearance.OWN;
        boolean slender = buf.readBoolean();
        String tone = buf.readUtf(Appearance.MAX_ID), eyes = buf.readUtf(Appearance.MAX_ID);
        Map<String, Appearance.Pick> picks = buf.readMap(FriendlyByteBuf.limitValue(HashMap::new, Appearance.MAX_PICKS),
                b -> b.readUtf(Appearance.MAX_ID),
                b -> new Appearance.Pick(b.readUtf(Appearance.MAX_ID), b.readUtf(Appearance.MAX_ID)));
        Appearance a = new Appearance(false, slender, tone, eyes, picks);
        return a.wellFormed() ? a : Appearance.OWN;
    }

    /** Sends name, species, look, verbs and turnings to the player and those who see them; a client refreshes the nameplate once it lands. */
    static final class Sync implements AttachmentSyncHandler<CharacterData> {
        @Override
        public boolean sendToPlayer(IAttachmentHolder holder, ServerPlayer to) {
            return ToClient.canSync(to);
        }

        @Override
        public void write(RegistryFriendlyByteBuf buf, CharacterData d, boolean initialSync) {
            buf.writeUtf(d.name, Naming.MAX_LENGTH * 4);
            buf.writeUtf(d.species, 64);
            buf.writeBoolean(d.created);
            writeLook(buf, d.look);
            buf.writeCollection(d.verbs, FriendlyByteBuf::writeUtf);
            buf.writeVarInt(d.turnings);
        }

        @Override
        public CharacterData read(IAttachmentHolder holder, RegistryFriendlyByteBuf buf, @Nullable CharacterData previous) {
            CharacterData d = previous != null ? previous : new CharacterData();
            d.name = buf.readUtf(Naming.MAX_LENGTH * 4);
            d.species = buf.readUtf(64);
            d.created = buf.readBoolean();
            d.look = readLook(buf);
            d.verbs = Set.copyOf(buf.readList(FriendlyByteBuf::readUtf));
            d.turnings = buf.readVarInt();
            if (holder instanceof Player p) {
                // The display name is cached on the player; recompute it after this value is in place.
                LogicalSidedProvider.WORKQUEUE.get(LogicalSide.CLIENT).execute(p::refreshDisplayName);
            }
            return d;
        }
    }
}
