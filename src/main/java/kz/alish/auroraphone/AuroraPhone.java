package kz.alish.auroraphone;

import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AuroraPhone {
	public static final String ID = "auroraphone";
	public static final Logger LOG = LoggerFactory.getLogger("Aurora Phone");

	private AuroraPhone() {
	}

	public static Identifier id(String p) {
		return Identifier.fromNamespaceAndPath(ID, p);
	}
}
