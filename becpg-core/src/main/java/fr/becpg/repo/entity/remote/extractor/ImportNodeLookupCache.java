package fr.becpg.repo.entity.remote.extractor;

import java.io.Serializable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;

/**
 * Remembers, for the duration of one remote import, the nodes already resolved from a path or
 * from the description of an association target.
 * <p>
 * A product payload designates the same few folders and the same characteristics many times
 * over; each of them is looked up once instead of once per reference.
 * <p>
 * Only hits are remembered. A node that was not found may be created later by the same import,
 * so a miss is always looked up again. A remembered node that no longer exists is dropped and
 * looked up again too.
 * <p>
 * Not thread-safe: an instance belongs to a single import, run by a single thread.
 */
final class ImportNodeLookupCache {

    private final Predicate<NodeRef> nodeExists;

    private final Map<String, NodeRef> nodesByPath = new HashMap<>();

    private final Map<TargetKey, NodeRef> nodesByTarget = new HashMap<>();

    /**
     * Creates an empty cache.
     *
     * @param nodeExists tells whether a remembered node still exists
     */
    ImportNodeLookupCache(Predicate<NodeRef> nodeExists) {
        this.nodeExists = nodeExists;
    }

    /**
     * Resolves a path, asking the resolver only when the path has no live node remembered.
     *
     * @param path the path to resolve
     * @param resolver the lookup to run on a miss; may return {@code null}
     * @return the node at this path, or {@code null} when the resolver finds none
     */
    NodeRef resolvePath(String path, Function<String, NodeRef> resolver) {
        return resolve(nodesByPath, path, () -> resolver.apply(path));
    }

    /**
     * Resolves an association target, asking the finder only when no live node is remembered for
     * the same description.
     *
     * @param target the description of the target
     * @param finder the lookup to run on a miss; may return {@code null}
     * @return the matching node, or {@code null} when the finder finds none
     */
    NodeRef resolveTarget(TargetKey target, Supplier<NodeRef> finder) {
        return resolve(nodesByTarget, target, finder);
    }

    private <K> NodeRef resolve(Map<K, NodeRef> nodes, K key, Supplier<NodeRef> lookup) {
        NodeRef known = nodes.get(key);
        if ((known != null) && nodeExists.test(known)) {
            return known;
        }
        NodeRef found = lookup.get();
        if (found != null) {
            nodes.put(key, found);
        } else {
            nodes.remove(key);
        }
        return found;
    }

    /**
     * Everything the lookup of an association target depends on.
     *
     * @param type the expected type of the target, or {@code null}
     * @param parentNodeRef the folder the target is looked up in, or {@code null}
     * @param properties the property values the target must carry
     * @param associations the associations the target must carry
     */
    record TargetKey(QName type, NodeRef parentNodeRef, Map<QName, Serializable> properties, Map<QName, List<NodeRef>> associations) {

        /**
         * Takes a snapshot of both maps, which the import goes on modifying after the lookup.
         */
        TargetKey {
            properties = new HashMap<>(properties);
            associations = new HashMap<>(associations);
        }
    }
}
