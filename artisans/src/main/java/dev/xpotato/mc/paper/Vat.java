package dev.xpotato.mc.paper;

import dev.xpotato.mc.domain.Binding;
import dev.xpotato.mc.weather.WeatherMod;
import java.util.Optional;
import dev.xpotato.mc.domain.TimedJob;
import dev.xpotato.mc.neoforge.MaterialComponents;
import dev.xpotato.mc.neoforge.SingleBlockPort;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class Vat extends BlockEntity {
    // Frozen definition. Future revisions must keep this definition for existing batches.
    public static final TimedJob.Recipe V1 = new TimedJob.Recipe("xpotato_paper:wash", 1,
            "minecraft:sugar_cane", 3, Binding.WASHED_PAPER, 3, 100, 200);
    // Same work units and output as V1. Only new batches use weather-assisted drying.
    public static final TimedJob.Recipe V2 = new TimedJob.Recipe(V1.id(), 2,
            V1.input(), V1.consume(), V1.output(), V1.produce(), V1.firstTicks(), V1.secondTicks());
    private boolean water;
    private TimedJob job;
    private CompoundTag unsupported;

    Vat(BlockPos pos, BlockState state) { super(PaperMod.TYPE.get(), pos, state); }

    private int stage() {
        if (job == null) return water ? 1 : 0;
        return switch (job.phase()) { case FIRST -> 2; case SECOND -> 3; case READY -> 4; };
    }

    private VatView display = VatView.WAITING;

    public VatView display() { return display; }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        if (unsupported != null) return VatView.INVALID.encode();
        return new VatView(stage(), job == null ? 0 : job.elapsed(), job != null && job.paused()).encode();
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider lookup) {
        display = VatView.decode(tag);
    }

    @Override public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet,
                                       HolderLookup.Provider lookup) {
        handleUpdateTag(packet.getTag(), lookup);
    }

    private void sync(boolean interaction) {
        level.blockEntityChanged(worldPosition);
        if (getBlockState().getValue(VatBlock.STAGE) != stage())
            level.setBlock(worldPosition, getBlockState().setValue(VatBlock.STAGE, stage()), 2);
        else if (interaction || (job != null && job.elapsed() % 20 == 0))
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    static void tick(Level level, BlockPos pos, BlockState state, Vat vat) {
        var job = vat.job;
        if (job == null || job.paused() || !(level instanceof ServerLevel server)
                || !SingleBlockPort.active(server, vat)) return;
        int before = job.elapsed();
        if (VatDrying.advance(job, true, VatDrying.due(job) ? WeatherMod.sample(server, pos) : Optional.empty()))
            vat.sync(before / 20 != job.elapsed() / 20);
    }

    boolean unreadable() { return unsupported != null; }

    void interact(Player player) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()
                || !SingleBlockPort.active(server, this) || player.isSpectator()) return;
        if (unsupported != null) {
            player.displayClientMessage(Component.translatable("vat.xpotato_paper.invalid"), true);
            return;
        }
        boolean changed = true;
        var held = player.getMainHandItem();
        if (stage() == 0 && held.is(Items.WATER_BUCKET) && held.getCount() == 1 && held.getComponentsPatch().isEmpty()) {
            water = true;
            if (!player.isCreative()) player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        } else if (stage() == 1 && held.is(Items.SUGAR_CANE) && held.getComponentsPatch().isEmpty()
                && held.getCount() >= V2.consume()) {
            job = new TimedJob(V2);
            water = false;
            if (!player.isCreative()) held.shrink(V2.consume());
        } else if (held.isEmpty() && job != null) {
            if (job.phase() == TimedJob.Phase.READY) player.setItemInHand(InteractionHand.MAIN_HAND, release());
            else job.togglePause();
        } else changed = false;
        if (changed || getBlockState().getValue(VatBlock.STAGE) != stage()) sync(true);
        int seconds = job == null ? 0 : (job.recipe().duration() - job.elapsed() + 19) / 20;
        String key = job != null && job.paused() ? "paused" : Integer.toString(stage());
        var message = Component.translatable("vat.xpotato_paper." + key, seconds);
        if (stage() == 3) {
            WeatherMod.sample(server, worldPosition).ifPresent(air -> {
                String band = air.relativeHumidity() >= .8 ? "wet" : air.relativeHumidity() < .4 ? "dry" : "normal";
                message.append(Component.translatable("vat.xpotato_paper.air." + band));
                if (job.recipe() == V2 && !job.paused() && VatDrying.bonus(air) > 0)
                    message.append(Component.translatable("vat.xpotato_paper.air.favorable"));
            });
        }
        player.displayClientMessage(message, true);
    }

    // Drain before spawning an item or transferring it to a player. Outputs and refunds are exclusive.
    ItemStack release() {
        if (job == null) return ItemStack.EMPTY;
        var current = job;
        job = null;
        if (current.phase() != TimedJob.Phase.READY)
            return new ItemStack(Items.SUGAR_CANE, current.recipe().consume());
        var paper = new ItemStack(Items.PAPER, current.recipe().produce());
        paper.set(MaterialComponents.SPEC.get(), current.recipe().output());
        return paper;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        if (unsupported != null) { tag.put("vat", unsupported.copy()); return; }
        var data = new CompoundTag();
        data.putInt("version", 1);
        data.putBoolean("water", water);
        if (job != null) {
            data.putString("recipe", job.recipe().id());
            data.putInt("revision", job.recipe().revision());
            data.putUUID("job", job.id());
            data.putInt("elapsed", job.elapsed());
            data.putBoolean("paused", job.paused());
        }
        tag.put("vat", data);
    }

    private static boolean flag(CompoundTag tag, String key) {
        return tag.contains(key, Tag.TAG_BYTE) && (tag.getByte(key) == 0 || tag.getByte(key) == 1);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        water = false;
        job = null;
        var data = tag.getCompound("vat");
        unsupported = data.copy();
        if (!data.contains("version", Tag.TAG_INT) || data.getInt("version") != 1
                || !flag(data, "water")) return;
        if (data.size() == 2) water = data.getBoolean("water");
        else {
            if (data.size() != 7 || data.getBoolean("water") || !data.hasUUID("job")
                    || !V1.id().equals(data.getString("recipe")) || !data.contains("revision", Tag.TAG_INT)
                    || !data.contains("elapsed", Tag.TAG_INT)
                    || !flag(data, "paused")) return;
            var recipe = switch (data.getInt("revision")) {
                case 1 -> V1;
                case 2 -> V2;
                default -> null;
            };
            if (recipe == null) return;
            try {
                job = new TimedJob(recipe, data.getUUID("job"), data.getInt("elapsed"), data.getBoolean("paused"));
            } catch (IllegalArgumentException invalid) { return; }
        }
        unsupported = null;
    }
}
