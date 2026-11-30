package fr.becpg.repo.activity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.alfresco.service.cmr.repository.NodeRef;

import fr.becpg.repo.activity.data.ActivityListDataItem;

/**
 * Keeps, for the duration of one transaction, the activities a new activity of an entity may be
 * merged with, so that they are read from the audit once per entity instead of once per activity.
 * <p>
 * An import creates every item of every list of the entity in one transaction, and each item posts
 * an activity that has to be compared with the recent ones. Once loaded, the activities of an
 * entity are kept up to date with what the transaction records and deletes.
 * <p>
 * Mirrors the two audit queries it replaces: the activities recorded during the last hour, or the
 * last activity of all when none was recorded that recently. The hour is the one of the recording,
 * not the creation date an activity carries: an activity recorded by the transaction is recent by
 * definition, and takes the place of a last activity that was not. A transaction is assumed to be
 * much shorter than that hour.
 * <p>
 * An activity recorded in the transaction has no identifier: the audit does not return the one it
 * assigns. A caller that needs to delete such an activity evicts the entity and reads the audit again.
 * <p>
 * Not thread-safe: an instance belongs to a single transaction, run by a single thread.
 */
final class RecentActivityCache {

    private static final Comparator<ActivityListDataItem> NEWEST_FIRST = Comparator
            .comparing(ActivityListDataItem::getCreatedDate, Comparator.nullsLast(Comparator.reverseOrder()));

    private final Map<NodeRef, MergeCandidates> candidatesByEntity = new HashMap<>();

    /**
     * Returns the activities a new activity of the entity may be merged with, when they are loaded.
     *
     * @param entityNodeRef the entity
     * @return the merge candidates, newest creation date first; empty when the entity is not loaded yet
     */
    Optional<List<ActivityListDataItem>> findMergeCandidates(NodeRef entityNodeRef) {
        MergeCandidates candidates = candidatesByEntity.get(entityNodeRef);
        if (candidates == null) {
            return Optional.empty();
        }
        return Optional.of(new ArrayList<>(candidates.activities));
    }

    /**
     * Remembers the activities of the entity recorded during the last hour.
     *
     * @param entityNodeRef the entity
     * @param activities the activities read from the audit
     */
    void loadRecent(NodeRef entityNodeRef, List<ActivityListDataItem> activities) {
        candidatesByEntity.put(entityNodeRef, new MergeCandidates(activities, true));
    }

    /**
     * Remembers the last activity of an entity that has none recorded during the last hour.
     *
     * @param entityNodeRef the entity
     * @param activities the last activity read from the audit, or nothing when the entity has none
     */
    void loadLast(NodeRef entityNodeRef, List<ActivityListDataItem> activities) {
        candidatesByEntity.put(entityNodeRef, new MergeCandidates(activities, false));
    }

    /**
     * Adds an activity the transaction has just recorded, when the entity is loaded. It replaces a
     * last activity that was not recent, as the audit would no longer return that one.
     *
     * @param entityNodeRef the entity
     * @param activity the recorded activity
     */
    void recorded(NodeRef entityNodeRef, ActivityListDataItem activity) {
        MergeCandidates candidates = candidatesByEntity.get(entityNodeRef);
        if (candidates != null) {
            candidates.add(activity);
        }
    }

    /**
     * Drops an activity the transaction has just deleted.
     *
     * @param activityId the identifier of the deleted audit entry
     */
    void deleted(Long activityId) {
        for (MergeCandidates candidates : candidatesByEntity.values()) {
            candidates.activities.removeIf(activity -> activityId.equals(activity.getId()));
        }
    }

    /**
     * Forgets the entity, whose activities are read from the audit again on the next request.
     *
     * @param entityNodeRef the entity
     */
    void evict(NodeRef entityNodeRef) {
        candidatesByEntity.remove(entityNodeRef);
    }

    /**
     * The merge candidates of one entity, and whether they were recorded during the last hour.
     */
    private static final class MergeCandidates {

        private final List<ActivityListDataItem> activities;

        private boolean recent;

        private MergeCandidates(List<ActivityListDataItem> activities, boolean recent) {
            this.activities = new ArrayList<>(activities);
            this.activities.sort(NEWEST_FIRST);
            this.recent = recent;
        }

        private void add(ActivityListDataItem activity) {
            if (!recent) {
                activities.clear();
                recent = true;
            }
            activities.add(activity);
            activities.sort(NEWEST_FIRST);
        }
    }
}
