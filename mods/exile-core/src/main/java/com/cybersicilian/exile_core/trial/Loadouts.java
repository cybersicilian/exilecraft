package com.cybersicilian.exile_core.trial;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile.rules.Perks;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.gear.AmmoSlots;
import com.cybersicilian.exile_core.gear.KitSwap;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.skills.SkillTable;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Trial loadouts (docs/bosses/trials.md): a character's combat power as a file a person or an assistant can read and
 * write: skill levels, perks, vessel raises, feats and every item in the inventory, worn and held, accessory slots
 * (Curios' rings, ammo rows and the rest, through {@link KitSwap#slots}) included. A loadout replaces all of these when
 * loaded; the character's own state is kept first ({@link #backupOnce}) and comes back with
 * {@link #restore}. Background, firsts and everything else outside combat power stay as they are.
 */
final class Loadouts {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String[] ARMOR = {"feet", "legs", "chest", "head"};
    /** An accessory slot's name: {@code curios.<kind>.<index>}, e.g. {@code curios.curio.0} (the pool), {@code curios.ammo.2}. */
    private static final String CURIOS = "curios.";

    private Loadouts() {}

    static Path dir(MinecraftServer server) {
        return FightReport.dir(server).resolve("loadouts");
    }

    static List<String> names(MinecraftServer server) {
        try (Stream<Path> files = Files.list(dir(server))) {
            return files.map(f -> f.getFileName().toString()).filter(n -> n.endsWith(".json"))
                    .map(n -> n.substring(0, n.length() - 5)).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    static String clean(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
    }

    // ---- reading a character -------------------------------------------------------------------------------------

    /** What the player fights with now: skills, perks, attributes, feats, items and the stats they come to. */
    static JsonObject describe(ServerPlayer p) {
        Progress pr = ExileXp.of(p).progress();
        JsonObject o = new JsonObject();
        JsonObject skills = new JsonObject();
        for (Skill s : Skill.values()) if (pr.level(s) > 1) skills.addProperty(s.id(), pr.level(s));
        o.add("skills", skills);
        JsonArray perks = new JsonArray();
        pr.perks().stream().filter(id -> !Perks.isRootId(id)).sorted().forEach(perks::add);
        o.add("perks", perks);
        JsonObject attrs = new JsonObject();
        for (Attribute a : Attribute.values()) if (pr.attribute(a) > 0) attrs.addProperty(a.id(), pr.attribute(a));
        o.add("attributes", attrs);
        JsonArray feats = new JsonArray();
        pr.feats().stream().sorted().forEach(feats::add);
        o.add("feats", feats);
        o.add("items", items(p));
        o.add("stats", stats(p));
        return o;
    }

    private static JsonArray items(ServerPlayer p) {
        RegistryOps<JsonElement> ops = p.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        Inventory inv = p.getInventory();
        JsonArray out = new JsonArray();
        for (int i = 0; i < inv.getContainerSize(); i++) add(out, ops, slotName(i), inv.getItem(i));
        KitSwap.Slots acc = KitSwap.slots();
        if (acc != null) {
            for (String kind : acc.kinds(p)) {
                for (int i = 0; i < acc.size(p, kind); i++) add(out, ops, CURIOS + kind + "." + i, acc.get(p, kind, i));
            }
        }
        return out;
    }

    private static void add(JsonArray out, RegistryOps<JsonElement> ops, String slot, ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemStack.CODEC.encodeStart(ops, stack).result().ifPresent(json -> {
            JsonObject o = new JsonObject();
            o.addProperty("slot", slot);
            o.add("item", json);
            out.add(o);
        });
    }

    private static JsonObject stats(ServerPlayer p) {
        JsonObject o = new JsonObject();
        FightLog.attribute(o, p, "max_health", Attributes.MAX_HEALTH);
        FightLog.attribute(o, p, "armor", Attributes.ARMOR);
        FightLog.attribute(o, p, "armor_toughness", Attributes.ARMOR_TOUGHNESS);
        FightLog.attribute(o, p, "attack_damage", Attributes.ATTACK_DAMAGE);
        FightLog.attribute(o, p, "attack_speed", Attributes.ATTACK_SPEED);
        FightLog.attribute(o, p, "movement_speed", Attributes.MOVEMENT_SPEED);
        BodyHealth body = ExileBody.health(p);
        if (body != null) {
            JsonObject parts = new JsonObject();
            for (BodyPart part : BodyPart.values()) parts.addProperty(part.id(), body.max(part));
            o.add("body_max", parts);
        }
        return o;
    }

    /** "hotbar.0" to "hotbar.8", "pack.9" to "pack.35", then "feet", "legs", "chest", "head", "offhand". */
    static String slotName(int i) {
        if (i < 9) return "hotbar." + i;
        if (i < 36) return "pack." + i;
        if (i < 40) return ARMOR[i - 36];
        return i == 40 ? "offhand" : String.valueOf(i);
    }

    static int slotIndex(String name) {
        for (int a = 0; a < ARMOR.length; a++) if (ARMOR[a].equals(name)) return 36 + a;
        if (name.equals("offhand")) return 40;
        try {
            return Integer.parseInt(name.substring(name.indexOf('.') + 1));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    // ---- writing a character -------------------------------------------------------------------------------------

    /** Edits the character's progress as its saved tag and loads it back; level-up drafts it earns count as taken. */
    static void editProgress(ServerPlayer p, Consumer<CompoundTag> edit) {
        PlayerData d = ExileXp.of(p);
        CompoundTag prog = d.serializeNBT(p.registryAccess()).getCompound("progress");
        edit.accept(prog);
        prog.put("offer", new ListTag());
        setProgress(p, prog);
        if (d.progress().draftsPending() > 0) {
            prog.putInt("drafts_done", d.progress().draftsEarned());
            setProgress(p, prog);
        }
    }

    /** Replaces the character's progress with a saved tag ({@code ProgressNbt}'s form), as a load from disk would. */
    private static void setProgress(ServerPlayer p, CompoundTag prog) {
        PlayerData d = ExileXp.of(p);
        CompoundTag all = d.serializeNBT(p.registryAccess());
        all.put("progress", prog);
        d.deserializeNBT(p.registryAccess(), all);
        Ledger.syncHud(p, true);
    }

    static CompoundTag child(CompoundTag tag, String key) {
        if (!tag.contains(key)) tag.put(key, new CompoundTag());
        return tag.getCompound(key);
    }

    static void setLevel(CompoundTag prog, Skill s, int level) {
        CompoundTag xp = child(prog, "xp");
        if (level <= 1) xp.remove(s.id());
        else xp.putLong(s.id(), XpCurve.xpForLevel(level));
    }

    static void save(ServerPlayer p, String name, @Nullable String note) throws IOException {
        JsonObject o = new JsonObject();
        o.addProperty("name", name);
        if (note != null) o.addProperty("note", note);
        describe(p).entrySet().forEach(e -> o.add(e.getKey(), e.getValue()));
        o.remove("stats");
        Path file = dir(p.server).resolve(clean(name) + ".json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, GSON.toJson(o), StandardCharsets.UTF_8);
    }

    /** Loads a loadout over the player; returns what it could not place (unknown skills, perks, items). */
    static List<String> load(ServerPlayer p, String name) throws IOException {
        Path file = dir(p.server).resolve(clean(name) + ".json");
        JsonObject o = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
        List<String> missed = new ArrayList<>();
        editProgress(p, prog -> {
            prog.put("xp", new CompoundTag());
            for (Map.Entry<String, JsonElement> e : obj(o, "skills").entrySet()) {
                Skill.byId(e.getKey()).ifPresentOrElse(s -> setLevel(prog, s, e.getValue().getAsInt()),
                        () -> missed.add("skill " + e.getKey()));
            }
            CompoundTag perks = new CompoundTag();
            for (JsonElement e : arr(o, "perks")) {
                String id = e.getAsString();
                if (SkillTable.node(id).isPresent()) perks.putInt(id, 1);
                else missed.add("perk " + id);
            }
            prog.put("perks", perks);
            CompoundTag attrs = new CompoundTag();
            for (Map.Entry<String, JsonElement> e : obj(o, "attributes").entrySet()) {
                Attribute.byId(e.getKey()).ifPresentOrElse(a -> attrs.putInt(a.id(), e.getValue().getAsInt()),
                        () -> missed.add("attribute " + e.getKey()));
            }
            prog.put("attributes", attrs);
            if (o.has("feats")) {
                ListTag feats = new ListTag();
                for (JsonElement e : arr(o, "feats")) feats.add(StringTag.valueOf(e.getAsString()));
                prog.put("feats", feats);
            }
        });
        RegistryOps<JsonElement> ops = p.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        Inventory inv = p.getInventory();
        inv.clearContent();
        clearAccessories(p);
        AmmoSlots.refresh(p);  // the loadout's own perks may open ammo slots its items fill
        for (JsonElement e : arr(o, "items")) {
            JsonObject entry = e.getAsJsonObject();
            String slot = entry.get("slot").getAsString();
            ItemStack stack = ItemStack.CODEC.parse(ops, entry.get("item")).result().orElse(ItemStack.EMPTY);
            if (slot.startsWith(CURIOS)) {
                if (!wear(p, slot, stack)) missed.add("item in " + slot);
                continue;
            }
            int index = slotIndex(slot);
            if (index < 0 || index >= inv.getContainerSize() || stack.isEmpty()) missed.add("item in " + slot);
            else inv.setItem(index, stack);
        }
        p.inventoryMenu.broadcastChanges();
        return missed;
    }

    /** Puts {@code stack} in the accessory slot named {@code curios.<kind>.<index>}; false where it can't be worn. */
    private static boolean wear(ServerPlayer p, String slot, ItemStack stack) {
        KitSwap.Slots acc = KitSwap.slots();
        int dot = slot.lastIndexOf('.');
        if (acc == null || stack.isEmpty() || dot <= CURIOS.length()) return false;
        String kind = slot.substring(CURIOS.length(), dot);
        int index;
        try {
            index = Integer.parseInt(slot.substring(dot + 1));
        } catch (NumberFormatException e) {
            return false;
        }
        if (index < 0 || index >= acc.size(p, kind) || !acc.fits(p, kind, index, stack)) return false;
        acc.set(p, kind, index, stack);
        return true;
    }

    private static void clearAccessories(ServerPlayer p) {
        KitSwap.Slots acc = KitSwap.slots();
        if (acc == null) return;
        for (String kind : acc.kinds(p)) for (int i = 0; i < acc.size(p, kind); i++) acc.set(p, kind, i, ItemStack.EMPTY);
    }

    private static JsonObject obj(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonObject() ? o.getAsJsonObject(key) : new JsonObject();
    }

    private static JsonArray arr(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonArray() ? o.getAsJsonArray(key) : new JsonArray();
    }

    // ---- the character's own state -------------------------------------------------------------------------------

    private static Path backupFile(ServerPlayer p) {
        return FightReport.dir(p.server).resolve("backups").resolve(p.getStringUUID() + ".dat");
    }

    /** Keeps the character's progress, inventory and accessories exactly, once, before a trial first changes them. */
    static void backupOnce(ServerPlayer p) {
        if (Trials.backedUp(p)) return;
        CompoundTag tag = new CompoundTag();
        tag.put("progress", ExileXp.of(p).serializeNBT(p.registryAccess()).getCompound("progress"));
        tag.put("inventory", p.getInventory().save(new ListTag()));
        KitSwap.Slots acc = KitSwap.slots();
        if (acc != null) {
            CompoundTag worn = new CompoundTag();
            for (String kind : acc.kinds(p)) {
                List<ItemStack> stacks = new ArrayList<>();
                for (int i = 0; i < acc.size(p, kind); i++) stacks.add(acc.get(p, kind, i).copy());
                worn.put(kind, KitSwap.write(stacks, p.registryAccess()));
            }
            tag.put("curios", worn);
        }
        Path file = backupFile(p);
        try {
            Files.createDirectories(file.getParent());
            NbtIo.writeCompressed(tag, file);
            Trials.setBackedUp(p, true);
        } catch (IOException e) {
            ExileCore.LOGGER.error("Trial: could not back up {}", p.getGameProfile().getName(), e);
        }
    }

    /** Puts the character back as it was before its first trial change; false when there is nothing kept. */
    static boolean restore(ServerPlayer p) throws IOException {
        Path file = backupFile(p);
        if (!Trials.backedUp(p) || !Files.exists(file)) return false;
        CompoundTag tag = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        setProgress(p, tag.getCompound("progress"));
        p.getInventory().clearContent();
        p.getInventory().load(tag.getList("inventory", Tag.TAG_COMPOUND));
        KitSwap.Slots acc = KitSwap.slots();
        if (acc != null && tag.contains("curios")) {  // a backup from before #2076 has none: leave the slots as they are
            clearAccessories(p);
            AmmoSlots.refresh(p);
            CompoundTag worn = tag.getCompound("curios");
            for (String kind : worn.getAllKeys()) {
                List<ItemStack> stacks = KitSwap.read(worn.getList(kind, Tag.TAG_COMPOUND), p.registryAccess());
                for (int i = 0; i < stacks.size(); i++) {  // a slot not open (yet) hands its stack back to the inventory
                    if (i < acc.size(p, kind)) acc.set(p, kind, i, stacks.get(i));
                    else if (!stacks.get(i).isEmpty()) p.getInventory().placeItemBackInInventory(stacks.get(i));
                }
            }
        }
        p.inventoryMenu.broadcastChanges();
        Trials.setBackedUp(p, false);
        return true;
    }
}
