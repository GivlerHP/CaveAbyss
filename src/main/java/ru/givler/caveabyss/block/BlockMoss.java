package ru.givler.caveabyss.block;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.IGrowable;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;

/**
 * Moss block (and pale moss). Bone meal follows modern VegetationPatchFeature
 * "moss_patch_bonemeal": stone-like ground within an uneven radius of 1..3 turns into
 * moss, and part of the new surface gets a carpet or grass on top.
 */
public final class BlockMoss extends Block implements IGrowable {
    private final boolean pale;

    public BlockMoss(boolean pale) {
        super(Material.grass);
        this.pale = pale;
        String name = pale ? "pale_moss_block" : "moss_block";
        setBlockName(name).setBlockTextureName("caveabyss:" + name);
        setHardness(0.1F);
        setStepSound(soundTypeGrass);
        setHarvestLevel("hoe", 0);
        setCreativeTab(CreativeTabs.tabBlock);
    }

    /** Ground that moss and lush patches may replace. */
    public static boolean replaceable(Block block) {
        return block == Blocks.stone || block == Blocks.dirt || block == Blocks.grass
                || block == Blocks.gravel || block == CaveBlocks.deepslate || block == CaveBlocks.rootedDirt
                || block == CaveBlocks.mud;
    }

    @Override public boolean func_149851_a(World world, int x, int y, int z, boolean client) {
        return world.isAirBlock(x, y + 1, z);
    }

    @Override public boolean func_149852_a(World world, Random random, int x, int y, int z) { return true; }

    @Override public void func_149853_b(World world, Random random, int x, int y, int z) {
        Block carpet = pale ? CaveBlocks.paleMossCarpet : CaveBlocks.mossCarpet;
        int radiusX = 1 + random.nextInt(3), radiusZ = 1 + random.nextInt(3);
        for (int dx = -radiusX; dx <= radiusX; dx++) for (int dz = -radiusZ; dz <= radiusZ; dz++) {
            boolean corner = Math.abs(dx) == radiusX && Math.abs(dz) == radiusZ;
            if (corner && random.nextFloat() < 0.75F) continue;
            for (int dy = 2; dy >= -3; dy--) {
                int px = x + dx, py = y + dy, pz = z + dz;
                Block ground = world.getBlock(px, py, pz);
                if (!world.isAirBlock(px, py + 1, pz)) continue;
                if (ground != this && !replaceable(ground)) continue;
                if (ground != this) world.setBlock(px, py, pz, this, 0, 3);
                float roll = random.nextFloat();
                if (roll < 0.08F) world.setBlock(px, py + 1, pz, Blocks.tallgrass, 1, 3);
                else if (roll < 0.3F) world.setBlock(px, py + 1, pz, carpet, 0, 3);
                break;
            }
        }
    }
}
