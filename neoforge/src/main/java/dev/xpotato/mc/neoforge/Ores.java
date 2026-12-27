package dev.xpotato.mc.neoforge;

import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Supplier;

/** Resources are registered independently of world generation. */
final class Ores {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("xpotato_core");
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("xpotato_core");
    record Resource(String id, Supplier<Block> storage, Supplier<Block> stone, Supplier<Block> deep, Supplier<Item> raw) {}
    static final List<Resource> ALL = MineralIndex.ALL.stream().map(e -> resource(e.id())).toList();

    private static Supplier<Block> ore(String id, Block base) {
        var ore = BLOCKS.register(id, () -> new Block(BlockBehaviour.Properties.ofFullCopy(base)));
        ITEMS.registerSimpleBlockItem(id, ore);
        return ore;
    }

    private static Resource resource(String name) {
        return new Resource(name, ore("raw_"+name+"_block", Blocks.RAW_IRON_BLOCK), ore(name+"_ore", Blocks.IRON_ORE),
                ore("deepslate_"+name+"_ore", Blocks.DEEPSLATE_IRON_ORE),
                ITEMS.register("raw_"+name, () -> new Item(new Item.Properties())));
    }

    static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            for (var r : ALL) {
                if (e.getTabKey()==CreativeModeTabs.BUILDING_BLOCKS) e.accept(r.storage.get());
                else if (e.getTabKey()==CreativeModeTabs.NATURAL_BLOCKS) {
                    e.accept(r.stone.get());
                    e.accept(r.deep.get());
                } else if (e.getTabKey()==CreativeModeTabs.INGREDIENTS) e.accept(r.raw.get());
            }
        });
    }
}
