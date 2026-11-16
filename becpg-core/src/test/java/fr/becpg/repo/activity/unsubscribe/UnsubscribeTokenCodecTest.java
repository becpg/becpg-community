package fr.becpg.repo.activity.unsubscribe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Base64;
import java.util.Optional;

import org.junit.Test;

/**
 * Unit tests of the signed tokens of the activity emails unsubscribe link.
 *
 * @author valentin
 */
public class UnsubscribeTokenCodecTest {

	private static final byte[] KEY = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.US_ASCII);

	private static final byte[] OTHER_KEY = "fedcba9876543210fedcba9876543210".getBytes(StandardCharsets.US_ASCII);

	private static final String HOST = "plm.example.com";

	private static final String OTHER_HOST = "test-plm.example.com";

	private static final String USER = "jdoe";

	private static final Instant NOW = Instant.parse("2026-11-16T08:00:00Z");

	private static final String TOKEN_SEPARATOR = ".";

	private static final String TOKEN_SEPARATOR_REGEX = "\\.";

	private static UnsubscribeTokenCodec codecAt(Instant instant) {
		return new UnsubscribeTokenCodec(KEY, HOST, Clock.fixed(instant, ZoneOffset.UTC));
	}

	private static UnsubscribeTokenCodec codec() {
		return codecAt(NOW);
	}

	private static String encode(String value) {
		return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
	}

	@Test
	public void readsBackTheUserOfAFreshToken() {
		for (String userName : Arrays.asList(USER, "john.doe@becpg.fr", "a|b.c d=é")) {
			assertEquals(Optional.of(userName), codec().readUserName(codec().createToken(userName)));
		}
	}

	@Test
	public void createsUrlSafeTokens() {
		String token = codec().createToken("john.doe@becpg.fr");

		assertTrue(token, token.matches("[A-Za-z0-9_\\-]+\\.[0-9]+\\.[A-Za-z0-9_\\-]+"));
	}

	@Test
	public void acceptsATokenUntilItExpires() {
		String token = codec().createToken(USER);

		assertEquals(Optional.of(USER), codecAt(NOW.plus(UnsubscribeTokenCodec.VALIDITY).minusSeconds(1)).readUserName(token));
		assertEquals(Optional.empty(), codecAt(NOW.plus(UnsubscribeTokenCodec.VALIDITY).plusSeconds(1)).readUserName(token));
	}

	@Test
	public void rejectsAnAlteredSignature() {
		String token = codec().createToken(USER);
		assertEquals(Optional.of(USER), codec().readUserName(token));

		char last = token.charAt(token.length() - 1);
		String altered = token.substring(0, token.length() - 1) + (last == 'A' ? 'B' : 'A');

		assertEquals(Optional.empty(), codec().readUserName(altered));
	}

	@Test
	public void rejectsAnotherUserGraftedOnAValidSignature() {
		String token = codec().createToken(USER);
		assertEquals(Optional.of(USER), codec().readUserName(token));

		String[] parts = token.split(TOKEN_SEPARATOR_REGEX);
		String grafted = String.join(TOKEN_SEPARATOR, encode("admin"), parts[1], parts[2]);

		assertEquals(Optional.empty(), codec().readUserName(grafted));
	}

	@Test
	public void rejectsAnExtendedExpiry() {
		String token = codec().createToken(USER);
		assertEquals(Optional.of(USER), codec().readUserName(token));

		String[] parts = token.split(TOKEN_SEPARATOR_REGEX);
		long extended = Long.parseLong(parts[1]) + Duration.ofDays(365).toSeconds();
		String tampered = String.join(TOKEN_SEPARATOR, parts[0], Long.toString(extended), parts[2]);

		assertEquals(Optional.empty(), codec().readUserName(tampered));
	}

	@Test
	public void rejectsATokenSignedWithAnotherKey() {
		UnsubscribeTokenCodec otherInstance = new UnsubscribeTokenCodec(OTHER_KEY, HOST, Clock.fixed(NOW, ZoneOffset.UTC));
		String token = otherInstance.createToken(USER);

		assertEquals(Optional.of(USER), otherInstance.readUserName(token));
		assertEquals(Optional.empty(), codec().readUserName(token));
	}

	@Test
	public void rejectsATokenSignedForAnotherHost() {
		UnsubscribeTokenCodec clonedInstance = new UnsubscribeTokenCodec(KEY, OTHER_HOST, Clock.fixed(NOW, ZoneOffset.UTC));
		String token = clonedInstance.createToken(USER);

		assertEquals(Optional.of(USER), clonedInstance.readUserName(token));
		assertEquals(Optional.empty(), codec().readUserName(token));
	}

	@Test
	public void rejectsMalformedTokens() {
		String valid = codec().createToken(USER);
		assertEquals(Optional.of(USER), codec().readUserName(valid));

		String[] parts = valid.split(TOKEN_SEPARATOR_REGEX);
		for (String malformed : Arrays.asList(null, "", "   ", "abc", parts[0] + TOKEN_SEPARATOR + parts[1], valid + TOKEN_SEPARATOR + parts[2],
				String.join(TOKEN_SEPARATOR, parts[0], "soon", parts[2]), String.join(TOKEN_SEPARATOR, "!!", parts[1], parts[2]),
				String.join(TOKEN_SEPARATOR, parts[0], parts[1], "!!"))) {
			assertEquals(String.valueOf(malformed), Optional.empty(), codec().readUserName(malformed));
		}
	}

	@Test
	public void issuesDifferentTokensForDifferentUsers() {
		assertNotEquals(codec().createToken(USER), codec().createToken("jsmith"));
	}
}
