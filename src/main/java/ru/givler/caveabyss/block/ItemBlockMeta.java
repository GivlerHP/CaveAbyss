package ru.givler.caveabyss.block;

import net.minecraft.block.Block;
import net.minecraft.item.ItemBlockWithMetadata;

/** FML looks up the item constructor by exact argument types, so expose a (Block) one. */
public final class ItemBlockMeta extends ItemBlockWithMetadata {
    public ItemBlockMeta(Block block) {
        super(block, block);
    }
}
