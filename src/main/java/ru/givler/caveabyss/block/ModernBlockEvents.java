package ru.givler.caveabyss.block;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.UseHoeEvent;

/** Item-on-block conversions of modern versions that 1.7.10 has no hook for. */
public final class ModernBlockEvents {
    /** HoeItem: rooted dirt becomes dirt and pops one hanging roots item. */
    @SubscribeEvent
    public void onHoe(UseHoeEvent event) {
        World world = event.world;
        if (world.getBlock(event.x, event.y, event.z) != CaveBlocks.rootedDirt) return;
        if (!world.isRemote) {
            world.setBlock(event.x, event.y, event.z, Blocks.dirt, 0, 3);
            world.playSoundEffect(event.x + .5, event.y + .5, event.z + .5, "step.gravel", 1F, 1F);
            EntityItem item = new EntityItem(world, event.x + .5, event.y + 1.1, event.z + .5,
                    new ItemStack(CaveBlocks.hangingRoots));
            world.spawnEntityInWorld(item);
        }
        event.setResult(Event.Result.ALLOW);
    }

    /** PotionItem.useOn: a water bottle turns dirt (and coarse/rooted dirt) into mud. */
    @SubscribeEvent
    public void onInteract(PlayerInteractEvent event) {
        if (event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) return;
        ItemStack held = event.entityPlayer.getHeldItem();
        if (held == null || held.getItem() != Items.potionitem || held.getItemDamage() != 0) return;
        World world = event.world;
        Block block = world.getBlock(event.x, event.y, event.z);
        if (block != Blocks.dirt && block != CaveBlocks.rootedDirt) return;
        event.setCanceled(true);
        if (world.isRemote) return;
        world.setBlock(event.x, event.y, event.z, CaveBlocks.mud, 0, 3);
        world.playSoundEffect(event.x + .5, event.y + .5, event.z + .5, "game.neutral.swim.splash", 0.5F, 1F);
        if (!event.entityPlayer.capabilities.isCreativeMode) {
            held.stackSize--;
            ItemStack bottle = new ItemStack(Items.glass_bottle);
            if (held.stackSize <= 0) event.entityPlayer.setCurrentItemOrArmor(0, bottle);
            else if (!event.entityPlayer.inventory.addItemStackToInventory(bottle))
                event.entityPlayer.dropPlayerItemWithRandomChoice(bottle, false);
        }
    }
}
