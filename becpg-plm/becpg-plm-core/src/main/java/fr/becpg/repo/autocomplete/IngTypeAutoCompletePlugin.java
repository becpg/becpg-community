package fr.becpg.repo.autocomplete;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.extensions.surf.util.I18NUtil;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.autocomplete.impl.plugins.TargetAssocAutoCompletePlugin;
import fr.becpg.repo.product.data.ing.IngItem;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;

/**
 * Autocomplete plugin for {@code bcpg:ingTypeItem} values filtered by the allowed types configured
 * on the parent {@code bcpg:ing} in administration. Falls back to all {@code bcpg:ingTypeItem}
 * values when no parent ingredient is provided or when the ingredient defines no allowed types.
 *
 * @author matthieu
 */
@Service("ingTypeAutoCompletePlugin")
public class IngTypeAutoCompletePlugin extends TargetAssocAutoCompletePlugin {

	private static final String SOURCE_TYPE_ING_TYPE = "ingType";

	@Autowired
	private AlfrescoRepository<RepositoryEntity> alfrescoRepository;

	/**
	 * Sets the repository used to load ingredient items.
	 *
	 * @param alfrescoRepository the repository
	 */
	public void setAlfrescoRepository(AlfrescoRepository<RepositoryEntity> alfrescoRepository) {
		this.alfrescoRepository = alfrescoRepository;
	}

	/** {@inheritDoc} */
	@Override
	public String[] getHandleSourceTypes() {
		return new String[] { SOURCE_TYPE_ING_TYPE };
	}

	/** {@inheritDoc} */
	@Override
	public AutoCompletePage suggest(String sourceType, String query, Integer pageNum, Integer pageSize, Map<String, Serializable> props) {
		if (props != null) {
			Set<NodeRef> allowedTypes = extractAllowedIngTypes((String) props.get(AutoCompleteService.PROP_PARENT));
			if (!allowedTypes.isEmpty()) {
				List<NodeRef> filtered = filterByQuery(allowedTypes, query);
				return new AutoCompletePage(filtered, pageNum, pageSize, getTargetAssocValueExtractor());
			}
		}
		return super.suggest(sourceType, query, pageNum, pageSize, props);
	}

	private Set<NodeRef> extractAllowedIngTypes(String propParent) {
		Set<NodeRef> allowedTypes = new LinkedHashSet<>();
		if (propParent == null || propParent.isBlank()) {
			return allowedTypes;
		}
		for (String token : propParent.split(",")) {
			String trimmed = token.trim();
			if (NodeRef.isNodeRef(trimmed)) {
				NodeRef parentRef = new NodeRef(trimmed);
				if (nodeService.exists(parentRef)
						&& entityDictionaryService.isSubClass(nodeService.getType(parentRef), PLMModel.TYPE_ING)
						&& alfrescoRepository.findOne(parentRef) instanceof IngItem ingItem) {
					allowedTypes.addAll(ingItem.getAllIngTypes());
				}
			}
		}
		return allowedTypes;
	}

	private List<NodeRef> filterByQuery(Set<NodeRef> candidates, String query) {
		List<NodeRef> filtered = new ArrayList<>();
		for (NodeRef candidate : candidates) {
			if (isAllQuery(query) || matchesIngTypeLabel(candidate, query)) {
				filtered.add(candidate);
			}
		}
		return filtered;
	}

	private boolean matchesIngTypeLabel(NodeRef ingTypeRef, String query) {
		String lvValue = (String) nodeService.getProperty(ingTypeRef, BeCPGModel.PROP_LV_VALUE);
		if (lvValue != null && isQueryMatch(query, lvValue)) {
			return true;
		}
		Serializable legalNameProp = nodeService.getProperty(ingTypeRef, BeCPGModel.PROP_LEGAL_NAME);
		if (legalNameProp instanceof MLText mlText) {
			String localized = mlText.getClosestValue(I18NUtil.getContentLocale());
			if (localized != null && isQueryMatch(query, localized)) {
				return true;
			}
		}
		String name = (String) nodeService.getProperty(ingTypeRef, ContentModel.PROP_NAME);
		return name != null && isQueryMatch(query, name);
	}

}
