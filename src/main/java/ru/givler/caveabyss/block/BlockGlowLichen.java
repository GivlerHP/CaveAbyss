package ru.givler.caveabyss.block;

import java.util.Random;
import net.minecraft.block.IGrowable;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * Glow lichen (light 7). 1.7.10 metadata cannot hold six face flags, so the lichen covers
 * every adjacent sturdy face, which is what generated lichen looks like in practice.
 * Shears only, replaceable, bone meal spreads one patch to a nearby supported air cell
 * (MultifaceSpreader "same position / adjacent / wrap around" in one step).
 */
public final class BlockGlowLichen extends BlockCavePlant implements IGrowable {
    private static int renderId = -1;

    public BlockGlowLichen() {
        super("glow_lichen");
        shearOnly = true;
        setLightLevel(7 / 15F);
        setStepSound(soundTypeGrass);
    }

    public static void setRenderId(int id) { renderId = id; }
    @Override public int getRenderType() { return renderId; }
    @Override public boolean isReplaceable(IBlockAccess world, int x, int y, int z) { return true; }

    public static boolean faceSolid(IBlockAccess world, int x, int y, int z, ForgeDirection side) {
        return world.isSideSolid(x + side.offsetX, y + side.offsetY, z + side.offsetZ, side.getOpposite(), false);
    }

    @Override public boolean canStay(IBlockAccess world, int x, int y, int z) {
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS)
            if (faceSolid(world, x, y, z, side)) return true;
        return false;
    }

    @Override public boolean func_149851_a(World world, int x, int y, int z, boolean client) { return true; }
    @Override public boolean func_149852_a(World world, Random random, int x, int y, int z) { return true; }

    @Override public void func_149853_b(World world, Random random, int x, int y, int z) {
        for (int attempt = 0; attempt < 12; attempt++) {
            int px = x + random.nextInt(3) - 1, py = y + random.nextInt(3) - 1, pz = z + random.nextInt(3) - 1;
            if (world.isAirBlock(px, py, pz) && canStay(world, px, py, pz)) {
                world.setBlock(px, py, pz, this, 0, 3);
                return;
            }
        }
    }
}
