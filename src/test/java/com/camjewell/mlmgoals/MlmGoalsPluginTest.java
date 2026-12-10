package com.camjewell.mlmgoals;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class MlmGoalsPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(MlmGoalsPlugin.class);
		RuneLite.main(args);
	}
}
