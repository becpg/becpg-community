package fr.becpg.repo.entity.datalist.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

import org.junit.Test;

/**
 * Unit tests for the once-per-extraction resolution of {@link DataListUserContext}.
 */
public class DataListUserContextTest {

    private final AtomicInteger adminCalls = new AtomicInteger();
    private final AtomicInteger licenseCalls = new AtomicInteger();
    private final AtomicInteger externalCalls = new AtomicInteger();

    @Test
    public void eachFactIsResolvedOnlyOnce() {
        DataListUserContext context = contextOf(true, false, true);

        for (int row = 0; row < 3; row++) {
            assertTrue(context.isAdminOrSystemManager());
            assertFalse(context.hasWriteLicense());
            assertTrue(context.isExternalUser());
        }

        assertEquals(1, adminCalls.get());
        assertEquals(1, licenseCalls.get());
        assertEquals(1, externalCalls.get());
    }

    @Test
    public void unusedFactsAreNeverResolved() {
        DataListUserContext context = contextOf(false, true, false);

        assertTrue(context.hasWriteLicense());

        assertEquals(0, adminCalls.get());
        assertEquals(1, licenseCalls.get());
        assertEquals(0, externalCalls.get());
    }

    private DataListUserContext contextOf(boolean admin, boolean license, boolean external) {
        return new DataListUserContext(counting(adminCalls, admin), counting(licenseCalls, license), counting(externalCalls, external));
    }

    private BooleanSupplier counting(AtomicInteger calls, boolean value) {
        return () -> {
            calls.incrementAndGet();
            return value;
        };
    }
}
