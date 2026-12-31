package dev.xpotato.mc.neoforge;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
public final class MaterialComponents {
    private static final DataComponentType<String> TYPE=DataComponentType.<String>builder()
        .persistent(Codec.sizeLimitedString(128)).networkSynchronized(ByteBufCodecs.stringUtf8(128)).build();
    public static final java.util.function.Supplier<DataComponentType<String>> SPEC=()->TYPE;
}
