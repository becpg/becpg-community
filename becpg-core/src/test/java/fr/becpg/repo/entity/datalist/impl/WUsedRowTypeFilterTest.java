package fr.becpg.repo.entity.datalist.impl;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.QName;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.entity.datalist.data.MultiLevelListData;

/**
 * Unit tests for {@link WUsedRowTypeFilter}.
 */
public class WUsedRowTypeFilterTest {

    private static final QName PRODUCT_TYPE = QName.createQName(BeCPGModel.BECPG_URI, "product");
    private static final QName RAW_MATERIAL_TYPE = QName.createQName(BeCPGModel.BECPG_URI, "rawMaterial");
    private static final QName PRICE_LIST_TYPE = QName.createQName(BeCPGModel.BECPG_URI, "priceList");
    private static final QName SUPPLIERS_ASPECT = QName.createQName(BeCPGModel.BECPG_URI, "suppliersAspect");

    private static final NodeRef SUPPLIER = new NodeRef("workspace://SpacesStore/supplier");
    private static final NodeRef RAW_MATERIAL = new NodeRef("workspace://SpacesStore/rawMaterial");
    private static final NodeRef PRICE_LIST_ROW = new NodeRef("workspace://SpacesStore/priceListRow");

    private EntityDictionaryService entityDictionaryService;
    private WUsedRowTypeFilter filter;

    @Before
    public void setUp() {
        NodeService nodeService = mock(NodeService.class);
        entityDictionaryService = mock(EntityDictionaryService.class);
        when(nodeService.getType(RAW_MATERIAL)).thenReturn(RAW_MATERIAL_TYPE);
        when(nodeService.getType(PRICE_LIST_ROW)).thenReturn(PRICE_LIST_TYPE);
        when(entityDictionaryService.isSubClass(PRODUCT_TYPE, BeCPGModel.TYPE_ENTITY_V2)).thenReturn(true);
        when(entityDictionaryService.isSubClass(RAW_MATERIAL_TYPE, PRODUCT_TYPE)).thenReturn(true);
        filter = new WUsedRowTypeFilter(nodeService, entityDictionaryService);
    }

    @Test
    public void keepsOnlyRowsOfTheEntityType() {
        MultiLevelListData wUsedData = buildWUsedData();

        filter.retainRowsOfEntityType(wUsedData, PRODUCT_TYPE);

        assertEquals(List.of(RAW_MATERIAL), List.copyOf(wUsedData.getTree().keySet()));
    }

    @Test
    public void leavesListItemTypesUntouched() {
        MultiLevelListData wUsedData = buildWUsedData();

        filter.retainRowsOfEntityType(wUsedData, PRICE_LIST_TYPE);

        assertEquals(2, wUsedData.getTree().size());
    }

    @Test
    public void leavesAspectsUntouched() {
        MultiLevelListData wUsedData = buildWUsedData();

        filter.retainRowsOfEntityType(wUsedData, SUPPLIERS_ASPECT);

        assertEquals(2, wUsedData.getTree().size());
    }

    @Test
    public void leavesTreeUntouchedWithoutItemType() {
        MultiLevelListData wUsedData = buildWUsedData();

        filter.retainRowsOfEntityType(wUsedData, null);

        assertEquals(2, wUsedData.getTree().size());
    }

    private MultiLevelListData buildWUsedData() {
        MultiLevelListData wUsedData = new MultiLevelListData(SUPPLIER, 0);
        wUsedData.getTree().put(RAW_MATERIAL, new MultiLevelListData(RAW_MATERIAL, 1));
        wUsedData.getTree().put(PRICE_LIST_ROW, new MultiLevelListData(SUPPLIER, 1));
        return wUsedData;
    }
}
