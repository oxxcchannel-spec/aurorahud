package kz.alish.aurorahud.cosmetics;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

/**
 * Вся косметика одного игрока. Свою собираем из настроек, чужую получаем по сети ({@link CosmeticSync}).
 * Отрисовка работает одинаково для всех.
 */
public final class Look {
	private static final Gson GSON = new Gson();

	public CosmeticsSettings.Cape cape = CosmeticsSettings.Cape.NONE;
	public CosmeticsSettings.Wings wings = CosmeticsSettings.Wings.NONE;
	public int wingsColor = 0xFFF2EEFF, wingsColor2 = 0xFFB388FF;
	public float wingsFlap = 1, wingsSize = 1;
	public CosmeticsSettings.Head head = CosmeticsSettings.Head.NONE;
	public int headColor = 0xFFFFD36E, headColor2 = 0xFFB388FF;
	public CosmeticsSettings.Back back = CosmeticsSettings.Back.NONE;
	public int backColor = 0xFFE79B5A, backColor2 = 0xFFFFFFFF;
	public CosmeticsSettings.Orbit orbit = CosmeticsSettings.Orbit.NONE;
	public int orbitColor = 0xFFB388FF;
	public float orbitSpeed = 1;
	public CosmeticsSettings.Trail trail = CosmeticsSettings.Trail.NONE;
	public int trailColor = 0xFFB388FF;
	public CosmeticsSettings.Pet pet = CosmeticsSettings.Pet.NONE;
	public int petBody = 0xFFB388FF, petAccent = 0xFF8EC5FF;
	public float petSize = 0.7f;
	public String petName = "";
	public float liveliness = 1;
	public boolean skinColors = true;

	public static Look of(CosmeticsSettings s) {
		Look l = new Look();
		l.cape = s.cape.e();
		l.wings = s.wings.e();
		l.wingsColor = s.wingsColor.c();
		l.wingsColor2 = s.wingsColor2.c();
		l.wingsFlap = s.wingsFlap.f();
		l.wingsSize = s.wingsSize.f();
		l.head = s.head.e();
		l.headColor = s.headColor.c();
		l.headColor2 = s.headColor2.c();
		l.back = s.back.e();
		l.backColor = s.backColor.c();
		l.backColor2 = s.backColor2.c();
		l.orbit = s.orbit.e();
		l.orbitColor = s.orbitColor.c();
		l.orbitSpeed = s.orbitSpeed.f();
		l.trail = s.trail.e();
		l.trailColor = s.trailColor.c();
		l.pet = s.pet.e();
		l.petBody = s.petBody.c();
		l.petAccent = s.petAccent.c();
		l.petSize = s.petSize.f();
		l.petName = s.petName.s();
		l.liveliness = s.liveliness.f();
		l.skinColors = s.skinColors.on();
		return l;
	}

	public boolean empty() {
		return cape == CosmeticsSettings.Cape.NONE && wings == CosmeticsSettings.Wings.NONE && head == CosmeticsSettings.Head.NONE
				&& back == CosmeticsSettings.Back.NONE && orbit == CosmeticsSettings.Orbit.NONE && trail == CosmeticsSettings.Trail.NONE
				&& pet == CosmeticsSettings.Pet.NONE;
	}

	// ------------------------------------------------------------------ сеть

	public String toJson() {
		JsonObject o = new JsonObject();
		// свой плащ из файла другим не передать — шлём «нет»
		o.addProperty("cape", cape == CosmeticsSettings.Cape.CUSTOM ? "NONE" : cape.name());
		o.addProperty("wings", wings.name());
		o.addProperty("wc", wingsColor);
		o.addProperty("wc2", wingsColor2);
		o.addProperty("wf", wingsFlap);
		o.addProperty("ws", wingsSize);
		o.addProperty("head", head.name());
		o.addProperty("hc", headColor);
		o.addProperty("hc2", headColor2);
		o.addProperty("back", back.name());
		o.addProperty("bc", backColor);
		o.addProperty("bc2", backColor2);
		o.addProperty("orbit", orbit.name());
		o.addProperty("oc", orbitColor);
		o.addProperty("os", orbitSpeed);
		o.addProperty("trail", trail.name());
		o.addProperty("tc", trailColor);
		o.addProperty("pet", pet.name());
		o.addProperty("pb", petBody);
		o.addProperty("pa", petAccent);
		o.addProperty("psz", petSize);
		o.addProperty("pn", petName.length() > 32 ? petName.substring(0, 32) : petName);
		o.addProperty("live", liveliness);
		o.addProperty("skin", skinColors);
		return GSON.toJson(o);
	}

	private static <E extends Enum<E>> E en(JsonObject o, String k, Class<E> c, E def) {
		try {
			return o.has(k) ? Enum.valueOf(c, o.get(k).getAsString()) : def;
		} catch (Exception e) {
			return def;
		}
	}

	private static int col(JsonObject o, String k, int def) {
		try {
			return o.has(k) ? o.get(k).getAsInt() | 0xFF000000 : def;
		} catch (Exception e) {
			return def;
		}
	}

	private static float fl(JsonObject o, String k, float def, float min, float max) {
		try {
			return o.has(k) ? Math.max(min, Math.min(max, o.get(k).getAsFloat())) : def;
		} catch (Exception e) {
			return def;
		}
	}

	/** Разбор чужой внешности. Всё проверяется и ограничивается — мусор из сети не ломает игру. */
	public static Look fromJson(JsonObject o) {
		Look l = new Look();
		l.cape = en(o, "cape", CosmeticsSettings.Cape.class, CosmeticsSettings.Cape.NONE);
		if (l.cape == CosmeticsSettings.Cape.CUSTOM) l.cape = CosmeticsSettings.Cape.NONE;
		l.wings = en(o, "wings", CosmeticsSettings.Wings.class, CosmeticsSettings.Wings.NONE);
		l.wingsColor = col(o, "wc", l.wingsColor);
		l.wingsColor2 = col(o, "wc2", l.wingsColor2);
		l.wingsFlap = fl(o, "wf", 1, 0, 3);
		l.wingsSize = fl(o, "ws", 1, 0.5f, 1.6f);
		l.head = en(o, "head", CosmeticsSettings.Head.class, CosmeticsSettings.Head.NONE);
		l.headColor = col(o, "hc", l.headColor);
		l.headColor2 = col(o, "hc2", l.headColor2);
		l.back = en(o, "back", CosmeticsSettings.Back.class, CosmeticsSettings.Back.NONE);
		l.backColor = col(o, "bc", l.backColor);
		l.backColor2 = col(o, "bc2", l.backColor2);
		l.orbit = en(o, "orbit", CosmeticsSettings.Orbit.class, CosmeticsSettings.Orbit.NONE);
		l.orbitColor = col(o, "oc", l.orbitColor);
		l.orbitSpeed = fl(o, "os", 1, 0.2f, 3);
		l.trail = en(o, "trail", CosmeticsSettings.Trail.class, CosmeticsSettings.Trail.NONE);
		l.trailColor = col(o, "tc", l.trailColor);
		l.pet = en(o, "pet", CosmeticsSettings.Pet.class, CosmeticsSettings.Pet.NONE);
		l.petBody = col(o, "pb", l.petBody);
		l.petAccent = col(o, "pa", l.petAccent);
		l.petSize = fl(o, "psz", 0.7f, 0.2f, 1.5f);
		try {
			String n = o.has("pn") ? o.get("pn").getAsString() : "";
			l.petName = n.replaceAll("[\\p{Cntrl}]", "");
			if (l.petName.length() > 32) l.petName = l.petName.substring(0, 32);
		} catch (Exception ignored) {
		}
		l.liveliness = fl(o, "live", 1, 0, 2);
		try {
			l.skinColors = !o.has("skin") || o.get("skin").getAsBoolean();
		} catch (Exception ignored) {
		}
		return l;
	}
}
