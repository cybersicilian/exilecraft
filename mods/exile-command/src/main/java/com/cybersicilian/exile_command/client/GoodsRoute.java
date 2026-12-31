package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.TownView.Good;
import java.util.ArrayDeque;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/** Follow an input without losing the previous good, filter or place in a large list. */
final class GoodsRoute {
    private record View(String id,String text,boolean gaps,int first) {}
    private final ArrayDeque<View> trail=new ArrayDeque<>();
    final TableSearch<Good> find;
    private UUID town;
    private String id="";
    private int first;
    private boolean gaps, exact;
    private View resume;
    private List<Good> source;
    private List<Good> rows=List.of();
    private int index=-1;

    GoodsRoute(Function<Good,String> text) {
        find=new TableSearch<>(text,this::changed).retainOnBack();
    }
    int first() { return first; }
    int index() { return index; }
    Good current() { return index<0?null:rows.get(index); }
    String wanted() { return exact && index<0?id:""; }
    boolean gaps() { return gaps; }
    boolean nested() { return !trail.isEmpty(); }
    boolean inspecting() { return resume!=null; }
    void enter(UUID town) {
        if (town.equals(this.town)) return;
        this.town=town;
        resume=null;
        trail.clear();
        restore(new View("","",false,0));
    }

    private View view() { return new View(id,find.value(),gaps,first); }
    private void restore(View back) {
        find.reset();
        find.replace(back.text);
        gaps=back.gaps;
        first=back.first;
        id=back.id;
        exact=!id.isBlank();
        source=null;
        rows=List.of();
        index=-1;
    }
    void leave() {
        var previous=resume!=null?resume:trail.peekFirst();
        if (previous!=null) restore(previous);
        trail.clear();
        resume=null;
        find.blur();
    }
    void inspect(String good) {
        if (resume==null) resume=view();
        trail.clear();
        restore(new View(good,"",false,0));
    }
    void follow(String good) {
        if (good.isBlank() || good.equals(id)) return;
        if (trail.size()==32) trail.removeFirst();
        trail.addLast(view());
        restore(new View(good,"",false,0));
    }
    boolean back() {
        var previous=trail.pollLast();
        if (previous==null) return false;
        restore(previous);
        return true;
    }
    private void changed() { first=0; source=null; exact=false; }
    void toggle() { gaps=!gaps; changed(); }
    void all() { gaps=false;find.clear();id="";changed(); }

    List<Good> read(List<Good> items,HallLayout box) {
        if (source!=items) {
            source=items;
            var hits=find.rows(items);
            rows=gaps?hits.stream().filter(row -> row.supply()>0).toList():hits;
            index=-1;
            for (int i=0;i<rows.size();i++) if (id.equals(rows.get(i).id())) { index=i; break; }
            if (index<0 && !exact && !rows.isEmpty()) index=0;
            if (index>=0) { id=rows.get(index).id(); exact=true; }
        }
        first=box.reveal(first,rows.size(),index);
        return rows;
    }
    /** Advance the viewport as a unit. A short last page keeps the selected good in view. */
    boolean page(int direction,HallLayout box) {
        int step=Integer.signum(direction)*box.count();
        if (step==0 || rows.isEmpty() || (step>0 ? first+step>=rows.size() : first==0)) return false;
        int next=first+step;
        first=box.fit(next,rows.size());
        return move(next,box);
    }
    boolean move(int next,HallLayout box) {
        if (rows.isEmpty()) return false;
        index=Math.clamp(next,0,rows.size()-1);
        id=rows.get(index).id();
        exact=true;
        first=box.reveal(first,rows.size(),index);
        return true;
    }
}
