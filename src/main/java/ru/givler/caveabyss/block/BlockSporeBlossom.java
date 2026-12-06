package ru.givler.caveabyss.block;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.Random;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Spore blossom: hangs from a sturdy ceiling, not in water. Client particles follow
 * SporeBlossomBlock.animateTick: one falling spore under the flower and 14 ambient
 * attempts in a 21x10x21 volume below it.
 */
public final class BlockSporeBlossom extends BlockCavePlant {
    private static int renderId = -1;
    private IIcon base;

    public BlockSporeBlossom() {
        super("spore_blossom");
        setBlockBounds(2 / 16F, 13 / 16F, 2 / 16F, 14 / 16F, 1, 14 / 16F);
    }

    public static void setRenderId(int id) { renderId = id; }
    @Override public int getRenderType() { return renderId; }

    @Override public boolean canStay(IBlockAccess world, int x, int y, int z) {
        return solidAbove(world, x, y, z) && !world.getBlock(x, y, z).getMaterial().isLiquid();
    }

    @Override @SideOnly(Side.CLIENT)
    public void randomDisplayTick(World world, int x, int y, int z, Random random) {
        world.spawnParticle("reddust", x + random.nextDouble(), y + 0.7, z + random.nextDouble(), 0.75, 0.45, 0.7);
        for (int i = 0; i < 14; i++) {
            int px = x + random.nextInt(21) - 10, py = y - random.nextInt(10), pz = z + random.nextInt(21) - 10;
            if (world.getBlock(px, py, pz).isOpaqueCube()) continue;
            world.spawnParticle("reddust", px + random.nextDouble(), py + random.nextDouble(),
                    pz + random.nextDouble(), 0.55, 0.75, 0.35);
        }
    }

    @Override @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        blockIcon = register.registerIcon("caveabyss:spore_blossom");
        base = register.registerIcon("caveabyss:spore_blossom_base");
    }

    @SideOnly(Side.CLIENT)
    public IIcon baseIcon() { return base; }
}
