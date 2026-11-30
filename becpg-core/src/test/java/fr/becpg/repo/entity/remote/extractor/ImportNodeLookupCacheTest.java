package fr.becpg.repo.entity.remote.extractor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.service.namespace.QName;
import org.junit.Test;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.entity.remote.extractor.ImportNodeLookupCache.TargetKey;

/**
 * Unit tests for {@link ImportNodeLookupCache}.
 */
public class ImportNodeLookupCacheTest {

    private static final String NUTS_PATH = "/app:company_home/cm:System/cm:Characts/bcpg:entityLists/cm:Nuts";

    private static final String ALLERGENS_PATH = "/app:company_home/cm:System/cm:Characts/bcpg:entityLists/cm:Allergens";

    private static final QName TYPE_NUT = QName.createQName(BeCPGModel.BECPG_URI, "nut");

    private static final QName TYPE_ALLERGEN = QName.createQName(BeCPGModel.BECPG_URI, "allergen");

    private static final String ENERGY = "Energie kcal";

    private static final String PROTEINS = "Proteines";

    private static final NodeRef NUTS_FOLDER = nodeRef("nuts-folder");

    private static final NodeRef ALLERGENS_FOLDER = nodeRef("allergens-folder");

    private static final NodeRef ENERGY_NUT = nodeRef("energy");

    private static final NodeRef RECREATED_NUT = nodeRef("energy-recreated");

    private final Set<NodeRef> deletedNodes = new HashSet<>();

    private final List<Object> lookups = new ArrayList<>();

    private final ImportNodeLookupCache cache = new ImportNodeLookupCache(nodeRef -> !deletedNodes.contains(nodeRef));

    @Test
    public void resolvesAPathOnlyOnce() {
        cache.resolvePath(NUTS_PATH, pathResolver(NUTS_FOLDER));

        NodeRef second = cache.resolvePath(NUTS_PATH, pathResolver(ALLERGENS_FOLDER));

        assertEquals(NUTS_FOLDER, second);
        assertEquals(1, lookups.size());
    }

    @Test
    public void resolvesEachPathOnItsOwn() {
        cache.resolvePath(NUTS_PATH, pathResolver(NUTS_FOLDER));

        NodeRef allergens = cache.resolvePath(ALLERGENS_PATH, pathResolver(ALLERGENS_FOLDER));

        assertEquals(ALLERGENS_FOLDER, allergens);
        assertEquals(List.of(NUTS_PATH, ALLERGENS_PATH), lookups);
    }

    @Test
    public void looksAMissingPathUpAgain() {
        NodeRef first = cache.resolvePath(NUTS_PATH, pathResolver(null));

        NodeRef second = cache.resolvePath(NUTS_PATH, pathResolver(NUTS_FOLDER));

        assertNull(first);
        assertEquals(NUTS_FOLDER, second);
        assertEquals(2, lookups.size());
    }

    @Test
    public void looksADeletedNodeUpAgain() {
        cache.resolvePath(NUTS_PATH, pathResolver(NUTS_FOLDER));
        deletedNodes.add(NUTS_FOLDER);

        NodeRef second = cache.resolvePath(NUTS_PATH, pathResolver(ALLERGENS_FOLDER));

        assertEquals(ALLERGENS_FOLDER, second);
        assertEquals(2, lookups.size());
    }

    @Test
    public void forgetsADeletedNodeThatIsNotFoundAnymore() {
        cache.resolvePath(NUTS_PATH, pathResolver(NUTS_FOLDER));
        deletedNodes.add(NUTS_FOLDER);
        cache.resolvePath(NUTS_PATH, pathResolver(null));
        deletedNodes.clear();

        NodeRef third = cache.resolvePath(NUTS_PATH, pathResolver(null));

        assertNull(third);
    }

    @Test
    public void findsTheSameTargetOnlyOnce() {
        findTarget(target(TYPE_NUT, NUTS_FOLDER, ENERGY), ENERGY_NUT);

        NodeRef second = findTarget(target(TYPE_NUT, NUTS_FOLDER, ENERGY), RECREATED_NUT);

        assertEquals(ENERGY_NUT, second);
        assertEquals(1, lookups.size());
    }

    @Test
    public void looksAMissingTargetUpAgain() {
        findTarget(target(TYPE_NUT, NUTS_FOLDER, ENERGY), null);

        NodeRef second = findTarget(target(TYPE_NUT, NUTS_FOLDER, ENERGY), ENERGY_NUT);

        assertEquals(ENERGY_NUT, second);
    }

    @Test
    public void tellsTargetsApartByPropertyValue() {
        findTarget(target(TYPE_NUT, NUTS_FOLDER, ENERGY), ENERGY_NUT);

        NodeRef proteins = findTarget(target(TYPE_NUT, NUTS_FOLDER, PROTEINS), RECREATED_NUT);

        assertEquals(RECREATED_NUT, proteins);
    }

    @Test
    public void tellsTargetsApartByType() {
        findTarget(target(TYPE_NUT, NUTS_FOLDER, ENERGY), ENERGY_NUT);

        NodeRef allergen = findTarget(target(TYPE_ALLERGEN, NUTS_FOLDER, ENERGY), RECREATED_NUT);

        assertEquals(RECREATED_NUT, allergen);
    }

    @Test
    public void tellsTargetsApartByParent() {
        findTarget(target(TYPE_NUT, NUTS_FOLDER, ENERGY), ENERGY_NUT);

        NodeRef elsewhere = findTarget(target(TYPE_NUT, ALLERGENS_FOLDER, ENERGY), RECREATED_NUT);

        assertEquals(RECREATED_NUT, elsewhere);
    }

    @Test
    public void tellsTargetsApartByAssociation() {
        Map<QName, List<NodeRef>> associations = Map.of(BeCPGModel.ASSOC_ENTITY_TPL_REF, List.of(NUTS_FOLDER));
        findTarget(target(TYPE_NUT, NUTS_FOLDER, ENERGY), ENERGY_NUT);

        NodeRef associated = findTarget(new TargetKey(TYPE_NUT, NUTS_FOLDER, nameIs(ENERGY), associations), RECREATED_NUT);

        assertEquals(RECREATED_NUT, associated);
    }

    @Test
    public void keepsATargetWhosePropertiesAreModifiedAfterwards() {
        Map<QName, Serializable> properties = nameIs(ENERGY);
        findTarget(new TargetKey(TYPE_NUT, NUTS_FOLDER, properties, Map.of()), ENERGY_NUT);
        properties.put(ContentModel.PROP_NAME, PROTEINS);

        NodeRef second = findTarget(target(TYPE_NUT, NUTS_FOLDER, ENERGY), RECREATED_NUT);

        assertEquals(ENERGY_NUT, second);
    }

    @Test
    public void acceptsATargetWithoutTypeParentOrValue() {
        Map<QName, Serializable> properties = new HashMap<>();
        properties.put(ContentModel.PROP_NAME, null);
        findTarget(new TargetKey(null, null, properties, Map.of()), ENERGY_NUT);

        NodeRef second = findTarget(new TargetKey(null, null, properties, Map.of()), RECREATED_NUT);

        assertEquals(ENERGY_NUT, second);
    }

    private Function<String, NodeRef> pathResolver(NodeRef result) {
        return path -> {
            lookups.add(path);
            return result;
        };
    }

    private NodeRef findTarget(TargetKey target, NodeRef result) {
        return cache.resolveTarget(target, () -> {
            lookups.add(target);
            return result;
        });
    }

    private static TargetKey target(QName type, NodeRef parentNodeRef, String name) {
        return new TargetKey(type, parentNodeRef, nameIs(name), Map.of());
    }

    private static Map<QName, Serializable> nameIs(String name) {
        Map<QName, Serializable> properties = new HashMap<>();
        properties.put(ContentModel.PROP_NAME, name);
        return properties;
    }

    private static NodeRef nodeRef(String id) {
        return new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, id);
    }
}
