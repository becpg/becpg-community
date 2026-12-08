package fr.becpg.repo.entity.datalist.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.repo.transaction.AlfrescoTransactionSupport;
import org.alfresco.repo.transaction.AlfrescoTransactionSupport.TxnReadState;
import org.alfresco.service.cmr.preference.PreferenceService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.namespace.QName;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import fr.becpg.repo.entity.datalist.MultiLevelDataListService;
import fr.becpg.repo.entity.datalist.PaginatedExtractedItems;
import fr.becpg.repo.entity.datalist.data.DataListFilter;
import fr.becpg.repo.entity.datalist.data.MultiLevelListData;
import fr.becpg.repo.helper.AttributeExtractorService;
import fr.becpg.repo.helper.UserPreferenceWriter;
import fr.becpg.repo.helper.impl.AttributeExtractorServiceImpl.AttributeExtractorStructure;
import fr.becpg.repo.search.PaginatedSearchCache;

/**
 * Unit tests for the depth preference handling and the pagination window of {@link MultiLevelExtractor}.
 */
public class MultiLevelExtractorTest {

    private static final String USER_NAME = "export.user";
    private static final String BECPG_URI = "http://www.bcpg.fr/model/becpg/1.0";
    private static final QName ING_LIST_TYPE = QName.createQName(BECPG_URI, "ingList");
    private static final NodeRef ENTITY_NODE_REF = new NodeRef("workspace://SpacesStore/entity");

    private static final String ROW_PREFIX = "workspace://SpacesStore/";
    private static final List<String> FLATTENED_ROWS = Arrays.asList("a", "a1", "a2", "b", "c", "c1");

    private PreferenceService preferenceService;
    private UserPreferenceWriter userPreferenceWriter;
    private PaginatedSearchCache paginatedSearchCache;
    private MultiLevelExtractor extractor;

    @Before
    public void setUp() {
        preferenceService = mock(PreferenceService.class);
        when(preferenceService.getPreferences(anyString())).thenReturn(new HashMap<String, Serializable>());
        userPreferenceWriter = mock(UserPreferenceWriter.class);

        paginatedSearchCache = mock(PaginatedSearchCache.class);
        when(paginatedSearchCache.getSearchMultiLevelResults(any())).thenReturn(new MultiLevelListData(ENTITY_NODE_REF, 0));

        extractor = new RowRecordingExtractor();
        extractor.setNodeService(nodeServiceReturningListType());
        extractor.setPermissionService(permissionServiceAllowingRead());
        extractor.setAttributeExtractorService(mock(AttributeExtractorService.class));
        extractor.setMultiLevelDataListService(mock(MultiLevelDataListService.class));
        extractor.setPreferenceService(preferenceService);
        extractor.setUserPreferenceWriter(userPreferenceWriter);
        extractor.setPaginatedSearchCache(paginatedSearchCache);
    }

    @Test
    public void readOnlyExportPageDoesNotSaveDepthPreference() {
        extractInTransaction(TxnReadState.TXN_READ_ONLY);

        verify(userPreferenceWriter, never()).savePreferencesUnlessLocked(anyString(), anyMap());
    }

    @Test
    public void readWriteExtractionSavesDepthPreference() {
        extractInTransaction(TxnReadState.TXN_READ_WRITE);

        verify(userPreferenceWriter).savePreferencesUnlessLocked(eq(USER_NAME), anyMap());
    }

    @Test
    public void storedDepthReturnedAsStringIsNotSavedAgain() {
        when(preferenceService.getPreference(anyString(), anyString())).thenReturn("0");

        extractInTransaction(TxnReadState.TXN_READ_WRITE);

        verify(userPreferenceWriter, never()).savePreferencesUnlessLocked(anyString(), anyMap());
    }

    @Test
    public void storedDepthReturnedAsStringIsUpdatedWhenItDiffers() {
        when(preferenceService.getPreference(anyString(), anyString())).thenReturn("2");

        extractInTransaction(TxnReadState.TXN_READ_WRITE);

        verify(userPreferenceWriter).savePreferencesUnlessLocked(eq(USER_NAME), anyMap());
    }

    @Test
    public void toDepthReadsNumbersAndText() {
        assertEquals(Integer.valueOf(2), MultiLevelExtractor.toDepth(2));
        assertEquals(Integer.valueOf(3), MultiLevelExtractor.toDepth(" 3 "));
    }

    @Test
    public void toDepthIgnoresMissingOrInvalidValues() {
        assertNull(MultiLevelExtractor.toDepth(null));
        assertNull(MultiLevelExtractor.toDepth("deep"));
    }

    @Test
    public void sameDepthComparesStoredValueWhateverItsType() {
        assertTrue(MultiLevelExtractor.isSameDepth("3", 3));
        assertTrue(MultiLevelExtractor.isSameDepth(3, 3));
        assertFalse(MultiLevelExtractor.isSameDepth("1", 3));
        assertFalse(MultiLevelExtractor.isSameDepth(null, 0));
    }

    @Test
    public void pageModeExtractsTheRequestedPageAcrossLevels() {
        DataListFilter dataListFilter = createFilterWithDepth();
        dataListFilter.getPagination().setPageSize(4);
        dataListFilter.getPagination().setPage(2);

        assertEquals(Arrays.asList("c", "c1"), extractRows(dataListFilter));
    }

    @Test
    public void explicitWindowTakesPrecedenceAcrossLevels() {
        DataListFilter dataListFilter = createFilterWithDepth();
        dataListFilter.getPagination().setPageSize(4);
        dataListFilter.getPagination().setPage(2);
        dataListFilter.getPagination().setStartIndex(1);
        dataListFilter.getPagination().setMaxItems(3);

        assertEquals(Arrays.asList("a1", "a2", "b"), extractRows(dataListFilter));
    }

    @Test
    public void windowBeyondTheEndExtractsNoRowButKeepsTheTotal() {
        DataListFilter dataListFilter = createFilterWithDepth();
        dataListFilter.getPagination().setStartIndex(20);
        dataListFilter.getPagination().setMaxItems(5);

        PaginatedExtractedItems extractedItems = extract(dataListFilter);

        assertTrue(extractedItems.getPageItems().isEmpty());
        assertEquals(FLATTENED_ROWS.size(), extractedItems.getFullListSize());
    }

    private List<String> extractRows(DataListFilter dataListFilter) {
        List<String> rows = new ArrayList<>();
        for (Map<String, Object> item : extract(dataListFilter).getPageItems()) {
            rows.add(((String) item.get(AbstractDataListExtractor.PROP_NODE)).substring(ROW_PREFIX.length()));
        }
        return rows;
    }

    private PaginatedExtractedItems extract(DataListFilter dataListFilter) {
        when(paginatedSearchCache.getSearchMultiLevelResults(any())).thenReturn(createTwoLevelTree());
        try (MockedStatic<AlfrescoTransactionSupport> transactionSupport = mockStatic(AlfrescoTransactionSupport.class);
                MockedStatic<AuthenticationUtil> authenticationUtil = mockStatic(AuthenticationUtil.class)) {
            transactionSupport.when(AlfrescoTransactionSupport::getTransactionReadState).thenReturn(TxnReadState.TXN_READ_ONLY);
            authenticationUtil.when(AuthenticationUtil::getFullyAuthenticatedUser).thenReturn(USER_NAME);
            return extractor.extract(dataListFilter, Collections.emptyList());
        }
    }

    private MultiLevelListData createTwoLevelTree() {
        MultiLevelListData root = new MultiLevelListData(ENTITY_NODE_REF, 0);
        MultiLevelListData levelA = addRow(root, "a", 1);
        addRow(levelA, "a1", 2);
        addRow(levelA, "a2", 2);
        addRow(root, "b", 1);
        addRow(addRow(root, "c", 1), "c1", 2);
        return root;
    }

    private MultiLevelListData addRow(MultiLevelListData parent, String id, int depth) {
        MultiLevelListData row = new MultiLevelListData(ENTITY_NODE_REF, depth);
        parent.getTree().put(new NodeRef(ROW_PREFIX + id), row);
        return row;
    }

    private NodeService nodeServiceReturningListType() {
        NodeService nodeService = mock(NodeService.class);
        when(nodeService.getType(any())).thenReturn(ING_LIST_TYPE);
        return nodeService;
    }

    private PermissionService permissionServiceAllowingRead() {
        PermissionService permissionService = mock(PermissionService.class);
        when(permissionService.hasReadPermission(any())).thenReturn(AccessStatus.ALLOWED);
        return permissionService;
    }

    /**
     * Extractor reducing a row to its node reference, so that the tests observe which rows fall in the window.
     */
    private static class RowRecordingExtractor extends MultiLevelExtractor {

        @Override
        public Map<String, Object> extractJSON(NodeRef nodeRef, List<AttributeExtractorStructure> metadataFields, Map<String, Object> props,
                Map<NodeRef, Map<String, Object>> cache) {
            Map<String, Object> row = new HashMap<>();
            row.put(PROP_NODE, nodeRef.toString());
            return row;
        }

        @Override
        protected boolean computeRowWriteAccess(DataListFilter dataListFilter, NodeRef itemNodeRef) {
            return true;
        }
    }

    private void extractInTransaction(TxnReadState readState) {
        try (MockedStatic<AlfrescoTransactionSupport> transactionSupport = mockStatic(AlfrescoTransactionSupport.class);
                MockedStatic<AuthenticationUtil> authenticationUtil = mockStatic(AuthenticationUtil.class)) {
            transactionSupport.when(AlfrescoTransactionSupport::getTransactionReadState).thenReturn(readState);
            authenticationUtil.when(AuthenticationUtil::getFullyAuthenticatedUser).thenReturn(USER_NAME);
            extractor.extract(createFilterWithDepth(), Collections.emptyList());
        }
    }

    private DataListFilter createFilterWithDepth() {
        DataListFilter dataListFilter = new DataListFilter();
        dataListFilter.setDataType(ING_LIST_TYPE);
        dataListFilter.setEntityNodeRefs(Collections.singletonList(ENTITY_NODE_REF));
        Map<String, String> criteriaMap = new HashMap<>();
        criteriaMap.put(DataListFilter.PROP_DEPTH_LEVEL, "0");
        dataListFilter.setCriteriaMap(criteriaMap);
        return dataListFilter;
    }
}
