package com.cybersicilian.exile_wilderness.world.wayworks;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** No game classes. Compare the real scheduler to destructive list draws and
 * compare whole-block reservations to a dense occupancy grid. */
final class MigrationProbe {
    private record Choice(int id, int weight) {}

    private static void choices(String line) {
        var entries=new ArrayList<Choice>();
        for (String token : line.split(" ")) entries.add(new Choice(entries.size(),Integer.parseInt(token)));
        var choices=new StartChoices<>(entries,Choice::weight);
        for (int sample=0;sample<128;sample++) {
            var expected=new ArrayList<Integer>();
            var actual=new ArrayList<Integer>();
            var reference=new Random(sample);
            var subject=new Random(sample);
            var remaining=new ArrayList<>(entries);
            int accept=sample%(entries.size()+1);
            while (!remaining.isEmpty()) {
                int pick=0;
                if (entries.size()>1) {
                    int sum=0;
                    for (var e:remaining) sum+=e.weight;
                    int roll=reference.nextInt(sum);
                    while ((roll-=remaining.get(pick).weight)>=0) pick++;
                }
                int id=remaining.remove(pick).id;
                expected.add(id);
                if (id==accept) break;
            }
            boolean found=choices.select(subject::nextInt,e->{actual.add(e.id);return e.id==accept;});
            if (found!=(accept<entries.size()) || !actual.equals(expected) || reference.nextLong()!=subject.nextLong())
                throw new AssertionError(line+" expected "+expected+" got "+actual);
        }
    }

    private static void occupancy() {
        var random=new Random(27);
        for (int trial=0;trial<100;trial++) {
            var space=new PieceSpace(new PieceSpace.Box(-8,-8,-8,7,7,7));
            space.exclude(new PieceSpace.Box(-9,-9,-9,-4,-4,-4));
            boolean[][][] used=new boolean[16][16][16];
            for (int i=0;i<1000;i++) {
                int x=random.nextInt(20)-10, y=random.nextInt(20)-10, z=random.nextInt(20)-10;
                int a=x+random.nextInt(5), b=y+random.nextInt(5), c=z+random.nextInt(5);
                boolean fits=true;
                for (int u=x;u<=a;u++) for (int v=y;v<=b;v++) for (int w=z;w<=c;w++)
                    if (u< -8 || v< -8 || w< -8 || u>7 || v>7 || w>7 || (u<=-4 && v<=-4 && w<=-4)
                            || used[u+8][v+8][w+8]) fits=false;
                if (fits!=space.reserve(new PieceSpace.Box(x,y,z,a,b,c))) throw new AssertionError("overlap");
                if (fits) for (int u=x;u<=a;u++) for (int v=y;v<=b;v++) for (int w=z;w<=c;w++)
                    used[u+8][v+8][w+8]=true;
            }
        }
    }

    private record Piece(int index, PiecePlan.Footprint box) {}

    private static long project(String row) {
        var pieces=new ArrayList<Piece>();
        for (String token : row.split(" ")) {
            PiecePlan.Footprint box=null;
            if (!token.equals("-")) {
                var b=java.util.Arrays.stream(token.split(",")).mapToInt(Integer::parseInt).toArray();
                box=new PiecePlan.Footprint(b[0],b[1],b[2],b[3]);
            }
            pieces.add(new Piece(pieces.size(),box));
        }
        var plan=new PiecePlan<>(pieces,Piece::box);
        long skipped=0;
        for (var pivot:pieces) {
            if (pivot.box==null) continue;
            for (int x=pivot.box.x0()-1;x<=pivot.box.x1()+1;x++)
                for (int z=pivot.box.z0()-1;z<=pivot.box.z1()+1;z++) {
                    final int u=x,v=z;
                    java.util.function.Predicate<Piece> hits=p->p.box==null || p.box.covers(u,v);
                    var local=plan.at(x,z);
                    if (!local.stream().filter(hits).toList().equals(pieces.stream().filter(hits).toList()))
                        throw new AssertionError("missing piece or wrong order");
                    skipped+=pieces.size()-local.size();
                }
        }
        return skipped;
    }

    private static void projection(String[] args) throws Exception {
        if (project("0,0,2,1 - -1,-1,0,0 1,0,2,2 - 1,1,1,1 1,1,1,1 -2,2,2,2")==0)
            throw new AssertionError("no filtering");
        if (project("-10,0,35,0 -")!=0) throw new AssertionError("unbounded index");
        if (args.length>1) {
            var rows=Files.readAllLines(Path.of(args[1]));
            long skipped=0;
            for (String row:rows) skipped+=project(row);
            System.out.println(rows.size()+" saved starts, "+skipped+" candidate visits skipped in projection trials");
        }
    }

    public static void main(String[] args) throws Exception {
        List<String> groups=args.length==0 ? List.of("1","3 1","5 2 9 3","1 1 1 1 1","1000 1 50")
                : Files.readAllLines(Path.of(args[0]));
        if (groups.isEmpty()) throw new AssertionError("no structure sets");
        groups.forEach(MigrationProbe::choices);
        occupancy();
        projection(args);
        System.out.println(groups.size()+" groups, "+groups.size()*128+" selection sequences, 100000 box trials passed");
    }
}
