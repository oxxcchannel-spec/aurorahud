package kz.alish.aurorahud.test;

import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.aurorahud.combat.CombatFx;
import kz.alish.aurorahud.cosmetics.CosmeticsFx;
import kz.alish.aurorahud.cosmetics.CosmeticsSettings;
import kz.alish.aurorahud.fx.ZoomFx;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;

/** То, что в новой игре рисуется по-новому. */
public class PortShots implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext c) {
		if (System.getenv("AURORA_CLEAN") != null) return;
		c.getInput().resizeWindow(1366, 768);
		c.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.resizeGui();
			mc.gui.setScreen(new TitleScreen());
		});
		c.waitTicks(30);
		c.takeScreenshot("v01_title");
		c.runOnClient(mc -> mc.gui.setScreen(new OptionsScreen(mc.gui.screen(), mc.options)));
		c.waitTicks(10);
		c.takeScreenshot("v02_options");
		c.runOnClient(mc -> mc.gui.setScreen(new TitleScreen()));
		c.waitTicks(5);
		try (TestSingleplayerContext w = c.worldBuilder().setUseConsistentSettings(true).adjustSettings(s -> {
			s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
			s.setAllowCommands(true);
		}).create()) {
			var s = w.getServer();
			for (String t : new String[]{"time set 6000", "give @p diamond_sword", "fill 3 -60 -4 6 -58 -4 oak_planks", "setblock 0 -60 3 chest", "setblock 2 -60 3 furnace", "setblock 4 -60 3 enchanting_table",
					"summon zombie -2 -60 5 {NoAI:1b,PersistenceRequired:1b}", "summon cow 3 -60 6 {NoAI:1b}", "summon item 1 -60 2.5 {Item:{id:\"minecraft:diamond\",count:3}}",
					"item replace block 0 -60 3 container.0 with diamond_sword", "item replace block 0 -60 3 container.4 with golden_apple 5", "item replace block 0 -60 3 container.12 with netherite_ingot 2", "tp @p 0 -60 0 0 10"}) s.runCommand(t);
			c.waitTicks(60);
			c.runOnClient(mc -> {
				CombatFx.settings.hitboxes.set(true);
				CombatFx.settings.hbPassive.set(true);
				CombatFx.settings.hbItems.set(true);
			});
			c.waitTicks(10);
			c.takeScreenshot("v03_hitboxes");
			c.getInput().holdKey(InputConstants.KEY_C);
			c.waitTicks(20);
			c.takeScreenshot("v04_zoom");
			System.out.println("MENUTEST зум " + c.computeOnClient(mc -> ZoomFx.currentDivisor()));
			c.getInput().releaseKey(InputConstants.KEY_C);
			c.waitTicks(20);
			c.getInput().holdKey(InputConstants.KEY_LALT);
			c.waitTicks(3);
			c.runOnClient(mc -> mc.player.turn(700, -60));
			c.waitTicks(5);
			c.takeScreenshot("v05_freelook");
			c.getInput().releaseKey(InputConstants.KEY_LALT);
			c.waitTicks(5);
			for (int v = 0; v < 3; v++) {
				int k = v;
				c.runOnClient(mc -> {
					var q = CosmeticsFx.settings;
					q.wings.set(new CosmeticsSettings.Wings[]{CosmeticsSettings.Wings.ANGEL, CosmeticsSettings.Wings.DRAGON, CosmeticsSettings.Wings.NONE}[k]);
					q.head.set(new CosmeticsSettings.Head[]{CosmeticsSettings.Head.HALO, CosmeticsSettings.Head.CROWN, CosmeticsSettings.Head.CAT_EARS}[k]);
					q.back.set(new CosmeticsSettings.Back[]{CosmeticsSettings.Back.NONE, CosmeticsSettings.Back.NONE, CosmeticsSettings.Back.CAT_TAIL}[k]);
					q.orbit.set(new CosmeticsSettings.Orbit[]{CosmeticsSettings.Orbit.CRYSTALS, CosmeticsSettings.Orbit.RING, CosmeticsSettings.Orbit.CUBES}[k]);
					q.pet.set(new CosmeticsSettings.Pet[]{CosmeticsSettings.Pet.SPIRIT, CosmeticsSettings.Pet.CAT, CosmeticsSettings.Pet.GHOST}[k]);
					mc.options.setCameraType(k == 1 ? CameraType.THIRD_PERSON_FRONT : CameraType.THIRD_PERSON_BACK);
				});
				c.waitTicks(30);
				c.takeScreenshot("v06_cosmetics" + v);
			}
			c.runOnClient(mc -> {
				CombatFx.settings.hitboxes.set(false);
				mc.options.setCameraType(CameraType.FIRST_PERSON);
			});
			s.runCommand("gamemode survival @p");
			s.runCommand("effect give @p resistance 200 5");
			s.runCommand("setblock 0 -60 0 fire");
			c.waitTicks(25);
			c.takeScreenshot("v07_fire");
			s.runCommand("setblock 0 -60 0 air");
			s.runCommand("effect give @p fire_resistance 200 0");
			s.runCommand("tp @p 0 -60 0 0 30");
			s.runCommand("item replace entity @p weapon.mainhand with bow");
			s.runCommand("give @p arrow 10");
			c.waitTicks(10);
			c.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			c.waitTicks(25);
			c.runOnClient(mc -> mc.player.setXRot(-10));
			c.waitTicks(5);
			c.takeScreenshot("v08_bow");
			c.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			c.waitTicks(20);
			int[][] at = {{0, 3}, {2, 3}, {4, 3}};
			for (int i = 0; i < 3; i++) {
				int[] p = at[i];
				s.runCommand("tp @p " + (p[0] + 0.5) + " -60 1.2");
				c.waitTicks(5);
				c.runOnClient(mc -> mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, new net.minecraft.world.phys.Vec3(p[0] + 0.5, -59.5, p[1] + 0.4)));
				c.waitTicks(3);
				c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
				c.waitTicks(15);
				if (i == 0) c.runOnClient(mc -> {
					int[] b = kz.alish.aurorahud.compat.Access.screenBox((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) mc.gui.screen());
					double k = mc.getWindow().getGuiScale();
					POS[0] = (b[0] + 16) * k;
					POS[1] = (b[1] + 26) * k;
				});
				if (i == 0) c.getInput().setCursorPos(POS[0], POS[1]);
				c.waitTicks(5);
				c.takeScreenshot("v09_box" + i);
				c.runOnClient(mc -> mc.player.closeContainer());
				c.waitTicks(5);
			}
			c.getInput().pressKey(InputConstants.KEY_Y);
			c.waitTicks(15);
			c.takeScreenshot("v10_map");
			c.runOnClient(mc -> mc.gui.setScreen(null));
			c.getInput().pressKey(InputConstants.KEY_ESCAPE);
			c.waitTicks(10);
			c.takeScreenshot("v11_pause");
			c.runOnClient(mc -> mc.gui.setScreen(null));
			c.waitTicks(5);
		}
	}

	private static final double[] POS = new double[2];
}
