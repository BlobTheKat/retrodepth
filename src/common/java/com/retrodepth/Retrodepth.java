package com.retrodepth;

import com.retrodepth.compat.Compat;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Retrodepth implements ModInitializer {
	public static final String MOD_ID = "retrodepth";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		Compat.registerBackports();
		LOGGER.info("Retrodepth initialized");
	}
}
