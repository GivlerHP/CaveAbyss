package ru.givler.caveabyss.block;

import net.minecraft.block.BlockFalling;
import net.minecraft.block.material.Material;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

public abstract class BlockFallingSpike extends BlockFalling {
    private static int renderId = 1;

    protected BlockFallingSpike(Material material, String name, String texture) {
        super(material);
        setBlockName(name);
        setBlockTextureName("caveabyss:" + texture);
        setTickRandomly(true);
        setCreativeTab(CaveCreativeTab.INSTANCE);
        setBlockBounds(.3125F, 0, .3125F, .6875F, 1, .6875F);
    }

    public static void setRenderId(int id) { renderId = id; }
    @Override public int getRenderType() { return renderId; }
    @Override public boolean isOpaqueCube() { return false; }
    @Override public boolean renderAsNormalBlock() { return false; }
    @Override public int getMobilityFlag() { return 1; }

    @Override public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        return AxisAlignedBB.getBoundingBox(x + .3125, y, z + .3125, x + .6875, y + 1, z + .6875);
    }

    /** Shatter on impact instead of placing a new spike on the floor. */
    @Override public void func_149828_a(World world, int x, int y, int z, int meta) {
        world.setBlockToAir(x, y, z);
        if (world.getGameRules().getGameRuleBooleanValue("doTileDrops")) dropBlockAsItem(world, x, y, z, 0, 0);
    }
}
