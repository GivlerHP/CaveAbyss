package ru.givler.caveabyss.block;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.Random;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Hanging roots (single block under a sturdy ceiling, shears only) and pale hanging moss
 * (a chain from the ceiling with a separate tip sprite; grows downward like the modern block).
 */
public final class BlockHangingPlant extends BlockCavePlant {
    private final boolean chain;
    private IIcon tip;

    public BlockHangingPlant(String name, boolean chain) {
        super(name);
        this.chain = chain;
        shearOnly = true;
        setTickRandomly(chain);
        if (!chain) setBlockBounds(2 / 16F, 10 / 16F, 2 / 16F, 14 / 16F, 1, 14 / 16F);
        else setBlockBounds(1 / 16F, 0, 1 / 16F, 15 / 16F, 1, 15 / 16F);
    }

    @Override public boolean canStay(IBlockAccess world, int x, int y, int z) {
        return chain && world.getBlock(x, y + 1, z) == this || solidAbove(world, x, y, z);
    }

    @Override public void updateTick(World world, int x, int y, int z, Random random) {
        // Modern HangingMossBlock grows only rarely and only from the tip.
        if (!chain || world.isRemote || random.nextInt(10) != 0 || !world.isAirBlock(x, y - 1, z)) return;
        int length = 1;
        while (length < 6 && world.getBlock(x, y + length, z) == this) length++;
        if (length < 6) world.setBlock(x, y - 1, z, this, 0, 3);
    }

    @Override @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        super.registerBlockIcons(register);
        tip = chain ? register.registerIcon(getTextureName() + "_tip") : blockIcon;
    }

    @Override @SideOnly(Side.CLIENT)
    public IIcon getIcon(IBlockAccess world, int x, int y, int z, int side) {
        return chain && world.getBlock(x, y - 1, z) != this ? tip : blockIcon;
    }
}
