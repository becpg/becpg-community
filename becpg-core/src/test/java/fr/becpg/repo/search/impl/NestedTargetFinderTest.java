package fr.becpg.repo.search.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.ClassDefinition;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Answers;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.search.SearchWarning;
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
    private static final QName SUPPLIERS = QName.createQName(BeCPGModel.BECPG_URI, "suppliers");
    private static final QName SUPPLIER = QName.createQName(BeCPGModel.BECPG_URI, "supplier");
    private static final String SUPPLIERS_TITLE = "Suppliers";
    private static final String PLANTS_TITLE = "Plants";
    private static final String LEGAL_NAME_TITLE = "Legal name";
    private static final String LEGAL_NAME_KEY = "bcpg:legalName";
    private static final String ACME = "Acme";
    private static final int CAP = 2000;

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

    @Test
    public void theLookupAsksOneTargetMoreThanTheCap() {
        NestedTargetFinder lookup = finderReturning(query);
        when(query.list()).thenReturn(nodes(3));

        lookup.findTargets(SUPPLIERS, Map.of(LEGAL_NAME_KEY, ACME));

        verify(query).maxResults(CAP + 1);
    }

    @Test
    public void targetsUpToTheCapAreCompleteWithoutWarning() {
        NestedTargetFinder lookup = finderReturning(query);
        when(query.list()).thenReturn(nodes(CAP));

        NestedTargets targets = lookup.findTargets(SUPPLIERS, Map.of(LEGAL_NAME_KEY, ACME));

        assertEquals(CAP, targets.targets().size());
        assertTrue(targets.warnings().isEmpty());
    }

    @Test
    public void targetsOverTheCapAreCutToTheCap() {
        NestedTargetFinder lookup = finderReturning(query);
        when(query.list()).thenReturn(nodes(CAP + 1));

        NestedTargets targets = lookup.findTargets(SUPPLIERS, Map.of(LEGAL_NAME_KEY, ACME));

        assertEquals(CAP, targets.targets().size());
    }

    @Test
    public void targetsOverTheCapRaiseATruncationWarningNamingTheAssociationAndTheCriteria() {
        NestedTargetFinder lookup = finderReturning(query);
        when(query.list()).thenReturn(nodes(CAP + 1));

        NestedTargets targets = lookup.findTargets(SUPPLIERS, Map.of(LEGAL_NAME_KEY, ACME));

        SearchWarning expected = SearchWarning.nestedTargetsTruncated(new SearchWarning.Label("bcpg:suppliers", SUPPLIERS_TITLE), LEGAL_NAME_TITLE, CAP);
        assertEquals(List.of(expected), targets.warnings());
    }

    @Test
    public void aTruncatedLookupOfAPathWarnsTheEnclosingQuery() {
        BeCPGQueryBuilder pathQuery = mock(BeCPGQueryBuilder.class, Answers.RETURNS_SELF);
        NestedTargetFinder lookup = finderReturning(pathQuery);
        AssociationDefinition plants = association(PLANTS_TITLE, SUPPLIER);
        when(entityDictionaryService.getAssociation(PLANTS)).thenReturn(plants);
        when(pathQuery.list()).thenReturn(nodes(CAP + 1));

        lookup.addCriterion(query, "bcpg:plants|bcpg:legalName", ACME);

        verify(query).addWarning(argThat(warning -> PLANTS_TITLE.equals(warning.field().title()) && warning.limit() == CAP));
    }

    @Test
    public void theWarningsOfTheTargetQueryAreKept() {
        NestedTargetFinder lookup = finderReturning(query);
        SearchWarning pathWarning = SearchWarning.nestedTargetsTruncated(new SearchWarning.Label("bcpg:plants", PLANTS_TITLE), LEGAL_NAME_TITLE, CAP);
        when(query.list()).thenReturn(nodes(1));
        when(query.getWarnings()).thenReturn(List.of(pathWarning));

        NestedTargets targets = lookup.findTargets(SUPPLIERS, Map.of(LEGAL_NAME_KEY, ACME));

        assertEquals(List.of(pathWarning), targets.warnings());
    }

    @Test
    public void criteriaTitlesFallBackOnTheNameAndJoinThePaths() {
        PropertyDefinition legalName = mock(PropertyDefinition.class);
        when(entityDictionaryService.getProperty(LEGAL_NAME)).thenReturn(legalName);
        when(entityDictionaryService.getTitle(legalName, null)).thenReturn(LEGAL_NAME_TITLE);

        assertEquals("bcpg:plants > " + LEGAL_NAME_TITLE, finder.criteriaTitles(Map.of("bcpg:plants|bcpg:legalName", ACME)));
    }

    private NestedTargetFinder finderReturning(BeCPGQueryBuilder targetQuery) {
        AssociationDefinition suppliers = association(SUPPLIERS_TITLE, SUPPLIER);
        when(entityDictionaryService.getAssociation(SUPPLIERS)).thenReturn(suppliers);
        PropertyDefinition legalName = mock(PropertyDefinition.class);
        when(entityDictionaryService.getProperty(LEGAL_NAME)).thenReturn(legalName);
        when(entityDictionaryService.getTitle(legalName, null)).thenReturn(LEGAL_NAME_TITLE);
        NestedTargetFinder lookup = spy(finder);
        doReturn(targetQuery).when(lookup).newQuery();
        return lookup;
    }

    private AssociationDefinition association(String title, QName targetType) {
        AssociationDefinition definition = mock(AssociationDefinition.class);
        ClassDefinition targetClass = mock(ClassDefinition.class);
        when(targetClass.getName()).thenReturn(targetType);
        when(definition.getTargetClass()).thenReturn(targetClass);
        when(entityDictionaryService.getTitle(definition, null)).thenReturn(title);
        return definition;
    }

    private static List<NodeRef> nodes(int count) {
        List<NodeRef> nodes = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            nodes.add(new NodeRef("workspace://SpacesStore/target" + i));
        }
        return nodes;
    }
}
