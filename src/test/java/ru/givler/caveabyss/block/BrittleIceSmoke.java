package ru.givler.caveabyss.block;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import sun.misc.Unsafe;

final class BrittleIceSmoke {
    private static final class IceWorld extends WorldServer {
        IceWorld() { super(null, null, "ice", 0, null, null); }
        EntityPlayerMP player;
        int age, schedules, neighbour;
        @Override public int getSavedLightValue(EnumSkyBlock type, int x, int y, int z) { return 0; }
        @Override public Block getBlock(int x, int y, int z) {
            return y == -8 && z == 0 && (x == 0 && age >= 0 || x == 1) ? CaveBlocks.brittleIce : Blocks.air;
        }
        @Override public int getBlockMetadata(int x, int y, int z) { return x == 0 ? age : neighbour; }
        @Override public boolean setBlockMetadataWithNotify(int x, int y, int z, int meta, int flags) {
            if (x == 0) age = meta;
            else neighbour = meta;
            return true;
        }
        @Override public boolean setBlockToAir(int x, int y, int z) { age = -1; return true; }
        @Override public void scheduleBlockUpdate(int x, int y, int z, Block block, int delay) {
            if (delay != 24) throw new AssertionError("ice delay");
            schedules++;
        }
        @Override public List getEntitiesWithinAABB(Class type, AxisAlignedBB area) {
            if (!area.intersectsWith(player.boundingBox)) throw new AssertionError("missed feet");
            return Arrays.asList(player);
        }
        @Override public void playSoundEffect(double x, double y, double z, String name, float volume, float pitch) {}
        @Override public void playAuxSFX(int effect, int x, int y, int z, int data) {}
    }

    static void run(Unsafe unsafe) throws Exception {
        IceWorld w = (IceWorld) unsafe.allocateInstance(IceWorld.class);
        unsafe.putObject(w, unsafe.objectFieldOffset(World.class.getDeclaredField("rand")), new Random(1));
        EntityPlayerMP player = w.player = (EntityPlayerMP) unsafe.allocateInstance(EntityPlayerMP.class);
        unsafe.putObject(player, unsafe.objectFieldOffset(net.minecraft.entity.Entity.class.getDeclaredField("boundingBox")),
                AxisAlignedBB.getBoundingBox(.2, -7, .2, .8, -5.2, .8));
        player.onGround = true;
        Block ice = CaveBlocks.brittleIce;
        ice.onEntityWalking(w, 0, -8, 0, player);
        ice.onEntityWalking(w, 0, -8, 0, player);
        for (int i = 1; i <= 3; i++) {
            if (w.age != (4 | i) || w.schedules != i) throw new AssertionError("standing stage " + i);
            ice.updateTick(w, 0, -8, 0, w.rand);
        }
        if (w.age != -1 || w.neighbour != 5) throw new AssertionError("standing break and propagation");
        w.age = 0;
        ice.onFallenUpon(w, 0, -8, 0, player, 1.1F);
        ice.onEntityWalking(w, 0, -8, 0, player);
        if (w.age != 6) throw new AssertionError("jump counted incorrectly");
        player.onGround = false;
        ice.updateTick(w, 0, -8, 0, w.rand);
        if (w.age != 2) throw new AssertionError("airborne pressure");
        player.onGround = true;
        w.age = 0;
        ice.onFallenUpon(w, 0, -8, 0, player, 1.8F);
        if (w.age != 7) throw new AssertionError("medium fall");
        ice.onFallenUpon(w, 0, -8, 0, player, 1.1F);
        if (w.age != -1) throw new AssertionError("jump during cooldown");
        w.age = 0;
        ice.onFallenUpon(w, 0, -8, 0, player, 2.7F);
        if (w.age != -1) throw new AssertionError("high fall");
    }
}
