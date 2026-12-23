package jurek.bach.network;

import jurek.bach.Challenges;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client -> server toggle request, also used server -> client to confirm the new state. */
public record ChallengeTogglePayload(String challengeId, boolean enabled) implements CustomPacketPayload {
	public static final Type<ChallengeTogglePayload> TYPE = new Type<>(Challenges.id("toggle"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ChallengeTogglePayload> CODEC = new StreamCodec<>() {
		@Override
		public ChallengeTogglePayload decode(RegistryFriendlyByteBuf buf) {
			return new ChallengeTogglePayload(buf.readUtf(), buf.readBoolean());
		}

		@Override
		public void encode(RegistryFriendlyByteBuf buf, ChallengeTogglePayload payload) {
			buf.writeUtf(payload.challengeId());
			buf.writeBoolean(payload.enabled());
		}
	};

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
