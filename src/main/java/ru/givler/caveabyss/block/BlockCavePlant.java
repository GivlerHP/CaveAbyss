package ru.givler.caveabyss.block;

import java.util.ArrayList;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.IShearable;
import net.minecraftforge.common.util.ForgeDirection;

/** Non-colliding plant that must keep a support block; drops through shears when {@link #shearOnly}. */
public abstract class BlockCavePlant extends Block implements IShearable {
    protected boolean shearOnly;
    private static int crossRender = 1;

    protected BlockCavePlant(String name) {
        super(Material.plants);
        setBlockName(name);
        setBlockTextureName("caveabyss:" + name);
        setHardness(0F);
        setStepSound(soundTypeGrass);
        setCreativeTab(CreativeTabs.tabDecorations);
    }

    /** Support check used by placement, neighbour updates and world generation. */
    public abstract boolean canStay(IBlockAccess world, int x, int y, int z);

    @Override public boolean canPlaceBlockAt(World world, int x, int y, int z) {
        return super.canPlaceBlockAt(world, x, y, z) && canStay(world, x, y, z);
    }

    @Override public boolean canBlockStay(World world, int x, int y, int z) {
        return canStay(world, x, y, z);
    }

    @Override public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbour) {
        if (!canStay(world, x, y, z)) {
            dropBlockAsItem(world, x, y, z, world.getBlockMetadata(x, y, z), 0);
            world.setBlockToAir(x, y, z);
        }
    }

    static boolean solidBelow(IBlockAccess world, int x, int y, int z) {
        return world.isSideSolid(x, y - 1, z, ForgeDirection.UP, false);
    }

    static boolean solidAbove(IBlockAccess world, int x, int y, int z) {
        return world.isSideSolid(x, y + 1, z, ForgeDirection.DOWN, false);
    }

    @Override public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) { return null; }
    @Override public boolean isOpaqueCube() { return false; }
    @Override public boolean renderAsNormalBlock() { return false; }
    @Override public int getRenderType() { return crossRender; }
    @Override public boolean isReplaceable(IBlockAccess world, int x, int y, int z) { return false; }

    @Override public Item getItemDropped(int metadata, Random random, int fortune) {
        return shearOnly ? null : super.getItemDropped(metadata, random, fortune);
    }

    @Override public boolean isShearable(ItemStack item, IBlockAccess world, int x, int y, int z) { return shearOnly; }

    @Override public ArrayList<ItemStack> onSheared(ItemStack item, IBlockAccess world, int x, int y, int z, int fortune) {
        ArrayList<ItemStack> result = new ArrayList<ItemStack>();
        result.add(new ItemStack(this));
        return result;
    }
}
