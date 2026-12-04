package fr.becpg.repo.project.burnchart;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.Test;

/**
 * Unit tests of the content-based equality of the burn chart series.
 */
public class BurnChartTest {

	private static final List<LocalDate> DATES = List.of(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 9));

	@Test
	public void chartsWithSameSeriesAreEqual() {
		BurnChart chart = chart(new double[] { 1d, 3d });
		BurnChart copy = chart(new double[] { 1d, 3d });

		assertEquals(chart, copy);
		assertEquals(chart.hashCode(), copy.hashCode());
	}

	@Test
	public void chartsWithDifferentSeriesDiffer() {
		assertNotEquals(chart(new double[] { 1d, 3d }), chart(new double[] { 1d, 4d }));
	}

	@Test
	public void toStringPrintsSeriesContent() {
		assertTrue(chart(new double[] { 1d, 3d }).toString().contains("done=[1.0, 3.0]"));
	}

	private static BurnChart chart(double[] done) {
		return new BurnChart(DATES, new double[] { 4d, 4d }, done, new double[] { 0d, 4d }, 1);
	}
}
