package dev.xpotato.mc.neoforge;

import dev.xpotato.mc.common.Port;
import dev.xpotato.mc.domain.Planner;
import dev.xpotato.mc.domain.Planner.*;
import dev.xpotato.mc.materials.Catalog;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * One fixed 1:1 recipe per instance. Keep the port with its block entity, never in a world index.
 * Subclasses own both slots. A change to either must advance the observed sequence.
 */
public abstract class SingleBlockPort<T extends BlockEntity> implements Port {
    private final ServerLevel level;
    private final T owner;
    private final Supplier<Catalog> catalog;
    private final Minimum rule;
    private Plan pending;
    private int tick;

    protected SingleBlockPort(ServerLevel level, T owner, Supplier<Catalog> catalog, Minimum rule) {
        this.level = Objects.requireNonNull(level);
        this.owner = Objects.requireNonNull(owner);
        this.catalog = Objects.requireNonNull(catalog);
        this.rule = Objects.requireNonNull(rule);
    }

    /** Side-effect free. Include exact input identity, capacity for this output and slot versions. */
    protected abstract Input snapshot(T machine);

    /** Publish both new slots in a single swap before notifying neighbours. */
    protected abstract void apply(T machine, Plan plan);

    private void checkThread() {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("server thread required");
    }

    public static boolean active(ServerLevel level, BlockEntity owner) {
        var pos = owner.getBlockPos();
        if (owner.getLevel() == level && !owner.isRemoved() && level.shouldTickBlocksAt(pos)) {
            var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            return chunk != null && chunk.getBlockEntities().get(pos) == owner;
        }
        return false;
    }

    @Override public final Input observe() {
        checkThread();
        return active(level, owner) ? snapshot(owner) : new Input(0, 0, "", 0, 0, false);
    }

    @Override public final Result prepare() {
        checkThread();
        pending = null;
        var result = Planner.one(catalog.get(), observe(), rule);
        if (result instanceof Plan plan) {
            pending = plan;
            tick = level.getServer().getTickCount();
        }
        return result;
    }

    @Override public final boolean tryCommit(Plan plan) {
        checkThread();
        // Reference identity binds the ticket to this port, even for identical machines.
        if (plan == null || plan != pending) return false;
        pending = null;
        if (level.getServer().getTickCount() != tick || !plan.current(catalog.get(), observe())) return false;
        apply(owner, plan);
        return true;
    }
}
