package dev.xpotato.mc.common;

import dev.xpotato.mc.domain.Planner;

/** Server adapter must check identity, version and capacity in the same operation. */
public interface Port {
    Planner.Input observe();
    boolean tryCommit(Planner.Plan plan);
}
