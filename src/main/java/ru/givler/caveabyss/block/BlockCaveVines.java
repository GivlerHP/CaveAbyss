package ru.givler.caveabyss.block;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.ArrayList;
import java.util.Random;
import net.minecraft.block.IGrowable;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Cave vines (modern CaveVinesBlock + CaveVinesPlantBlock in one block).
 * Metadata bit 0: glow berries. The lowest vine is the growing head.
 * Head grows downward with 10% per random tick into air, up to 25 blocks below support;
 * a new segment carries berries with 11% chance. Berries emit light 14,
 * are picked by use (no item needed) and bone meal adds them.
 */
public final class BlockCaveVines extends BlockCavePlant implements IGrowable {
    public static final int MAX_LENGTH = 26;
    private IIcon head, headLit, body, bodyLit;

    public BlockCaveVines() {
        super("cave_vines");
        setTickRandomly(true);
        setBlockBounds(1 / 16F, 0, 1 / 16F, 15 / 16F, 1, 15 / 16F);
    }

    public static boolean hasBerries(int metadata) { return (metadata & 1) != 0; }

    @Override public boolean canStay(IBlockAccess world, int x, int y, int z) {
        return world.getBlock(x, y + 1, z) == this || solidAbove(world, x, y, z);
    }

    @Override public int getLightValue(IBlockAccess world, int x, int y, int z) {
        return world.getBlock(x, y, z) == this && hasBerries(world.getBlockMetadata(x, y, z)) ? 14 : 0;
    }

    @Override public void updateTick(World world, int x, int y, int z, Random random) {
        if (world.isRemote || random.nextFloat() >= 0.1F || !world.isAirBlock(x, y - 1, z)) return;
        int length = 1;
        while (length < MAX_LENGTH && world.getBlock(x, y + length, z) == this) length++;
        if (length >= MAX_LENGTH) return;
        world.setBlock(x, y - 1, z, this, random.nextFloat() < 0.11F ? 1 : 0, 3);
    }

    @Override public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player,
                                              int side, float hx, float hy, float hz) {
        int metadata = world.getBlockMetadata(x, y, z);
        if (!hasBerries(metadata)) return false;
        if (!world.isRemote) {
            dropBlockAsItem(world, x, y, z, new ItemStack(CaveBlocks.glowBerries));
            world.playSoundEffect(x + .5, y + .5, z + .5, "dig.grass", 1F, 0.8F + world.rand.nextFloat() * 0.4F);
            world.setBlockMetadataWithNotify(x, y, z, metadata & ~1, 3);
        }
        return true;
    }

    @Override public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int metadata, int fortune) {
        ArrayList<ItemStack> drops = new ArrayList<ItemStack>();
        if (hasBerries(metadata)) drops.add(new ItemStack(CaveBlocks.glowBerries));
        return drops;
    }

    @Override public Item getItem(World world, int x, int y, int z) { return CaveBlocks.glowBerries; }

    @Override public boolean func_149851_a(World world, int x, int y, int z, boolean client) {
        return !hasBerries(world.getBlockMetadata(x, y, z));
    }

    @Override public boolean func_149852_a(World world, Random random, int x, int y, int z) { return true; }

    @Override public void func_149853_b(World world, Random random, int x, int y, int z) {
        world.setBlockMetadataWithNotify(x, y, z, world.getBlockMetadata(x, y, z) | 1, 3);
    }

    @Override @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        head = register.registerIcon("caveabyss:cave_vines");
        headLit = register.registerIcon("caveabyss:cave_vines_lit");
        body = register.registerIcon("caveabyss:cave_vines_plant");
        bodyLit = register.registerIcon("caveabyss:cave_vines_plant_lit");
        blockIcon = head;
    }

    @Override @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int metadata) { return hasBerries(metadata) ? headLit : head; }

    @Override @SideOnly(Side.CLIENT)
    public IIcon getIcon(IBlockAccess world, int x, int y, int z, int side) {
        boolean lit = hasBerries(world.getBlockMetadata(x, y, z));
        if (world.getBlock(x, y - 1, z) == this) return lit ? bodyLit : body;
        return lit ? headLit : head;
    }
}
