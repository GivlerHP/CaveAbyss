package ru.givler.caveabyss.block;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.List;
import net.minecraft.block.BlockWall;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;

public class BlockBasicWall extends BlockWall {
    private final BlockBase source;
    private final boolean mboConnections;

    protected BlockBasicWall(BlockBase source) {
        super(source);
        this.source = source;
        mboConnections = Loader.isModLoaded("mbo");
        source.applyProperties(this);
        setBlockName(source.name + "_wall");
        setCreativeTab(CaveCreativeTab.INSTANCE);
    }

    static BlockBasicWall register(BlockBase source) {
        BlockBasicWall wall = new BlockBasicWall(source);
        GameRegistry.registerBlock(wall, source.name + "_wall");
        GameRegistry.addShapedRecipe(new ItemStack(wall, 6), "###", "###", '#', source);
        return wall;
    }

    @Override
    public boolean canConnectWallTo(IBlockAccess world, int x, int y, int z) {
        // MBO patches BlockWall to handle mixed materials and player-disabled connections.
        if (!mboConnections && world.getBlock(x, y, z) instanceof BlockBasicWall) return true;
        return super.canConnectWallTo(world, x, y, z);
    }

    @Override @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) { return source.getIcon(side, 0); }

    @Override @SideOnly(Side.CLIENT)
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void getSubBlocks(Item item, CreativeTabs tab, List list) {
        list.add(new ItemStack(item));
    }

    @Override public int damageDropped(int meta) { return 0; }
}
