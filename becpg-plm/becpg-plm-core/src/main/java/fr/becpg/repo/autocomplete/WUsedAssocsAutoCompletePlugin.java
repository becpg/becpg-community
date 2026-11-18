package fr.becpg.repo.autocomplete;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.springframework.stereotype.Service;

import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.helper.BeCPGQueryHelper;
import fr.becpg.repo.product.helper.WUsedAssociationResolver;

/**
 * Suggests the lists a change order can propagate its where used through, labelled by the title of the list and of
 * its association.
 */
@Service("wUsedAssocsAutoCompletePlugin")
public class WUsedAssocsAutoCompletePlugin implements AutoCompletePlugin {

	private static final String SOURCE_TYPE_WUSED_ASSOCS = "wUsedAssocs";

	private static final String LABEL_FORMAT = "%s (%s)";

	private static final String CSS_CLASS = "file";

	private final WUsedAssociationResolver wUsedAssociationResolver;

	private final EntityDictionaryService entityDictionaryService;

	private final NamespaceService namespaceService;

	/**
	 * Constructor.
	 *
	 * @param wUsedAssociationResolver the resolver giving the eligible associations
	 * @param entityDictionaryService the dictionary giving the titles
	 * @param namespaceService the namespace service formatting the association names
	 */
	public WUsedAssocsAutoCompletePlugin(WUsedAssociationResolver wUsedAssociationResolver, EntityDictionaryService entityDictionaryService,
			NamespaceService namespaceService) {
		this.wUsedAssociationResolver = wUsedAssociationResolver;
		this.entityDictionaryService = entityDictionaryService;
		this.namespaceService = namespaceService;
	}

	/** {@inheritDoc} */
	@Override
	public String[] getHandleSourceTypes() {
		return new String[] { SOURCE_TYPE_WUSED_ASSOCS };
	}

	/** {@inheritDoc} */
	@Override
	public AutoCompletePage suggest(String sourceType, String query, Integer pageNum, Integer pageSize, Map<String, Serializable> props) {
		List<AutoCompleteEntry> suggestions = new ArrayList<>();
		for (QName association : wUsedAssociationResolver.getEligibleWUsedAssociations()) {
			AutoCompleteEntry suggestion = toSuggestion(association);
			if (BeCPGQueryHelper.isQueryMatch(query, suggestion.getName())) {
				suggestions.add(suggestion);
			}
		}
		return new AutoCompletePage(suggestions, pageNum, pageSize, entries -> entries);
	}

	/**
	 * Builds the suggestion of an association, labelled by the title of its list then of the association.
	 *
	 * @param association the eligible association
	 * @return the suggestion, valued with the prefixed name of the association
	 */
	private AutoCompleteEntry toSuggestion(QName association) {
		AssociationDefinition associationDefinition = entityDictionaryService.getAssociation(association);
		String listTitle = associationDefinition.getSourceClass().getTitle(entityDictionaryService);
		String associationTitle = associationDefinition.getTitle(entityDictionaryService);
		String label = String.format(LABEL_FORMAT, listTitle, associationTitle);
		return new AutoCompleteEntry(association.toPrefixString(namespaceService), label, CSS_CLASS);
	}
}
