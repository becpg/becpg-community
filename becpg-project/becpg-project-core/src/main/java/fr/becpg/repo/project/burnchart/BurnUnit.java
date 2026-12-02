package fr.becpg.repo.project.burnchart;

/**
 * What a burn chart counts.
 */
public enum BurnUnit {

	/** Number of tasks. */
	TASKS,
	/** Planned duration of the tasks, in days. */
	DAYS,
	/** Budgeted time of the tasks, in hours. */
	HOURS;

	/**
	 * @param value the unit name, in any case
	 * @return the unit, {@link #TASKS} when the name is missing or unknown
	 */
	public static BurnUnit parse(String value) {
		for (BurnUnit unit : values()) {
			if (unit.name().equalsIgnoreCase(value)) {
				return unit;
			}
		}
		return TASKS;
	}
}
