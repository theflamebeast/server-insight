package dev.flamebeast.serverinsight.state;

/**
 * Whether the server checked the player's account with Mojang at login.
 *
 * An online-mode server opens with an encryption request that asks the client to
 * authenticate; an offline-mode server skips it. That request is the whole signal, and
 * it is passive: the client receives it whatever we do.
 *
 * Login happens BEFORE the play-phase JOIN event, so this is deliberately not cleared
 * by ServerInsightRuntime.reset(): that would wipe it the moment it became useful.
 * Each new login starts it over instead. Written on the netty thread (login packets
 * are not handed to the client thread), read on the client thread, hence volatile.
 */
public final class LoginAuth {
	public enum Mode {
		/** No login seen yet. */
		UNKNOWN,
		/** No encryption request: accounts are not verified. */
		OFFLINE,
		/** Encryption requested and the client told to authenticate with Mojang. */
		ONLINE,
		/** Encrypted, but the server waived authentication. */
		ENCRYPTED_UNVERIFIED
	}

	private volatile Mode mode = Mode.UNKNOWN;

	public void beginLogin() {
		mode = Mode.OFFLINE;
	}

	public void onEncryptionRequest(boolean shouldAuthenticate) {
		mode = shouldAuthenticate ? Mode.ONLINE : Mode.ENCRYPTED_UNVERIFIED;
	}

	public Mode mode() {
		return mode;
	}
}
