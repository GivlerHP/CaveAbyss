package ru.givler.caveabyss.block;

import net.minecraft.block.material.Material;
import net.minecraft.world.IBlockAccess;

/** Hot floor and the source of downward bubble columns in source water. */
public final class BlockMagma extends BlockBase {
    public BlockMagma() {
        super(Material.rock, "magma");
        setHardness(0.5F);
        setResistance(2.5F);
        setLightLevel(9.0F / 15.0F);
        setHarvestLevel("pickaxe", 0);
        setStepSound(soundTypeStone);
    }

    @Override
    public int getMixedBrightnessForBlock(IBlockAccess world, int x, int y, int z) {
        // The texture's dark stone stays dark, while its orange seams remain
        // emissive even below an ocean's unlit ceiling.
        return 0xF000F0;
    }
}
