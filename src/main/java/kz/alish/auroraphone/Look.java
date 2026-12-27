package kz.alish.auroraphone;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.UUID;

/** Как выглядит собеседник прямо сейчас: поворот головы, поза, вещи и место. По этому рисуется «фронтальная камера». */
public record Look(UUID who, float headYaw, float pitch, int flags, List<ItemStack> items) implements CustomPacketPayload {
	public static final int CROUCH = 1, SWING = 2, NIGHT = 4, CAVE = 8, NETHER = 16, END = 32, WATER = 64, RAIN = 128, ITEMS = 256;
	public static final Type<Look> TYPE = new Type<>(AuroraPhone.id("look"));
	public static final StreamCodec<RegistryFriendlyByteBuf, Look> CODEC = StreamCodec.of((b, p) -> {
		b.writeUUID(p.who);
		b.writeFloat(p.headYaw);
		b.writeFloat(p.pitch);
		b.writeVarInt(p.flags);
		if ((p.flags & ITEMS) != 0) ItemStack.OPTIONAL_LIST_STREAM_CODEC.encode(b, p.items);
	}, b -> {
		UUID u = b.readUUID();
		float y = b.readFloat(), x = b.readFloat();
		int f = b.readVarInt();
		return new Look(u, y, x, f, (f & ITEMS) != 0 ? ItemStack.OPTIONAL_LIST_STREAM_CODEC.decode(b) : List.of());
	});

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
