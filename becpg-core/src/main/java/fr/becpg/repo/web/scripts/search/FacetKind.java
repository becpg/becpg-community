package fr.becpg.repo.web.scripts.search;

/**
 * How a facet of the search page counts its field and turns a picked value into a criterion of the advanced search.
 *
 * @author matthieu
 */
public enum FacetKind {

	/** The most frequent values of the field; a picked value is a criterion on the field itself. */
	VALUES(""),

	/** The mimetypes of the content; a picked mimetype is the mimetype criterion of the advanced search. */
	MIMETYPE(""),

	/** Fixed date ranges relative to today; a picked range is a date range criterion. */
	DATE("-date-range"),

	/** Fixed content size ranges; a picked range is a number range criterion. */
	SIZE("-range");

	private final String criterionSuffix;

	FacetKind(String criterionSuffix) {
		this.criterionSuffix = criterionSuffix;
	}

	/**
	 * Gives the suffix of the advanced search criterion of a range facet.
	 *
	 * @return the suffix, empty for a facet of values
	 */
	public String criterionSuffix() {
		return criterionSuffix;
	}

	/**
	 * Tells whether the facet counts fixed ranges rather than values.
	 *
	 * @return {@code true} for the date and size facets
	 */
	public boolean isRange() {
		return !criterionSuffix.isEmpty();
	}
}
