package ru.givler.caveabyss.block;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.IGrowable;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

/**
 * Rooted dirt (bone meal grows hanging roots below; a hoe turns it into dirt and drops
 * roots, see ModernBlockEvents) and mud (collision is 14/16 high, so entities sink a bit;
 * a water bottle turns dirt into mud).
 */
public final class BlockSoil extends Block implements IGrowable {
    private final boolean mud;

    public BlockSoil(boolean mud) {
        super(Material.ground);
        this.mud = mud;
        String name = mud ? "mud" : "rooted_dirt";
        setBlockName(name).setBlockTextureName("caveabyss:" + name);
        setHardness(0.5F);
        setStepSound(mud ? soundTypeGravel : soundTypeGravel);
        setHarvestLevel("shovel", 0);
        setCreativeTab(CreativeTabs.tabBlock);
    }

    @Override public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        return mud ? AxisAlignedBB.getBoundingBox(x, y, z, x + 1, y + 14 / 16D, z + 1)
                : super.getCollisionBoundingBoxFromPool(world, x, y, z);
    }

    @Override public void onEntityCollidedWithBlock(World world, int x, int y, int z, Entity entity) {
        if (mud) { entity.motionX *= 0.9; entity.motionZ *= 0.9; }
    }

    @Override public boolean func_149851_a(World world, int x, int y, int z, boolean client) {
        return !mud && world.isAirBlock(x, y - 1, z);
    }

    @Override public boolean func_149852_a(World world, Random random, int x, int y, int z) { return true; }

    @Override public void func_149853_b(World world, Random random, int x, int y, int z) {
        if (world.isAirBlock(x, y - 1, z)) world.setBlock(x, y - 1, z, CaveBlocks.hangingRoots, 0, 3);
    }
}
