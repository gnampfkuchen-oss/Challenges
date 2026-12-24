package jurek.bach.challenge;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Captures the loot table id of the container currently being unpacked. Vanilla clears the
 * container's loot table field before filling it, so the id must be recorded at the start of
 * {@code unpackLootTable} / {@code unpackChestVehicleLootTable}.
 */
public final class ChestLootContext {
	private static final ThreadLocal<Deque<String>> TABLE_IDS = ThreadLocal.withInitial(ArrayDeque::new);

	private ChestLootContext() {
	}

	public static void push(String tableId) {
		if (tableId != null) {
			TABLE_IDS.get().push(tableId);
		} else {
			TABLE_IDS.get().push("");
		}
	}

	public static void pop() {
		Deque<String> stack = TABLE_IDS.get();
		if (!stack.isEmpty()) {
			stack.pop();
		}
		if (stack.isEmpty()) {
			TABLE_IDS.remove();
		}
	}

	/** Loot table id of the innermost container currently being unpacked, or null. */
	public static String currentTableId() {
		Deque<String> stack = TABLE_IDS.get();
		if (stack.isEmpty()) {
			return null;
		}
		String id = stack.peek();
		return id.isEmpty() ? null : id;
	}
}
