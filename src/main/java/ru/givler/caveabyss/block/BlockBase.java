package ru.givler.caveabyss.block;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import ru.givler.caveabyss.CaveAbyss;

public class BlockBase extends Block {
    final String name;

    public BlockBase(Material material, String name) {
        this(material, name, name);
    }

    public BlockBase(Material material, String name, String texture) {
        this(material, name, texture, CaveCreativeTab.INSTANCE);
    }

    /** Custom icon renderers may omit the sprite. A null tab keeps a block hidden. */
    protected BlockBase(Material material, String name, String texture, CreativeTabs tab) {
        super(material);
        this.name = name;
        setBlockName(name);
        if (texture != null) setBlockTextureName(CaveAbyss.ID + ":" + texture);
        setCreativeTab(tab);
    }

    void applyProperties(Block shape) {
        shape.setHardness(blockHardness);
        shape.setResistance(blockResistance / 3F);
        shape.setStepSound(stepSound);
        shape.slipperiness = slipperiness;
        if (getHarvestTool(0) != null) shape.setHarvestLevel(getHarvestTool(0), getHarvestLevel(0));
    }
}
