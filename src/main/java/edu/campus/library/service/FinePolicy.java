package edu.campus.library.service;

import edu.campus.library.domain.fine.FineStrategy;
import edu.campus.library.domain.member.MemberType;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;

/** Chooses the fine Strategy for a reader type. Configured in App. */
public class FinePolicy {
    private final Function<MemberType, FineStrategy> strategies;

    /** A fixed strategy per reader type. */
    public FinePolicy(Map<MemberType, FineStrategy> strategies) {
        Map<MemberType, FineStrategy> copy = new EnumMap<>(strategies);
        for (MemberType t : MemberType.values()) {
            if (!copy.containsKey(t)) {
                throw new IllegalArgumentException("No fine strategy for " + t);
            }
        }
        this.strategies = copy::get;
    }

    /** Strategies looked up each time, e.g. from the current library settings. */
    public FinePolicy(Function<MemberType, FineStrategy> strategies) {
        this.strategies = strategies;
    }

    public FineStrategy strategyFor(MemberType type) {
        return strategies.apply(type);
    }
}
