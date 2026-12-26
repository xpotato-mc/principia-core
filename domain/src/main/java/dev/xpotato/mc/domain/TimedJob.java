package dev.xpotato.mc.domain;

import java.util.UUID;

/** One reserved batch, with a fixed two-stage schedule. The machine owns its single payout. */
public final class TimedJob {
    public enum Phase { FIRST, SECOND, READY }
    public record Recipe(String id, int revision, String input, int consume, String output, int produce,
                         int firstTicks, int secondTicks) {
        public Recipe {
            if (id.isBlank() || input.isBlank() || output.isBlank() || revision < 1 || consume < 1
                    || produce < 1 || firstTicks < 1 || secondTicks < 1)
                throw new IllegalArgumentException("Invalid timed recipe");
            Math.addExact(firstTicks, secondTicks);
        }
        public int duration() { return firstTicks + secondTicks; }
    }

    private final Recipe recipe;
    private final UUID id;
    private int elapsed;
    private boolean paused;

    public TimedJob(Recipe recipe) {
        this(recipe, UUID.randomUUID(), 0, false);
    }

    public TimedJob(Recipe recipe, UUID id, int elapsed, boolean paused) {
        if (elapsed < 0 || elapsed > recipe.duration() || (elapsed == recipe.duration() && paused))
            throw new IllegalArgumentException("Invalid progress");
        this.recipe = recipe;
        this.id = java.util.Objects.requireNonNull(id);
        this.elapsed = elapsed;
        this.paused = paused;
    }

    public Recipe recipe() { return recipe; }
    public UUID id() { return id; }
    public int elapsed() { return elapsed; }
    public boolean paused() { return paused; }
    public Phase phase() {
        if (elapsed == recipe.duration()) return Phase.READY;
        return elapsed < recipe.firstTicks() ? Phase.FIRST : Phase.SECOND;
    }
    public void togglePause() {
        if (phase() != Phase.READY) paused = !paused;
    }
    public boolean advance(boolean ticking) {
        if (!ticking || paused || phase() == Phase.READY) return false;
        elapsed++;
        return true;
    }
}
