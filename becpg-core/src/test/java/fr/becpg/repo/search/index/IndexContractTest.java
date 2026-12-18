package fr.becpg.repo.search.index;

import static org.junit.Assert.assertEquals;

import org.alfresco.service.namespace.DynamicNamespacePrefixResolver;
import org.alfresco.service.namespace.QName;
import org.junit.Test;

import fr.becpg.model.BeCPGModel;

/**
 * Unit tests of the field names of {@link IndexContract}.
 */
public class IndexContractTest {

    private static final String BCPG_PREFIX = "bcpg";

    @Test
    public void aPropertyFieldIsItsEncodedPrefixedName() {
        DynamicNamespacePrefixResolver namespaceResolver = new DynamicNamespacePrefixResolver();
        namespaceResolver.registerNamespace(BCPG_PREFIX, BeCPGModel.BECPG_URI);

        assertEquals("bcpg%3Asuppliers", IndexContract.field(QName.createQName(BeCPGModel.BECPG_URI, "suppliers"), namespaceResolver));
    }

    @Test
    public void aDataListIsNestedUnderTheLocalNameOfItsItemType() {
        String path = IndexContract.nestedPath(QName.createQName(BeCPGModel.BECPG_URI, "ingList"));

        assertEquals("dl_ingList", path);
        assertEquals("dl_ingList.bcpg%3AingListIng", IndexContract.nestedField(path, "bcpg%3AingListIng"));
    }

    @Test
    public void theTieBreakerIsTheEncodedNodeDbid() {
        assertEquals("sys%3Anode%2Ddbid", IndexContract.NODE_DBID_FIELD);
    }
}
