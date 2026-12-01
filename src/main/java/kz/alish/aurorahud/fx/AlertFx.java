package kz.alish.aurorahud.fx;

import kz.alish.aurorahud.hud.HudManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class AlertFx {
	public static AlertSettings settings;
	private static boolean hpArmed = true, foodArmed = true, airArmed = true;
	private static int lastTotems = -1;
	private static final java.util.Set<Integer> durWarned = new java.util.HashSet<>();

	private AlertFx() {
	}

	private static void play(Minecraft mc, float pitch) {
		SoundEvent ev = switch (settings.sound.e()) {
			case PLING -> SoundEvents.NOTE_BLOCK_PLING.value();
			case BELL -> SoundEvents.NOTE_BLOCK_BELL.value();
			case CHIME -> SoundEvents.NOTE_BLOCK_CHIME.value();
			case BASS -> SoundEvents.NOTE_BLOCK_BASS.value();
			case XP -> SoundEvents.EXPERIENCE_ORB_PICKUP;
		};
		mc.getSoundManager().play(SimpleSoundInstance.forUI(ev, pitch, settings.volume.f()));
	}

	public static void tick(Minecraft mc) {
		if (settings == null || !settings.enabled.on() || !HudManager.get().masterOn()) return;
		LocalPlayer p = mc.player;
		if (p == null || mc.gameMode == null || !mc.gameMode.canHurtPlayer() || p.isDeadOrDying()) return;

		if (settings.lowHp.on()) {
			boolean low = p.getHealth() <= settings.lowHpBelow.i();
			if (low && hpArmed) {
				play(mc, 0.6f);
				hpArmed = false;
			} else if (p.getHealth() > settings.lowHpBelow.i() + 2) hpArmed = true;
		}
		if (settings.lowFood.on()) {
			int f = p.getFoodData().getFoodLevel();
			if (f <= settings.lowFoodBelow.i() && foodArmed) {
				play(mc, 0.9f);
				foodArmed = false;
			} else if (f > settings.lowFoodBelow.i() + 2) foodArmed = true;
		}
		if (settings.lowAir.on()) {
			boolean low = p.getAirSupply() < p.getMaxAirSupply() / 4;
			if (low && airArmed) {
				play(mc, 1.6f);
				airArmed = false;
			} else if (p.getAirSupply() >= p.getMaxAirSupply() / 2) airArmed = true;
		}
		if (settings.lowDur.on()) {
			ItemStack[] check = {p.getMainHandItem(), p.getOffhandItem(), p.getItemBySlot(EquipmentSlot.HEAD),
					p.getItemBySlot(EquipmentSlot.CHEST), p.getItemBySlot(EquipmentSlot.LEGS), p.getItemBySlot(EquipmentSlot.FEET)};
			for (ItemStack st : check) {
				if (st.isEmpty() || !st.isDamageableItem()) continue;
				int max = Math.max(1, st.getMaxDamage());
				float left = (max - st.getDamageValue()) * 100f / max;
				int key = System.identityHashCode(st);
				if (left < settings.lowDurBelow.i()) {
					if (durWarned.add(key)) play(mc, 1.2f);
				} else durWarned.remove(key);
			}
		}
		if (settings.totemPop.on()) {
			int t = 0;
			var inv = p.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(Items.TOTEM_OF_UNDYING)) t += inv.getItem(i).getCount();
			if (lastTotems >= 0 && t < lastTotems && p.getHealth() <= 2f) play(mc, 2f);
			lastTotems = t;
		}
	}
}
