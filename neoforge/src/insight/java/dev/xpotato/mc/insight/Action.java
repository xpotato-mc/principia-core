package dev.xpotato.mc.insight;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public record Action(boolean held) implements CustomPacketPayload {
    public static final Type<Action> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Insight.ID,"hold"));
    static final StreamCodec<FriendlyByteBuf,Action> CODEC =
            StreamCodec.of((b,a) -> b.writeBoolean(a.held), b -> new Action(b.readBoolean()));
    public Type<Action> type() { return TYPE; }

    // Only contiguous vertical trunks qualify. No entity, loot or collision is created by the client.
    public record Fall(BlockPos base, BlockState state, int height, Direction direction) implements CustomPacketPayload {
        public static Consumer<Fall> display = fall -> {};
        static final Type<Fall> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Insight.ID,"fall"));
        static final StreamCodec<FriendlyByteBuf,Fall> CODEC = StreamCodec.of((b,f) -> {
            b.writeBlockPos(f.base);
            b.writeVarInt(Block.getId(f.state));
            b.writeByte(f.height);
            b.writeByte(f.direction.get2DDataValue());
        }, b -> new Fall(b.readBlockPos(), Block.stateById(b.readVarInt()),
                Math.min(16,b.readUnsignedByte()), Direction.from2DDataValue(b.readUnsignedByte())));
        public Type<Fall> type() { return TYPE; }
    }
}
