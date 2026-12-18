package fr.becpg.repo.project;

import org.alfresco.service.namespace.QName;

import fr.becpg.model.ProjectModel;
import fr.becpg.repo.search.BeCPGQueryBuilder;

/**
 * Gives the field to search the resources of a task with: the association itself on the OpenSearch index, which
 * indexes it directly, its mirror property on Solr, which does not index associations.
 */
public final class TaskResourcesSearchField {

	private TaskResourcesSearchField() {
	}

	/**
	 * Gives the field holding the resources of a task in the search index.
	 *
	 * @return {@code pjt:tlResources} on OpenSearch, {@code pjt:tlResourcesAssocIndex} on Solr
	 */
	public static QName get() {
		return BeCPGQueryBuilder.isIndexQuerySupported() ? ProjectModel.ASSOC_TL_RESOURCES : mirror();
	}

	@SuppressWarnings("removal")
	private static QName mirror() {
		return ProjectModel.PROP_TL_RESOURCES_ASSOC_INDEX;
	}
}
