package fr.becpg.repo.activity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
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
 * an activity that has to be compared with the activities of the last hour. Once loaded, the
 * activities of an entity are kept up to date with what the transaction records and deletes.
 * <p>
 * Mirrors the two audit queries it replaces: the activities of the last hour, newest first, or the
 * newest activity of all when none is that recent.
 * <p>
 * An activity recorded in the transaction has no identifier: the audit does not return the one it
 * assigns. A caller that needs to delete such an activity evicts the entity and reads the audit again.
 * <p>
 * Not thread-safe: an instance belongs to a single transaction, run by a single thread.
 */
final class RecentActivityCache {

    static final long MERGE_WINDOW_MS = 60L * 60L * 1000L;

    private static final Comparator<ActivityListDataItem> NEWEST_FIRST = Comparator
            .comparing(ActivityListDataItem::getCreatedDate, Comparator.nullsLast(Comparator.reverseOrder()));

    private final Map<NodeRef, List<ActivityListDataItem>> activitiesByEntity = new HashMap<>();

    /**
     * Returns the activities a new activity of the entity may be merged with, when they are loaded.
     *
     * @param entityNodeRef the entity
     * @param now the time of the new activity
     * @return the activities of the last hour, newest first, or the newest one when none is that
     *         recent; empty when the entity is not loaded yet
     */
    Optional<List<ActivityListDataItem>> findMergeCandidates(NodeRef entityNodeRef, Date now) {
        List<ActivityListDataItem> activities = activitiesByEntity.get(entityNodeRef);
        if (activities == null) {
            return Optional.empty();
        }
        List<ActivityListDataItem> lastHour = lastHour(activities, now);
        if (lastHour.isEmpty() && !activities.isEmpty()) {
            return Optional.of(List.of(activities.get(0)));
        }
        return Optional.of(lastHour);
    }

    /**
     * Remembers what the audit holds for the entity.
     *
     * @param entityNodeRef the entity
     * @param activities the activities read from the audit
     */
    void load(NodeRef entityNodeRef, List<ActivityListDataItem> activities) {
        List<ActivityListDataItem> loaded = new ArrayList<>(activities);
        loaded.sort(NEWEST_FIRST);
        activitiesByEntity.put(entityNodeRef, loaded);
    }

    /**
     * Adds an activity the transaction has just recorded, when the entity is loaded.
     *
     * @param entityNodeRef the entity
     * @param activity the recorded activity, its creation date set
     */
    void recorded(NodeRef entityNodeRef, ActivityListDataItem activity) {
        List<ActivityListDataItem> activities = activitiesByEntity.get(entityNodeRef);
        if (activities != null) {
            activities.add(activity);
            activities.sort(NEWEST_FIRST);
        }
    }

    /**
     * Drops an activity the transaction has just deleted.
     *
     * @param activityId the identifier of the deleted audit entry
     */
    void deleted(Long activityId) {
        for (List<ActivityListDataItem> activities : activitiesByEntity.values()) {
            activities.removeIf(activity -> activityId.equals(activity.getId()));
        }
    }

    /**
     * Forgets the entity, whose activities are read from the audit again on the next request.
     *
     * @param entityNodeRef the entity
     */
    void evict(NodeRef entityNodeRef) {
        activitiesByEntity.remove(entityNodeRef);
    }

    private static List<ActivityListDataItem> lastHour(List<ActivityListDataItem> activities, Date now) {
        Date from = new Date(now.getTime() - MERGE_WINDOW_MS);
        List<ActivityListDataItem> lastHour = new ArrayList<>();
        for (ActivityListDataItem activity : activities) {
            Date created = activity.getCreatedDate();
            if ((created != null) && !created.before(from) && !created.after(now)) {
                lastHour.add(activity);
            }
        }
        return lastHour;
    }
}
