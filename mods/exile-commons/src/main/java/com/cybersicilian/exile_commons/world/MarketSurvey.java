package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_commons.finance.MarketGround;

/** SettlementData.Town.square uses the centre of the largest commercial district.
 * If a concave boundary leaves that square outside the parcel, grant no lease. */
final class MarketSurvey {
    private MarketSurvey() {}
    static MarketGround.Site square(Districts book) {
        var d=book.largest(DistrictKind.COMMERCIAL).orElse(null);
        if(d==null || d.cells.isEmpty()) return null;
        int[] m=d.cells.middle();
        return d.cells.contains(m[0],m[1])?new MarketGround.Site(d.id,m[0],m[1]):null;
    }
}
