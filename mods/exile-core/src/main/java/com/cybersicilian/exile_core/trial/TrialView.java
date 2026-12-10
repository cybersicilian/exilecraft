package com.cybersicilian.exile_core.trial;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile.rules.Perks;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.SkillTable;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * What the trial screen shows, sent whole after every change: the switches, every skill, perk and attribute pick, the
 * saved loadouts and the latest fights (their {@code index.jsonl} summary lines, newest first). {@code open} asks the
 * client to open the screen; otherwise it only refreshes one already open. {@code said} answers the last action.
 */
public record TrialView(boolean open, Switches switches, List<SkillRow> skills, List<PerkRow> perks, List<AttrRow> attributes,
                        List<String> loadouts, List<String> fights, List<String> live, String folder, String said,
                        boolean failed, List<BossRow> bosses, int called) implements CustomPacketPayload {
    public static final Type<TrialView> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "trial_view"));
    public static final StreamCodec<FriendlyByteBuf, TrialView> CODEC = StreamCodec.of((b, v) -> v.write(b), TrialView::read);

    /** Fights sent, newest first, and the most of {@code index.jsonl} read from its end. */
    private static final int FIGHTS = 40, LINE = 30_000, TAIL = 1 << 20;

    public record Switches(boolean immortal, boolean recording, boolean kept, int averted) {}

    public record SkillRow(String id, String area, int level) {}

    public record PerkRow(String id, String skill, String name, String text, int level, boolean capstone, boolean taken) {}

    public record AttrRow(String id, int points) {}

    /**
     * A boss the Bosses tab can call (#2706, from {@link BossCalls}): its command word, plain name, icon's item id ("" for
     * none) and what its call needs, as {@link BossCalls.Need} ids ({@code night}, {@code thunder}, {@code open_sky})
     * and {@code in:<dimension id>}.
     */
    public record BossRow(String id, String name, String icon, List<String> needs) {}

    @Override
    public Type<TrialView> type() { return TYPE; }

    static TrialView of(ServerPlayer p, boolean open, TrialActions.Said said) {
        Progress pr = ExileXp.of(p).progress();
        List<SkillRow> skills = new ArrayList<>();
        List<PerkRow> perks = new ArrayList<>();
        for (Skill s : Skill.values()) {
            skills.add(new SkillRow(s.id(), s.area().id(), pr.level(s)));
            SkillTable.constellation(s).ifPresent(con -> {
                for (Perks.Node n : con.nodes()) {
                    if (!n.isRoot()) perks.add(new PerkRow(n.id(), s.id(), n.name(), n.text(), n.level(), n.capstone(), pr.perks().contains(n.id())));
                }
            });
        }
        List<AttrRow> attrs = new ArrayList<>();
        for (Attribute a : Attribute.values()) attrs.add(new AttrRow(a.id(), pr.attribute(a)));
        Switches sw = new Switches(Trials.immortal(p), Trials.recording(p), Trials.backedUp(p), Trials.averted(p));
        List<String> live = FightLog.status(p).stream().map(Component::getString).map(String::strip).toList();
        Path dir = FightReport.dir(p.server).toAbsolutePath();
        return new TrialView(open, sw, skills, perks, attrs, Loadouts.names(p.server), fights(dir.resolve("fights").resolve("index.jsonl")),
                live, dir.toString(), said.text(), !said.ok(), bossRows(), BossCallCommand.standing(p.server));
    }

    /** Every callable boss as a row of the Bosses tab, in the order registered. */
    private static List<BossRow> bossRows() {   // not bosses(): that is the record's accessor
        List<BossRow> out = new ArrayList<>();
        for (BossCalls.Call call : BossCalls.all()) {
            List<String> needs = new ArrayList<>();
            if (call.dimension() != null) needs.add("in:" + call.dimension().location());
            for (BossCalls.Need n : BossCalls.Need.values()) if (call.needs(n)) needs.add(n.name().toLowerCase(java.util.Locale.ROOT));
            ItemStack icon = call.icon().get();
            out.add(new BossRow(call.id(), call.name(), icon.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(icon.getItem()).toString(), needs));
        }
        return out;
    }

    /** The newest fight lines of the index, read from its end so a long history costs one read. */
    private static List<String> fights(Path index) {
        if (!Files.exists(index)) return List.of();
        try (RandomAccessFile f = new RandomAccessFile(index.toFile(), "r")) {
            long from = Math.max(0, f.length() - TAIL);
            byte[] bytes = new byte[(int) (f.length() - from)];
            f.seek(from);
            f.readFully(bytes);
            List<String> lines = new ArrayList<>(List.of(new String(bytes, StandardCharsets.UTF_8).split("\n")));
            if (from > 0 && !lines.isEmpty()) lines.removeFirst();
            lines.removeIf(l -> l.isBlank() || l.length() > LINE);
            Collections.reverse(lines);
            return List.copyOf(lines.subList(0, Math.min(FIGHTS, lines.size())));
        } catch (IOException e) {
            ExileCore.LOGGER.warn("Trial: could not read {}", index, e);
            return List.of();
        }
    }

    private void write(FriendlyByteBuf b) {
        b.writeBoolean(open);
        b.writeBoolean(switches.immortal());
        b.writeBoolean(switches.recording());
        b.writeBoolean(switches.kept());
        b.writeVarInt(switches.averted());
        b.writeCollection(skills, (o, s) -> {
            o.writeUtf(s.id());
            o.writeUtf(s.area());
            o.writeVarInt(s.level());
        });
        b.writeCollection(perks, (o, r) -> {
            o.writeUtf(r.id());
            o.writeUtf(r.skill());
            o.writeUtf(r.name());
            o.writeUtf(r.text());
            o.writeVarInt(r.level());
            o.writeBoolean(r.capstone());
            o.writeBoolean(r.taken());
        });
        b.writeCollection(attributes, (o, a) -> {
            o.writeUtf(a.id());
            o.writeVarInt(a.points());
        });
        b.writeCollection(loadouts, FriendlyByteBuf::writeUtf);
        b.writeCollection(fights, (o, s) -> o.writeUtf(s, LINE));
        b.writeCollection(live, FriendlyByteBuf::writeUtf);
        b.writeUtf(folder);
        b.writeUtf(said);
        b.writeBoolean(failed);
        b.writeCollection(bosses, (o, r) -> {
            o.writeUtf(r.id());
            o.writeUtf(r.name());
            o.writeUtf(r.icon());
            o.writeCollection(r.needs(), FriendlyByteBuf::writeUtf);
        });
        b.writeVarInt(called);
    }

    private static TrialView read(FriendlyByteBuf b) {
        boolean open = b.readBoolean();
        Switches sw = new Switches(b.readBoolean(), b.readBoolean(), b.readBoolean(), b.readVarInt());
        List<SkillRow> skills = b.readList(i -> new SkillRow(i.readUtf(), i.readUtf(), i.readVarInt()));
        List<PerkRow> perks = b.readList(i -> new PerkRow(i.readUtf(), i.readUtf(), i.readUtf(), i.readUtf(), i.readVarInt(),
                i.readBoolean(), i.readBoolean()));
        List<AttrRow> attrs = b.readList(i -> new AttrRow(i.readUtf(), i.readVarInt()));
        List<String> loadouts = b.readList(FriendlyByteBuf::readUtf);
        List<String> fights = b.readList(i -> i.readUtf(LINE));
        List<String> live = b.readList(FriendlyByteBuf::readUtf);
        String folder = b.readUtf(), said = b.readUtf();
        boolean failed = b.readBoolean();
        List<BossRow> bosses = b.readList(i -> new BossRow(i.readUtf(), i.readUtf(), i.readUtf(), i.readList(FriendlyByteBuf::readUtf)));
        return new TrialView(open, sw, skills, perks, attrs, loadouts, fights, live, folder, said, failed, bosses, b.readVarInt());
    }
}
