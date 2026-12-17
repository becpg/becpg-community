package fr.becpg.repo.web.scripts.search;

import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

import org.alfresco.service.namespace.QName;

/**
 * Gives the title of a facet: the display name configured in the Search Manager, translated when it is a message key,
 * the title of the field otherwise.
 *
 * <p>The Search Manager stores either a text typed by the administrator or a message key of Share, such as
 * {@code faceted-search.facet-menu.facet.formats}. A key the repository does not know is sent along with the title of
 * the field, so that the search page can translate it with the Share messages and fall back on that title.</p>
 *
 * @author matthieu
 */
public class FacetTitleResolver {

	private static final Pattern MESSAGE_KEY = Pattern.compile("[\\w-]+(\\.[\\w-]+)+");

	private static final String NO_MESSAGE_KEY = "";

	/**
	 * The title of a facet.
	 *
	 * @param label the title shown
	 * @param messageKey the message key for the search page to translate, empty when the label is final
	 */
	public record FacetTitle(String label, String messageKey) {
	}

	private final Function<String, Optional<String>> messages;

	private final Function<QName, String> fieldTitles;

	/**
	 * <p>Constructor for FacetTitleResolver.</p>
	 *
	 * @param messages gives the message of a key, empty when the key is unknown
	 * @param fieldTitles gives the title of a field
	 */
	public FacetTitleResolver(Function<String, Optional<String>> messages, Function<QName, String> fieldTitles) {
		this.messages = messages;
		this.fieldTitles = fieldTitles;
	}

	/**
	 * Gives the title of a facet.
	 *
	 * @param request the facet
	 * @return its title
	 */
	public FacetTitle titleOf(SearchFacetRequest request) {
		String displayName = request.displayName().trim();
		if (displayName.isEmpty()) {
			return new FacetTitle(fieldTitles.apply(request.field()), NO_MESSAGE_KEY);
		}
		if (!MESSAGE_KEY.matcher(displayName).matches()) {
			return new FacetTitle(displayName, NO_MESSAGE_KEY);
		}
		return messages.apply(displayName).map(message -> new FacetTitle(message, NO_MESSAGE_KEY))
				.orElseGet(() -> new FacetTitle(fieldTitles.apply(request.field()), displayName));
	}
}
