package ru.givler.caveabyss.block;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

public abstract class BlockAquaticPlant extends BlockBase {
    private static int renderId = 1;
    private final String[] textures;
    private IIcon[] icons;

    protected BlockAquaticPlant(String name, String... textures) {
        super(Material.water, name, null);
        this.textures = textures;
        setHardness(0F);
        setStepSound(soundTypeGrass);
    }

    public static void setRenderId(int id) { renderId = id; }

    @Override public void registerBlockIcons(IIconRegister register) {
        icons = new IIcon[textures.length];
        for (int i = 0; i < icons.length; i++) icons[i] = register.registerIcon("caveabyss:" + textures[i]);
        blockIcon = icons[0];
    }

    @Override public IIcon getIcon(int side, int metadata) {
        return icons == null ? blockIcon : icons[Math.min(metadata & 7, icons.length - 1)];
    }

    @Override public int getRenderType() { return renderId; }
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

    @Override public Item getItemDropped(int metadata, Random random, int fortune) {
        return Item.getItemFromBlock(this);
    }
}
