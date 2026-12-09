package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;

import java.util.Comparator;

/**
 * The game's company (docs/companies.md: a players' house, or one character alone) and the realm house that stands for
 * it. {@code company} is the game's key: a house's id, or {@code c:} and a character id for someone in no house.
 */
public record CompanyHouse(String company, HouseId house) {
    public static final Comparator<CompanyHouse> ORDER = Comparator.comparing(CompanyHouse::company);
}
