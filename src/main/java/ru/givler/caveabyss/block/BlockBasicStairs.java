package ru.givler.caveabyss.block;

import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.block.BlockStairs;
import net.minecraft.item.ItemStack;

public final class BlockBasicStairs extends BlockStairs {
    private BlockBasicStairs(BlockBase source) {
        super(source, 0);
        source.applyProperties(this);
        setBlockName(source.name + "_stairs");
        setCreativeTab(CaveCreativeTab.INSTANCE);
    }

    static BlockBasicStairs register(BlockBase source) {
        BlockBasicStairs stairs = new BlockBasicStairs(source);
        GameRegistry.registerBlock(stairs, source.name + "_stairs");
        GameRegistry.addShapedRecipe(new ItemStack(stairs, 4), "#  ", "## ", "###", '#', source);
        return stairs;
    }
}
