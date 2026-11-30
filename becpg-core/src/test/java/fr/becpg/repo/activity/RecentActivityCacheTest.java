package fr.becpg.repo.activity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Date;
import java.util.List;
import java.util.Optional;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.StoreRef;
import org.junit.Test;

import fr.becpg.repo.activity.data.ActivityListDataItem;

/**
 * Unit tests for {@link RecentActivityCache}.
 */
public class RecentActivityCacheTest {

    private static final long MINUTE_MS = 60L * 1000L;

    private static final int THREE_DAYS_IN_MINUTES = 3 * 24 * 60;

    private static final String ACTIVITY_DATA_PREFIX = "created minutes ago: ";

    private static final NodeRef ENTITY = new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, "entity");

    private static final NodeRef OTHER_ENTITY = new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, "other");

    private final Date now = new Date();

    private final RecentActivityCache cache = new RecentActivityCache();

    @Test
    public void knowsNothingOfAnEntityNotLoaded() {
        assertFalse(cache.findMergeCandidates(ENTITY).isPresent());
    }

    @Test
    public void ignoresARecordOfAnEntityNotLoaded() {
        cache.recorded(ENTITY, activity(null, 1));

        assertFalse(cache.findMergeCandidates(ENTITY).isPresent());
    }

    @Test
    public void returnsTheRecentActivitiesNewestFirst() {
        ActivityListDataItem older = activity(1L, 30);
        ActivityListDataItem newer = activity(2L, 5);
        cache.loadRecent(ENTITY, List.of(older, newer));

        assertEquals(List.of(newer, older), candidates(ENTITY));
    }

    @Test
    public void keepsARecentlyRecordedActivityWhateverItsCreationDate() {
        ActivityListDataItem copiedFromABranch = activity(1L, THREE_DAYS_IN_MINUTES);
        ActivityListDataItem recent = activity(2L, 5);
        cache.loadRecent(ENTITY, List.of(copiedFromABranch, recent));

        assertEquals(List.of(recent, copiedFromABranch), candidates(ENTITY));
    }

    @Test
    public void returnsTheLastActivityOfAnEntityWithoutRecentOne() {
        ActivityListDataItem last = activity(1L, 120);
        cache.loadLast(ENTITY, List.of(last));

        assertEquals(List.of(last), candidates(ENTITY));
    }

    @Test
    public void returnsNothingForAnEntityWithoutActivity() {
        cache.loadLast(ENTITY, List.of());

        assertTrue(candidates(ENTITY).isEmpty());
    }

    @Test
    public void addsARecordedActivityToTheRecentOnes() {
        ActivityListDataItem loaded = activity(1L, 10);
        cache.loadRecent(ENTITY, List.of(loaded));
        ActivityListDataItem recorded = activity(null, 0);

        cache.recorded(ENTITY, recorded);

        assertEquals(List.of(recorded, loaded), candidates(ENTITY));
    }

    @Test
    public void replacesALastActivityThatWasNotRecentByTheRecordedOne() {
        cache.loadLast(ENTITY, List.of(activity(1L, 120)));
        ActivityListDataItem recorded = activity(null, 0);

        cache.recorded(ENTITY, recorded);

        assertEquals(List.of(recorded), candidates(ENTITY));
    }

    @Test
    public void keepsEveryActivityRecordedAfterALastOneThatWasNotRecent() {
        cache.loadLast(ENTITY, List.of(activity(1L, 120)));
        ActivityListDataItem first = activity(null, 1);
        ActivityListDataItem second = activity(null, 0);

        cache.recorded(ENTITY, first);
        cache.recorded(ENTITY, second);

        assertEquals(List.of(second, first), candidates(ENTITY));
    }

    @Test
    public void dropsADeletedActivity() {
        ActivityListDataItem kept = activity(1L, 10);
        cache.loadRecent(ENTITY, List.of(kept, activity(2L, 5)));

        cache.deleted(2L);

        assertEquals(List.of(kept), candidates(ENTITY));
    }

    @Test
    public void keepsTheEntitiesApart() {
        cache.loadRecent(ENTITY, List.of(activity(1L, 10)));
        cache.loadLast(OTHER_ENTITY, List.of());

        cache.recorded(OTHER_ENTITY, activity(null, 1));

        assertEquals(1, candidates(ENTITY).size());
    }

    @Test
    public void forgetsAnEvictedEntity() {
        cache.loadRecent(ENTITY, List.of(activity(1L, 10)));

        cache.evict(ENTITY);

        assertFalse(cache.findMergeCandidates(ENTITY).isPresent());
    }

    @Test
    public void doesNotChangeTheCandidatesAlreadyReturned() {
        cache.loadRecent(ENTITY, List.of(activity(1L, 10)));
        List<ActivityListDataItem> candidates = candidates(ENTITY);

        cache.deleted(1L);

        assertEquals(1, candidates.size());
    }

    private List<ActivityListDataItem> candidates(NodeRef entityNodeRef) {
        Optional<List<ActivityListDataItem>> candidates = cache.findMergeCandidates(entityNodeRef);
        assertTrue(candidates.isPresent());
        return candidates.get();
    }

    private ActivityListDataItem activity(Long id, int minutesAgo) {
        ActivityListDataItem activity = new ActivityListDataItem();
        activity.setId(id);
        activity.setActivityData(ACTIVITY_DATA_PREFIX + minutesAgo);
        activity.setCreated(new Date(now.getTime() - (minutesAgo * MINUTE_MS)));
        return activity;
    }
}
