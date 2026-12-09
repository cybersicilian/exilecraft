package com.cybersicilian.exile_core.trial;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.SkillTable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * What a trial can do to a character, shared by {@code /exile trial} and the trial screen: each change keeps the
 * character's own state first ({@link Loadouts#backupOnce}) and answers with one plain line.
 */
final class TrialActions {
    private TrialActions() {}

    static final int MAX_LEVEL = 99, MAX_POINTS = 99;

    /** The answer to an action: what happened, or why nothing did. */
    record Said(boolean ok, String text) {
        static Said ok(String text) { return new Said(true, text); }
        static Said no(String text) { return new Said(false, text); }
        static final Said NONE = new Said(true, "");
    }

    static Said immortal(ServerPlayer p, boolean on) {
        Trials.setImmortal(p, on);
        return Said.ok(on ? "Immortal: a killing blow is counted and undone." : "Mortal again.");
    }

    static Said record(ServerPlayer p, boolean on) {
        Trials.setRecording(p, on);
        if (on) return Said.ok("Recording: the next boss fight is written down.");
        List<Path> files = FightLog.stop(p, "stopped");
        return Said.ok(files.isEmpty() ? "Not recording." : "Not recording; wrote " + names(files) + ".");
    }

    static Said heal(ServerPlayer p) {
        Trials.revive(p);
        return Said.ok("Whole again.");
    }

    static Said stop(ServerPlayer p) {
        List<Path> files = FightLog.stop(p, "stopped");
        return files.isEmpty() ? Said.no("No fight was being recorded.") : Said.ok("Wrote " + names(files) + ".");
    }

    static Said watch(ServerPlayer p, LivingEntity boss) {
        Trials.setRecording(p, true);
        FightLog.watch(p, boss);
        return Said.ok("Recording the fight with " + boss.getName().getString() + ".");
    }

    /** {@code id} a skill's id or {@code all}. */
    static Said skill(ServerPlayer p, String id, int level) {
        List<Skill> skills = skills(id);
        if (skills.isEmpty()) return Said.no("No skill " + id + ".");
        int to = Math.clamp(level, 1, MAX_LEVEL);
        Loadouts.backupOnce(p);
        Loadouts.editProgress(p, prog -> skills.forEach(s -> Loadouts.setLevel(prog, s, to)));
        return Said.ok((skills.size() == 1 ? SkillTable.name(id).getString() : "Every skill") + " is level " + to + ".");
    }

    static Said perk(ServerPlayer p, String id, boolean take) {
        var node = SkillTable.node(id);
        if (node.isEmpty() || node.get().isRoot()) return Said.no("No perk " + id + ".");
        Loadouts.backupOnce(p);
        Loadouts.editProgress(p, prog -> {
            if (take) Loadouts.child(prog, "perks").putInt(id, 1);
            else Loadouts.child(prog, "perks").remove(id);
        });
        return Said.ok((take ? "Took " : "Dropped ") + node.get().name() + ".");
    }

    /** Takes every perk of the skill (or {@code all}) its level allows, or drops all of them. */
    static Said perks(ServerPlayer p, String id, boolean take) {
        List<Skill> skills = skills(id);
        if (skills.isEmpty()) return Said.no("No skill " + id + ".");
        List<String> ids = new ArrayList<>();
        for (Skill s : skills) {
            int level = ExileXp.of(p).progress().level(s);
            SkillTable.constellation(s).ifPresent(con -> con.nodes().stream()
                    .filter(n -> !n.isRoot() && (!take || n.level() <= level)).forEach(n -> ids.add(n.id())));
        }
        Loadouts.backupOnce(p);
        Loadouts.editProgress(p, prog -> ids.forEach(n -> {
            if (take) Loadouts.child(prog, "perks").putInt(n, 1);
            else Loadouts.child(prog, "perks").remove(n);
        }));
        return Said.ok(take ? "Took " + ids.size() + " perks up to each skill's level." : "Dropped every perk.");
    }

    static Said attribute(ServerPlayer p, String id, int points) {
        Attribute a = Attribute.byId(id).orElse(null);
        if (a == null) return Said.no("No attribute " + id + ".");
        int to = Math.clamp(points, 0, MAX_POINTS);
        Loadouts.backupOnce(p);
        Loadouts.editProgress(p, prog -> Loadouts.child(prog, "attributes").putInt(a.id(), to));
        return Said.ok(a.id() + " has " + to + " points.");
    }

    /** Puts {@code stack} in inventory slot {@code slot} (0-35 the pack and hotbar, 36-39 armour, 40 the off hand). */
    static Said slot(ServerPlayer p, int slot, ItemStack stack) {
        if (slot < 0 || slot > 40) return Said.no("No slot " + slot + ".");
        Loadouts.backupOnce(p);
        p.getInventory().setItem(slot, stack.copy());
        p.inventoryMenu.broadcastChanges();
        return Said.ok(stack.isEmpty() ? "Emptied " + Loadouts.slotName(slot) + "."
                : stack.getCount() + " " + stack.getHoverName().getString() + " in " + Loadouts.slotName(slot) + ".");
    }

    static Said clear(ServerPlayer p) {
        Loadouts.backupOnce(p);
        p.getInventory().clearContent();
        p.inventoryMenu.broadcastChanges();
        return Said.ok("Emptied the inventory.");
    }

    static Said save(ServerPlayer p, String name) {
        if (name.isBlank()) return Said.no("Name the loadout first.");
        String clean = Loadouts.clean(name.strip());
        try {
            Loadouts.save(p, clean, null);
        } catch (IOException e) {
            return Said.no("Could not save " + clean + ": " + e.getMessage());
        }
        return Said.ok("Saved loadout " + clean + ".");
    }

    static Said load(ServerPlayer p, String name) {
        String clean = Loadouts.clean(name);
        List<String> missed;
        Loadouts.backupOnce(p);
        try {
            missed = Loadouts.load(p, clean);
        } catch (IOException | RuntimeException e) {
            return Said.no("Could not load " + clean + ": " + e.getMessage());
        }
        return missed.isEmpty() ? Said.ok("Loaded " + clean + ".")
                : Said.no("Loaded " + clean + "; left out " + String.join(", ", missed) + ".");
    }

    static Said delete(ServerPlayer p, String name) {
        String clean = Loadouts.clean(name);
        try {
            return Files.deleteIfExists(Loadouts.dir(p.server).resolve(clean + ".json"))
                    ? Said.ok("Deleted loadout " + clean + ".") : Said.no("No loadout " + clean + ".");
        } catch (IOException e) {
            return Said.no("Could not delete " + clean + ": " + e.getMessage());
        }
    }

    static Said restore(ServerPlayer p) {
        try {
            if (!Loadouts.restore(p)) return Said.no("Nothing to restore: no trial has changed this character.");
        } catch (IOException e) {
            return Said.no("Could not restore: " + e.getMessage());
        }
        return Said.ok("Your character is as it was before the trial.");
    }

    private static List<Skill> skills(String id) {
        return id.equals("all") ? Arrays.asList(Skill.values()) : Skill.byId(id).map(List::of).orElse(List.of());
    }

    private static String names(List<Path> files) {
        return String.join(", ", files.stream().map(f -> f.getFileName().toString()).toList());
    }
}
