package kz.alish.aurorahud.bots;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Кто с кем сейчас дерётся, и счётчики урона. */
final class DuelManager {
	private static final Map<UUID, Duel> DUELS = new HashMap<>();
	private static final Map<UUID, String[]> LAST = new HashMap<>();
	private static final String[] STEPS = {"easy", "normal", "hard", "master"};

	private DuelManager() {
	}

	static void init() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, src, base, taken, blocked) -> {
			if (!(e instanceof ServerPlayer victim)) return;
			FightStats v = stats(victim);
			ServerPlayer by = src.getEntity() instanceof ServerPlayer sp && sp != victim ? sp : null;
			FightStats a = by == null ? null : stats(by);
			if (blocked && taken <= 0) {
				if (v != null) v.blocked++;
				return;
			}
			if (v != null && by != null) v.gotHit();
			if (a != null) a.hit();
			if (by instanceof AuroraBot b && b.isUsingItem() && Gear.SPEAR.test(b.getUseItem())) b.stats.act("попал с разгона");
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register((e, src, amount) -> {
			if (!(e instanceof ServerPlayer p)) return true;
			// добивающий удар в AFTER_DAMAGE не приходит — считаем его здесь
			if (!holdsTotem(p) && src.getEntity() instanceof ServerPlayer by && by != p) {
				FightStats a = stats(by);
				if (a != null) a.hit();
			}
			if (p instanceof AuroraBot) return true;
			Duel d = DUELS.get(p.getUUID());
			if (d == null) return true;
			if (d.fighting() && holdsTotem(p)) {
				d.mine.pops++;
				return true;
			}
			d.lose();
			return false;
		});
	}

	private static boolean holdsTotem(ServerPlayer p) {
		for (var h : net.minecraft.world.InteractionHand.values()) if (p.getItemInHand(h).has(net.minecraft.core.component.DataComponents.DEATH_PROTECTION)) return true;
		return false;
	}

	private static FightStats stats(ServerPlayer p) {
		if (p instanceof AuroraBot b) return b.stats;
		Duel d = DUELS.get(p.getUUID());
		return d == null ? null : d.mine;
	}

	static void start(ServerPlayer p, String kit, String diff, String style, int count, int rounds) {
		stop(p);
		BotManager.clear();
		BotManager.function(p, "duel/clear");
		LAST.put(p.getUUID(), new String[]{kit, diff, style, String.valueOf(count), String.valueOf(rounds)});
		Duel d = new Duel(p, kit, diff, style, count, rounds);
		DUELS.put(p.getUUID(), d);
		d.round();
	}

	static boolean rematch(ServerPlayer p, int step) {
		String[] l = LAST.get(p.getUUID());
		if (l == null) return false;
		String diff = l[1];
		if (step != 0) {
			int i = 1;
			for (int k = 0; k < STEPS.length; k++) if (STEPS[k].equals(diff)) i = k;
			diff = STEPS[Math.max(0, Math.min(3, i + step))];
		}
		start(p, l[0], diff, l[2], Integer.parseInt(l[3]), Integer.parseInt(l[4]));
		return true;
	}

	static void stop(ServerPlayer p) {
		Duel d = DUELS.remove(p.getUUID());
		if (d != null) d.end();
	}

	static void stopAll() {
		for (Duel d : new ArrayList<>(DUELS.values())) d.end();
		DUELS.clear();
	}

	static void tick() {
		for (Duel d : new ArrayList<>(DUELS.values())) {
			if (!d.tick() && DUELS.get(d.p.getUUID()) == d) {
				DUELS.remove(d.p.getUUID());
				d.end();
			}
		}
	}

	static void scoreboard(ServerPlayer p) {
		p.sendSystemMessage(Component.literal("── Твои бои ──").withStyle(ChatFormatting.LIGHT_PURPLE));
		for (String k : new String[]{"sword", "axe", "smp", "nethpot", "diapot", "uhc", "mace", "crystal", "cart", "bow", "spear", "spearmace", "boxing"}) {
			int[] s = DuelBook.score(p, k);
			if (s[0] + s[1] == 0) continue;
			p.sendSystemMessage(Component.literal(KitNames.of(k) + ": ").withStyle(ChatFormatting.GRAY)
					.append(Component.literal(s[0] + " побед").withStyle(ChatFormatting.GREEN)).append(Component.literal(" · " + s[1] + " поражений").withStyle(ChatFormatting.RED))
					.append(Component.literal("   умный бот: " + String.format("%.1f", DuelBook.level(p, k)) + " из 3").withStyle(ChatFormatting.DARK_GRAY)));
		}
	}
}
