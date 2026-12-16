package fr.becpg.repo.admin.patch;

import org.alfresco.service.namespace.QName;

import fr.becpg.repo.admin.AssociationIndexerService;

/**
 * Fills {@code pjt:tlResourcesAssocIndex}, the mirror property of the task resources.
 *
 * @author matthieu
 * @deprecated since 26.3.0: the mirror properties {@code <association>AssocIndex} only let Solr search an association as a property. On OpenSearch, becpg-search-indexer indexes the associations themselves as keyword fields, searched through {@code AssociationAwareDictionaryServiceFactory}; the mechanism stays active as long as Solr is supported and goes away with it.
 */
@Deprecated(since = "26.3.0", forRemoval = true)
public class TaskListResourcesAssocIndexPatch extends AbstractBeCPGPatch {

	/** Constant <code>PROJECT_URI="http://www.bcpg.fr/model/project/1.0"</code> */
	private static final String PROJECT_URI = "http://www.bcpg.fr/model/project/1.0";

	/** Constant <code>TYPE_TASK_LIST</code> */
	private static final QName TYPE_TASK_LIST = QName.createQName(PROJECT_URI, "taskList");

	/** Constant <code>ASSOC_TL_RESOURCES</code> */
	private static final QName ASSOC_TL_RESOURCES = QName.createQName(PROJECT_URI, "tlResources");

	private AssociationIndexerService associationIndexerService;
	
	/**
	 * <p>Setter for the field <code>associationIndexerService</code>.</p>
	 *
	 * @param associationIndexerService a {@link fr.becpg.repo.admin.AssociationIndexerService} object
	 */
	public void setAssociationIndexerService(AssociationIndexerService associationIndexerService) {
		this.associationIndexerService = associationIndexerService;
	}
	
	/** {@inheritDoc} */
	@Override
	protected String applyInternal() throws Exception {
		associationIndexerService.reindexAssocs(TYPE_TASK_LIST, ASSOC_TL_RESOURCES);
		return null;
	}
	
}
