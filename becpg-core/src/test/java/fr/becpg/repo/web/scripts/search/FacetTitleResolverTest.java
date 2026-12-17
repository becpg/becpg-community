package fr.becpg.repo.web.scripts.search;

import static org.junit.Assert.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.alfresco.model.ContentModel;
import org.junit.Test;

/**
 * Unit tests of the facet titles given by {@link FacetTitleResolver}.
 */
public class FacetTitleResolverTest {

	private static final String CREATOR_KEY = "faceted-search.facet-menu.facet.creator";
	private static final String CUSTOM_KEY = "custom.facet.title";
	private static final String FIELD_TITLE = "Created by";

	private final FacetTitleResolver resolver = new FacetTitleResolver(key -> Optional.ofNullable(Map.of(CREATOR_KEY, "Creator").get(key)),
			field -> FIELD_TITLE);

	private static SearchFacetRequest facet(String displayName) {
		return new SearchFacetRequest(ContentModel.PROP_CREATOR, FacetKind.VALUES, displayName, 5, 1, List.of());
	}

	@Test
	public void aFacetWithoutDisplayNameTakesTheTitleOfItsField() {
		assertEquals(new FacetTitleResolver.FacetTitle(FIELD_TITLE, ""), resolver.titleOf(facet("")));
	}

	@Test
	public void aKnownMessageKeyIsTranslated() {
		assertEquals(new FacetTitleResolver.FacetTitle("Creator", ""), resolver.titleOf(facet(CREATOR_KEY)));
	}

	@Test
	public void aTextIsShownAsIs() {
		assertEquals(new FacetTitleResolver.FacetTitle("Effective From", ""), resolver.titleOf(facet("Effective From")));
	}

	@Test
	public void anUnknownMessageKeyIsLeftToTheSearchPageWithTheFieldTitleAsFallback() {
		assertEquals(new FacetTitleResolver.FacetTitle(FIELD_TITLE, CUSTOM_KEY), resolver.titleOf(facet(CUSTOM_KEY)));
	}
}
