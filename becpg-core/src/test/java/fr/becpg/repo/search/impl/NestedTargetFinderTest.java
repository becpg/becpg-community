package fr.becpg.repo.search.impl;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Answers;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.search.index.IndexCondition;

/**
 * Unit tests of the clauses {@link NestedTargetFinder} puts on the query of the association targets.
 */
public class NestedTargetFinderTest {

    private static final String BCPG_PREFIX = "bcpg";
    private static final String NODE_A = "workspace://SpacesStore/a";
    private static final String NODE_B = "workspace://SpacesStore/b";
    private static final QName LEGAL_NAME = QName.createQName(BeCPGModel.BECPG_URI, "legalName");
    private static final QName PLANTS = QName.createQName(BeCPGModel.BECPG_URI, "plants");
    private static final QName ALLERGEN_LIST = QName.createQName(BeCPGModel.BECPG_URI, "allergenList");

    private final NamespaceService namespaceService = mock(NamespaceService.class);
    private final EntityDictionaryService entityDictionaryService = mock(EntityDictionaryService.class);
    private final BeCPGQueryBuilder query = mock(BeCPGQueryBuilder.class, Answers.RETURNS_SELF);
    private final NestedTargetFinder finder = new NestedTargetFinder(entityDictionaryService, namespaceService);

    @Before
    public void setUp() {
        when(namespaceService.getNamespaceURI(BCPG_PREFIX)).thenReturn(BeCPGModel.BECPG_URI);
        when(namespaceService.getPrefixes(BeCPGModel.BECPG_URI)).thenReturn(List.of(BCPG_PREFIX));
    }

    @Test
    public void rangeKeepsItsBoundsAndOpensAnEmptySide() {
        finder.addCriterion(query, "bcpg:legalName", "10..");

        verify(query).andBetween(LEGAL_NAME, "10", "MAX");
    }

    @Test
    public void caretIsAPrefix() {
        finder.addCriterion(query, "bcpg:legalName", "^Acme");

        verify(query).andPropQuery(LEGAL_NAME, "Acme*");
    }

    @Test
    public void aPropertyIsMatchedAsAPhrase() {
        finder.addCriterion(query, "bcpg:legalName", "Acme Foods");

        verify(query).andPropQuery(LEGAL_NAME, "\"Acme Foods\"");
    }

    @Test
    public void aWildcardIsKept() {
        finder.addCriterion(query, "bcpg:legalName", "Acme*");

        verify(query).andPropQuery(LEGAL_NAME, "Acme*");
    }

    @Test
    public void anAssociationIsATermsConditionOnItsField() {
        when(entityDictionaryService.getAssociation(PLANTS)).thenReturn(mock(AssociationDefinition.class));

        finder.addCriterion(query, "bcpg:plants", NODE_A + "," + NODE_B);

        verify(query).andIndexCondition(IndexCondition.terms("bcpg%3Aplants", List.of(NODE_A, NODE_B)));
    }

    @Test
    public void aDataListPathAsksOneLineOfTheTarget() {
        when(entityDictionaryService.isSubClass(ALLERGEN_LIST, BeCPGModel.TYPE_ENTITYLIST_ITEM)).thenReturn(true);

        finder.addCriterion(query, "bcpg:allergenList|bcpg:allergenListAllergen", NODE_A);

        verify(query).andNested(ALLERGEN_LIST, List.of(IndexCondition.terms("bcpg%3AallergenListAllergen", List.of(NODE_A))));
    }
}
