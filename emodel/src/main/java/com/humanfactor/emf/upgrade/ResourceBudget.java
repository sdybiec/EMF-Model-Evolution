package com.humanfactor.emf.upgrade;

/**
 * A pre-flight size guard for a full-DOM migration. Because the engine loads the whole instance into
 * memory and holds source + target trees during a step (~2× the model's resident size, per version step),
 * a very large instance can exhaust the heap. This lets a caller set an input-size ceiling and choose what
 * happens when an instance exceeds it — <b>before</b> the load, so an oversized file is refused cleanly
 * rather than dying with an {@link OutOfMemoryError} mid-run.
 *
 * <p>It is a simple byte-size gate on the serialized input, not a precise heap predictor (the in-memory
 * footprint of a parsed model is a multiple of its serialized size that varies by model). Treat the limit
 * as an operational guard rail sized from measurement on representative instances (see
 * {@code docs/EModel-Large-Models.md}), not an exact OOM boundary.
 */
public final class ResourceBudget {

	/** What to do when an input exceeds the limit. */
	public enum Policy {
		/** No guard — any size is allowed (the default; behaviour is unchanged). */
		OFF,
		/** Log a warning and proceed. */
		WARN,
		/** Refuse the instance (the caller skips/aborts it) before loading. */
		REFUSE
	}

	private final Policy policy;
	private final long maxBytes;

	private ResourceBudget(Policy policy, long maxBytes) {
		this.policy = (policy == null) ? Policy.OFF : policy;
		this.maxBytes = maxBytes;
	}

	/** A disabled budget — every size passes. */
	public static ResourceBudget unlimited() {
		return new ResourceBudget(Policy.OFF, Long.MAX_VALUE);
	}

	/**
	 * A budget that applies {@code policy} to inputs larger than {@code maxBytes}. A non-positive
	 * {@code maxBytes} or a null/{@code OFF} policy yields an {@link #unlimited()} guard.
	 */
	public static ResourceBudget of(Policy policy, long maxBytes) {
		if (policy == null || policy == Policy.OFF || maxBytes <= 0) {
			return unlimited();
		}
		return new ResourceBudget(policy, maxBytes);
	}

	public Policy getPolicy() {
		return policy;
	}

	public long getMaxBytes() {
		return maxBytes;
	}

	/** The outcome of an {@link ResourceBudget#evaluate(long)} check. */
	public static final class Decision {
		private final boolean allowed;
		private final boolean warn;
		private final String message;

		Decision(boolean allowed, boolean warn, String message) {
			this.allowed = allowed;
			this.warn = warn;
			this.message = message;
		}

		/** True when the run may proceed (always true unless the policy is REFUSE and the limit is exceeded). */
		public boolean isAllowed() {
			return allowed;
		}

		/** True when the caller should log {@link #getMessage()} as a warning (WARN policy, over the limit). */
		public boolean isWarning() {
			return warn;
		}

		/** A human-readable explanation, or null when the input is within budget. */
		public String getMessage() {
			return message;
		}
	}

	/**
	 * Decides whether an input of {@code inputBytes} may be migrated. Within budget (or unlimited): allowed,
	 * no message. Over the limit under {@code WARN}: allowed, with a warning message. Over the limit under
	 * {@code REFUSE}: not allowed, with an explanatory message.
	 */
	public Decision evaluate(long inputBytes) {
		if (policy == Policy.OFF || inputBytes <= maxBytes) {
			return new Decision(true, false, null);
		}
		String message = "instance is " + HeapUsage.formatBytes(inputBytes) + ", over the "
				+ HeapUsage.formatBytes(maxBytes) + " limit (full-DOM migration needs several times the "
				+ "serialized size in heap; free heap ~" + HeapUsage.formatBytes(HeapUsage.availableBytes()) + ")";
		if (policy == Policy.WARN) {
			return new Decision(true, true, message);
		}
		return new Decision(false, false, message);
	}

	/** Parses a policy name (case-insensitive; null/blank → {@link Policy#OFF}). */
	public static Policy parsePolicy(String value) {
		if (value == null || value.trim().isEmpty()) {
			return Policy.OFF;
		}
		String normalized = value.trim().toUpperCase(java.util.Locale.ROOT);
		for (Policy p : Policy.values()) {
			if (p.name().equals(normalized)) {
				return p;
			}
		}
		throw new IllegalArgumentException("unknown oversize policy '" + value + "'; expected off, warn, or refuse");
	}
}
