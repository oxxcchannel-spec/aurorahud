package kz.alish.aurorahud.bots;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Бой по раундам: отсчёт, полоса здоровья бота, счёт серии, разбор после раунда. Смерти нет — просто новый раунд. */
final class Duel {
	/** Площадка: где стоит игрок, где бот и какая функция датапака её чинит. */
	record Arena(String id, Vec3 player, float playerYaw, Vec3 bot, float botYaw) {
	}

	static Arena arenaFor(String kit) {
		return switch (kit) {
			case "uhc" -> new Arena("uhc", new Vec3(0.5, 101, 106.5), 0, new Vec3(0.5, 101, 141.5), 180);
			case "mace" -> new Arena("mace", new Vec3(60.5, 101, 71.5), 180, new Vec3(60.5, 101, 59.5), 0);
			case "crystal", "cart" -> new Arena("crystal", new Vec3(-59.5, 101, 9.5), 180, new Vec3(-59.5, 101, -8.5), 0);
			case "bow" -> new Arena("bow", new Vec3(0.5, 101, -50.5), 180, new Vec3(0.5, 101, -84.5), 0);
			case "spear", "spearmace" -> new Arena("joust", new Vec3(-59.5, 101, 74.5), 180, new Vec3(-59.5, 101, 46.5), 0);
			default -> new Arena("arena", new Vec3(0.5, 101, 48.5), 0, new Vec3(0.5, 101, 72.5), 180);
		};
	}

	private enum State {COUNTDOWN, FIGHT, PAUSE, OVER}

	static final int BOXING = 100;

	final ServerPlayer p;
	final String kit, diff, style;
	final int count, rounds;
	private final Arena arena;
	private final List<AuroraBot> bots = new ArrayList<>();
	private final ServerBossEvent bar = new ServerBossEvent(Component.literal("⚔"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
	FightStats mine = new FightStats();
	private State state = State.OVER;
	private int timer, wins, losses, fight;
	private double level;
	/** Из творческого вернём обратно после боя. */
	private final boolean creative;

	Duel(ServerPlayer p, String kit, String diff, String style, int count, int rounds) {
		this.p = p;
		this.kit = kit;
		this.diff = diff;
		this.style = style;
		this.count = count;
		this.rounds = rounds;
		this.arena = arenaFor(kit);
		creative = p.isCreative();
	}

	private boolean drill() {
		return style.equals("shield") || style.equals("dodge");
	}

	/** В творческом бот игрока не видит и ранить не может — бой был бы ненастоящим. */
	private void survival() {
		if (p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL) return;
		boolean was = p.isCreative();
		p.setGameMode(GameType.SURVIVAL);
		if (was) p.sendSystemMessage(Component.literal("Бой идёт в выживании: в творческом бот тебя не видит. После боя верну как было.").withStyle(ChatFormatting.GRAY));
	}

	void round() {
		survival();
		clearBots();
		ServerLevel lv = p.level();
		BotManager.function(p, "duel/prepare_" + arena.id);
		p.teleportTo(lv, arena.player.x, arena.player.y, arena.player.z, Set.of(), arena.playerYaw, 0f, true);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		p.clearFire();
		BotManager.function(p, "kit/" + kit);
		p.setHealth(p.getMaxHealth());
		p.getInventory().setSelectedSlot(0);
		level = diff.equals("smart") ? DuelBook.level(p, kit) : Skill.parse(diff).level;
		for (int i = 0; i < count; i++) {
			double off = (i - (count - 1) / 2.0) * 3;
			AuroraBot bot = BotManager.spawn(lv, arena.bot.add(off, 0, 0), arena.botYaw, kit, new Skill(level), style, List.of("pvp_duel"));
			bot.duel = true;
			bot.brain.frozen = true;
			bots.add(bot);
		}
		mine = new FightStats();
		state = State.COUNTDOWN;
		timer = 70;
		fight = 0;
		bar.addPlayer(p);
		BotManager.function(p, "duel/hide");
		bar();
	}

	private String title() {
		return KitNames.of(kit) + " · " + (diff.equals("smart") ? "Умный бот" : new Skill(level).label());
	}

	private void bar() {
		float hp = 0, max = 0;
		StringBuilder who = new StringBuilder();
		for (AuroraBot b : bots) {
			hp += Math.max(0, b.isAlive() ? b.getHealth() : 0);
			max += b.getMaxHealth();
			if (who.length() > 0) who.append(", ");
			who.append(b.getGameProfile().name());
		}
		String s = title() + (drill() ? "" : "   " + wins + " : " + losses) + "   ";
		if (kit.equals("boxing")) s += "удары " + mine.hits + " : " + enemyHits();
		else s += who + " " + (int) Math.ceil(hp) + "❤";
		bar.setName(Component.literal(s));
		bar.setProgress(kit.equals("boxing") ? Math.min(1f, mine.hits / (float) BOXING) : max <= 0 ? 0 : Math.min(1f, hp / max));
	}

	private int enemyHits() {
		int n = 0;
		for (AuroraBot b : bots) n += b.stats.hits;
		return n;
	}

	/** false — бой закончен и больше не нужен. */
	boolean tick() {
		if (p.isRemoved() || p.hasDisconnected() || p.isSpectator()) return false;
		if (p.position().distanceToSqr(arena.player) > 75 * 75) return false;
		switch (state) {
			case COUNTDOWN -> {
				if (p.position().subtract(arena.player).horizontalDistance() > 1.2)
					p.teleportTo(p.level(), arena.player.x, arena.player.y, arena.player.z, Set.of(), p.getYRot(), p.getXRot(), true);
				if (timer == 60 || timer == 40 || timer == 20) {
					show(Component.literal(String.valueOf(timer / 20)).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD),
							timer == 60 ? Component.literal(title()).withStyle(ChatFormatting.GRAY) : Component.empty(), 0, 22, 0);
					sound(SoundEvents.NOTE_BLOCK_HAT.value(), 1f, 1.2f);
				}
				if (--timer <= 0) {
					show(Component.literal("Бой!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), Component.empty(), 0, 14, 6);
					sound(SoundEvents.NOTE_BLOCK_PLING.value(), 1f, 1.8f);
					for (AuroraBot b : bots) b.brain.frozen = false;
					if (kit.equals("boxing")) {
						box(p);
						bots.forEach(Duel::box);
					}
					state = State.FIGHT;
				}
			}
			case FIGHT -> {
				fight++;
				if (!p.isSpectator()) survival();
				mine.track(p.getHealth() + p.getAbsorptionAmount());
				if (fight % 4 == 0) bar();
				boolean alive = false;
				for (AuroraBot b : bots) {
					if (b.isAlive()) alive = true;
					if (b.isAlive() && b.getY() < 80) b.teleportTo(arena.bot.x, arena.bot.y, arena.bot.z);
				}
				if (kit.equals("boxing") && !drill()) {
					if (mine.hits >= BOXING) finish(true);
					else if (enemyHits() >= BOXING) finish(false);
				} else if (!alive) finish(true);
				else if (fight > 20 * 60 * 6 && !drill()) {
					p.sendSystemMessage(Component.literal("Время вышло — ничья").withStyle(ChatFormatting.GRAY));
					next();
				}
			}
			case PAUSE -> {
				if (--timer <= 0) round();
			}
			case OVER -> {
				if (--timer <= 0) return false;
			}
		}
		return true;
	}

	private static void box(ServerPlayer e) {
		e.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, -1, 4, true, false, false));
	}

	/** Игрока добили: вместо смерти раунд проигран. */
	boolean lose() {
		if (state == State.FIGHT) finish(false);
		p.setHealth(p.getMaxHealth());
		return true;
	}

	boolean fighting() {
		return state == State.FIGHT;
	}

	boolean holdsTotem() {
		for (InteractionHand h : InteractionHand.values()) if (p.getItemInHand(h).has(DataComponents.DEATH_PROTECTION)) return true;
		return false;
	}

	private void finish(boolean win) {
		if (win) wins++;
		else losses++;
		float left = 0;
		for (AuroraBot b : bots) if (b.isAlive()) left += b.getHealth();
		DuelBook.record(p, kit, win, diff.equals("smart"), win ? p.getHealth() : left);
		show(Component.literal(win ? "Победа!" : "Поражение").withStyle(win ? ChatFormatting.GOLD : ChatFormatting.RED, ChatFormatting.BOLD),
				Component.literal(wins + " : " + losses + (win ? "" : "   у бота осталось " + (int) Math.ceil(left) + "❤")).withStyle(ChatFormatting.GRAY), 2, 50, 12);
		sound(win ? SoundEvents.PLAYER_LEVELUP : SoundEvents.BEACON_DEACTIVATE, 0.9f, win ? 1.3f : 0.9f);
		summary();
		if (!bots.isEmpty() && p.getRandom().nextInt(3) > 0)
			p.sendSystemMessage(Component.literal("<" + bots.getFirst().getGameProfile().name() + "> " + word(win)));
		for (AuroraBot b : bots) b.brain.frozen = true;
		next();
	}

	private String word(boolean win) {
		String[] a = win ? new String[]{"gg", "хорош", "ладно, ещё раз", "нормально играешь", "gg wp"} : new String[]{"gg", "ещё?", "почти", "давай реванш", "ez... шучу, gg"};
		return a[p.getRandom().nextInt(a.length)];
	}

	private void next() {
		p.setHealth(p.getMaxHealth());
		p.clearFire();
		if (wins >= rounds || losses >= rounds) {
			boolean won = wins > losses;
			if (rounds > 1) p.sendSystemMessage(Component.literal("Серия " + (won ? "за тобой" : "за ботом") + ": " + wins + " : " + losses)
					.withStyle(won ? ChatFormatting.GOLD : ChatFormatting.RED, ChatFormatting.BOLD));
			p.sendSystemMessage(Component.empty().append(button("↻ Реванш", "/aurorabot rematch", ChatFormatting.GREEN, "Тот же набор и сложность"))
					.append("  ").append(button("▲ Сложнее", "/aurorabot harder", ChatFormatting.RED, "На ступень выше"))
					.append("  ").append(button("▼ Легче", "/aurorabot easier", ChatFormatting.YELLOW, "На ступень ниже"))
					.append("  ").append(button("☰ Меню", "/trigger pvp set 1", ChatFormatting.LIGHT_PURPLE, "Все наборы и режимы"))
					.append("  ").append(button("⌂ Лобби", "/aurorabot leave", ChatFormatting.GRAY, "Вернуться")));
			state = State.OVER;
			timer = 60;
		} else {
			state = State.PAUSE;
			timer = 70;
		}
	}

	static MutableComponent button(String text, String cmd, ChatFormatting color, String tip) {
		return Component.literal("[" + text + "]").withStyle(Style.EMPTY.withColor(color)
				.withClickEvent(new ClickEvent.RunCommand(cmd)).withHoverEvent(new HoverEvent.ShowText(Component.literal(tip))));
	}

	private void summary() {
		FightStats e = new FightStats();
		for (AuroraBot b : bots) {
			e.hits += b.stats.hits;
			e.crits += b.stats.crits;
			e.taken += b.stats.taken;
			e.pops += b.stats.pops;
			e.bestCombo = Math.max(e.bestCombo, b.stats.bestCombo);
			e.worst = Math.max(e.worst, b.stats.worst);
			b.stats.acts.forEach((k, v) -> e.acts.merge(k, v, Integer::sum));
		}
		int s = fight / 20;
		p.sendSystemMessage(Component.literal("── Разбор раунда · " + s / 60 + ":" + String.format("%02d", s % 60) + " ──").withStyle(ChatFormatting.LIGHT_PURPLE));
		line("Удары", mine.hits, e.hits);
		line("Урон", Math.round(e.taken), Math.round(mine.taken));
		line("Лучшее комбо", mine.bestCombo, e.bestCombo);
		line("Самый сильный удар", Math.round(e.worst), Math.round(mine.worst));
		if (mine.pops + e.pops > 0) line("Потрачено тотемов", mine.pops, e.pops);
		StringBuilder a = new StringBuilder();
		e.acts.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(5)
				.forEach(x -> a.append(a.isEmpty() ? "" : ", ").append(x.getKey()).append(" ×").append(x.getValue()));
		if (!a.isEmpty()) p.sendSystemMessage(Component.literal("Приёмы бота: " + a).withStyle(ChatFormatting.DARK_GRAY));
	}

	private void line(String name, int me, int bot) {
		p.sendSystemMessage(Component.literal(name + ": ").withStyle(ChatFormatting.GRAY)
				.append(Component.literal("ты " + me).withStyle(me >= bot ? ChatFormatting.GREEN : ChatFormatting.WHITE))
				.append(Component.literal(" · бот " + bot).withStyle(bot > me ? ChatFormatting.RED : ChatFormatting.WHITE)));
	}

	private void show(Component title, Component sub, int in, int stay, int out) {
		p.connection.send(new ClientboundSetTitlesAnimationPacket(in, stay, out));
		p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
		p.connection.send(new ClientboundSetTitleTextPacket(title));
	}

	private void sound(SoundEvent s, float v, float pitch) {
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.MASTER, v, pitch);
	}

	private void clearBots() {
		for (AuroraBot b : bots) BotManager.remove(b);
		bots.clear();
	}

	void end() {
		clearBots();
		bar.removeAllPlayers();
		if (!p.isRemoved()) BotManager.function(p, "duel/show");
		p.removeEffect(MobEffects.RESISTANCE);
		if (creative && !p.isRemoved() && !p.hasDisconnected()) p.setGameMode(GameType.CREATIVE);
	}
}
