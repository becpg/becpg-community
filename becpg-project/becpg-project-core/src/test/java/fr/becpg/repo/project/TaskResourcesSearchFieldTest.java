package fr.becpg.repo.project;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mockStatic;

import org.junit.Test;
import org.mockito.MockedStatic;

import fr.becpg.model.ProjectModel;
import fr.becpg.repo.search.BeCPGQueryBuilder;

/**
 * The Kanban "my tasks" filter and the workload search the resources association on OpenSearch and its mirror property
 * on Solr.
 */
public class TaskResourcesSearchFieldTest {

	@Test
	public void onTheIndexTheResourcesAssociationIsSearched() {
		try (MockedStatic<BeCPGQueryBuilder> builder = mockStatic(BeCPGQueryBuilder.class)) {
			builder.when(BeCPGQueryBuilder::isIndexQuerySupported).thenReturn(true);

			assertEquals(ProjectModel.ASSOC_TL_RESOURCES, TaskResourcesSearchField.get());
		}
	}

	@SuppressWarnings("removal")
	@Test
	public void onSolrTheMirrorPropertyIsSearched() {
		try (MockedStatic<BeCPGQueryBuilder> builder = mockStatic(BeCPGQueryBuilder.class)) {
			builder.when(BeCPGQueryBuilder::isIndexQuerySupported).thenReturn(false);

			assertEquals(ProjectModel.PROP_TL_RESOURCES_ASSOC_INDEX, TaskResourcesSearchField.get());
		}
	}
}
