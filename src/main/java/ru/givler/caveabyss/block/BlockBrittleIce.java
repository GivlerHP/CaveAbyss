package ru.givler.caveabyss.block;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBreakable;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.util.IIcon;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;

/**
 * Brittle ice (26.4 BrittleIceBlock / CrackingIceBlock). Metadata bits 0-1: crack age 0..3,
 * bit 2: cooldown, standing in for the scheduled tick vanilla uses as a 24-tick cooldown.
 *
 * A living entity standing on it (players always, mobs only with mobGriefing; strays and
 * frostbites never) cracks it one stage per 24 ticks. A block that breaks at age 3 leaves
 * no drop and cracks every neighbouring brittle ice one stage. Drops itself only with silk
 * touch; strong block light melts it away into air.
 */
public final class BlockBrittleIce extends BlockBreakable {
    private static final int DELAY = 24;
    private final IIcon[] ages = new IIcon[4];

    public BlockBrittleIce() {
        super("caveabyss:brittle_ice_0", Material.ice, false);
        setBlockName("brittle_ice");
        slipperiness = 0.98F;
        setHardness(0.5F);
        setLightOpacity(3);
        setStepSound(soundTypeGlass);
        setTickRandomly(true);
        setCreativeTab(CreativeTabs.tabBlock);
    }

    @Override @SideOnly(Side.CLIENT) public int getRenderBlockPass() { return 1; }

    @Override public void onEntityWalking(World world, int x, int y, int z, Entity entity) {
        if (world.isRemote || !breaks(world, entity)) return;
        int meta = world.getBlockMetadata(x, y, z);
        if ((meta & 4) != 0) return;
        if (crack(world, x, y, z)) propagate(world, x, y, z);
        else world.scheduleBlockUpdate(x, y, z, this, DELAY);
    }

    private static boolean breaks(World world, Entity entity) {
        if (!(entity instanceof EntityLivingBase)) return false;
        String name = EntityList.getEntityString(entity);
        if (name != null && (name.toLowerCase().contains("stray") || name.toLowerCase().contains("frostbite")))
            return false;
        return entity instanceof EntityPlayer || world.getGameRules().getGameRuleBooleanValue("mobGriefing");
    }

    /** One crack stage; returns true when the block broke. */
    private boolean crack(World world, int x, int y, int z) {
        int meta = world.getBlockMetadata(x, y, z);
        int age = meta & 3;
        if (age < 3) {
            world.setBlockMetadataWithNotify(x, y, z, (age + 1) | 4, 2);
            world.playSoundEffect(x + .5, y + .5, z + .5, "dig.glass", 0.6F, 1.4F + world.rand.nextFloat() * 0.3F);
            if (age == 0) world.playAuxSFX(2001, x, y, z, Block.getIdFromBlock(this));
            return false;
        }
        world.playAuxSFX(2001, x, y, z, Block.getIdFromBlock(this));
        world.setBlockToAir(x, y, z);
        return true;
    }

    private void propagate(World world, int x, int y, int z) {
        int[][] sides = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (int[] d : sides) {
            int nx = x + d[0], ny = y + d[1], nz = z + d[2];
            if (world.getBlock(nx, ny, nz) != this || (world.getBlockMetadata(nx, ny, nz) & 4) != 0) continue;
            if (!crack(world, nx, ny, nz)) world.scheduleBlockUpdate(nx, ny, nz, this, DELAY);
        }
    }

    @Override public void updateTick(World world, int x, int y, int z, Random random) {
        int meta = world.getBlockMetadata(x, y, z);
        if ((meta & 4) != 0) world.setBlockMetadataWithNotify(x, y, z, meta & 3, 2);
        // IceBlock: melts in bright block light; brittle ice melts into air.
        if (world.getSavedLightValue(EnumSkyBlock.Block, x, y, z) > 11) world.setBlockToAir(x, y, z);
    }

    @Override public Item getItemDropped(int meta, Random random, int fortune) { return null; }
    @Override public int quantityDropped(Random random) { return 0; }
    @Override protected boolean canSilkHarvest() { return true; }
    @Override public int damageDropped(int meta) { return 0; }
    @Override public int getMobilityFlag() { return 0; }

    @Override @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        for (int i = 0; i < 4; i++) ages[i] = register.registerIcon("caveabyss:brittle_ice_" + i);
        blockIcon = ages[0];
    }

    @Override @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) { return ages[meta & 3]; }
}
