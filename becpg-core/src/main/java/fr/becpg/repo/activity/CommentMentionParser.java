package fr.becpg.repo.activity;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.commons.text.StringEscapeUtils;
import org.htmlcleaner.ContentToken;
import org.htmlcleaner.HtmlCleaner;
import org.htmlcleaner.TagNode;

/**
 * Reads the users mentioned in a comment ({@code @userName}) and the comment text without its mentions.
 *
 * A mention starts a word: the {@code @} of an email address written in the text is not one. The punctuation that
 * follows a mention is not part of the user name, and the blocks of the HTML comment are read as separate lines, so a
 * mention ending a paragraph is not joined to the next one.
 *
 * Stateless and thread-safe.
 */
public class CommentMentionParser {

	private static final Log logger = LogFactory.getLog(CommentMentionParser.class);

	private static final Pattern MENTION_PATTERN = Pattern.compile("(?<![^\\s(\\[])@([a-zA-Z0-9]\\S*)");

	private static final Pattern TRAILING_PUNCTUATION_PATTERN = Pattern.compile("[.,;:!?)\\]}'\"»]+$");

	private static final Pattern REPEATED_SPACES_PATTERN = Pattern.compile("[ \\t]{2,}");

	private static final String NON_BREAKING_SPACE = "\u00A0";

	private static final String LINE_SEPARATOR = "\n";

	private static final Set<String> BLOCK_TAGS = Set.of("p", "div", "br", "li", "ul", "ol", "h1", "h2", "h3", "h4", "h5", "h6", "pre",
			"blockquote", "tr", "td", "th", "table");

	/**
	 * Users mentioned in a comment and the comment text once the mentions are removed.
	 *
	 * @param userNames the mentioned user names, each once, in the order they appear
	 * @param text the plain text of the comment without its mentions
	 */
	public record CommentMentions(List<String> userNames, String text) {
	}

	/**
	 * Reads the mentions of a comment.
	 *
	 * @param commentHtml the comment, in HTML or plain text
	 * @return the mentioned users and the text without them, empty for a blank comment
	 */
	public CommentMentions parse(String commentHtml) {
		if ((commentHtml == null) || commentHtml.isBlank()) {
			return new CommentMentions(List.of(), "");
		}
		String text = toPlainText(commentHtml).replace(NON_BREAKING_SPACE, " ");
		Set<String> userNames = new LinkedHashSet<>();
		StringBuilder textWithoutMentions = new StringBuilder();
		Matcher matcher = MENTION_PATTERN.matcher(text);
		while (matcher.find()) {
			String mentionedName = matcher.group(1);
			String userName = TRAILING_PUNCTUATION_PATTERN.matcher(mentionedName).replaceAll("");
			userNames.add(userName);
			matcher.appendReplacement(textWithoutMentions, Matcher.quoteReplacement(mentionedName.substring(userName.length())));
		}
		matcher.appendTail(textWithoutMentions);
		return new CommentMentions(new ArrayList<>(userNames), normalizeLines(textWithoutMentions.toString()));
	}

	/**
	 * Trims each line, collapses repeated spaces and drops the empty lines left by the removed mentions.
	 *
	 * @param text the comment text
	 * @return the normalized text
	 */
	private String normalizeLines(String text) {
		List<String> lines = new ArrayList<>();
		for (String line : text.split(LINE_SEPARATOR)) {
			String trimmedLine = REPEATED_SPACES_PATTERN.matcher(line).replaceAll(" ").trim();
			if (!trimmedLine.isEmpty()) {
				lines.add(trimmedLine);
			}
		}
		return String.join(LINE_SEPARATOR, lines);
	}

	/**
	 * Converts an HTML comment to plain text, one line per block element.
	 *
	 * @param commentHtml the comment, in HTML or plain text
	 * @return the plain text, HTML entities decoded
	 */
	private String toPlainText(String commentHtml) {
		HtmlCleaner cleaner = new HtmlCleaner(commentHtml);
		try {
			cleaner.clean();
		} catch (IOException e) {
			logger.error("Could not parse HTML comment", e);
		}
		StringBuilder textBuilder = new StringBuilder();
		appendText(cleaner.getBodyNode(), textBuilder);
		return textBuilder.toString();
	}

	/**
	 * Appends the text of a node and of its descendants, ending each block element with a line separator.
	 *
	 * @param node the HTML node
	 * @param textBuilder the text being built
	 */
	private void appendText(TagNode node, StringBuilder textBuilder) {
		for (Object child : node.getChildren()) {
			if (child instanceof ContentToken contentToken) {
				textBuilder.append(StringEscapeUtils.unescapeHtml4(contentToken.getContent()));
			} else if (child instanceof TagNode tagNode) {
				appendText(tagNode, textBuilder);
				if (BLOCK_TAGS.contains(tagNode.getName())) {
					textBuilder.append(LINE_SEPARATOR);
				}
			}
		}
	}
}
