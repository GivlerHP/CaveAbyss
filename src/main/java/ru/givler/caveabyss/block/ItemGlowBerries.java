package ru.givler.caveabyss.block;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/** Food item that plants its block: glow berries under a ceiling. */
public final class ItemGlowBerries extends ItemFood {
    private final Block plant;

    public ItemGlowBerries(String name, Block plant) {
        super(2, 0.1F, false);
        this.plant = plant;
        setUnlocalizedName(name);
        setTextureName("caveabyss:" + name);
    }

    @Override
    public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z,
                             int side, float hx, float hy, float hz) {
        if (!world.getBlock(x, y, z).isReplaceable(world, x, y, z)) {
            switch (side) {
                case 0: y--; break; case 1: y++; break; case 2: z--; break;
                case 3: z++; break; case 4: x--; break; default: x++;
            }
        }
        if (!player.canPlayerEdit(x, y, z, side, stack) || !world.isAirBlock(x, y, z)
                || !plant.canPlaceBlockAt(world, x, y, z)) return false;
        if (!world.isRemote) {
            world.setBlock(x, y, z, plant, 0, 3);
            world.playSoundEffect(x + .5, y + .5, z + .5, plant.stepSound.func_150496_b(), 1F, 0.8F);
            if (!player.capabilities.isCreativeMode) stack.stackSize--;
        }
        return true;
    }
}
