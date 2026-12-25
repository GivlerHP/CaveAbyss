package ru.givler.caveabyss.item;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.List;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

public final class ItemAbyssalPearl extends Item {
    private static final String LAST_USE = "CaveAbyssPearlUse";
    private static final int COOLDOWN = 240;

    public ItemAbyssalPearl() {
        setUnlocalizedName("abyssal_pearl");
        setTextureName("caveabyss:abyssal_pearl");
        setMaxStackSize(1);
        setCreativeTab(CreativeTabs.tabTools);
    }

    // Per player, so switching between pearls cannot bypass the cooldown.
    static boolean activate(NBTTagCompound state, long now) {
        long elapsed = now - state.getLong(LAST_USE);
        if (state.hasKey(LAST_USE) && elapsed >= 0 && elapsed < COOLDOWN) return false;
        state.setLong(LAST_USE, now);
        return true;
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (!world.isRemote && !player.isRiding() && player.isInsideOfMaterial(Material.water)
                && activate(player.getEntityData(), world.getTotalWorldTime())) {
            player.motionY = Math.max(player.motionY, 1.55D);
            player.velocityChanged = true;
            player.fallDistance = 0;
            world.playSoundAtEntity(player, "game.neutral.swim.splash", .6F, 1.25F);
        }
        return stack;
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings({"rawtypes","unchecked"})
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
        lines.add(StatCollector.translateToLocalFormatted("item.abyssal_pearl.desc", COOLDOWN / 20));
    }
}
