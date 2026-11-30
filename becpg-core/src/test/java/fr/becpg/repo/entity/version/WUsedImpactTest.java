package fr.becpg.repo.entity.version;

import static org.junit.Assert.assertEquals;

import java.util.List;

import org.junit.Test;

/**
 * Checks the reading of the where used propagation lists sent by the new version and merge requests (#33403).
 */
public class WUsedImpactTest {

	@Test
	public void commaSeparatedAssociationsAreRead() {
		assertEquals(List.of("bcpg:compoListProduct", "mpm:plResource"), WUsedImpact.parseWUsedAssocs("bcpg:compoListProduct, mpm:plResource"));
	}

	@Test
	public void blankAssociationsAreIgnored() {
		assertEquals(List.of("bcpg:compoListProduct"), WUsedImpact.parseWUsedAssocs(" ,bcpg:compoListProduct,, "));
	}

	@Test
	public void missingParameterGivesNoAssociation() {
		assertEquals(List.of(), WUsedImpact.parseWUsedAssocs(null));
	}
}
