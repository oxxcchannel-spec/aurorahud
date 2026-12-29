package kz.alish.craftofon;

import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Craftofon {
	public static final String ID = "craftofon";
	public static final Logger LOG = LoggerFactory.getLogger("Крафтофон");

	private Craftofon() {
	}

	public static Identifier id(String p) {
		return Identifier.fromNamespaceAndPath(ID, p);
	}
}
