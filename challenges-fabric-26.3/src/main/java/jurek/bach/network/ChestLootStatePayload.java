package jurek.bach.network;

import jurek.bach.Challenges;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

/** Server -> client: target loot table, its items, and overall chest-loot progress for the overlay. */
public record ChestLootStatePayload(
		boolean active,
		String targetTable,
		List<String> requiredItems,
		List<String> collectedItems,
		int totalCollected,
		int totalItems,
		int completedCount,
		int totalTables
) implements CustomPacketPayload {
	public static final Type<ChestLootStatePayload> TYPE = new Type<>(Challenges.id("chest_loot_state"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ChestLootStatePayload> CODEC = new StreamCodec<>() {
		@Override
		public ChestLootStatePayload decode(RegistryFriendlyByteBuf buf) {
			boolean active = buf.readBoolean();
			String table = buf.readUtf();
			List<String> required = readList(buf);
			List<String> collected = readList(buf);
			int totalCollected = buf.readVarInt();
			int totalItems = buf.readVarInt();
			int completed = buf.readVarInt();
			int totalTables = buf.readVarInt();
			return new ChestLootStatePayload(active, table, required, collected,
					totalCollected, totalItems, completed, totalTables);
		}

		@Override
		public void encode(RegistryFriendlyByteBuf buf, ChestLootStatePayload payload) {
			buf.writeBoolean(payload.active());
			buf.writeUtf(payload.targetTable() == null ? "" : payload.targetTable());
			writeList(buf, payload.requiredItems());
			writeList(buf, payload.collectedItems());
			buf.writeVarInt(payload.totalCollected());
			buf.writeVarInt(payload.totalItems());
			buf.writeVarInt(payload.completedCount());
			buf.writeVarInt(payload.totalTables());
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
