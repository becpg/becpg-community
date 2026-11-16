package fr.becpg.repo.web.scripts.users;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import java.util.Set;

import org.alfresco.query.PagingRequest;
import org.alfresco.query.PagingResults;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.AuthorityService;
import org.alfresco.service.cmr.security.AuthorityType;
import org.alfresco.service.cmr.security.PersonService;
import org.alfresco.service.cmr.security.PersonService.PersonInfo;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.repo.helper.AuthorityHelper;

/**
 * Unit tests of {@link ExportUsersWebScript}: an exported row must be importable back without changing the user.
 */
public class ExportUsersWebScriptTest {

	private static final String USER_NAME = "jdoe";

	private static final String DISABLE_COLUMN = "disable";

	private static final String GROUPS_COLUMN = "groups";

	private static final String SEARCH_PARAMETER = "search";

	private static final String GROUP_PRODUCERS = "GROUP_Producers";

	private static final String GROUP_QUALITY = "GROUP_Quality";

	private static final String GROUP_SITE_MANAGER = "GROUP_site_sample_SiteManager";

	private static final String ZONE_SHARE = "APP.SHARE";

	private final NodeService nodeService = mock(NodeService.class);

	private final PersonService personService = mock(PersonService.class);

	private final AuthorityService authorityService = mock(AuthorityService.class);

	private ExportUsersWebScript webScript;

	@Before
	public void setUp() {
		webScript = new ExportUsersWebScript();
		webScript.setNodeService(nodeService);
		webScript.setPersonService(personService);
		webScript.setAuthorityService(authorityService);
		mockSingleUser();
	}

	@Test
	public void disabledAccountShouldBeExportedAsDisabled() throws IOException {
		assertEquals("true", exportCell(DISABLE_COLUMN, false));
	}

	@Test
	public void enabledAccountShouldBeExportedAsEnabled() throws IOException {
		assertEquals("false", exportCell(DISABLE_COLUMN, true));
	}

	@Test
	public void groupsShouldBeExportedWithTheImportSeparator() throws IOException {
		mockDirectGroups(Set.of(GROUP_QUALITY, GROUP_PRODUCERS));

		assertEquals("Producers|Quality", exportCell(GROUPS_COLUMN, true));
	}

	@Test
	public void groupsShouldOnlyListDirectApplicationGroups() throws IOException {
		mockDirectGroups(Set.of(GROUP_QUALITY, GROUP_SITE_MANAGER));
		when(authorityService.getAuthorityZones(GROUP_SITE_MANAGER)).thenReturn(Set.of(ZONE_SHARE));

		assertEquals("Quality", exportCell(GROUPS_COLUMN, true));
	}

	@SuppressWarnings("unchecked")
	private void mockSingleUser() {
		PersonInfo person = new PersonInfo(new NodeRef("workspace://SpacesStore/jdoe"), USER_NAME, "John", "Doe");
		PagingResults<PersonInfo> people = mock(PagingResults.class);
		when(people.getPage()).thenReturn(List.of(person));
		when(personService.getPeople(anyString(), any(), any(), any(PagingRequest.class))).thenReturn(people);
		when(authorityService.getContainingAuthorities(eq(AuthorityType.GROUP), eq(USER_NAME), eq(true))).thenReturn(Set.of());
		when(authorityService.getContainingAuthoritiesInZone(eq(AuthorityType.GROUP), eq(USER_NAME), anyString(), any(), anyInt()))
				.thenReturn(Set.of());
	}

	private void mockDirectGroups(Set<String> groups) {
		when(authorityService.getContainingAuthorities(AuthorityType.GROUP, USER_NAME, true)).thenReturn(groups);
		when(authorityService.getContainingAuthoritiesInZone(eq(AuthorityType.GROUP), eq(USER_NAME), anyString(), any(), anyInt()))
				.thenReturn(groups);
		for (String group : groups) {
			when(authorityService.getAuthorityZones(group)).thenReturn(Set.of(AuthorityService.ZONE_APP_DEFAULT));
			when(authorityService.getShortName(group)).thenReturn(group.substring(AuthorityType.GROUP.getPrefixString().length()));
		}
	}

	private String exportCell(String column, boolean accountEnabled) throws IOException {
		try (MockedStatic<AuthorityHelper> authorityHelper = mockStatic(AuthorityHelper.class)) {
			authorityHelper.when(() -> AuthorityHelper.isAccountEnabled(USER_NAME)).thenReturn(accountEnabled);
			return readCell(export(), column);
		}
	}

	private byte[] export() throws IOException {
		WebScriptRequest req = mock(WebScriptRequest.class);
		WebScriptResponse res = mock(WebScriptResponse.class);
		ByteArrayOutputStream workbookBytes = new ByteArrayOutputStream();
		when(req.getParameter(SEARCH_PARAMETER)).thenReturn("*");
		when(res.getOutputStream()).thenReturn(nonClosing(workbookBytes));
		webScript.execute(req, res);
		return workbookBytes.toByteArray();
	}

	private static OutputStream nonClosing(ByteArrayOutputStream target) {
		return new OutputStream() {
			@Override
			public void write(int b) {
				target.write(b);
			}
		};
	}

	private static String readCell(byte[] workbookBytes, String column) throws IOException {
		try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(workbookBytes))) {
			Sheet sheet = workbook.getSheetAt(0);
			Row header = sheet.getRow(0);
			for (int i = 0; i < header.getLastCellNum(); i++) {
				if (column.equals(header.getCell(i).getStringCellValue())) {
					return sheet.getRow(1).getCell(i).getStringCellValue();
				}
			}
			throw new AssertionError("Missing column " + column);
		}
	}
}
