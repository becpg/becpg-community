package fr.becpg.repo.activity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

import fr.becpg.repo.activity.CommentMentionParser.CommentMentions;

/**
 * Unit tests for {@link CommentMentionParser}.
 */
public class CommentMentionParserTest {

	private final CommentMentionParser parser = new CommentMentionParser();

	@Test
	public void shouldReadAMentionFollowedByANonBreakingSpace() {
		CommentMentions mentions = parser.parse("<p>@jdoe&nbsp;Thanks</p>");

		assertEquals(List.of("jdoe"), mentions.userNames());
	}

	@Test
	public void shouldNotJoinAMentionToTheNextParagraph() {
		CommentMentions mentions = parser.parse("<p>@jdoe</p><p>Thanks</p>");

		assertEquals(List.of("jdoe"), mentions.userNames());
	}

	@Test
	public void shouldIgnoreThePunctuationFollowingAMention() {
		CommentMentions mentions = parser.parse("<p>Hello @jdoe, could you check (@asmith)?</p>");

		assertEquals(List.of("jdoe", "asmith"), mentions.userNames());
	}

	@Test
	public void shouldReadAUserNameThatIsAnEmailAddress() {
		CommentMentions mentions = parser.parse("<p>@j.doe@example.com please check</p>");

		assertEquals(List.of("j.doe@example.com"), mentions.userNames());
	}

	@Test
	public void shouldNotReadAnEmailAddressWrittenInTheTextAsAMention() {
		CommentMentions mentions = parser.parse("<p>Write to contact@example.com</p>");

		assertTrue(mentions.userNames().isEmpty());
	}

	@Test
	public void shouldReadEachMentionedUserOnce() {
		CommentMentions mentions = parser.parse("<p>@jdoe @asmith @jdoe</p>");

		assertEquals(List.of("jdoe", "asmith"), mentions.userNames());
	}

	@Test
	public void shouldRemoveTheMentionsFromTheText() {
		CommentMentions mentions = parser.parse("<p>@jdoe&nbsp;Thanks for the <b>sheet</b></p><p>@asmith FYI</p>");

		assertEquals("Thanks for the sheet\nFYI", mentions.text());
	}

	@Test
	public void shouldRemoveOnlyTheMentionsFromTheText() {
		CommentMentions mentions = parser.parse("<p>@jdoe and @jdoe2, write to anne@jdoe.org</p>");

		assertEquals("and , write to anne@jdoe.org", mentions.text());
	}

	@Test
	public void shouldFindNoMentionInABlankComment() {
		CommentMentions mentions = parser.parse("  ");

		assertTrue(mentions.userNames().isEmpty());
	}
}
