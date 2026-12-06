package ru.givler.caveabyss.block;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.IGrowable;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IProjectile;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Big dripleaf (stem + leaf in one block, the topmost block is the leaf) and small dripleaf.
 *
 * Big: metadata bits 0-1 facing, bits 2-3 tilt (0 none, 1 unstable, 2 partial, 3 full).
 * As in BigDripleafBlock: an entity standing on the leaf (above y+11/16) makes it unstable;
 * then partial after 10 ticks, full after 10 more (no collision), back to none after 100.
 * Projectiles tilt it fully, redstone resets it. Bone meal on the leaf adds a stem block.
 *
 * Small: metadata bit 3 = upper half, bits 0-1 facing. Bone meal replaces it with a
 * big dripleaf of random height 2..5.
 */
public final class BlockDripleaf extends BlockCavePlant implements IGrowable {
    public static final int NONE = 0, UNSTABLE = 1, PARTIAL = 2, FULL = 3;
    private static final int[] DELAY = {-1, 10, 10, 100};
    private static int renderId = -1;
    private final boolean big;
    private IIcon top, stem, stemTop;

    public BlockDripleaf(boolean big) {
        super(big ? "big_dripleaf" : "small_dripleaf");
        this.big = big;
        if (!big) shearOnly = true;
    }

    public boolean isBig() { return big; }
    public static void setRenderId(int id) { renderId = id; }
    @Override public int getRenderType() { return renderId; }
    public static int tilt(int metadata) { return metadata >> 2 & 3; }
    public static int facing(int metadata) { return metadata & 3; }

    public static boolean supports(Block block) {
        return block == Blocks.clay || block == Blocks.dirt || block == Blocks.grass || block == Blocks.farmland
                || block == CaveBlocks.mossBlock || block == CaveBlocks.rootedDirt || block == CaveBlocks.mud;
    }

    @Override public boolean canStay(IBlockAccess world, int x, int y, int z) {
        Block below = world.getBlock(x, y - 1, z);
        if (big) return below == this || supports(below);
        if ((world.getBlockMetadata(x, y, z) & 8) != 0) return below == this;
        return supports(below) && world.getBlock(x, y + 1, z) == this;
    }

    @Override public boolean canPlaceBlockAt(World world, int x, int y, int z) {
        Block below = world.getBlock(x, y - 1, z);
        if (big) return world.getBlock(x, y, z).isReplaceable(world, x, y, z) && (below == this || supports(below));
        return world.isAirBlock(x, y, z) && world.isAirBlock(x, y + 1, z) && supports(below);
    }

    @Override public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
        int facing = MathHelper.floor_double(placer.rotationYaw * 4 / 360 + 0.5) & 3;
        if (big && world.getBlock(x, y - 1, z) == this) facing = facing(world.getBlockMetadata(x, y - 1, z));
        world.setBlockMetadataWithNotify(x, y, z, facing, 2);
        if (!big) world.setBlock(x, y + 1, z, this, facing | 8, 2);
    }

    public boolean isLeaf(IBlockAccess world, int x, int y, int z) {
        return big && world.getBlock(x, y + 1, z) != this;
    }

    @Override public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        if (!isLeaf(world, x, y, z)) return null;
        int tilt = tilt(world.getBlockMetadata(x, y, z));
        if (tilt == FULL) return null;
        return AxisAlignedBB.getBoundingBox(x, y + 11 / 16D, z, x + 1, y + (tilt == PARTIAL ? 13 : 15) / 16D, z + 1);
    }

    @Override public void setBlockBoundsBasedOnState(IBlockAccess world, int x, int y, int z) {
        if (isLeaf(world, x, y, z)) setBlockBounds(0, 0, 0, 1, 15 / 16F, 1);
        else setBlockBounds(5 / 16F, 0, 5 / 16F, 11 / 16F, 1, 11 / 16F);
    }

    @Override public void onEntityCollidedWithBlock(World world, int x, int y, int z, Entity entity) {
        if (world.isRemote || !isLeaf(world, x, y, z) || world.isBlockIndirectlyGettingPowered(x, y, z)) return;
        int metadata = world.getBlockMetadata(x, y, z);
        if (entity instanceof IProjectile) setTilt(world, x, y, z, metadata, FULL, true);
        else if (tilt(metadata) == NONE && entity.onGround && entity.boundingBox.minY > y + 0.6875)
            setTilt(world, x, y, z, metadata, UNSTABLE, false);
    }

    @Override public void updateTick(World world, int x, int y, int z, Random random) {
        if (!isLeaf(world, x, y, z)) return;
        int metadata = world.getBlockMetadata(x, y, z);
        int tilt = tilt(metadata);
        if (world.isBlockIndirectlyGettingPowered(x, y, z) || tilt == FULL) reset(world, x, y, z, metadata);
        else if (tilt == UNSTABLE || tilt == PARTIAL) setTilt(world, x, y, z, metadata, tilt + 1, true);
    }

    @Override public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbour) {
        super.onNeighborBlockChange(world, x, y, z, neighbour);
        if (world.getBlock(x, y, z) == this && big && world.isBlockIndirectlyGettingPowered(x, y, z))
            reset(world, x, y, z, world.getBlockMetadata(x, y, z));
    }

    private void setTilt(World world, int x, int y, int z, int metadata, int tilt, boolean sound) {
        world.setBlockMetadataWithNotify(x, y, z, (metadata & 3) | tilt << 2, 2);
        if (sound) world.playSoundEffect(x + .5, y + .5, z + .5, "dig.grass", 1F, 0.8F + world.rand.nextFloat() * 0.4F);
        if (DELAY[tilt] > 0) world.scheduleBlockUpdate(x, y, z, this, DELAY[tilt]);
    }

    private void reset(World world, int x, int y, int z, int metadata) {
        if (tilt(metadata) == NONE) return;
        world.setBlockMetadataWithNotify(x, y, z, metadata & 3, 2);
        world.playSoundEffect(x + .5, y + .5, z + .5, "dig.grass", 1F, 1.2F);
    }

    @Override public int damageDropped(int metadata) { return 0; }

    @Override public boolean func_149851_a(World world, int x, int y, int z, boolean client) {
        if (!big) return true;
        return isLeaf(world, x, y, z) && world.isAirBlock(x, y + 1, z);
    }

    @Override public boolean func_149852_a(World world, Random random, int x, int y, int z) { return true; }

    @Override public void func_149853_b(World world, Random random, int x, int y, int z) {
        int metadata = world.getBlockMetadata(x, y, z);
        if (big) {
            world.setBlock(x, y + 1, z, this, metadata & 3, 3);
            return;
        }
        int bottom = (metadata & 8) != 0 ? y - 1 : y;
        placeBig(world, x, bottom, z, facing(metadata), 2 + random.nextInt(4));
    }

    /** BigDripleafBlock.placeWithRandomHeight: grows through air, water or small dripleaf. */
    public static void placeBig(World world, int x, int y, int z, int facing, int height) {
        int placed = 0;
        while (placed < height) {
            Block block = world.getBlock(x, y + placed, z);
            if (!block.isAir(world, x, y + placed, z) && block != CaveBlocks.smallDripleaf
                    && block != Blocks.water) break;
            placed++;
        }
        for (int i = 0; i < placed; i++) world.setBlock(x, y + i, z, CaveBlocks.bigDripleaf, facing, 2);
    }

    @Override @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        if (big) {
            top = register.registerIcon("caveabyss:big_dripleaf_top");
            stem = register.registerIcon("caveabyss:big_dripleaf_stem");
            stemTop = stem;
        } else {
            top = register.registerIcon("caveabyss:small_dripleaf_top");
            stem = register.registerIcon("caveabyss:small_dripleaf_stem_bottom");
            stemTop = register.registerIcon("caveabyss:small_dripleaf_stem_top");
        }
        blockIcon = top;
    }

    @SideOnly(Side.CLIENT) public IIcon leafIcon() { return top; }
    @SideOnly(Side.CLIENT) public IIcon stemIcon(boolean upper) { return upper ? stemTop : stem; }
}
