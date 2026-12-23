package jurek.bach.network;

import jurek.bach.Challenges;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

/** Server -> client: current target mob and collected/missing drops for the overlay. */
public record MobDropsStatePayload(
		boolean active,
		String targetMob,
		List<String> requiredDrops,
		List<String> collectedDrops,
		int completedCount,
		int totalMobs
) implements CustomPacketPayload {
	public static final Type<MobDropsStatePayload> TYPE = new Type<>(Challenges.id("mob_drops_state"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MobDropsStatePayload> CODEC = new StreamCodec<>() {
		@Override
		public MobDropsStatePayload decode(RegistryFriendlyByteBuf buf) {
			boolean active = buf.readBoolean();
			String mob = buf.readUtf();
			List<String> required = readList(buf);
			List<String> collected = readList(buf);
			int completed = buf.readVarInt();
			int total = buf.readVarInt();
			return new MobDropsStatePayload(active, mob, required, collected, completed, total);
		}

		@Override
		public void encode(RegistryFriendlyByteBuf buf, MobDropsStatePayload payload) {
			buf.writeBoolean(payload.active());
			buf.writeUtf(payload.targetMob() == null ? "" : payload.targetMob());
			writeList(buf, payload.requiredDrops());
			writeList(buf, payload.collectedDrops());
			buf.writeVarInt(payload.completedCount());
			buf.writeVarInt(payload.totalMobs());
		}

		private static List<String> readList(RegistryFriendlyByteBuf buf) {
			int count = buf.readVarInt();
			List<String> list = new ArrayList<>(count);
			for (int i = 0; i < count; i++) {
				list.add(buf.readUtf());
			}
			return list;
		}

		private static void writeList(RegistryFriendlyByteBuf buf, List<String> list) {
			buf.writeVarInt(list.size());
			for (String value : list) {
				buf.writeUtf(value);
			}
		}
	};

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
