package kz.alish.auroraphone;

import com.mojang.brigadier.CommandDispatcher;
import kz.alish.auroraphone.server.PhoneServer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Общая часть: предмет, звуки, пакеты, запуск сервера телефонии. */
public class AuroraPhone implements ModInitializer {
	public static final String ID = "auroraphone";
	public static final Logger LOG = LoggerFactory.getLogger("Aurora Phone");
	/** Клиент подставляет сюда открытие экрана телефона. */
	public static Runnable openPhone = () -> {
	};

	public static Identifier id(String p) {
		return Identifier.fromNamespaceAndPath(ID, p);
	}

	public static final String[] SOUNDS = {"ring1", "ring2", "ring3", "ring4", "dial", "busy", "connect", "hangup", "message", "sent", "shutter", "key"};
	public static final SoundEvent RING_NEAR = SoundEvent.createFixedRangeEvent(id("ring_near"), 12f);
	public static Item phone;

	public static class PhoneItem extends Item {
		public PhoneItem(Properties p) {
			super(p);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (level.isClientSide()) openPhone.run();
			return InteractionResult.SUCCESS;
		}
	}

	@Override
	public void onInitialize() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id("phone"));
		phone = Registry.register(BuiltInRegistries.ITEM, key, new PhoneItem(new Item.Properties().setId(key).stacksTo(1)));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(e -> e.accept(phone));
		for (String s : SOUNDS) Registry.register(BuiltInRegistries.SOUND_EVENT, id(s), SoundEvent.createVariableRangeEvent(id(s)));
		Registry.register(BuiltInRegistries.SOUND_EVENT, id("ring_near"), RING_NEAR);

		PayloadTypeRegistry.playC2S().register(Pkt.TYPE, Pkt.CODEC);
		PayloadTypeRegistry.playS2C().register(Pkt.TYPE, Pkt.CODEC);
		PayloadTypeRegistry.playS2C().register(Look.TYPE, Look.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Pkt.TYPE, (p, ctx) -> {
			PhoneServer s = PhoneServer.of(ctx.server());
			if (s != null) s.handle(ctx.player(), p);
		});
		ServerLifecycleEvents.SERVER_STARTED.register(PhoneServer::start);
		ServerLifecycleEvents.SERVER_STOPPING.register(PhoneServer::stop);
		ServerTickEvents.END_SERVER_TICK.register(srv -> {
			PhoneServer s = PhoneServer.of(srv);
			if (s != null) s.tick();
		});
		ServerPlayConnectionEvents.JOIN.register((h, sender, srv) -> {
			PhoneServer s = PhoneServer.of(srv);
			if (s != null) s.joined(h.getPlayer());
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, srv) -> {
			PhoneServer s = PhoneServer.of(srv);
			if (s != null) s.left(h.getPlayer().getUUID());
		});
	}
}
