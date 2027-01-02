package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.*;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import static com.cybersicilian.exile_core.skills.OddJobsWaveTenPerks.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

public final class Teaching {
    private Teaching() {}
    private static final String APPRENTICE = "apprentice", LEGACIES = "capstones";
    private record Guide(UUID student, UUID teacher, long end) {}
    private record Attempt(UUID student, Component lesson, long end) {}
    private static final Map<ServerPlayer, Guide> GUIDES = new WeakHashMap<>();
    private static final Map<ServerPlayer, Attempt> REVIEW = new WeakHashMap<>();

    private static Skill subject(ServerPlayer p, ItemStack paper) {
        if (paper.has(DataComponents.CUSTOM_NAME)) {
            String name = paper.getHoverName().getString().trim().toLowerCase(Locale.ROOT).replace(' ','_');
            var named = Skill.byId(name);
            if (named.isPresent()) return named.get();
        }
        return ExileXp.of(p).lastTrained;
    }

    private static boolean close(ServerPlayer p, ServerPlayer q) {
        return q != p && p.isAlive() && q.isAlive() && p.level() == q.level() && p.distanceToSqr(q) <= 144 && Fellows.sameParty(p,q)
                && p.hasLineOfSight(q);
    }

    static boolean pair(ServerPlayer p, ServerPlayer q, ItemStack held) {
        if (!close(p,q)) return false;
        if (held.is(Items.PAPER) && ExileSkills.has(p,POP_QUIZ)) {
            var skill = subject(p,held);
            if (skill == null) return false;
            var pool = SkillTable.constellation(skill).map(c -> c.nodes().stream().filter(n -> !n.isRoot()).toList())
                    .orElse(List.of());
            if (pool.isEmpty()) return false;
            var node = pool.get(p.getRandom().nextInt(pool.size()));
            var line = SkillTable.name(skill.id()).append(" · ").append(node.name()).append(" — ").append(node.text());
            p.sendSystemMessage(line);
            q.sendSystemMessage(line);
            ExileXp.awardFirst(p,Skill.named("teaching"),4,"quiz:"+skill.id()+":"+p.level().getDayTime()/24000);
        } else if (held.is(Items.BOOK) && ExileSkills.has(p,LEGACY)) {
            state(p).putUUID(APPRENTICE, Characters.id(q));
            p.displayClientMessage(Component.translatable("exile_core.teaching.apprentice",q.getDisplayName()),true);
        } else if (held.isEmpty() && ExileSkills.has(p,HANDS_ON)) {
            GUIDES.put(q,new Guide(Characters.id(q),Characters.id(p),p.level().getGameTime()+600));
            q.displayClientMessage(Component.translatable("exile_core.teaching.guide",p.getDisplayName()),true);
        } else return false;
        return true;
    }

    private static ServerPlayer teacher(ServerPlayer student) {
        var g = GUIDES.get(student);
        if (g == null) return null;
        if (student.level().getGameTime() <= g.end && Characters.is(student,g.student)
                && Characters.awake(student.server,g.teacher) instanceof ServerPlayer p
                && close(student,p) && ExileSkills.has(p,HANDS_ON)) return p;
        GUIDES.remove(student);
        return null;
    }

    public static int level(ServerPlayer student, Skill skill) {
        var guide = teacher(student);
        int own = ExileXp.of(student).level(skill);
        return guide == null ? own : Math.max(own, ExileXp.of(guide).level(skill));
    }

    /** Consume guidance per attempt, including the first attempt of a multi-set batch. */
    public static void finish(ServerPlayer student) {
        var p = teacher(student);
        GUIDES.remove(student);
        if (p != null) ExileXp.awardFirst(p,Skill.named("teaching"),5,"hands_on");
    }

    /** A finished set gives the mentor something to review. Only one nearby teacher can help. */
    public static void review(ServerPlayer student, Skill skill, int rating) {
        if (skill == null || rating < 1) return;
        var lesson = Component.translatable("exile_core.teaching.level", SkillTable.name(skill.id()),
                level(student, skill), rating);
        REVIEW.put(student, new Attempt(Characters.id(student), lesson, student.level().getGameTime() + 600));
        if (ExileXp.of(student).level(skill) >= rating) return;
        for (var teacher : Fellows.partyNear(student, student.position(), 12)) {
            if (!close(student, teacher) || !ExileSkills.has(teacher, PATIENCE)) continue;
            if (com.cybersicilian.exile_core.event.NicheActs.rationed(student, "patience", 600)) {
                ExileXp.awardFirst(teacher, Skill.named("teaching"), 4, "patience");
                ExileXp.award(student, skill, 8);
            }
            return;
        }
    }

    static boolean show(PerkAction c) {
        var student = (ServerPlayer)c.target;
        var attempt = REVIEW.get(student);
        if (!close(c.p,student) || attempt == null || attempt.end < c.now || !Characters.is(student,attempt.student))
            return c.say("No recent rated craft");
        c.p.displayClientMessage(attempt.lesson,true);
        return true;
    }

    static boolean board(PerkAction c) {
        Skill s = subject(c.p,c.h);
        if (s == null || !FieldMarks.place(c,"lesson",1,168000)) return false;
        var entry = FieldMarks.get(c.l).sites.get(c.b.asLong());
        entry.putString("subject",s.id());
        return true;
    }

    static void readBoard(ServerPlayer pupil, CompoundTag entry) {
        pupil.sendSystemMessage(Component.literal(entry.getString("label")));
        if (!entry.hasUUID("owner") || !entry.contains("subject")) return;
        if (Characters.is(pupil,entry.getUUID("owner"))) return;
        Skill.byId(entry.getString("subject")).ifPresent(skill -> {
            ExileXp.awardFirst(pupil,skill,8,"lesson:"+entry.getUUID("owner")+":"+entry.getLong("pos")+":"+entry.getLong("end"));
            pupil.displayClientMessage(SkillTable.name(skill.id()),true);
        });
    }

    static Skill place(PerkAction c) {
        if (!c.block) return null;
        if (c.s.is(BlockTags.ANVIL) || c.s.is(Blocks.SMITHING_TABLE) || c.s.is(Blocks.BLAST_FURNACE)) return Skill.SMITHING;
        if (c.s.is(BlockTags.CORAL_BLOCKS) || c.s.is(BlockTags.CORALS)) return Skill.named("fishing");
        if (c.s.is(Blocks.FARMLAND)) return Skill.FARMING;
        if (c.s.is(Blocks.ENCHANTING_TABLE)) return Skill.named("enchanting");
        return null;
    }

    static boolean explain(PerkAction c) {
        var s = place(c);
        if (s == null) return false;
        var def = SkillTable.def(s);
        if (def.isEmpty()) return false;
        int n = 0;
        for (var q : Fellows.partyNear(c.p,c.p.position(),12)) {
            if (!close(c.p,q)) continue;
            q.sendSystemMessage(SkillTable.name(s.id()).append(" · ").append(def.get().trainedBy()));
            ExileXp.awardFirst(q,s,8,"trip:"+s.id());
            n++;
        }
        return n > 0;
    }

    static void legacy(ServerPlayer mentor, Perks.Constellation tree) {
        var data = state(mentor);
        if (!data.hasUUID(APPRENTICE) || !(Characters.awake(mentor.server,data.getUUID(APPRENTICE)) instanceof ServerPlayer q)
                || !Fellows.sameParty(mentor,q)) return;
        var cap = tree.nodes().stream().filter(Perks.Node::capstone).filter(n -> !ExileSkills.has(q,n.id())).max(Comparator.comparingInt(Perks.Node::level));
        if (cap.isEmpty()) return;
        var d = state(q);
        if (!d.contains(LEGACIES)) d.put(LEGACIES,new CompoundTag());
        d.getCompound(LEGACIES).putBoolean(cap.get().id(),true);
        offer(q,ExileSkills.progress(q));
        q.sendSystemMessage(Component.translatable("exile_core.teaching.legacy",cap.get().name()));
    }

    static void offer(ServerPlayer pupil, Progress progress) {
        if (!progress.offer().isEmpty()) return;
        var data = state(pupil);
        if (!data.contains(LEGACIES)) return;
        var queue = data.getCompound(LEGACIES);
        for (String id : List.copyOf(queue.getAllKeys())) {
            var node = SkillTable.node(id);
            if (node.isEmpty() || progress.has(id)) { queue.remove(id); continue; }
            if (SkillDraft.trees(pupil).stream().noneMatch(t -> t.skill() == node.get().skill())) continue;
            if (progress.inherit(node.get())) { queue.remove(id); break; }
        }
        if (queue.isEmpty()) data.remove(LEGACIES);
    }
}
