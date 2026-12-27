package dev.xpotato.mc.paper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/** One input per machine. Several drives never multiply throughput. */
enum WorkshopDrive {
    MANUAL, STOPPED, RUNNING, UNKNOWN, WIND, ALIGNING, BLOCKED, CALM, BRAKE, UNAVAILABLE;

    static WorkshopDrive sample(ServerLevel level,BlockPos machine) {
        return sample(level,machine,false);
    }

    // Reset fractional work when changing the loaded batch or dismantling the mill.
    static void reset(ServerLevel level,BlockPos machine) {
        for (var side:Direction.Plane.HORIZONTAL) {
            var p=machine.relative(side);
            if (!level.isLoaded(p)) continue;
            var state=level.getBlockState(p);
            if (state.is(PaperMod.WINDMILL.get()) && state.getValue(Windmill.OUTPUT)==side.getOpposite()
                    && level.getBlockEntity(p) instanceof WindRotor rotor) rotor.reset();
        }
    }

    static WorkshopDrive sample(ServerLevel level,BlockPos machine,boolean advance) {
        boolean connected=false, unknown=false;
        WindRotor chosen=null;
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
            } else if (chosen==null && state.is(PaperMod.WINDMILL.get())
                    && state.getValue(Windmill.OUTPUT)==side.getOpposite()) {
                if (level.getBlockEntity(pos) instanceof WindRotor rotor) chosen=rotor;
                else unknown=true;
            }
        }
        // A working water wheel takes priority. Only the first attached rotor
        // in horizontal order can acquire work, even if multiple shafts exist.
        if (chosen!=null) return chosen.sample(level,machine,advance);
        return connected ? STOPPED : unknown ? UNKNOWN : MANUAL;
    }
}
