package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.cybersicilian.exile_core.multiblock.form.BlockChoices;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** A view of a compiled service pattern, with no controller, contents or placement
 * authority. Outward row one is immediately beyond the core, away from its host. */
public record YardGuide(ResourceLocation host, String name, List<ResourceLocation> modules,
                        List<Spot> spots, Map<Character, BlockChoices> palette,
                        char role, List<ResourceLocation> high, List<YardRating> ratings) {
    public YardGuide(ResourceLocation host,String name,List<ResourceLocation> modules,List<Spot> spots,
                     Map<Character,BlockChoices> palette,char role,List<ResourceLocation> high) {
        this(host,name,modules,spots,palette,role,high,List.of());
    }

    YardGuide withRatings(List<YardRating> rows) {
        return new YardGuide(host,name,modules,spots,palette,role,high,rows);
    }

    public record Spot(int right, int up, int out, int course, char key) {
        public Spot {
            if (right < -24 || right > 24 || up < 0 || up >= 48 || out < 1 || out > 49 ||
                    course < 0 || course > 3 || Character.isWhitespace(key) || Character.isISOControl(key))
                throw new IllegalArgumentException("Invalid service pattern position");
        }
    }
    public record Size(int width, int height, int depth) {}

    public YardGuide {
        modules = List.copyOf(modules);
        spots = List.copyOf(spots);
        palette = Map.copyOf(palette);
        high = List.copyOf(high);
        ratings = List.copyOf(ratings);
        if (name.isBlank() || name.length() > 128 || modules.isEmpty() || modules.size() > 32 || new HashSet<>(modules).size() != modules.size() ||
                spots.isEmpty() || spots.size() > 2048 || palette.isEmpty() || palette.size() > 128 ||
                palette.values().stream().anyMatch(p -> p.options().size() > 64))
            throw new IllegalArgumentException("Invalid service pattern dimensions");
        if (high.isEmpty() != (role == 0) || !high.isEmpty() && (!palette.containsKey(role)
                || !palette.get(role).options().containsAll(high) || new HashSet<>(high).size() != high.size()
                || high.containsAll(palette.get(role).options())))
            throw new IllegalArgumentException("Invalid service material list");
        var visited = new HashSet<Integer>();
        var keys = new HashSet<Character>();
        int mask = 0;
        var baseKeys = new HashSet<Character>();
        int[] first = {50,50,50,50}, last = new int[4];
        for (var s : spots) {
            if (!visited.add(((s.up * 50 + s.out) * 50 + 24 + s.right)))
                throw new IllegalArgumentException("Overlapping service pattern cells");
            keys.add(s.key);
            if (s.course == 0) baseKeys.add(s.key);
            first[s.course] = Math.min(first[s.course],s.out);
            last[s.course] = Math.max(last[s.course],s.out);
            mask |= 1 << s.course;
        }
        for (int i=1;i<first.length;i++) if (first[i] <= last[i-1])
            throw new IllegalArgumentException("Interleaved service courses");
        if (!baseKeys.equals(keys) || !keys.equals(palette.keySet()) || (mask & (mask + 1)) != 0)
            throw new IllegalArgumentException("Missing service pattern cells");
        int courseCount=Integer.bitCount(mask);
        if(ratings.size()>YardRating.MAX_CORES || ratings.stream().map(YardRating::core).distinct().count()!=ratings.size()
                || ratings.stream().map(YardRating::measure).distinct().count()>1)
            throw new IllegalArgumentException("Invalid core rating set");
        for(var r:ratings)if(r.standard().size()!=courseCount || r.graded().isEmpty()!=high.isEmpty())
            throw new IllegalArgumentException("Inconsistent yard rating dimensions");
    }

    static YardGuide of(ResourceLocation host,ServiceYards.Plan plan,List<ResourceLocation> modules) {
        var groups = plan.sections();
        var parts = new ArrayList<Spot>();
        var palette = new LinkedHashMap<Character,BlockChoices>();
        for (int i = 0; i <= groups.courses().size(); i++) {
            var cells = i == 0 ? plan.cells() : groups.courses().get(i - 1);
            for (var cell : cells) {
                char c = cell.key().charAt(0);
                var old = palette.putIfAbsent(c,cell.choices());
                if (old != null && !old.equals(cell.choices()))
                    throw new IllegalArgumentException("Inconsistent service role " + c);
                parts.add(new Spot(cell.right(),cell.up(),cell.out(),i,c));
            }
        }
        return new YardGuide(host,plan.name(),modules,parts,palette,groups.role().isEmpty() ? 0 : groups.role().charAt(0),
                groups.high().stream().sorted().toList());
    }

    public int maximum() { return spots.stream().mapToInt(Spot::course).max().orElseThrow(); }

    public Size size(int count) {
        if (count < 0 || count > maximum()) throw new IllegalArgumentException("Course out of range");
        int radius = 0, top = 0, depth = 0;
        for (var s : spots) if (s.course <= count) {
            radius = Math.max(radius, Math.abs(s.right));
            top = Math.max(top,s.up + 1);
            depth = Math.max(depth,s.out);
        }
        return new Size(2 * radius + 1,top,depth);
    }

    /** This diagram is local to a read-only Ledger page. The host design remains
     * the only target for orders, stamps or hologram requests. */
    public FrameGuide diagram(int act,int count,boolean upgraded) {
        if (upgraded && high.isEmpty()) throw new IllegalArgumentException("No service grade");
        var size = size(count);
        var rows = new char[size.height][size.depth][size.width];
        for (var level : rows) for (var row : level) Arrays.fill(row,' ');
        Map<Character,FrameGuide.Material> materials = new HashMap<>();
        for (var s : spots) if (s.course <= count) {
            rows[s.up][size.depth - s.out][size.width / 2 + s.right] = s.key;
            materials.computeIfAbsent(s.key,k -> {
                var options = palette.get(k).options();
                var choice = options.getFirst();
                if (k == role) choice = options.stream().filter(id -> high.contains(id) == upgraded).findFirst().orElseThrow();
                return new FrameGuide.Material(choice.toString(),
                        options.stream().map(id -> BlockMatcher.parse(id.toString())).toList());
            });
        }
        var layers = Arrays.stream(rows).map(level -> Arrays.stream(level).map(String::new).toList()).toList();
        var reference = host.withPath("service_guide/" + host.getPath());
        return new FrameGuide(reference,host.getPath(),act,false,false,layers,Map.copyOf(materials));
    }
}
