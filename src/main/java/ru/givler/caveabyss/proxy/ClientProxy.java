package ru.givler.caveabyss.proxy;

import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import ru.givler.caveabyss.integration.thaumcraft.ThaumcraftIntegration;
import ru.givler.caveabyss.integration.thaumcraft.ThaumcraftOreRenderer;
import ru.givler.caveabyss.client.AmethystBudRenderer;
import ru.givler.caveabyss.client.AquaticPlantRenderer;
import ru.givler.caveabyss.client.MagmaBubbleEffects;
import cpw.mods.fml.common.FMLCommonHandler;

public class ClientProxy extends CommonProxy {

	@Override
	public void preInit(FMLPreInitializationEvent event) {
		super.preInit(event);
	}
	
	@Override
	public void init(FMLInitializationEvent event) {
		super.init(event);
		cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
				ru.givler.caveabyss.entity.EntityFallingDripstone.class,
				new ru.givler.caveabyss.client.FallingDripstoneRenderer());
		cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
				ru.givler.caveabyss.entity.EntityFallingIcicle.class,
				new ru.givler.caveabyss.client.FallingDripstoneRenderer());
		AmethystBudRenderer.register();
		ru.givler.caveabyss.client.TreasureMapRenderer.register();
		ru.givler.caveabyss.client.PointedDripstoneRenderer.register();
		AquaticPlantRenderer.register();
		ru.givler.caveabyss.client.ModernPlantRenderer.register();
		FMLCommonHandler.instance().bus().register(new MagmaBubbleEffects());
		ru.givler.caveabyss.client.ClientNegativeChunkSync chunkSync = new ru.givler.caveabyss.client.ClientNegativeChunkSync();
		FMLCommonHandler.instance().bus().register(chunkSync);
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(chunkSync);
		if (ThaumcraftIntegration.isEnabled()) ThaumcraftOreRenderer.register();
	}
	
	@Override
	public void postInit(FMLPostInitializationEvent event) {
		super.postInit(event);
	}

}
