package fr.becpg.repo.web.scripts.search;

import java.util.List;
import java.util.Optional;

import org.alfresco.model.ContentModel;
import org.alfresco.service.namespace.NamespacePrefixResolver;
import org.alfresco.service.namespace.QName;

import fr.becpg.repo.search.ContentAttributeField;

/**
 * A facet asked for a search: its field, how it is counted and how much of it is shown.
 *
 * @param field the property, association or content field ({@code cm:content.mimetype}) counted
 * @param kind how the field is counted
 * @param displayName the title configured in the Search Manager, a message key or a text, empty to use the title of
 *            the field
 * @param maxValues the most values shown
 * @param hitThreshold the fewest results a value needs to be shown
 * @param buckets the fixed ranges of a date or size facet, empty otherwise
 * @author matthieu
 */
public record SearchFacetRequest(QName field, FacetKind kind, String displayName, int maxValues, int hitThreshold, List<RangeBucket> buckets) {

	private static final String CRITERION_PREFIX = "prop_";

	private static final String MIMETYPE_CRITERION = CRITERION_PREFIX + "mimetype";

	private static final String PREFIX_SEPARATOR = ":";

	private static final String CRITERION_SEPARATOR = "_";

	/**
	 * Copies the ranges.
	 *
	 * @param field the field counted
	 * @param kind how the field is counted
	 * @param displayName the configured title, empty for none
	 * @param maxValues the most values shown
	 * @param hitThreshold the fewest results a value needs
	 * @param buckets the fixed ranges, empty for a facet of values
	 */
	public SearchFacetRequest {
		buckets = List.copyOf(buckets);
	}

	/**
	 * Gives the advanced search criterion a picked value becomes, when the search page cannot derive it from the field
	 * name: the range criterion of a date or size facet, the mimetype criterion of the main content.
	 *
	 * @param namespaceResolver gives the prefix of the field
	 * @return the criterion name, empty when it is the default one of the field
	 */
	public Optional<String> criterion(NamespacePrefixResolver namespaceResolver) {
		if (kind == FacetKind.MIMETYPE) {
			return ContentAttributeField.of(field).filter(contentField -> ContentModel.PROP_CONTENT.equals(contentField.contentProperty()))
					.map(contentField -> MIMETYPE_CRITERION);
		}
		if (kind.isRange()) {
			return Optional.of(CRITERION_PREFIX + field.toPrefixString(namespaceResolver).replace(PREFIX_SEPARATOR, CRITERION_SEPARATOR)
					+ kind.criterionSuffix());
		}
		return Optional.empty();
	}
}
