package dev.xpotato.mc.paper;

import dev.xpotato.mc.weather.WeatherMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class WindRotor extends BlockEntity {
    private WindWork work=WindWork.NEW;
    private BlockPos attached;
    private long last=-1;

    WindRotor(BlockPos pos,BlockState state) {
        super(PaperMod.ROTOR.get(),pos,state);
    }

    void reset() {
        if (attached==null) return;
        attached=null;
        work=WindWork.NEW;
        setChanged();
    }

    // Read-only previews and interactions must never move the shaft or earn credit.
    WorkshopDrive sample(ServerLevel level,BlockPos machine,boolean advance) {
        var air=WeatherMod.sample(level,worldPosition).orElse(null);
        if (air==null || air.tick()!=level.getGameTime()) return WorkshopDrive.UNAVAILABLE;
        double x=air.eastMps(),z=air.southMps();
        double scale=Math.max(Math.abs(x),Math.abs(z));
        if (scale==0) return WorkshopDrive.CALM;
        // Four grid cells along the dominant axis, in the incoming direction.
        for (int i=1;i<=4;i++) {
            var p=worldPosition.offset((int)Math.round(-i*x/scale),0,(int)Math.round(-i*z/scale));
            if (p.equals(machine)) continue;
            if (!level.isLoaded(p) || !level.shouldTickBlocksAt(p)) return WorkshopDrive.UNKNOWN;
            if (!level.getBlockState(p).isAir()) return WorkshopDrive.BLOCKED;
        }
        var previous=machine.equals(attached) ? work : WindWork.NEW;
        var step=previous.step(x,z);
        if (advance && step.next()!=previous) {
            if (last>=0 && air.tick()-last<MillRun.INTERVAL) return WorkshopDrive.WIND;
            last=air.tick();
            work=step.next();
            attached=machine.immutable();
            setChanged();
            if (step.stroke()) return WorkshopDrive.RUNNING;
        }
        return switch (step.mode()) {
            case CALM -> WorkshopDrive.CALM;
            case BRAKE -> WorkshopDrive.BRAKE;
            case ALIGNING -> WorkshopDrive.ALIGNING;
            case WORKING -> WorkshopDrive.WIND;
        };
    }

    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
        super.saveAdditional(tag,lookup);
        if (attached!=null) {
            tag.putLong("mill",attached.asLong());
            tag.putDouble("yaw",work.yaw());
            tag.putInt("credit",work.remainder());
            tag.putLong("last",last);
        }
    }

    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
        super.loadAdditional(tag,lookup);
        attached=null;
        last=-1;
        work=WindWork.NEW;
        if (!tag.contains("mill")) return;
        var target=BlockPos.of(tag.getLong("mill"));
        double yaw=tag.getDouble("yaw");
        int credit=tag.getInt("credit");
        if (!target.equals(worldPosition.relative(getBlockState().getValue(Windmill.OUTPUT)))
                || !Double.isFinite(yaw) || credit<0 || credit>=1000) return;
        attached=target;
        work=new WindWork(yaw,credit);
        last=tag.getLong("last");
    }
}
