package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.district.*;
import com.cybersicilian.exile_commons.finance.MarketGround;

public final class MarketSurveyCheck {
    public static void main(String[] args) {
        var book=new Districts();
        var walls=new Cells();
        walls.add(40,40);
        book.restore(1,DistrictKind.RESIDENTIAL,"Hearth",walls,0);
        assert MarketSurvey.square(book)==null;
        var plot=new Cells();
        plot.add(-340,915);
        plot.add(-334,915);
        book.restore(47,DistrictKind.COMMERCIAL,"High Street",plot,0);
        assert MarketSurvey.square(book)==null;
        plot.add(-337,915);
        assert MarketSurvey.square(book).equals(new MarketGround.Site(47,-337,915));
        var next=new Cells();
        for(int i=0;i<5;i++) next.add(i,1);
        book.restore(48,DistrictKind.COMMERCIAL,"New Market",next,0);
        assert MarketSurvey.square(book).equals(new MarketGround.Site(48,2,1));
        System.out.println("PASS real market district, concave gap, new land and residential exclusion");
    }
}
