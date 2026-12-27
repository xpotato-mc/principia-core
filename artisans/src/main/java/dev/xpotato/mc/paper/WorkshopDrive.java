package dev.xpotato.mc.paper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/** One input per machine. Several drives never multiply throughput. */
enum WorkshopDrive {
    MANUAL, STOPPED, RUNNING, UNKNOWN;

    static WorkshopDrive sample(ServerLevel level,BlockPos machine) {
        boolean connected=false, unknown=false;
        for (var side:Direction.Plane.HORIZONTAL) {
            var pos=machine.relative(side);
            if (!level.isLoaded(pos) || !level.shouldTickBlocksAt(pos)) {
                unknown=true;
                continue;
            }
            var state=level.getBlockState(pos);
            if (state.is(PaperMod.WHEEL.get()) && state.getValue(WaterWheel.OUTPUT)==side.getOpposite()) {
                connected=true;
                if (WaterWheel.turns(level,pos,side)) return RUNNING;
            }
        }
        return connected ? STOPPED : unknown ? UNKNOWN : MANUAL;
    }
}
