package fr.becpg.repo.entity.datalist.impl;

import java.util.Iterator;
import java.util.Map.Entry;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.QName;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.entity.datalist.data.MultiLevelListData;

/**
 * Keeps the rows of a where-used list that match its item type when that item type is an entity type.
 *
 * <p>An association carried by entities, such as <code>bcpg:suppliers</code>, can also be carried by
 * list items (price list rows) or by other entities (non-conformities, projects). A where-used list
 * declared on an entity type, such as <code>bcpg:product</code>, shows only the entities of that type.
 * A where-used list declared on a list item type or on an aspect (the global where-used page passes the
 * source class of the association) is left untouched.</p>
 */
class WUsedRowTypeFilter {

    private final NodeService nodeService;

    private final EntityDictionaryService entityDictionaryService;

    /**
     * Creates the filter.
     *
     * @param nodeService the node service used to read the type of each row
     * @param entityDictionaryService the dictionary used to compare the types
     */
    WUsedRowTypeFilter(NodeService nodeService, EntityDictionaryService entityDictionaryService) {
        this.nodeService = nodeService;
        this.entityDictionaryService = entityDictionaryService;
    }

    /**
     * Removes the first-level rows whose node is not of the given entity type.
     *
     * @param wUsedData the where-used tree to filter in place
     * @param itemType the item type of the where-used list, may be null
     */
    void retainRowsOfEntityType(MultiLevelListData wUsedData, QName itemType) {
        if (!isEntityType(itemType)) {
            return;
        }
        for (Iterator<Entry<NodeRef, MultiLevelListData>> iterator = wUsedData.getTree().entrySet().iterator(); iterator.hasNext();) {
            if (!isOfType(iterator.next().getKey(), itemType)) {
                iterator.remove();
            }
        }
    }

    private boolean isEntityType(QName itemType) {
        return (itemType != null) && entityDictionaryService.isSubClass(itemType, BeCPGModel.TYPE_ENTITY_V2);
    }

    private boolean isOfType(NodeRef nodeRef, QName itemType) {
        return entityDictionaryService.isSubClass(nodeService.getType(nodeRef), itemType);
    }
}
