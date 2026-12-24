package kz.alish.aurorahud.bots;

import io.netty.channel.ChannelFutureListener;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.jetbrains.annotations.Nullable;

/** «Сетевое подключение» бота: пакеты никуда не уходят, но отдачу от ударов применяем сами. */
public final class BotConnection extends ServerGamePacketListenerImpl {
	private final AuroraBot bot;

	public BotConnection(MinecraftServer server, AuroraBot bot) {
		super(server, new Connection(PacketFlow.CLIENTBOUND), bot, CommonListenerCookie.createInitial(bot.getGameProfile(), false));
		this.bot = bot;
	}

	/** Бот «загружен» сразу — иначе игра держит его неуязвимым, как игрока на экране загрузки. */
	@Override
	public boolean hasClientLoaded() {
		return true;
	}

	/** Без этого эндер-жемчуг бота разбивался, но не переносил его. */
	@Override
	public boolean isAcceptingMessages() {
		return true;
	}

	@Override
	public void send(Packet<?> packet, @Nullable ChannelFutureListener listener) {
		// У настоящего игрока отдачу применяет клиент. Сервер в Player.attack шлёт пакет и откатывает скорость —
		// запоминаем скорость в момент отправки и вернём её боту в начале следующего тика.
		if (bot != null && packet instanceof ClientboundSetEntityMotionPacket m && m.getId() == bot.getId()) {
			bot.pendingMotion = bot.getDeltaMovement();
		}
	}
}
