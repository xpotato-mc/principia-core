package dev.xpotato.mc.insight.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value="principia_insight", dist=Dist.CLIENT)
public class Smoke {
    private int state;
    private net.minecraft.world.entity.animal.Cow cow;
    private int sample; private net.minecraft.core.BlockPos root;
    private void target(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (state!=1 || mc.screen!=null || mc.player==null) return;
        if (cow==null) {
            cow=new net.minecraft.world.entity.animal.Cow(net.minecraft.world.entity.EntityType.COW,mc.level);
            cow.setCustomName(net.minecraft.network.chat.Component.literal("Sample"));
        }
        if (sample==1) cow.setHealth(4);
        mc.hitResult=sample<2?new net.minecraft.world.phys.EntityHitResult(cow):null;
    }
    private Object read(String name) {
        try {
            var f=PrincipiaClient.class.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(null);
        } catch (Exception e) {throw new AssertionError(e);}
    }
    private int ticks;
    public Smoke() { NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,this::target); NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,this::tick); }
    void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (++ticks % 20 != 0 || mc.getOverlay() != null) return;
        System.out.println("XP_CLIENT "+state+" "+mc.screen);
        if (state == 0 && mc.screen instanceof TitleScreen title) {
            state++;
            mc.createWorldOpenFlows().createFreshLevel("Test", MinecraftServer.DEMO_SETTINGS,
                    WorldOptions.DEMO_OPTIONS, WorldPresets::createNormalWorldDimensions, title);
        } else if (state == 1 && mc.player != null && mc.screen == null) {
            if (sample==0) {
                var server=mc.getSingleplayerServer();
                server.execute(() -> {
                    var p=server.getPlayerList().getPlayers().getFirst();
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,new dev.xpotato.mc.insight.Action.Fall(p.blockPosition().north(3),net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState(),4,net.minecraft.core.Direction.EAST));
                });
            }
            System.out.println("XP_CLIENT mob "+sample+" "+read("name")+" "+read("health"));
            if (sample<2 && (!"Sample".equals(read("label")) || !(sample==0?"10 / 10":"4 / 10").equals(read("health")))) throw new AssertionError("mob value");
            if (sample==2 && read("name")!=null) throw new AssertionError("stale");
            if (++sample<3) return;
            state=10;
            root=mc.player.blockPosition().south(2).above();
            mc.player.setYRot(0);
            mc.player.setXRot(0);
            var server=mc.getSingleplayerServer();
            server.execute(() -> {
                var p=server.getPlayerList().getPlayers().getFirst();
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SHOVEL));
                var tool=p.getMainHandItem();
                tool.setDamageValue(tool.getMaxDamage()-2);
                var spare=new net.minecraft.world.item.ItemStack(tool.getItem());
                var reg=p.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
                var fortune=reg.getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.FORTUNE);
                tool.enchant(fortune,1);
                spare.enchant(fortune,3);
                spare.enchant(reg.getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY),2);
                p.getInventory().setItem(12,spare);
                server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"insight swap true");
                server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"insight dig true");
                for(var pos:net.minecraft.core.BlockPos.betweenClosed(root.offset(-1,0,-1),root.offset(1,1,1))) p.serverLevel().removeBlock(pos,false);
                for(var pos:java.util.List.of(root,root.east())) p.serverLevel().setBlockAndUpdate(pos,net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());
            });
        } else if (state==10) {
            mc.player.setYRot(0);
            mc.player.setXRot(0);
            System.out.println("XP_PREVIEW click "+mc.hitResult+" "+mc.player.getMainHandItem()+" focus="+mc.isWindowActive());
            KeyMapping.click(PrincipiaClient.chain.getKey());
            state=11;
        } else if (state==11) {
            if (!Selection.rendered) throw new AssertionError("XP_PREVIEW missing highlight "+mc.hitResult);
            System.out.println("XP_PREVIEW outline");
            mc.gameMode.startDestroyBlock(root,net.minecraft.core.Direction.NORTH);
            if (!Selection.started) throw new AssertionError("XP_PREVIEW no confirm");
            for(int i=0;i<6;i++) {
                if (mc.level.isEmptyBlock(root)) break;
                mc.gameMode.continueDestroyBlock(root,net.minecraft.core.Direction.NORTH);
            }
            state=12;
        } else if (state==12) {
            if (!mc.level.isEmptyBlock(root) || !mc.level.isEmptyBlock(root.east())) throw new AssertionError("XP_PREVIEW dig failed "+mc.level.getBlockState(root)+" "+mc.level.getBlockState(root.east()));
            var worn=mc.player.getInventory().getItem(12);
            if(worn.isEmpty() || worn.getMaxDamage()-worn.getDamageValue()!=1 || mc.player.getMainHandItem().getDamageValue()!=1)
                throw new AssertionError("XP_PREVIEW swap failed "+worn.getDamageValue()+" "+mc.player.getMainHandItem().getDamageValue());
            System.out.println("XP_PREVIEW dig and swap OK");
            state=1;
            state++;
            KeyMapping.click(PrincipiaClient.guideKey().getKey());
        } else if (state == 2 && mc.screen instanceof RecipeBrowser browser) {
            for (var widget : browser.children()) if (widget instanceof EditBox box) {
                if (PrincipiaClient.PAPER != PrincipiaClient.CORE) throw new AssertionError("partial test");
                box.setValue(PrincipiaClient.PAPER ? "#mat:paper_washed" : "=minecraft:stick");
                state++;
                break;
            }
        } else if (state == 3 && mc.screen instanceof RecipeBrowser browser) {
            if (!PrincipiaClient.PAPER) {
                if (browser.children().stream().noneMatch(w -> w instanceof Button b && b.visible && b.getMessage().getString().equals("Stick"))) throw new AssertionError("no sticks");
                for (var w : browser.children()) if (w instanceof Button b && b.visible && b.getMessage().getString().equals("Settings")) {
                    b.onPress();
                    state=5;
                    return;
                }
            }
            for (var widget : browser.children()) if (widget instanceof Button b && b.visible && b.getMessage().getString().equals("Instructions")) {
                b.onPress();
                state++;
                break;
            }
        } else if ((state == 5 && mc.screen instanceof InsightSettings) || (state == 4 && mc.screen != null && mc.screen.getClass().getName().endsWith("ArtisansClient$Guide"))) {
            System.out.println("XP_CLIENT_OK");
            mc.stop();
        }
    }
}
