package fr.becpg.repo.product.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Set;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Test;

import fr.becpg.repo.product.data.CharactDetailsValue;

/**
 * Unit tests of the reading of the sources of a material as a tree.
 *
 * @author matthieu
 */
public class MaterialSourceTreeTest {

	private static final NodeRef PRODUCT = new NodeRef("workspace://SpacesStore/product");
	private static final NodeRef SEMI_FINISHED = new NodeRef("workspace://SpacesStore/semiFinished");
	private static final NodeRef BOTTLE = new NodeRef("workspace://SpacesStore/bottle");
	private static final NodeRef CAP = new NodeRef("workspace://SpacesStore/cap");
	private static final NodeRef FLASK = new NodeRef("workspace://SpacesStore/flask");
	private static final NodeRef CARTON = new NodeRef("workspace://SpacesStore/carton");
	private static final Set<NodeRef> PACKAGINGS = Set.of(BOTTLE, CAP, FLASK, CARTON);

	private final CharactDetailsValue bottle = source(PRODUCT, BOTTLE, 0, 60d);
	private final CharactDetailsValue cap = source(BOTTLE, CAP, 1, 20d);
	private final CharactDetailsValue flask = source(BOTTLE, FLASK, 1, 40d);
	private final CharactDetailsValue carton = source(PRODUCT, CARTON, 0, 30d);

	@Test
	public void aPackagingDetailedByComponentsIsNotALeaf() {
		assertEquals(List.of(cap, flask, carton), new MaterialSourceTree(List.of(bottle, cap, flask, carton)).leaves());
	}

	@Test
	public void aPackagingWithoutComponentIsALeaf() {
		assertTrue(new MaterialSourceTree(List.of(bottle, cap, carton)).isLeaf(carton));
	}

	@Test
	public void aSourceOfTheSameEntityAtAnotherDepthDoesNotDetailIt() {
		CharactDetailsValue capTwoLevelsDown = source(BOTTLE, CAP, 2, 5d);

		assertTrue(new MaterialSourceTree(List.of(bottle, capTwoLevelsDown)).isLeaf(bottle));
	}

	@Test
	public void theRootOfAComponentIsItsPackaging() {
		assertSame(bottle, new MaterialSourceTree(List.of(bottle, cap, flask)).packagingOf(flask, PACKAGINGS::contains));
	}

	@Test
	public void aFirstLevelSourceIsItsOwnRoot() {
		assertSame(carton, new MaterialSourceTree(List.of(bottle, cap, carton)).packagingOf(carton, PACKAGINGS::contains));
	}

	@Test
	public void thePackagingOfASemiFinishedProductStaysThePackaging() {
		CharactDetailsValue semiFinished = source(PRODUCT, SEMI_FINISHED, 0, 60d);
		CharactDetailsValue nestedBottle = source(SEMI_FINISHED, BOTTLE, 1, 60d);
		CharactDetailsValue nestedCap = source(BOTTLE, CAP, 2, 20d);
		MaterialSourceTree tree = new MaterialSourceTree(List.of(semiFinished, nestedBottle, nestedCap));

		assertSame(nestedBottle, tree.packagingOf(nestedCap, PACKAGINGS::contains));
		assertSame(nestedBottle, tree.packagingOf(nestedBottle, PACKAGINGS::contains));
	}

	@Test
	public void aSourceWithoutDepthIsNeitherDetailedNorDetailing() {
		CharactDetailsValue withoutDepth = new CharactDetailsValue(BOTTLE, CAP, CAP, 20d, null, null);
		MaterialSourceTree tree = new MaterialSourceTree(List.of(bottle, withoutDepth));

		assertTrue(tree.isLeaf(bottle));
		assertSame(withoutDepth, tree.packagingOf(withoutDepth, PACKAGINGS::contains));
	}

	@Test
	public void noSourceGivesNoLeaf() {
		assertTrue(new MaterialSourceTree(null).leaves().isEmpty());
	}

	@Test
	public void aFirstLevelSourceIsNotALeafOnceDetailed() {
		assertFalse(new MaterialSourceTree(List.of(bottle, cap)).isLeaf(bottle));
	}

	private static CharactDetailsValue source(NodeRef parent, NodeRef key, int level, double weight) {
		return new CharactDetailsValue(parent, key, key, weight, level, null);
	}
}
