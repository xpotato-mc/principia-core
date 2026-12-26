package dev.xpotato.mc.ferment;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

import static dev.xpotato.mc.ferment.Batch.Item.*;

/** Single server-thread test machine. Quantities are game items, not physical masses. */
public final class Batch {
    public enum Item {
        CANE, JUICE, BAGASSE, PAPER, SUGAR, MOLASSES, BLACK_SUGAR,
        PADDY, WHITE_RICE, BRAN_AND_HUSKS, KOJI, WATER, YEAST, BASE, SAKE, LEES
    }

    /** Zero ticks marks immediate processing. The two sugar routes compete for the same juice. */
    public enum Recipe {
        PRESS(Map.of(CANE, 3), Map.of(JUICE, 1, BAGASSE, 1), 0),
        SEPARATE(Map.of(JUICE, 1), Map.of(SUGAR, 2, MOLASSES, 1), 0),
        CONCENTRATE(Map.of(JUICE, 1), Map.of(BLACK_SUGAR, 3), 0),
        PULP(Map.of(BAGASSE, 1), Map.of(PAPER, 1), 0),
        MILL(Map.of(PADDY, 3), Map.of(WHITE_RICE, 2, BRAN_AND_HUSKS, 1), 0),
        MAKE_KOJI(Map.of(WHITE_RICE, 1), Map.of(KOJI, 1), 0),
        FERMENT_MOLASSES(Map.of(MOLASSES, 1, WATER, 1, YEAST, 1), Map.of(BASE, 1), 1200),
        BREW_SAKE(Map.of(WHITE_RICE, 2, KOJI, 1, WATER, 1, YEAST, 1), Map.of(SAKE, 1, LEES, 1), 2400);

        private final Map<Item, Integer> inputs, outputs;
        private final int ticks;

        Recipe(Map<Item, Integer> inputs, Map<Item, Integer> outputs, int ticks) {
            this.inputs = inputs;
            this.outputs = outputs;
            this.ticks = ticks;
        }
        public Map<Item, Integer> inputs() { return inputs; }
        public Map<Item, Integer> outputs() { return outputs; }
        public int ticks() { return ticks; }
    }

    public enum Phase { IDLE, PROCESSING, PAUSED, READY }

    private final EnumMap<Item, Integer> inventory = new EnumMap<>(Item.class);
    private final EnumMap<Item, Integer> remaining = new EnumMap<>(Item.class);
    private Recipe active;
    private int elapsed;
    private boolean paused;

    /** Persist enum names, never ordinals. The world adapter must replace, not merge, state. */
    public record Snapshot(int version, Recipe recipe, int elapsed, boolean paused,
                           Map<Item,Integer> stock, Map<Item,Integer> pending) {
        public Snapshot {
            stock = Map.copyOf(stock);
            pending = Map.copyOf(pending);
            if (version != 1 || elapsed < 0 || stock.values().stream().anyMatch(n -> n < 0))
                throw new IllegalArgumentException("Invalid version, time or inventory");
            if (recipe == null) {
                if (elapsed != 0 || paused || !pending.isEmpty())
                    throw new IllegalArgumentException("Invalid idle state");
            } else {
                if (elapsed > recipe.ticks || (elapsed == recipe.ticks) != !pending.isEmpty()
                        || (paused && elapsed == recipe.ticks))
                    throw new IllegalArgumentException("Invalid batch state");
                pending.forEach((item, n) -> {
                    if (n < 1 || n > recipe.outputs.getOrDefault(item, 0))
                        throw new IllegalArgumentException("Invalid pending quantity");
                });
                if (pending.isEmpty()) {
                    for (var output : recipe.outputs.entrySet())
                        Math.addExact(stock.getOrDefault(output.getKey(), 0), output.getValue());
                }
                var reserved = pending.isEmpty() ? recipe.inputs : pending;
                for (var pair : reserved.entrySet())
                    Math.addExact(stock.getOrDefault(pair.getKey(), 0), pair.getValue());
            }
        }
    }

    public Snapshot snapshot() { return new Snapshot(1, active, elapsed, paused, inventory, remaining); }

    public static Batch restore(Snapshot state) {
        var machine = new Batch();
        machine.active = state.recipe;
        machine.elapsed = state.elapsed;
        machine.paused = state.paused;
        machine.inventory.putAll(state.stock);
        machine.remaining.putAll(state.pending);
        return machine;
    }

    public Phase phase() {
        if (active == null) return Phase.IDLE;
        if (!remaining.isEmpty()) return Phase.READY;
        return paused ? Phase.PAUSED : Phase.PROCESSING;
    }

    public int elapsed() { return elapsed; }
    public int count(Item item) { return inventory.getOrDefault(item, 0); }

    public void deposit(Item item, int count) {
        if (active != null) throw new IllegalStateException("Batch already reserved");
        if (count <= 0) throw new IllegalArgumentException("Non-positive quantity");
        inventory.merge(item, count, Math::addExact);
    }

    public boolean reserve(Recipe recipe) {
        Objects.requireNonNull(recipe);
        if (active != null) return false;
        for (var entry : recipe.inputs.entrySet())
            if (count(entry.getKey()) < entry.getValue()) return false;
        for (var output : recipe.outputs.entrySet())
            if (count(output.getKey()) > Integer.MAX_VALUE - output.getValue()) return false;
        recipe.inputs.forEach((item, qty) -> inventory.put(item, count(item) - qty));
        active = recipe;
        if (recipe.ticks == 0) remaining.putAll(recipe.outputs);
        return true;
    }

    public void pause(boolean value) {
        if (active != null && remaining.isEmpty()) paused = value;
    }

    public boolean tick(boolean ticking) {
        if (!ticking || phase() != Phase.PROCESSING) return false;
        if (++elapsed == active.ticks) remaining.putAll(active.outputs);
        return true;
    }

    /** One output at a time. A full destination leaves all pending items in place. */
    public int take(Item item, int room) {
        if (room < 0) throw new IllegalArgumentException("Negative room");
        int pending = remaining.getOrDefault(item, 0);
        int amount = Math.min(room, pending);
        if (amount == 0) return 0;
        if (pending == amount) remaining.remove(item);
        else remaining.put(item, pending - amount);
        if (remaining.isEmpty()) reset();
        return amount;
    }

    /** Normal dismantling pays out reserved inputs OR unclaimed outputs, plus unused stock. */
    public Map<Item, Integer> dismantle() {
        if (active != null) {
            var payout = remaining.isEmpty() ? active.inputs : remaining;
            var drops = new EnumMap<>(inventory);
            payout.forEach((item, qty) -> drops.merge(item, qty, Math::addExact));
            inventory.clear();
            inventory.putAll(drops);
            reset();
        }
        inventory.values().removeIf(qty -> qty == 0);
        var result = Map.copyOf(inventory);
        inventory.clear();
        return result;
    }

    private void reset() {
        active = null;
        elapsed = 0;
        paused = false;
        remaining.clear();
    }
}
