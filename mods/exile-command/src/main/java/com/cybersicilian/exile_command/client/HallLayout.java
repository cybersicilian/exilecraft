package com.cybersicilian.exile_command.client;

/** The same measured cells drive drawing, keyboard focus, hit tests and the compact layout. */
record HallLayout(TownFrame b, boolean assignedRow) {
    HallLayout(TownFrame b) { this(b,false); }
    enum View { JOBS, COMPARE, REVIEW, CREW, SKILLS }
    boolean tight() { return b.map() < 315; }
    boolean wide() { return b.map() >= 454; }
    int left() { return b.pad(); }
    int end() { return b.map() - left(); }
    int width() { return end() - left(); }
    int bar() { return b.compact() ? 17 : Math.clamp(b.height()/16, 20, 30); }
    int row() { return b.compact() ? 14 : Math.clamp((b.bottom()-b.top())/12, 16, 26); }
    int head() { return b.top()+bar(); }
    int start() { return head()+row(); }
    int tail() { return b.bottom()-bar(); }
    int count() { return Math.max(1,(tail()-start())/row()-(assignedRow?1:0)); }
    int at(double x, double y, int first) {
        return x < left() || x >= end() || y < start() || y >= start()+count()*row()
                ? -1 : first + (int)((y-start())/row());
    }
    int fit(int first, int total) { return Math.clamp(first, 0, Math.max(0,total-count())); }
    int reveal(int first, int total, int at) {
        if (at < 0 || at >= total) return fit(first,total);
        return fit(Math.clamp(first,Math.max(0,at-count()+1),at),total);
    }
    int supplyEdge(int col) {
        // Stock and Short are whole numbers. Give the recovered space to actual good names.
        int figures=bands()-1;
        int first=Math.min(176,Math.min(width()-figures*40,Math.max(119,width()*38/100)));
        return col<=0?left():col>=bands()?end():left()+first+(width()-first)*(col-1)/figures;
    }
    int bands() { return tight() ? 3 : wide() ? 5 : 4; }
    int cols(View mode) {
        return switch (mode) {
            case JOBS, REVIEW -> bands();
            case CREW -> 8;
            case COMPARE -> wide() ? 6 : tight() ? 3 : 4;
            case SKILLS -> tight() ? 4 : 7;
        };
    }
    int edge(View mode, int i) {
        if (i == 0) return left();
        if (i >= cols(mode)) return end();
        // On the smallest screen leave just enough for the staffing count or the level.
        if (tight() && i==2 && mode==View.JOBS) return end()-46;
        if (tight() && i==2 && mode==View.COMPARE) return end()-Math.max(71,width()/3);
        int prefix = switch (mode) {
            case CREW -> Math.min(146, Math.min(width()-7*16, Math.max(83,width()/4)));
            case SKILLS -> Math.min(142, tight() ? 81 : Math.max(91, width()/4));
            case COMPARE -> tight() ? 78 : Math.min(139,Math.max(91,width()/4));
            default -> Math.min(145, tight() ? 81 : Math.max(91,width()/4));
        };
        return left()+prefix+(width()-prefix)*(i-1)/(cols(mode)-1);
    }
    int size(View mode, int i) { return edge(mode, i+1)-edge(mode,i); }
    int column(View mode, double x) {
        if (x >= left()) for (int i=0;i<cols(mode);i++) if (x < edge(mode,i+1)) return i;
        return -1;
    }
    int find() { return end() - Math.min(180, Math.max(74, width()/3)); }
    int middle() { return find() - Math.min(101, Math.max(56, width()/4)); }
    int page(int i) { return left()+width()*i/4+(tight()?(i==1?-4:i==2?3:0):0); }
    int control(double x) {
        if (x >= left() && x < end()) for (int i=0;i<4;i++) if (x < page(i+1)) return i;
        return -1;
    }
}
