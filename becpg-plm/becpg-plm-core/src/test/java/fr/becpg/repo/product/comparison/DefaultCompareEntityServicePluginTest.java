package fr.becpg.repo.product.comparison;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.QName;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.BeCPGModel;

/**
 * Unit tests of the key used to match multi-level datalist items in the comparison report.
 */
public class DefaultCompareEntityServicePluginTest {

	private static final QName PIVOT = QName.createQName(BeCPGModel.BECPG_URI, "pivotTest");
	private static final QName EMPTY_LIST_PROPERTY = QName.createQName(BeCPGModel.BECPG_URI, "emptyListTest");
	private static final QName FILLED_LIST_PROPERTY = QName.createQName(BeCPGModel.BECPG_URI, "filledListTest");

	private static final NodeRef CHILD = new NodeRef("workspace://SpacesStore/child");
	private static final NodeRef PARENT = new NodeRef("workspace://SpacesStore/parent");
	private static final NodeRef ROOT = new NodeRef("workspace://SpacesStore/root");

	private NodeService nodeService;
	private DefaultCompareEntityServicePlugin plugin;

	@Before
	public void setUp() {
		nodeService = mock(NodeService.class);
		DictionaryService dictionaryService = mock(DictionaryService.class);
		when(dictionaryService.getProperty(PIVOT)).thenReturn(mock(PropertyDefinition.class));
		plugin = new DefaultCompareEntityServicePlugin(null, null, nodeService, dictionaryService, null, null, null, null, null, null, null,
				null);
	}

	@Test
	public void keyIncludesParentLevels() {
		givenItem(CHILD, "child", PARENT);
		givenItem(PARENT, "parent", ROOT);
		givenItem(ROOT, "root", null);

		assertEquals("child|parent|root", plugin.getKeyFromPivots(CHILD, List.of(PIVOT)));
	}

	@Test
	public void cyclicParentLevelsDoNotRecurseForever() {
		givenItem(CHILD, "child", PARENT);
		givenItem(PARENT, "parent", CHILD);

		assertEquals("child|parent", plugin.getKeyFromPivots(CHILD, List.of(PIVOT)));
	}

	@Test
	public void itemThatIsItsOwnParentIsKeyedOnce() {
		givenItem(CHILD, "child", CHILD);

		assertEquals("child", plugin.getKeyFromPivots(CHILD, List.of(PIVOT)));
	}

	@Test
	public void emptyMultiValuedPropertyComparesAsUnset() {
		Map<QName, Serializable> properties = new HashMap<>();
		properties.put(EMPTY_LIST_PROPERTY, new ArrayList<NodeRef>());
		properties.put(FILLED_LIST_PROPERTY, new ArrayList<>(List.of(CHILD)));
		properties.put(PIVOT, "value");

		Map<QName, Serializable> filtered = DefaultCompareEntityServicePlugin.withoutEmptyCollections(properties);

		assertEquals(Set.of(FILLED_LIST_PROPERTY, PIVOT), filtered.keySet());
	}

	private void givenItem(NodeRef item, String pivotValue, NodeRef parentLevel) {
		when(nodeService.getProperty(item, PIVOT)).thenReturn(pivotValue);
		when(nodeService.hasAspect(item, BeCPGModel.ASPECT_DEPTH_LEVEL)).thenReturn(true);
		when(nodeService.getProperty(item, BeCPGModel.PROP_PARENT_LEVEL)).thenReturn(parentLevel);
	}
}
