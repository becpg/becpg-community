package fr.becpg.repo.product.report;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

import org.alfresco.service.cmr.repository.NodeRef;

import fr.becpg.repo.product.data.CharactDetailsValue;

/**
 * Sources of one material, as the material details of a product list them, read as a tree: a
 * source one level deeper whose parent is the entity of another source details that source, as
 * the components of a packaging detail the packaging.
 *
 * <p>The leaves are what finally brings the material: a component, or a packaging that declares
 * no component of that material. Their weights add up to the weight of the material without
 * counting anything twice.</p>
 *
 * @author matthieu
 */
public final class MaterialSourceTree {

	private final List<CharactDetailsValue> sources;

	/**
	 * Builds the tree of the sources of one material.
	 *
	 * @param sources the sources of the material, of every depth, may be null
	 */
	public MaterialSourceTree(List<CharactDetailsValue> sources) {
		this.sources = sources != null ? List.copyOf(sources) : List.of();
	}

	/**
	 * Sources no other source details, in the order of the material details.
	 *
	 * @return the leaves of the tree, empty when there is no source
	 */
	public List<CharactDetailsValue> leaves() {
		List<CharactDetailsValue> leaves = new ArrayList<>();
		for (CharactDetailsValue source : sources) {
			if (isLeaf(source)) {
				leaves.add(source);
			}
		}
		return leaves;
	}

	/**
	 * Tells whether no other source details a source.
	 *
	 * @param source a source of the material
	 * @return true when no source of the next depth belongs to its entity
	 */
	public boolean isLeaf(CharactDetailsValue source) {
		for (CharactDetailsValue candidate : sources) {
			if (isChildOf(candidate, source)) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Packaging a source is part of: climbing the chain of sources while the parent is still a
	 * packaging, so that a component gives its packaging and a packaging of a semi-finished product
	 * stays its own packaging instead of the semi-finished product.
	 *
	 * @param source a source of the material
	 * @param isPackaging whether the entity of a source is a packaging
	 * @return the highest packaging of the chain leading to the source, the source itself when its parent is no packaging
	 */
	public CharactDetailsValue packagingOf(CharactDetailsValue source, Predicate<NodeRef> isPackaging) {
		CharactDetailsValue packaging = source;
		CharactDetailsValue parent = parentOf(packaging);
		while ((parent != null) && isPackaging.test(parent.getKeyNodeRef())) {
			packaging = parent;
			parent = parentOf(packaging);
		}
		return packaging;
	}

	/**
	 * Source a source details, the depth strictly decreasing so that the chain always ends.
	 *
	 * @param source a source of the material
	 * @return the source of the previous depth whose entity holds it, null when there is none
	 */
	private CharactDetailsValue parentOf(CharactDetailsValue source) {
		for (CharactDetailsValue candidate : sources) {
			if (isChildOf(source, candidate)) {
				return candidate;
			}
		}
		return null;
	}

	private static boolean isChildOf(CharactDetailsValue child, CharactDetailsValue parent) {
		if ((child.getLevel() == null) || (parent.getLevel() == null) || (child.getParentNodeRef() == null)) {
			return false;
		}
		return (child.getLevel() == (parent.getLevel() + 1)) && Objects.equals(child.getParentNodeRef(), parent.getKeyNodeRef());
	}
}
