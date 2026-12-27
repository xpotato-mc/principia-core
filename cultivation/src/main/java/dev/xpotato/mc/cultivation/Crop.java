package dev.xpotato.mc.cultivation;

import java.util.Objects;
import java.util.Optional;

/**
 * One server-side crop transition at a time. Only stage and progress belong in block state.
 * The adapter must commit against the observed block before applying any drop, and must
 * not run a second loot path. No inventory, clock, chunk access or random source here.
 */
public final class Crop {
    public enum Seed { BUD_CUTTING, PADDY }
    public enum Stage {
        PLANTED(8), ROOTED(8), SEEDLING(4), TILLERING(4), HEADING(4), RIPE(0), REMOVED(0);
        private final int threshold;
        Stage(int threshold) { this.threshold = threshold; }
    }
    /** CANE_GROUND includes the vanilla water and ground checks, excluding cane-on-cane. */
    public enum Site { CANE_GROUND, WET_PADDY, DRY_PADDY, PAUSED, UNKNOWN, INVALID }
    public enum Event { RECHECK, GROWTH_SUCCESS, BREAK }
    public enum Effect { NONE, REPLACE_WITH_VANILLA_CANE_AGE_0, DROP_ONE_CUTTING, DROP_ONE_PADDY, DROP_THREE_PADDY }

    private Stage stage;
    private int progress;

    private Crop(Stage stage, int progress) {
        this.stage = Objects.requireNonNull(stage);
        if (progress < 0 || progress >= Math.max(1, stage.threshold))
            throw new IllegalArgumentException("Invalid crop progress");
        this.progress = progress;
    }

    public Stage stage() { return stage; }
    public int progress() { return progress; }

    public static int cuttingsFromCane(int stalks) {
        if (stalks < 0) throw new IllegalArgumentException("Negative cane count");
        return Math.multiplyExact(stalks, 2);
    }

    /** The caller consumes one seed only after successful placement. */
    public static Optional<Crop> plant(Seed seed, Site site, boolean empty) {
        Objects.requireNonNull(site);
        Stage initial = switch (seed) {
            case BUD_CUTTING -> site == Site.CANE_GROUND ? Stage.PLANTED : null;
            case PADDY -> site == Site.WET_PADDY ? Stage.SEEDLING : null;
        };
        return empty && initial != null ? Optional.of(new Crop(initial, 0)) : Optional.empty();
    }

    public static Crop restore(Stage stage, int progress) { return new Crop(stage, progress); }

    /** UNKNOWN includes unreadable or unloaded surroundings. DRY_PADDY still allows harvest. */
    public Effect apply(Site site, Event event) {
        Objects.requireNonNull(site);
        Objects.requireNonNull(event);
        if (stage == Stage.REMOVED || (site == Site.UNKNOWN && event != Event.BREAK)) return Effect.NONE;

        boolean cane = stage == Stage.PLANTED || stage == Stage.ROOTED;
        boolean suitable = cane ? site == Site.CANE_GROUND : site == Site.WET_PADDY;
        boolean paused = site == Site.PAUSED || (!cane && site == Site.DRY_PADDY);
        if (event == Event.BREAK || (!suitable && !paused)) {
            if (cane) return remove(Effect.DROP_ONE_CUTTING);
            return remove(stage == Stage.RIPE ? Effect.DROP_THREE_PADDY : Effect.DROP_ONE_PADDY);
        }
        if (paused || event != Event.GROWTH_SUCCESS || stage == Stage.RIPE) return Effect.NONE;
        if (++progress < stage.threshold) return Effect.NONE;
        if (stage == Stage.ROOTED) return remove(Effect.REPLACE_WITH_VANILLA_CANE_AGE_0);
        progress = 0;
        stage = switch (stage) {
            case PLANTED -> Stage.ROOTED;
            case SEEDLING -> Stage.TILLERING;
            case TILLERING -> Stage.HEADING;
            case HEADING -> Stage.RIPE;
            default -> throw new IllegalStateException("Unexpected crop stage " + stage);
        };
        return Effect.NONE;
    }

    /** Called once after irrigation, light and growth hooks pass. Only the first success can use compost. */
    int growIrrigatedRice(boolean composted) {
        if (stage!=Stage.SEEDLING && stage!=Stage.TILLERING && stage!=Stage.HEADING)
            throw new IllegalStateException("Expected a growing rice plant");
        int steps=composted && stage==Stage.SEEDLING && progress==0 ? 3 : 1;
        for (int i=0;i<steps;i++) apply(Site.WET_PADDY,Event.GROWTH_SUCCESS);
        return steps;
    }

    private Effect remove(Effect effect) {
        stage = Stage.REMOVED;
        progress = 0;
        return effect;
    }
}
