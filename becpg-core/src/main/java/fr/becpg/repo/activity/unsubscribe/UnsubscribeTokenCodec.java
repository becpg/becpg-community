package fr.becpg.repo.activity.unsubscribe;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import fr.becpg.common.BeCPGException;

/**
 * Creates and reads the signed tokens carried by the one-click unsubscribe link of the activity emails.
 * <p>
 * A token reads {@code base64url(userName).expiry.base64url(signature)}, where the expiry is in epoch seconds and the
 * signature is the HMAC-SHA256, under the key of the instance, of the instance host, the encoded user name and the
 * expiry. Signing the host keeps a token of one instance from working on a copy of it that shares the same key.
 * <p>
 * Thread-safe: instances are immutable.
 *
 * @author valentin
 */
public class UnsubscribeTokenCodec {

	/** How long an unsubscribe link stays valid after the email was sent. */
	public static final Duration VALIDITY = Duration.ofDays(30);

	private static final String HMAC_ALGORITHM = "HmacSHA256";

	private static final String SEPARATOR = ".";

	private static final String SEPARATOR_REGEX = "\\.";

	private static final String HOST_SEPARATOR = "\n";

	private static final int TOKEN_PARTS = 3;

	private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();

	private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

	private final SecretKeySpec key;

	private final String instanceHost;

	private final Clock clock;

	/**
	 * Builds a codec bound to one instance.
	 *
	 * @param key the secret key of the instance
	 * @param instanceHost the host name of the instance, part of the signed data
	 * @param clock the clock giving the current time
	 */
	public UnsubscribeTokenCodec(byte[] key, String instanceHost, Clock clock) {
		this.key = new SecretKeySpec(key, HMAC_ALGORITHM);
		this.instanceHost = instanceHost;
		this.clock = clock;
	}

	/**
	 * Creates a token designating the given user, valid for {@link #VALIDITY}.
	 *
	 * @param userName the user to unsubscribe
	 * @return the URL-safe token
	 */
	public String createToken(String userName) {
		String encodedUserName = ENCODER.encodeToString(userName.getBytes(StandardCharsets.UTF_8));
		String expiry = Long.toString(clock.instant().plus(VALIDITY).getEpochSecond());
		return String.join(SEPARATOR, encodedUserName, expiry, ENCODER.encodeToString(sign(encodedUserName, expiry)));
	}

	/**
	 * Reads the user designated by a token.
	 *
	 * @param token the token received
	 * @return the user name, or empty when the token is malformed, altered, expired or signed for another instance
	 */
	public Optional<String> readUserName(String token) {
		if ((token == null) || token.isBlank()) {
			return Optional.empty();
		}
		try {
			return readParts(token.split(SEPARATOR_REGEX, -1));
		} catch (IllegalArgumentException e) {
			return Optional.empty();
		}
	}

	private Optional<String> readParts(String[] parts) {
		if ((parts.length != TOKEN_PARTS) || !isSignedBy(parts) || isExpired(parts[1])) {
			return Optional.empty();
		}
		return Optional.of(new String(DECODER.decode(parts[0]), StandardCharsets.UTF_8));
	}

	private boolean isSignedBy(String[] parts) {
		return MessageDigest.isEqual(sign(parts[0], parts[1]), DECODER.decode(parts[2]));
	}

	private boolean isExpired(String expiry) {
		return clock.instant().getEpochSecond() > Long.parseLong(expiry);
	}

	private byte[] sign(String encodedUserName, String expiry) {
		String signedData = String.join(HOST_SEPARATOR, instanceHost, encodedUserName + SEPARATOR + expiry);
		try {
			Mac mac = Mac.getInstance(HMAC_ALGORITHM);
			mac.init(key);
			return mac.doFinal(signedData.getBytes(StandardCharsets.UTF_8));
		} catch (GeneralSecurityException e) {
			throw new BeCPGException("Cannot sign the activities unsubscribe token", e);
		}
	}
}
