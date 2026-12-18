package fr.becpg.repo.web.scripts.search;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;

import org.alfresco.repo.search.impl.solr.facet.SolrFacetModel;
import org.alfresco.repo.search.impl.solr.facet.SolrFacetProperties;
import org.alfresco.repo.search.impl.solr.facet.SolrFacetProperties.CustomProperties;
import org.alfresco.service.namespace.NamespaceException;
import org.alfresco.service.namespace.NamespacePrefixResolver;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

/**
 * Restricts the filters of the Alfresco Search Manager to some searched types.
 *
 * <p>A filter lists the types it serves in its {@value #TYPES_PROPERTY} custom property, type names (prefixed or in
 * the {@code {uri}name} form) stored
 * as a list or as a comma separated text (a default filter of {@code solr-facets-config.properties} with a single
 * type). A filter without types serves every search. A typed filter serves the search of one of its types or of a
 * subtype: a filter of {@code bcpg:product} serves the search of raw materials.</p>
 *
 * @author matthieu
 */
public class FacetTypeScope {

	/** Name of the custom property of a Search Manager filter listing the types it serves. */
	public static final String TYPES_PROPERTY = "becpgTypes";

	/** The custom property listing the types a filter serves. */
	public static final QName TYPES_PROPERTY_QNAME = QName.createQName(SolrFacetModel.SOLR_FACET_CUSTOM_PROPERTY_URL, TYPES_PROPERTY);

	private static final Log logger = LogFactory.getLog(FacetTypeScope.class);

	private static final String TYPE_SEPARATOR = ",";

	private final NamespacePrefixResolver namespaceResolver;

	private final BiPredicate<QName, QName> isSubClass;

	/**
	 * <p>Constructor for FacetTypeScope.</p>
	 *
	 * @param namespaceResolver resolves the prefixes of the type names
	 * @param isSubClass tells whether a type, the first argument, is the second one or one of its subtypes
	 */
	public FacetTypeScope(NamespacePrefixResolver namespaceResolver, BiPredicate<QName, QName> isSubClass) {
		this.namespaceResolver = namespaceResolver;
		this.isSubClass = isSubClass;
	}

	/**
	 * Keeps the filters serving a search: those typed for the searched type first, then those of every type, each in
	 * the Search Manager order. A search without type keeps the filters of every type only, and a filter whose types
	 * are all unknown serves no search.
	 *
	 * @param facets the Search Manager filters, in their display order
	 * @param searchedType the type searched, {@code null} for a search across types
	 * @return the filters serving the search
	 */
	public List<SolrFacetProperties> select(List<SolrFacetProperties> facets, QName searchedType) {
		List<SolrFacetProperties> typed = new ArrayList<>(facets.size());
		List<SolrFacetProperties> untyped = new ArrayList<>(facets.size());
		for (SolrFacetProperties facet : facets) {
			if (typeNamesOf(facet).isEmpty()) {
				untyped.add(facet);
			} else if (serves(typesOf(facet), searchedType)) {
				typed.add(facet);
			}
		}
		typed.addAll(untyped);
		return typed;
	}

	/**
	 * Reads the types a filter serves, leaving out the names whose prefix is unknown, such as the types of a module
	 * that is not installed.
	 *
	 * @param facet the Search Manager filter
	 * @return the types, empty when the filter serves every type
	 */
	public List<QName> typesOf(SolrFacetProperties facet) {
		List<QName> types = new ArrayList<>();
		for (String typeName : typeNamesOf(facet)) {
			resolve(typeName).ifPresent(types::add);
		}
		return types;
	}

	private boolean serves(List<QName> types, QName searchedType) {
		if (searchedType == null) {
			return false;
		}
		for (QName type : types) {
			if (isSubClass.test(searchedType, type)) {
				return true;
			}
		}
		return false;
	}

	private static List<String> typeNamesOf(SolrFacetProperties facet) {
		Set<CustomProperties> customProperties = facet.getCustomProperties();
		List<String> typeNames = new ArrayList<>();
		if (customProperties == null) {
			return typeNames;
		}
		for (CustomProperties customProperty : customProperties) {
			if (TYPES_PROPERTY_QNAME.equals(customProperty.getName())) {
				addTypeNames(customProperty.getValue(), typeNames);
			}
		}
		return typeNames;
	}

	private static void addTypeNames(Serializable value, List<String> typeNames) {
		if (value instanceof Collection<?> values) {
			for (Object item : values) {
				addTypeNames(item instanceof Serializable serializable ? serializable : null, typeNames);
			}
		} else if (value != null) {
			for (String typeName : value.toString().split(TYPE_SEPARATOR)) {
				if (!typeName.isBlank()) {
					typeNames.add(typeName.trim());
				}
			}
		}
	}

	private Optional<QName> resolve(String typeName) {
		try {
			if (typeName.charAt(0) == QName.NAMESPACE_BEGIN) {
				return Optional.of(QName.createQName(typeName));
			}
			return Optional.of(QName.createQName(typeName, namespaceResolver));
		} catch (NamespaceException e) {
			if (logger.isDebugEnabled()) {
				logger.debug("Search Manager filter type left out, invalid name or unknown prefix: " + typeName);
			}
			return Optional.empty();
		}
	}
}
