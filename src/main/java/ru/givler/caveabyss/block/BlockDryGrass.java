package ru.givler.caveabyss.block;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.List;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.IGrowable;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Short (meta 0) and tall (meta 1) dry grass on sand, terracotta or dirt; bone meal makes short grass tall. */
public final class BlockDryGrass extends BlockCavePlant implements IGrowable {
    private IIcon tall;

    public BlockDryGrass() {
        super("short_dry_grass");
        shearOnly = true;
        setBlockBounds(2 / 16F, 0, 2 / 16F, 14 / 16F, 13 / 16F, 14 / 16F);
    }

    @Override public boolean canStay(IBlockAccess world, int x, int y, int z) {
        Block soil = world.getBlock(x, y - 1, z);
        return soil == Blocks.sand || soil == Blocks.hardened_clay || soil == Blocks.stained_hardened_clay
                || soil == Blocks.dirt || soil == Blocks.grass;
    }

    @Override public int damageDropped(int metadata) { return metadata; }

    @Override public java.util.ArrayList<ItemStack> onSheared(ItemStack item, IBlockAccess world, int x, int y, int z, int fortune) {
        java.util.ArrayList<ItemStack> result = new java.util.ArrayList<ItemStack>();
        result.add(new ItemStack(this, 1, world.getBlockMetadata(x, y, z)));
        return result;
    }
    @Override public boolean isReplaceable(IBlockAccess world, int x, int y, int z) { return true; }

    @Override public boolean func_149851_a(World world, int x, int y, int z, boolean client) {
        return world.getBlockMetadata(x, y, z) == 0;
    }

    @Override public boolean func_149852_a(World world, Random random, int x, int y, int z) { return true; }
    @Override public void func_149853_b(World world, Random random, int x, int y, int z) {
        world.setBlockMetadataWithNotify(x, y, z, 1, 3);
    }

    @Override @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        blockIcon = register.registerIcon("caveabyss:short_dry_grass");
        tall = register.registerIcon("caveabyss:tall_dry_grass");
    }

    @Override @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int metadata) { return metadata == 1 ? tall : blockIcon; }

    @Override @SideOnly(Side.CLIENT)
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void getSubBlocks(Item item, CreativeTabs tab, List list) {
        list.add(new ItemStack(item, 1, 0));
        list.add(new ItemStack(item, 1, 1));
    }
}
