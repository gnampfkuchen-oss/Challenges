package jurek.bach.network;

import jurek.bach.Challenges;
import jurek.bach.challenge.Challenge;
import jurek.bach.challenge.ChallengeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

/** Server -> client: opens the challenge menu with all challenge metadata and on/off states. */
public record ChallengeMenuPayload(boolean open, List<Entry> challenges) implements CustomPacketPayload {
	public static final Type<ChallengeMenuPayload> TYPE = new Type<>(Challenges.id("menu"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ChallengeMenuPayload> CODEC = new StreamCodec<>() {
		@Override
		public ChallengeMenuPayload decode(RegistryFriendlyByteBuf buf) {
			boolean open = buf.readBoolean();
			int count = buf.readVarInt();
			List<Entry> entries = new ArrayList<>(count);
			for (int i = 0; i < count; i++) {
				entries.add(new Entry(buf.readUtf(), buf.readBoolean(), buf.readUtf(), buf.readUtf(), buf.readUtf()));
			}
			return new ChallengeMenuPayload(open, entries);
		}

		@Override
		public void encode(RegistryFriendlyByteBuf buf, ChallengeMenuPayload payload) {
			buf.writeBoolean(payload.open());
			buf.writeVarInt(payload.challenges.size());
			for (Entry entry : payload.challenges) {
				buf.writeUtf(entry.id());
				buf.writeBoolean(entry.enabled());
				buf.writeUtf(entry.name());
				buf.writeUtf(entry.description());
				buf.writeUtf(entry.category());
			}
		}
	};

	/** Snapshot of the server's current challenges, used on join and when opening the GUI. */
	public static ChallengeMenuPayload snapshot(boolean open) {
		List<Entry> entries = new ArrayList<>();
		for (Challenge challenge : ChallengeRegistry.all()) {
			entries.add(new Entry(
					challenge.id(),
					challenge.isEnabled(),
					challenge.displayName().getString(),
					challenge.description().getString(),
					challenge.category()));
		}
		return new ChallengeMenuPayload(open, entries);
	}

	public record Entry(String id, boolean enabled, String name, String description, String category) {
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
