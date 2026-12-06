package ru.givler.caveabyss.block;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Moss carpet: a 1/16 layer on any non-air block, like vanilla carpet. */
public final class BlockMossCarpet extends Block {
    public BlockMossCarpet(boolean pale) {
        super(Material.carpet);
        String name = pale ? "pale_moss_carpet" : "moss_carpet";
        // Vanilla moss carpet uses the moss block sprite on every face.
        setBlockName(name).setBlockTextureName("caveabyss:" + (pale ? "pale_moss_carpet" : "moss_block"));
        setHardness(0.1F);
        setStepSound(soundTypeGrass);
        setBlockBounds(0, 0, 0, 1, 1 / 16F, 1);
        setCreativeTab(CreativeTabs.tabDecorations);
    }

    @Override public boolean isOpaqueCube() { return false; }
    @Override public boolean renderAsNormalBlock() { return false; }

    @Override public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        return AxisAlignedBB.getBoundingBox(x, y, z, x + 1, y + 1 / 16D, z + 1);
    }

    @Override public boolean shouldSideBeRendered(IBlockAccess world, int x, int y, int z, int side) {
        return side == 1 || super.shouldSideBeRendered(world, x, y, z, side);
    }

    @Override public boolean canPlaceBlockAt(World world, int x, int y, int z) {
        return super.canPlaceBlockAt(world, x, y, z) && canBlockStay(world, x, y, z);
    }

    @Override public boolean canBlockStay(World world, int x, int y, int z) {
        return !world.isAirBlock(x, y - 1, z);
    }

    @Override public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbour) {
        if (!canBlockStay(world, x, y, z)) {
            dropBlockAsItem(world, x, y, z, 0, 0);
            world.setBlockToAir(x, y, z);
        }
    }
}
