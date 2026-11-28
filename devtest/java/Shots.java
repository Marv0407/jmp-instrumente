package net.jmp.instrumente.devtest;

import net.jmp.instrumente.JmpInstrumente;
import net.jmp.instrumente.ModBlocks;
import net.jmp.instrumente.organ.OrganConsoleBlock;
import net.jmp.instrumente.organ.OrganStructure;
import net.jmp.instrumente.organ.OrganTier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.List;

/** Lokale Screenshots (devtest/run.sh shots): baut alle Orgelgroessen und fotografiert sie. Nicht Teil der Mod. */
@EventBusSubscriber(modid = JmpInstrumente.MOD_ID, value = Dist.CLIENT)
public final class Shots {
    private static int tick;
    private static BlockPos base;
    private static final List<double[]> views = new ArrayList<>();

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("jmp.shots")) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.getSingleplayerServer() == null) {
            return;
        }
        tick++;
        if (tick == 40) {
            mc.options.hideGui = true;
            base = mc.player.blockPosition();
            mc.getSingleplayerServer().execute(() -> build(mc.getSingleplayerServer().overworld()));
        }
        int start = 140;
        int step = 80;
        if (tick >= start && (tick - start) % step == 0) {
            int idx = (tick - start) / step;
            if (idx > 0) {
                Screenshot.grab(mc.gameDirectory, "orgel_" + (idx - 1) + ".png", mc.getMainRenderTarget(), c -> {
                });
            }
            if (idx < views.size()) {
                double[] v = views.get(idx);
                mc.getSingleplayerServer().execute(() -> {
                    var sp = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                    sp.teleportTo(mc.getSingleplayerServer().overworld(), v[0], v[1], v[2], (float) v[3], (float) v[4]);
                });
            } else {
                mc.stop();
            }
        }
    }

    /** Blick von (px,py,pz) (Fusshoehe) auf (tx,ty,tz): x,y,z,yaw,pitch */
    private static double[] look(double px, double py, double pz, double tx, double ty, double tz) {
        double eye = py + 1.62;
        double dx = tx - px, dz = tz - pz;
        double yaw = -Math.toDegrees(Math.atan2(dx, dz));
        double pitch = Math.toDegrees(Math.atan2(eye - ty, Math.sqrt(dx * dx + dz * dz)));
        return new double[]{px, py, pz, yaw, pitch};
    }

    private static void build(ServerLevel level) {
        level.setDayTime(6000);
        level.setWeatherParameters(100000, 0, false, false);
        int x = base.getX();
        int z = base.getZ() + 10;
        int y = base.getY();
        for (int dx = -5; dx < 70; dx++) {
            for (int dz = -12; dz < 4; dz++) {
                level.setBlock(new BlockPos(x + dx, y - 1, z + dz), Blocks.POLISHED_ANDESITE.defaultBlockState(), 2);
            }
            for (int dy = 0; dy < 16; dy++) {
                level.setBlock(new BlockPos(x + dx, y + dy, z + 2), Blocks.WHITE_CONCRETE.defaultBlockState(), 2);
            }
        }
        int cx = x + 60;
        for (OrganTier tier : OrganTier.values()) {
            if (tier == OrganTier.NONE) continue;
            BlockPos origin = new BlockPos(cx, y, z + 1);
            for (int i = 0; i < tier.width; i++) {
                for (int j = 0; j < tier.height; j++) {
                    level.setBlock(OrganStructure.cell(origin, Direction.NORTH, i, j), ModBlocks.ORGAN_PIPES.get()
                            .defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH), 2);
                }
            }
            BlockPos consolePos = OrganStructure.cell(origin, Direction.NORTH, (tier.width - 1) / 2, 0).north();
            level.setBlock(consolePos, ModBlocks.ORGAN_CONSOLE.get().defaultBlockState()
                    .setValue(OrganConsoleBlock.FACING, Direction.NORTH), 2);
            // wie ein Klick auf den Spieltisch: Wand erkennen und bilden
            ModBlocks.ORGAN_CONSOLE.get().setPlacedBy(level, consolePos, level.getBlockState(consolePos), null,
                    net.minecraft.world.item.ItemStack.EMPTY);
            double midX = origin.getX() - (tier.width - 1) / 2.0 + 0.5;
            double dist = 3.5 + tier.height * 1.15;
            views.add(look(midX + dist * 0.35, y, z + 1 - dist, midX, y + tier.height / 2.0, z + 1.0));
            cx -= tier.width + 2;
        }
        BlockPos single = new BlockPos(cx, y, z + 1);
        level.setBlock(single, ModBlocks.ORGAN_PIPES.get().defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH), 2);
        views.add(look(cx + 1.2, y, z - 1.6, cx + 0.5, y + 0.5, z + 1.5));
        views.add(look(x + 36, y + 6, z - 30, x + 36, y + 5, z + 1));
    }
}
