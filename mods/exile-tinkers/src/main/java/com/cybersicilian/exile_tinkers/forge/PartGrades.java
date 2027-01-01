package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.assembly.ToolGrade;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.forging.Profile;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.modifier.TinkersModifiers;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import com.cybersicilian.exile.rules.forging.Temper;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolPartsHook;
import slimeknights.tconstruct.library.tools.part.IToolPart;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * What each part slot of a graded tool was made at, kept on the tool so swapping a part at the Tinker Station
 * re-grades it (#393): the slot takes the new part's grade, the rest and the fit stay, and the tool's grade is
 * worked out again by {@link ToolGrade}. Stored in the tool's persistent data: {@code exile_tinkers:part_grades} (one
 * grade ordinal per part slot, -1 for a slot laid empty) and {@code exile_tinkers:fit} (absent for gear the station
 * built). A tool with no record (loot, or built before records) counts every part at its current grade.
 *
 * <p>The parts' profiles are kept the same way ({@code exile_tinkers:part_profiles}, #2912): the tool leans by its
 * first shaped part ({@link Profile#lean}), so swapping that part out takes the lean with it and swapping a shaped
 * part in brings its own. A tool with no profile record keeps the lean it has until a shaped part is swapped in.
 *
 * <p>Recorded .11 parts bring their own temper and fold. Legacy temper and the fit's look stay as they were. A socket a Masterwork grade brought is never taken back, so a
 * gem in it is never lost.
 */
public final class PartGrades {
    static final ResourceLocation PARTS = ExileTinkers.id("part_grades");
    static final ResourceLocation FIT = ExileTinkers.id("fit");
    static final ResourceLocation PROFILES = ExileTinkers.id("part_profiles");
    private static final int EMPTY = -1;
    private static final ResourceLocation EDGES = ExileTinkers.id("part_edges");
    private static final ResourceLocation EXTRA = ExileTinkers.id("edge_traits");

    static void applyEdges(ToolStack tool, List<ItemStack> parts) {
        int[] edges=new int[parts.size()];
        for (int i=0;i<edges.length;i++) edges[i]=edge(parts.get(i));
        updateEdges(tool,edges);
    }

    private static int edge(ItemStack part) {
        Forged f=part.isEmpty()?null:part.get(Forge.FORGED.get());
        return f!=null && f.differential()?1:0;
    }

    /** A hard edge and a springy back. Only remove traits this treatment actually added. */
    private static boolean updateEdges(ToolStack tool,int[] edges) {
        var data=tool.getPersistentData();
        boolean active=Arrays.stream(edges).anyMatch(v -> v!=0);
        if (active || data.contains(EDGES,Tag.TAG_INT_ARRAY)) data.put(EDGES,new IntArrayTag(edges));
        int prior=data.getInt(EXTRA);
        int owned=prior;
        for (var temper:List.of(Temper.STRAW,Temper.BLUE)) {
            var id=ForgedTools.temperModifier(temper);
            int flag=temper==Temper.STRAW?1:2;
            if (active && tool.getUpgrades().getLevel(id)==0) {
                tool.addModifier(id,1);
                owned|=flag;
            } else if (!active && (owned&flag)!=0) {
                if (tool.getUpgrades().getLevel(id)>0) tool.removeModifier(id,1);
                owned&=~flag;
            }
        }
        if (owned!=prior) data.putInt(EXTRA,owned);
        return owned!=prior;
    }

    private static boolean replaceEdge(ToolStack tool,int index,ItemStack part,int size) {
        int[] edges=new int[size];
        if (tool.getPersistentData().contains(EDGES,Tag.TAG_INT_ARRAY)) {
            int[] kept=tool.getPersistentData().get(EDGES,(tag,key)->tag.getIntArray(key));
            System.arraycopy(kept,0,edges,0,Math.min(kept.length,size));
        }
        edges[index]=edge(part);
        return updateEdges(tool,edges);
    }

    private PartGrades() {
    }

    /** Remembers the parts' grades, in part order, and the fit, on a freshly built tool. */
    static void record(ToolStack tool, List<ItemStack> parts, Optional<ForgeQuality> fit) {
        int[] grades = new int[parts.size()];
        for (int i = 0; i < grades.length; i++) {
            ItemStack part = parts.get(i);
            PartState.record(tool,i,part);
            grades[i] = part.isEmpty() ? EMPTY : ForgedTools.gradeOf(part).ordinal();
        }
        tool.getPersistentData().put(PARTS, new IntArrayTag(grades));
        fit.ifPresent(f -> tool.getPersistentData().putInt(FIT, f.ordinal()));
        int[] profiles = new int[parts.size()];
        for (int i = 0; i < profiles.length; i++) {
            ItemStack part = parts.get(i);
            profiles[i] = part.isEmpty() ? EMPTY : ForgedTools.profileOf(part).ordinal();
        }
        tool.getPersistentData().put(PROFILES, new IntArrayTag(profiles));
    }

    /**
     * Re-leans a tool whose part at {@code index} is now {@code part}: the slot takes the new part's profile and the
     * tool leans by its first shaped part again. True when its lean changed.
     */
    private static boolean reprofile(ToolStack tool, int index, ItemStack part, int size) {
        boolean recorded = tool.getPersistentData().contains(PROFILES, Tag.TAG_INT_ARRAY);
        int[] profiles = new int[size];
        Arrays.fill(profiles, EMPTY);
        if (recorded) {
            int[] kept = tool.getPersistentData().get(PROFILES, (tag, key) -> tag.getIntArray(key));
            System.arraycopy(kept, 0, profiles, 0, Math.min(kept.length, size));
        }
        profiles[index] = ForgedTools.profileOf(part).ordinal();
        tool.getPersistentData().put(PROFILES, new IntArrayTag(profiles));
        List<Profile> laid = new ArrayList<>();
        for (int p : profiles) {
            laid.add(p < 0 || p >= Profile.values().length ? null : Profile.values()[p]);
        }
        Optional<Profile> want = Profile.lean(laid);
        Optional<Profile> has = lean(tool);
        if (want.equals(has) || (!recorded && want.isEmpty())) {
            return false;   // no record and no shaped part come in: the lean it has stays
        }
        has.ifPresent(p -> {
            ModifierId old = ForgedTools.profileModifier(p);
            tool.removeModifier(old, tool.getUpgrades().getLevel(old));
        });
        want.ifPresent(p -> tool.addModifier(ForgedTools.profileModifier(p), 1));
        return true;
    }

    /** The profile the tool's lean modifier says, none with none. */
    static Optional<Profile> lean(ToolStack tool) {
        for (Profile p : Profile.values()) {
            if (p.leans() && tool.getUpgrades().getLevel(ForgedTools.profileModifier(p)) > 0) {
                return Optional.of(p);
            }
        }
        return Optional.empty();
    }

    /**
     * If this station craft swapped a part on the tool in its tool slot, re-grades the result; true when it was a
     * swap (so it is not also graded as a fresh build). The swapped slot is found as Tinkers finds it
     * ({@code TinkerStationPartSwapping}): the first part in the inputs, at its own input index when the tool wants
     * that part there, else at the first slot that takes it.
     */
    static boolean onSwap(Container station, ItemStack result) {
        ItemStack held = station.getContainerSize() > 1 ? station.getItem(0) : ItemStack.EMPTY;
        if (held.isEmpty() || !ToolStack.isInitialized(held) || held.getItem() != result.getItem()) {
            return false;
        }
        ToolStack tool = ToolStack.from(result);
        List<IToolPart> wanted = ToolPartsHook.parts(tool.getDefinition());
        for (int i = 0; i + 1 < station.getContainerSize(); i++) {
            ItemStack input = station.getItem(i + 1);
            if (input.getItem() instanceof IToolPart part && wanted.contains(part)) {
                int index = i < wanted.size() && wanted.get(i) == part ? i : wanted.indexOf(part);
                if (PartState.matches(tool,index,input)) PartState.surface(result,index,input);
                if (swap(tool, index, input)) {
                    tool.rebuildStats();
                    tool.updateStack(result);
                }
                return true;
            }
        }
        return false;
    }

    /** Re-grades and re-leans a tool whose part at {@code index} is now {@code part}; true when its modifiers changed. */
    public static boolean swap(ToolStack tool, int index, ItemStack part) {
        int size = ToolPartsHook.parts(tool.getDefinition()).size();
        Optional<ForgeQuality> fit = tool.getPersistentData().contains(FIT, Tag.TAG_INT)
                ? Optional.of(ForgeQuality.values()[tool.getPersistentData().getInt(FIT)]) : Optional.empty();
        ForgeQuality current = current(tool);
        int[] grades;
        if (tool.getPersistentData().contains(PARTS, Tag.TAG_INT_ARRAY)) {
            int[] kept = tool.getPersistentData().get(PARTS, (tag, key) -> tag.getIntArray(key));
            grades = Arrays.copyOf(kept, size);
            Arrays.fill(grades, Math.min(kept.length, size), size, EMPTY);   // slots the record never saw
        } else {
            grades = new int[size];
            Arrays.fill(grades, current.ordinal());   // no record: every part at the tool's grade
        }
        if (index < 0 || index >= size) {
            return false;
        }
        boolean leaned = reprofile(tool, index, part, size);
        // Remove only the extra differential traits before promoting a new primary temper.
        // Keep the edge array intact so replaceEdge can reapply other slots afterwards.
        boolean detached=false;
        if (com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED) {
            int owned=tool.getPersistentData().getInt(EXTRA);
            if (owned!=0) {
                for (Temper t:List.of(Temper.STRAW,Temper.BLUE)) {
                    var id=ForgedTools.temperModifier(t);
                    if ((owned & (t==Temper.STRAW?1:2))!=0 && tool.getUpgrades().getLevel(id)>0)
                        tool.removeModifier(id,1);
                }
                tool.getPersistentData().putInt(EXTRA,0);
                detached=true;
            }
        }
        boolean facingChanged=PartState.swap(tool,index,part);
        boolean edgeChanged=replaceEdge(tool,index,part,size);
        grades[index] = ForgedTools.gradeOf(part).ordinal();
        tool.getPersistentData().put(PARTS, new IntArrayTag(grades));
        List<ForgeQuality> laid = new ArrayList<>();
        for (int g : grades) {
            if (g != EMPTY) {
                laid.add(ForgeQuality.values()[g]);
            }
        }
        ForgeQuality grade = fit.map(f -> ToolGrade.of(laid, f)).orElseGet(() -> ToolGrade.ofParts(laid));
        if (grade == current) {
            return leaned || detached || edgeChanged || facingChanged;
        }
        if (current != ForgeQuality.PLAIN) {
            ModifierId old = ForgedTools.qualityModifier(current);
            tool.removeModifier(old, tool.getUpgrades().getLevel(old));
        }
        if (grade != ForgeQuality.PLAIN) {
            tool.addModifier(ForgedTools.qualityModifier(grade), 1);
        }
        if (grade == ForgeQuality.MASTERWORK && tool.getUpgrades().getLevel(TinkersModifiers.SOCKET) == 0) {
            tool.addModifier(TinkersModifiers.SOCKET, 1);
        }
        return true;
    }

    /** The grade the tool's quality modifier says, Plain with none. */
    static ForgeQuality current(ToolStack tool) {
        for (ForgeQuality q : ForgeQuality.values()) {
            if (q != ForgeQuality.PLAIN && tool.getUpgrades().getLevel(ForgedTools.qualityModifier(q)) > 0) {
                return q;
            }
        }
        return ForgeQuality.PLAIN;
    }
}
