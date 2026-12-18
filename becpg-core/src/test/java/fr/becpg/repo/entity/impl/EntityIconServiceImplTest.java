package fr.becpg.repo.entity.impl;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.ContentReader;
import org.alfresco.service.cmr.repository.ContentService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import fr.becpg.repo.entity.EntityService;

/**
 * Unit tests of the icon CSS written for the custom icons of the types and of the templates.
 */
@RunWith(MockitoJUnitRunner.class)
public class EntityIconServiceImplTest {

	private static final String TEMPLATE_ID = "0b1c2d3e-template";
	private static final String TEMPLATE_ICON = "generic-finishedProduct-" + TEMPLATE_ID + "-16.png";
	private static final String TYPE_ICON = "generic-finishedProduct-16.png";
	private static final String TEMPLATE_IMAGE_SELECTOR = ".entity.finishedProduct-" + TEMPLATE_ID + " img[src*=\"-finishedProduct-16.png\"]";
	private static final String TEMPLATE_FILE_SELECTOR = ".entity.finishedProduct-" + TEMPLATE_ID + " span.finishedProduct-file";
	private static final byte[] TEMPLATE_IMAGE = "template-png".getBytes(StandardCharsets.UTF_8);
	private static final byte[] TYPE_IMAGE = "type-png".getBytes(StandardCharsets.UTF_8);
	private static final String TYPE_ICON_VARIABLE = "var(--icon-finishedProduct-16)";

	@Mock
	private EntityService entityService;

	@Mock
	private ContentService contentService;

	@InjectMocks
	private EntityIconServiceImpl entityIconService;

	@Before
	public void setUp() {
		NodeRef templateIconNodeRef = new NodeRef("workspace://SpacesStore/template-icon");
		NodeRef typeIconNodeRef = new NodeRef("workspace://SpacesStore/type-icon");
		Map<String, NodeRef> icons = new LinkedHashMap<>();
		icons.put(TYPE_ICON, typeIconNodeRef);
		icons.put(TEMPLATE_ICON, templateIconNodeRef);
		when(entityService.getEntityIcons()).thenReturn(icons);
		stubIconContent(typeIconNodeRef, TYPE_IMAGE);
		stubIconContent(templateIconNodeRef, TEMPLATE_IMAGE);
	}

	@Test
	public void templateImageRuleCarriesTheTemplateImage() {
		String rule = ruleOf(writeCss(), TEMPLATE_IMAGE_SELECTOR);
		assertTrue(rule, rule.contains("content: url('data:image/png;base64," + encoded(TEMPLATE_IMAGE) + "') !important;"));
		assertFalse(rule, rule.contains(TYPE_ICON_VARIABLE));
	}

	@Test
	public void templateFileRuleCarriesTheTemplateImage() {
		String rule = ruleOf(writeCss(), TEMPLATE_FILE_SELECTOR);
		assertTrue(rule, rule.contains("background-image: url('data:image/png;base64," + encoded(TEMPLATE_IMAGE) + "') !important;"));
		assertFalse(rule, rule.contains(TYPE_ICON_VARIABLE));
	}

	@Test
	public void typeImageRuleStillUsesTheTypeVariable() {
		String rule = ruleOf(writeCss(), "img[src*=\"-finishedProduct-16.png\"]{");
		assertTrue(rule, rule.contains("content: " + TYPE_ICON_VARIABLE + ";"));
	}

	private void stubIconContent(NodeRef iconNodeRef, byte[] image) {
		ContentReader reader = mock(ContentReader.class);
		when(reader.exists()).thenReturn(true);
		when(reader.getMimetype()).thenReturn("image/png");
		when(reader.getContentInputStream()).thenAnswer(invocation -> new ByteArrayInputStream(image));
		when(contentService.getReader(iconNodeRef, ContentModel.PROP_CONTENT)).thenReturn(reader);
	}

	private String writeCss() {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		entityIconService.writeIconCSS(out);
		return out.toString(StandardCharsets.UTF_8);
	}

	/**
	 * @param css the written CSS
	 * @param selector the start of the selector of a rule
	 * @return the rule starting at the selector, up to its closing bracket
	 */
	private static String ruleOf(String css, String selector) {
		int start = css.indexOf(selector);
		assertTrue("Missing rule " + selector + " in " + css, start >= 0);
		return css.substring(start, css.indexOf('}', start) + 1);
	}

	private static String encoded(byte[] image) {
		return Base64.getEncoder().encodeToString(image);
	}

}
