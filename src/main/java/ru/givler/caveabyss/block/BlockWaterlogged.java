package ru.givler.caveabyss.block;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

public abstract class BlockWaterlogged extends BlockBase {
    protected BlockWaterlogged(String name, String texture) {
        super(Material.water, name, texture);
    }

    @Override public int getRenderBlockPass() { return 1; }
    @Override public boolean canRenderInPass(int pass) { return pass == 0 || pass == 1; }
    @Override public boolean isOpaqueCube() { return false; }
    @Override public boolean renderAsNormalBlock() { return false; }
    @Override public boolean isReplaceable(IBlockAccess world, int x, int y, int z) { return false; }
    @Override public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) { return null; }

    protected static boolean sourceWater(World world, int x, int y, int z) {
        Block block = world.getBlock(x, y, z);
        return (block == Blocks.water || block == Blocks.flowing_water)
                && world.getBlockMetadata(x, y, z) == 0;
    }

    @Override
    public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z,
                                   boolean willHarvest) {
        return world.setBlock(x, y, z, Blocks.water, 0, 3);
    }
}
