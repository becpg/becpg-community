package fr.becpg.repo.product.formulation.ecobalyse;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.PLMModel;
import fr.becpg.repo.cache.BeCPGCacheService;
import fr.becpg.repo.product.data.RawMaterialData;
import fr.becpg.repo.product.data.productList.LCAListDataItem;
import fr.becpg.repo.product.formulation.lca.LCADatabaseService;
import fr.becpg.repo.product.formulation.lca.plugin.EcobalyseLCADatabasePlugin;

/**
 * Unit tests of the choice of the impacts a component brings to the formulation.
 */
public class EcobalyseImpactProviderTest {

	private static final NodeRef COMPONENT = new NodeRef("workspace://SpacesStore/component");

	private static final NodeRef DATABASE = new NodeRef("workspace://SpacesStore/ecobalyse-database");

	private static final NodeRef OTHER_DATABASE = new NodeRef("workspace://SpacesStore/other-ecobalyse-database");

	private static final NodeRef CLIMATE_CHANGE = new NodeRef("workspace://SpacesStore/climate-change");

	private static final String ALIAS = "soft-wheat-fr";

	private static final String ID = "38788025-a65e-4edf-a92f-aab0b89b0d61";

	private static final String LABEL = "Soft wheat FR";

	private final NodeService nodeService = mock(NodeService.class);

	private final EcobalyseIngredientService ecobalyseIngredientService = mock(EcobalyseIngredientService.class);

	private final LCADatabaseService lcaDatabaseService = mock(LCADatabaseService.class);

	private final BeCPGCacheService cacheService = mock(BeCPGCacheService.class);

	private final EcobalyseImpactProvider provider = new EcobalyseImpactProvider();

	private final RawMaterialData component = new RawMaterialData();

	@Before
	public void setUp() {
		provider.setNodeService(nodeService);
		provider.setEcobalyseIngredientService(ecobalyseIngredientService);
		provider.setLcaDatabaseService(lcaDatabaseService);
		provider.setBeCPGCacheService(cacheService);
		when(cacheService.getFromTransactionCache(anyString(), anyString(), any()))
				.thenAnswer(invocation -> ((Supplier<?>) invocation.getArgument(2)).get());

		component.setNodeRef(COMPONENT);
		component.setLcaList(new ArrayList<>());

		when(ecobalyseIngredientService.findByCode(any()))
				.thenReturn(Optional.of(EcobalyseIngredient.builder().withIdentity(ID, ALIAS, LABEL).build()));
		when(lcaDatabaseService.findDatabases(EcobalyseLCADatabasePlugin.METHOD)).thenReturn(List.of(DATABASE));
		when(lcaDatabaseService.findLCAList(eq(DATABASE), anyList())).thenReturn(impacts());
	}

	@Test
	public void enteredLcaListIsKept() {
		givenCode(ALIAS);
		component.getLcaList().add(impact(2d));

		List<LCAListDataItem> lcaList = provider.getLcaList(component);

		assertSame(component.getLcaList(), lcaList);
		verify(lcaDatabaseService, never()).findDatabases(any());
	}

	@Test
	public void emptyLcaListTakesTheImpactsOfTheEcobalyseCode() {
		givenCode(ALIAS);

		List<LCAListDataItem> lcaList = provider.getLcaList(component);

		assertEquals(1, lcaList.size());
		assertEquals(CLIMATE_CHANGE, lcaList.get(0).getLca());
	}

	@Test
	public void templateLinesWithoutValueTakeTheImpactsOfTheEcobalyseCode() {
		givenCode(ALIAS);
		LCAListDataItem templateLine = new LCAListDataItem();
		templateLine.setLca(CLIMATE_CHANGE);
		component.getLcaList().add(templateLine);

		List<LCAListDataItem> lcaList = provider.getLcaList(component);

		assertEquals(1.2d, lcaList.get(0).getValue(), 0d);
	}

	@Test
	public void templateLinesAtZeroTakeTheImpactsOfTheEcobalyseCode() {
		givenCode(ALIAS);
		component.getLcaList().add(impact(0d));

		List<LCAListDataItem> lcaList = provider.getLcaList(component);

		assertEquals(1.2d, lcaList.get(0).getValue(), 0d);
	}

	@Test
	public void componentWithoutLcaListDatalistTakesTheImpactsOfItsCode() {
		givenCode(ALIAS);
		component.setLcaList(null);

		assertEquals(1, provider.getLcaList(component).size());
	}

	@Test
	public void componentWithoutCodeKeepsItsEmptyList() {
		givenCode("  ");

		assertSame(component.getLcaList(), provider.getLcaList(component));
		verify(lcaDatabaseService, never()).findDatabases(any());
	}

	@Test
	public void codeMissingFromTheDatabasesKeepsTheEmptyList() {
		givenCode(ALIAS);
		when(lcaDatabaseService.findLCAList(eq(DATABASE), anyList())).thenReturn(new ArrayList<>());

		assertSame(component.getLcaList(), provider.getLcaList(component));
	}

	@Test
	public void codeMissingFromTheDatabasesIsReportedThroughTheTransactionCache() {
		givenCode(ALIAS);
		when(lcaDatabaseService.findLCAList(eq(DATABASE), anyList())).thenReturn(new ArrayList<>());

		provider.getLcaList(component);

		verify(cacheService, times(1)).getFromTransactionCache(anyString(), eq(ALIAS), any());
	}

	@Test
	public void resolvedCodeIsNotReported() {
		givenCode(ALIAS);

		provider.getLcaList(component);

		verify(cacheService, never()).getFromTransactionCache(anyString(), anyString(), any());
	}

	@Test
	public void nextDatabaseIsReadWhenTheFirstMissesTheIngredient() {
		givenCode(ALIAS);
		when(lcaDatabaseService.findDatabases(EcobalyseLCADatabasePlugin.METHOD)).thenReturn(List.of(OTHER_DATABASE, DATABASE));
		when(lcaDatabaseService.findLCAList(eq(OTHER_DATABASE), anyList())).thenReturn(new ArrayList<>());

		assertEquals(1, provider.getLcaList(component).size());
	}

	@Test
	public void labelCodeIsLookedUpByIdentifierAliasAndName() {
		givenCode(LABEL);

		provider.getLcaList(component);

		verify(lcaDatabaseService).findLCAList(DATABASE, List.of(LABEL, ID, ALIAS));
	}

	@Test
	public void unresolvedCodeIsLookedUpAsEntered() {
		when(ecobalyseIngredientService.findByCode(any())).thenReturn(Optional.empty());

		assertEquals(List.of("custom-entry"), provider.lookupKeys("custom-entry"));
	}

	@Test
	public void componentNotYetSavedKeepsItsList() {
		component.setNodeRef(null);
		component.setLcaList(null);

		assertNull(provider.getLcaList(component));
	}

	private void givenCode(String code) {
		when(nodeService.getProperty(COMPONENT, PLMModel.PROP_ECOBALYSE_CODE)).thenReturn(code);
	}

	private List<LCAListDataItem> impacts() {
		List<LCAListDataItem> impacts = new ArrayList<>();
		impacts.add(impact(1.2d));
		return impacts;
	}

	private LCAListDataItem impact(double value) {
		LCAListDataItem item = new LCAListDataItem();
		item.setLca(CLIMATE_CHANGE);
		item.setValue(value);
		return item;
	}

}
