package fr.becpg.repo.entity.version;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.version.VersionType;

/**
 * Describes the impact of a new version of an entity on the entities using it.
 *
 * @param entityNodeRef the entity whose where used entities get a new version
 * @param versionType the version type of the where used entities
 * @param description the description of the new versions
 * @param effectiveDate the effective date of the change, null for none
 * @param wUsedAssocs the prefixed names of the associations the where used is propagated through, on top of the
 *            default association of the entity, empty for none
 */
public record WUsedImpact(NodeRef entityNodeRef, VersionType versionType, String description, Date effectiveDate, List<String> wUsedAssocs) {

	private static final String ASSOCS_SEPARATOR = ",";

	/**
	 * Replaces missing associations by none.
	 */
	public WUsedImpact {
		wUsedAssocs = (wUsedAssocs == null) ? List.of() : List.copyOf(wUsedAssocs);
	}

	/**
	 * Builds an impact propagated through the default association of the entity only.
	 *
	 * @param entityNodeRef the entity whose where used entities get a new version
	 * @param versionType the version type of the where used entities
	 * @param description the description of the new versions
	 * @param effectiveDate the effective date of the change, null for none
	 */
	public WUsedImpact(NodeRef entityNodeRef, VersionType versionType, String description, Date effectiveDate) {
		this(entityNodeRef, versionType, description, effectiveDate, List.of());
	}

	/**
	 * Reads the associations of a comma separated request parameter, ignoring the blanks.
	 *
	 * @param wUsedAssocs the comma separated prefixed names of the associations, null or empty for none
	 * @return the prefixed names of the associations, empty for none
	 */
	public static List<String> parseWUsedAssocs(String wUsedAssocs) {
		List<String> associations = new ArrayList<>();
		if (wUsedAssocs != null) {
			for (String association : wUsedAssocs.split(ASSOCS_SEPARATOR)) {
				if (!association.isBlank()) {
					associations.add(association.trim());
				}
			}
		}
		return associations;
	}
}
