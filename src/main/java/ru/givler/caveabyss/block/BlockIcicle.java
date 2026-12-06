package ru.givler.caveabyss.block;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * Icicle (26.4 IcicleBlock): a stalactite only, hanging from a sturdy ceiling.
 * The root segment grows the icicle down to 4 blocks when it hangs from packed ice/ice
 * and the spot is dark. Segments below the root melt off and fall when block light is
 * above 4 (or below a melting block); unsupported segments fall too. Falling icicles hurt
 * what they land on and shatter. Free tips drip snow dust.
 */
public final class BlockIcicle extends BlockFalling {
    public static final int MAX_LENGTH = 4;
    private static int renderId = 1;
    private final IIcon[] shapes = new IIcon[5];

    public BlockIcicle() {
        super(Material.ice);
        setBlockName("icicle");
        setBlockTextureName("caveabyss:icicle_tip");
        setHardness(0.5F);
        setStepSound(soundTypeGlass);
        setTickRandomly(true);
        setCreativeTab(CreativeTabs.tabDecorations);
        setBlockBounds(.3125F, 0, .3125F, .6875F, 1, .6875F);
    }

    public static void setRenderId(int id) { renderId = id; }
    @Override public int getRenderType() { return renderId; }
    @Override public boolean isOpaqueCube() { return false; }
    @Override public boolean renderAsNormalBlock() { return false; }
    @Override @SideOnly(Side.CLIENT) public int getRenderBlockPass() { return 1; }
    @Override public int getMobilityFlag() { return 1; }

    private boolean anchored(IBlockAccess world, int x, int y, int z) {
        return world.isSideSolid(x, y + 1, z, ForgeDirection.DOWN, false);
    }

    private boolean supported(World world, int x, int y, int z) {
        int top = y;
        while (top < 255 && world.getBlock(x, top + 1, z) == this) top++;
        return anchored(world, x, top, z);
    }

    @Override public boolean canPlaceBlockOnSide(World world, int x, int y, int z, int side) {
        return side == 0 && (world.getBlock(x, y + 1, z) == this || anchored(world, x, y, z));
    }

    @Override public boolean canPlaceBlockAt(World world, int x, int y, int z) {
        return canPlaceBlockOnSide(world, x, y, z, 0);
    }

    @Override public void onBlockAdded(World world, int x, int y, int z) {
        world.scheduleBlockUpdate(x, y, z, this, 2);
    }

    @Override public void onNeighborBlockChange(World world, int x, int y, int z, Block block) {
        world.markBlockRangeForRenderUpdate(x, y - 2, z, x, y + 2, z);
        if (!world.isRemote) world.scheduleBlockUpdate(x, y, z, this, 2);
    }

    @Override public void updateTick(World world, int x, int y, int z, Random random) {
        if (world.isRemote) return;
        if (!supported(world, x, y, z)) {
            fall(world, x, y, z);
            return;
        }
        boolean root = world.getBlock(x, y + 1, z) != this;
        if (!root && melting(world, x, y, z)) {
            if (world.isAirBlock(x, y - 1, z) || world.getBlock(x, y - 1, z) == this) fall(world, x, y, z);
            else {
                dropBlockAsItem(world, x, y, z, 0, 0);
                world.setBlockToAir(x, y, z);
            }
            return;
        }
        if (root && random.nextFloat() < 0.011377778F) grow(world, x, y, z);
    }

    private boolean melting(World world, int x, int y, int z) {
        Block below = world.getBlock(x, y - 1, z), below2 = world.getBlock(x, y - 2, z);
        return world.getSavedLightValue(EnumSkyBlock.Block, x, y, z) > 4
                || below.getMaterial() == Material.lava || below2.getMaterial() == Material.lava
                || below == Blocks.fire || below == Blocks.torch || below2 == Blocks.torch
                || below == CaveBlocks.magma || below2 == CaveBlocks.magma;
    }

    private void grow(World world, int x, int y, int z) {
        Block base = world.getBlock(x, y + 1, z);
        if (base != Blocks.packed_ice && base != Blocks.ice && base != CaveBlocks.packedIceBricks) return;
        int tip = y, length = 1;
        while (world.getBlock(x, tip - 1, z) == this) { tip--; length++; }
        if (length >= MAX_LENGTH || !world.isAirBlock(x, tip - 1, z) || melting(world, x, tip - 1, z)) return;
        world.setBlock(x, tip - 1, z, this, 0, 3);
    }

    private void fall(World world, int x, int y, int z) {
        // Same as a pointed dripstone stalactite (26.4 SpeleothemBlock): the chain below
        // loses support and follows, each segment falling and hurting what it lands on.
        world.setBlockToAir(x, y, z);
        world.spawnEntityInWorld(new ru.givler.caveabyss.entity.EntityFallingIcicle(world, x + .5, y + .5, z + .5));
    }

    /** Falling icicles shatter on landing. */
    @Override public void func_149828_a(World world, int x, int y, int z, int meta) {
        world.playAuxSFX(2001, x, y, z, Block.getIdFromBlock(this));
        world.setBlockToAir(x, y, z);
        if (world.getGameRules().getGameRuleBooleanValue("doTileDrops")) dropBlockAsItem(world, x, y, z, 0, 0);
    }

    @Override public void randomDisplayTick(World world, int x, int y, int z, Random random) {
        if (world.getBlock(x, y - 1, z) == this || !world.isAirBlock(x, y - 1, z) || random.nextFloat() > 0.05F) return;
        world.spawnParticle("snowshovel", x + .5, y - .05, z + .5, 0, -0.02, 0);
    }

    @Override public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        return AxisAlignedBB.getBoundingBox(x + .3125, y, z + .3125, x + .6875, y + 1, z + .6875);
    }

    @Override @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        String[] names = {"tip", "tip_merge", "frustum", "middle", "base"};
        for (int i = 0; i < names.length; i++) shapes[i] = register.registerIcon("caveabyss:icicle_" + names[i]);
        blockIcon = shapes[0];
    }

    @Override @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) { return shapes[0]; }

    /** Same shape rules as pointed dripstone: tip, frustum above it, base at the root, middle between. */
    @Override @SideOnly(Side.CLIENT)
    public IIcon getIcon(IBlockAccess world, int x, int y, int z, int side) {
        if (world.getBlock(x, y - 1, z) != this) return shapes[0];
        if (world.getBlock(x, y - 2, z) != this) return shapes[2];
        return world.getBlock(x, y + 1, z) == this ? shapes[3] : shapes[4];
    }
}
