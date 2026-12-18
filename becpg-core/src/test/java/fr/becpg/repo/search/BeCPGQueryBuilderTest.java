package fr.becpg.repo.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Test;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.search.index.IndexClosure;

/**
 * Unit tests for the queries {@link BeCPGQueryBuilder} sends to the database engine.
 */
public class BeCPGQueryBuilderTest {

	private static final String CODE = "PF-1";
	private static final String SUPPLIERS = "bcpg:suppliers";
	private static final String SUPPLIERS_TITLE = "Suppliers";
	private static final String COUNTRY = "Country";
	private static final int LIMIT = 2000;
	private static final String QUOTED_VALUE = "\"R-C\u0153ur\" reusable packaging";
	private static final NodeRef NODE_REF = new NodeRef("workspace://SpacesStore/2bd2bc27-7c5b-4d9a-9b55-3c0f4a8f0e11");

	@Test
	public void buildsAnFtsQueryInDatabase() {
		String query = BeCPGQueryBuilder.createQuery().ofType(BeCPGModel.TYPE_ENTITY_V2).andPropEquals(BeCPGModel.PROP_CODE, CODE).inDB()
				.toString();

		assertFalse(query.contains("SELECT"));
		assertTrue(query.contains("TYPE:\"" + BeCPGModel.TYPE_ENTITY_V2 + "\""));
		assertTrue(query.contains("=" + BeCPGModel.PROP_CODE + ":\"" + CODE + "\""));
	}

	@Test
	public void escapesTheQuotesOfAnExactValue() {
		String query = BeCPGQueryBuilder.createQuery().ofType(BeCPGModel.TYPE_LIST_VALUE)
				.andPropEquals(BeCPGModel.PROP_LV_VALUE, QUOTED_VALUE).inDB().toString();

		assertTrue(query.contains("=" + BeCPGModel.PROP_LV_VALUE + ":\"\\\"R-C\u0153ur\\\" reusable packaging\""));
	}

	@Test
	public void keepsAValueWithoutQuotesUnchanged() {
		assertEquals(CODE, BeCPGQueryBuilder.escapeQuotes(CODE));
	}

	@Test
	public void testsNullOrUnsetWithIsNullOnlyInDatabase() {
		String query = BeCPGQueryBuilder.createQuery().ofType(BeCPGModel.TYPE_ENTITY_V2).isNullOrUnset(BeCPGModel.PROP_SORT).inDB().toString();

		assertTrue(query.contains("ISNULL:\"" + BeCPGModel.PROP_SORT + "\""));
		assertFalse(query.contains("ISUNSET"));
	}

	@Test
	public void keepsIsUnsetOutsideDatabase() {
		String query = BeCPGQueryBuilder.createQuery().ofType(BeCPGModel.TYPE_ENTITY_V2).isNullOrUnset(BeCPGModel.PROP_SORT).toString();

		assertTrue(query.contains("ISUNSET:\"" + BeCPGModel.PROP_SORT + "\""));
	}

	@Test
	public void keepsIdsInTheDatabaseQuery() {
		String query = BeCPGQueryBuilder.createQuery().andID(NODE_REF).inDB().toString();

		assertTrue(query.contains("ID:\"" + NODE_REF + "\""));
	}

	@Test
	public void excludesIdsInTheDatabaseQuery() {
		String query = BeCPGQueryBuilder.createQuery().ofType(BeCPGModel.TYPE_ENTITY_V2).andNotID(NODE_REF).inDB().toString();

		assertTrue(query.contains("-=ID:\"" + NODE_REF + "\""));
	}

	@Test
	public void indexConditionsAreRefusedWithoutTheElasticsearchSubsystem() {
		BeCPGQueryBuilder query = BeCPGQueryBuilder.createQuery().ofType(BeCPGModel.TYPE_ENTITY_V2).andWhereUsed(IndexClosure.WUSED_COMPO, List.of(NODE_REF));

		assertFalse(BeCPGQueryBuilder.isIndexQuerySupported());
		assertThrows(IllegalStateException.class, query::list);
	}

	@Test
	public void indexConditionsLeaveTheAftsQueryUnchanged() {
		String query = BeCPGQueryBuilder.createQuery().ofType(BeCPGModel.TYPE_ENTITY_V2).andWhereUsed(IndexClosure.WUSED_COMPO, List.of(NODE_REF)).toString();

		assertFalse(query.contains(IndexClosure.WUSED_COMPO.field()));
	}

	@Test
	public void keepsTheSameWarningOnce() {
		BeCPGQueryBuilder query = BeCPGQueryBuilder.createQuery().addWarning(truncationWarning()).addWarning(truncationWarning());

		assertEquals(List.of(truncationWarning()), query.getWarnings());
	}

	@Test
	public void aCopyKeepsTheWarnings() {
		BeCPGQueryBuilder query = BeCPGQueryBuilder.createQuery().addWarning(truncationWarning());

		assertEquals(List.of(truncationWarning()), query.clone().getWarnings());
	}

	@Test
	public void aNewQueryHasNoWarning() {
		assertTrue(BeCPGQueryBuilder.createQuery().getWarnings().isEmpty());
	}

	private static SearchWarning truncationWarning() {
		return SearchWarning.nestedTargetsTruncated(new SearchWarning.Label(SUPPLIERS, SUPPLIERS_TITLE), COUNTRY, LIMIT);
	}
}
