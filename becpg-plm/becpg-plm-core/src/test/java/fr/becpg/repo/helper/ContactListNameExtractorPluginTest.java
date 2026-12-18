package fr.becpg.repo.helper;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import fr.becpg.model.PLMModel;
import fr.becpg.repo.expressions.ExpressionService;

/**
 * Unit tests of the display name of a contact in an association autocomplete: the name format
 * of the field tells homonymous contacts apart (#39433).
 */
@RunWith(MockitoJUnitRunner.class)
public class ContactListNameExtractorPluginTest {

	private static final NodeRef CONTACT = new NodeRef("workspace://SpacesStore/contact");
	private static final String FIRST_NAME = "Jane";
	private static final String LAST_NAME = "Doe";
	private static final String FULL_NAME = "Jane Doe";
	private static final String JOB_TITLE_FORMAT = "{bcpg:contactListJobTitle}";
	private static final String JOB_TITLE = "Quality manager";

	@Mock
	private NodeService nodeService;

	@Mock
	private ExpressionService expressionService;

	@InjectMocks
	private ContactListNameExtractorPlugin plugin;

	@Test
	public void nameFormatIsApplied() {
		when(expressionService.extractExpr(eq(CONTACT), isNull(), eq(JOB_TITLE_FORMAT))).thenReturn(JOB_TITLE);

		assertEquals(JOB_TITLE, plugin.extractPropName(PLMModel.TYPE_CONTACTLIST, CONTACT, JOB_TITLE_FORMAT));
	}

	@Test
	public void missingFormatKeepsFirstAndLastName() {
		givenContactName();

		assertEquals(FULL_NAME, plugin.extractPropName(PLMModel.TYPE_CONTACTLIST, CONTACT, null));
	}

	@Test
	public void blankFormatKeepsFirstAndLastName() {
		givenContactName();

		assertEquals(FULL_NAME, plugin.extractPropName(PLMModel.TYPE_CONTACTLIST, CONTACT, "  "));
	}

	private void givenContactName() {
		when(nodeService.getProperty(CONTACT, PLMModel.PROP_CONTACT_LIST_FIRST_NAME)).thenReturn(FIRST_NAME);
		when(nodeService.getProperty(CONTACT, PLMModel.PROP_CONTACT_LIST_LAST_NAME)).thenReturn(LAST_NAME);
	}
}
