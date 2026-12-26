package dev.xpotato.mc.neoforge;

import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Persist the stable spec key, never a catalog index, revision, or computed properties. */
public final class MaterialComponents {
    private MaterialComponents() {}

    private static final int MAX_LENGTH = 128;
    private static final DeferredRegister.DataComponents TYPES =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, "xpotato_core");

    // Keep unknown strings readable. Binding decides which pairs are safe for processing.
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> SPEC =
            TYPES.registerComponentType("material_spec_v1", builder -> builder
                    .persistent(Codec.sizeLimitedString(MAX_LENGTH))
                    .networkSynchronized(ByteBufCodecs.stringUtf8(MAX_LENGTH)));

    static void register(IEventBus bus) {
        TYPES.register(bus);
    }
}
