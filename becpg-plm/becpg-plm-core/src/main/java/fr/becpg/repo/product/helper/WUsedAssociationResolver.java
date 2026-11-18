package fr.becpg.repo.product.helper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.QName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.model.MPMModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.repository.RepositoryEntity;
import fr.becpg.repo.repository.RepositoryEntityDefReader;

/**
 * Resolves where-used pivot associations from source item types.
 *
 * @author matthieu
 * @version $Id: $Id
 */
@Service("wUsedAssociationResolver")
public class WUsedAssociationResolver {

    /** Lists a change order knows how to update, the only ones its where used can be propagated through */
    private static final List<QName> UPDATABLE_LISTS = List.of(PLMModel.TYPE_COMPOLIST, PLMModel.TYPE_PACKAGINGLIST, MPMModel.TYPE_PROCESSLIST);

    private final NodeService nodeService;

    private final EntityDictionaryService entityDictionaryService;

    private final RepositoryEntityDefReader<RepositoryEntity> repositoryEntityDefReader;

    /**
     * <p>Constructor for WUsedAssociationResolver.</p>
     *
     * @param nodeService the node service
     * @param entityDictionaryService the dictionary, giving the list each association belongs to
     * @param repositoryEntityDefReader the reader of the datalist definitions, giving their default pivot associations
     */
    @Autowired
    public WUsedAssociationResolver(@Qualifier("nodeService") NodeService nodeService, EntityDictionaryService entityDictionaryService,
            RepositoryEntityDefReader<RepositoryEntity> repositoryEntityDefReader) {
        this.nodeService = nodeService;
        this.entityDictionaryService = entityDictionaryService;
        this.repositoryEntityDefReader = repositoryEntityDefReader;
    }

    /**
     * Lists the associations a change order can propagate its where used through: the default pivot associations of
     * the lists a change order knows how to update (composition, packaging and process).
     *
     * @return the eligible where used associations
     */
    public List<QName> getEligibleWUsedAssociations() {
        List<QName> eligibleAssociations = new ArrayList<>();
        for (QName pivotAssociation : repositoryEntityDefReader.getDefaultPivotAssocs()) {
            AssociationDefinition associationDefinition = entityDictionaryService.getAssociation(pivotAssociation);
            if ((associationDefinition != null) && isUpdatableList(associationDefinition.getSourceClass().getName())
                    && !eligibleAssociations.contains(pivotAssociation)) {
                eligibleAssociations.add(pivotAssociation);
            }
        }
        return eligibleAssociations;
    }

    /**
     * Tells whether a change order knows how to update a list of this type.
     *
     * @param listType the type of the list holding the association
     * @return true for a composition, packaging or process list, or one of their subtypes
     */
    private boolean isUpdatableList(QName listType) {
        for (QName updatableList : UPDATABLE_LISTS) {
            if (entityDictionaryService.isSubClass(listType, updatableList)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Keeps common where-used associations for all source items.
     *
     * @param sourceList source items
     * @return common where-used associations
     */
    public List<QName> evaluateWUsedAssociations(List<NodeRef> sourceList) {
        List<QName> associationQNames = null;

        for (NodeRef sourceNodeRef : sourceList) {
            if (associationQNames == null) {
                associationQNames = evaluateWUsedAssociations(sourceNodeRef);
            } else {
                associationQNames.retainAll(evaluateWUsedAssociations(sourceNodeRef));
            }
        }

        if (associationQNames == null) {
            return Collections.emptyList();
        }

        return associationQNames;
    }

    /**
     * Resolves where-used pivot associations from one source item type.
     *
     * @param sourceNodeRef source item node reference
     * @return where-used associations
     */
    public List<QName> evaluateWUsedAssociations(NodeRef sourceNodeRef) {
        List<QName> wUsedAssociations = new ArrayList<>();

        QName nodeType = nodeService.getType(sourceNodeRef);

        if (nodeType.isMatch(PLMModel.TYPE_RAWMATERIAL) || nodeType.isMatch(PLMModel.TYPE_LOCALSEMIFINISHEDPRODUCT)
                || nodeType.isMatch(PLMModel.TYPE_SEMIFINISHEDPRODUCT) || nodeType.isMatch(PLMModel.TYPE_FINISHEDPRODUCT)
                || nodeType.isMatch(PLMModel.TYPE_LOGISTICUNIT)) {
            wUsedAssociations.add(PLMModel.ASSOC_COMPOLIST_PRODUCT);
        } else if (nodeType.isMatch(PLMModel.TYPE_PACKAGINGMATERIAL) || nodeType.isMatch(PLMModel.TYPE_PACKAGINGKIT)) {
            wUsedAssociations.add(PLMModel.ASSOC_PACKAGINGLIST_PRODUCT);
        } else if (nodeType.isMatch(PLMModel.TYPE_RESOURCEPRODUCT)) {
            wUsedAssociations.add(MPMModel.ASSOC_PL_RESOURCE);
        }

        return wUsedAssociations;
    }
}
