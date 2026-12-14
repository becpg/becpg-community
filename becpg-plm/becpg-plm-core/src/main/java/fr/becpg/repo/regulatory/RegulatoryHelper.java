package fr.becpg.repo.regulatory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.springframework.extensions.surf.util.I18NUtil;

import fr.becpg.repo.product.data.ing.IngItem;
import fr.becpg.repo.product.data.ing.IngTypeItem;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.IngListDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;

/**
 * <p>RegulatoryHelper class.</p>
 *
 * @author matthieu
 */
public class RegulatoryHelper {
	/** Constant <code>DECERNIS_PREFIX="DECERNIS_"</code> */
	public static final String DECERNIS_PREFIX = "DECERNIS_";
	/** Constant <code>BECPG_PREFIX = "BECPG_"</code> */
	public static final String BECPG_PREFIX = "BECPG_";

	/**
	 * <p>Constructor for RegulatoryHelper.</p>
	 */
	private RegulatoryHelper() {
		// Private constructor to prevent instantiation
	}
	
	/**
	 * <p>extractIngTypes.</p>
	 *
	 * @param ingListDataItem a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @param alfrescoRepository a {@link fr.becpg.repo.repository.AlfrescoRepository} object
	 * @return a {@link java.util.List} object
	 */
	public static List<IngTypeItem> extractIngTypes(IngListDataItem ingListDataItem, AlfrescoRepository<RepositoryEntity> alfrescoRepository) {
		if (ingListDataItem.getIngTypes() != null && !ingListDataItem.getIngTypes().isEmpty()) {
			return ingListDataItem.getIngTypes().stream()
					.map(ingTypeRef -> (IngTypeItem) alfrescoRepository.findOne(ingTypeRef))
					.toList();
		}
		IngItem ingItem = (IngItem) alfrescoRepository.findOne(ingListDataItem.getIng());
		if (ingItem != null && ingItem.getIngType() != null) {
			return List.of(ingItem.getIngType());
		}
		return List.of();
	}

	/**
	 * Extracts the effective ingredient type nodeRefs for an ingredient list line:
	 * line-level {@code ingListIngTypes} if present, otherwise the ingredient's primary {@code ingTypeV2}.
	 *
	 * @param ingListDataItem the ingredient list line
	 * @param alfrescoRepository the repository used to load the ingredient when no override is set
	 * @return list of effective ingredient type nodeRefs, never null
	 */
	public static List<NodeRef> extractIngTypeNodeRefs(IngListDataItem ingListDataItem, AlfrescoRepository<RepositoryEntity> alfrescoRepository) {
		if (ingListDataItem == null) {
			return Collections.emptyList();
		}
		if (ingListDataItem.getIngTypes() != null && !ingListDataItem.getIngTypes().isEmpty()) {
			return normalizeIngTypes(ingListDataItem.getIngTypes());
		}
		if (ingListDataItem.getIng() != null && alfrescoRepository != null) {
			IngItem ingItem = (IngItem) alfrescoRepository.findOne(ingListDataItem.getIng());
			if (ingItem != null && ingItem.getIngType() != null && ingItem.getIngType().getNodeRef() != null) {
				return List.of(ingItem.getIngType().getNodeRef());
			}
		}
		return Collections.emptyList();
	}

	/**
	 * Resolves the effective ingredient types from a composition override and an ingredient line:
	 * {@code compoList.ingTypes} takes precedence over {@code ingList.ingTypes}.
	 *
	 * @param compoListDataItem the composition line, possibly null
	 * @param ingListDataItem the ingredient list line, possibly null
	 * @return list of effective ingredient type nodeRefs, never null
	 */
	public static List<NodeRef> resolveEffectiveIngTypes(CompoListDataItem compoListDataItem, IngListDataItem ingListDataItem) {
		return resolveEffectiveIngTypes(compoListDataItem != null ? compoListDataItem.getIngTypes() : null, ingListDataItem);
	}

	/**
	 * Resolves the effective ingredient types from a composition override list and an ingredient line.
	 *
	 * @param compoIngTypes the composition-level override list, possibly null or empty
	 * @param ingListDataItem the ingredient list line, possibly null
	 * @return list of effective ingredient type nodeRefs, never null
	 */
	public static List<NodeRef> resolveEffectiveIngTypes(List<NodeRef> compoIngTypes, IngListDataItem ingListDataItem) {
		if (compoIngTypes != null && !compoIngTypes.isEmpty()) {
			return normalizeIngTypes(compoIngTypes);
		}
		if (ingListDataItem != null && ingListDataItem.getIngTypes() != null && !ingListDataItem.getIngTypes().isEmpty()) {
			return normalizeIngTypes(ingListDataItem.getIngTypes());
		}
		return Collections.emptyList();
	}

	/**
	 * Returns a deduplicated, deterministically sorted list of non-null ingredient type nodeRefs.
	 *
	 * @param ingTypes raw ingredient type list, possibly null
	 * @return normalized list, never null
	 */
	public static List<NodeRef> normalizeIngTypes(List<NodeRef> ingTypes) {
		if (ingTypes == null || ingTypes.isEmpty()) {
			return Collections.emptyList();
		}
		List<NodeRef> normalized = new ArrayList<>();
		for (NodeRef ref : ingTypes) {
			if (ref != null && !normalized.contains(ref)) {
				normalized.add(ref);
			}
		}
		normalized.sort(Comparator.comparing(NodeRef::toString));
		return normalized;
	}

	/**
	 * <p>extractIngName.</p>
	 *
	 * @param ingItem a {@link fr.becpg.repo.product.data.ing.IngItem} object
	 * @return a {@link java.lang.String} object
	 */
	public static String extractIngName(IngItem ingItem) {
		MLText mlTextLegalName = ingItem.getLegalName();
		String legalName = mlTextLegalName != null ? mlTextLegalName.getClosestValue(I18NUtil.getContentLocale()) : null;
		return legalName != null && !legalName.isBlank() ? legalName : ingItem.getCharactName();
	}

	/**
	 * Keeps only the leading beCPG code of a requirement {@code <country> - <usage>}
	 * code. A usage may carry both its beCPG code and the Decernis phrase
	 * ({@code COSMETIC_BODY_CREAM_LOTION,DECERNIS_Body Cream/Lotion}); only the beCPG code is kept
	 * for display and filtering. A code with no beCPG part (food,
	 * {@code DECERNIS_<name>}) is returned unchanged as the only available token.
	 *
	 * @param regulatoryCode the raw requirement code, possibly null
	 * @return the shortened code, or null when the input is null
	 */
	public static String shortenRegulatoryCode(String regulatoryCode) {
		if (regulatoryCode == null) {
			return null;
		}
		return regulatoryCode.split(",(?=" + DECERNIS_PREFIX + ")")[0].trim();
	}
}
