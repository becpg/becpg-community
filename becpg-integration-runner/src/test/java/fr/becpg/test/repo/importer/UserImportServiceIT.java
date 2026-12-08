/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG.
 *
 * This file is part of beCPG
 *
 * beCPG is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * beCPG is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.test.repo.importer;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.repo.template.TemplateNode;
import org.alfresco.service.cmr.action.Action;
import org.alfresco.service.cmr.action.ActionService;
import org.alfresco.service.cmr.model.FileInfo;
import org.alfresco.service.cmr.repository.ChildAssociationRef;
import org.alfresco.service.cmr.repository.ContentWriter;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.TemplateService;
import org.alfresco.service.cmr.security.AuthorityType;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.jsoup.Jsoup;
import org.junit.After;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;
import org.springframework.test.util.ReflectionTestUtils;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.action.executer.UserImporterActionExecuter;
import fr.becpg.repo.authentication.BeCPGUserAccount;
import fr.becpg.repo.authentication.BeCPGUserAccountService;
import fr.becpg.repo.authentication.provider.IdentityServiceAccountProvider;
import fr.becpg.repo.helper.AuthorityHelper;
import fr.becpg.repo.importer.user.UserImporterService;
import fr.becpg.repo.mail.BeCPGMailService;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.web.scripts.users.ExportUsersWebScript;
import fr.becpg.test.BeCPGPLMTestHelper;
import fr.becpg.test.PLMBaseTestCase;

public class UserImportServiceIT extends PLMBaseTestCase {

	private static final String CSV_MIMETYPE = "text/csv";

	private static final String XLSX_MIMETYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

	private static final String FREEMARKER_ENGINE = "freemarker";

	private static final String IMPORT_USER_MAIL_TEMPLATE_PREFIX = "importuser-email";

	/** Its only special character, {@code ?}, lies outside the former special character alphabet. */
	private static final String PASSWORD_WITH_UNLISTED_SPECIAL = "Abcdefghij123?";

	/** Holds {@code &#9}, which an unescaped HTML mail shows as a tab instead of the three characters. */
	private static final String HTML_SENSITIVE_PASSWORD = "Ab&#9}cdEFgh12";

	/** Matches every other rule of the policy, so only its space can make the import fail. */
	private static final String PASSWORD_WITH_SPACE = "Abcdefgh 12345!";

	private static final String PASSWORD_POLICY_VIOLATION = "Password does not match the security policy";

	private static final long DEFERRED_IMPORT_TIMEOUT_MS = 60000L;

	private static final long DEFERRED_IMPORT_POLL_MS = 500L;

	@Autowired
	private UserImporterService userImporterService;

	@Autowired
	private TemplateService templateService;

	@Autowired
	private BeCPGUserAccountService beCPGUserAccountService;

	@Autowired
	private ActionService actionService;

	private static final Log logger = LogFactory.getLog(UserImportServiceIT.class);

	private final Set<String> usersToCleanup = new LinkedHashSet<>();

	private final Set<NodeRef> homeFoldersToCleanup = new LinkedHashSet<>();

	@After
	public void cleanupUsersAndHomeFolders() {
		inWriteTx(() -> {
			Set<NodeRef> foldersToDelete = new LinkedHashSet<>(homeFoldersToCleanup);
			for (String username : usersToCleanup) {
				if (personService.personExists(username)) {
					NodeRef personNodeRef = personService.getPerson(username);
					NodeRef homeFolder = (NodeRef) nodeService.getProperty(personNodeRef, ContentModel.PROP_HOMEFOLDER);
					if (homeFolder != null) {
						foldersToDelete.add(homeFolder);
					}
					personService.deletePerson(personNodeRef);
				}
			}
			for (NodeRef homeFolder : foldersToDelete) {
				if (homeFolder != null && nodeService.exists(homeFolder)) {
					nodeService.deleteNode(homeFolder);
				}
			}
			usersToCleanup.clear();
			homeFoldersToCleanup.clear();
			return null;
		});
	}

	@Test
	public void testImportUserXLSXShouldCreateUserWithDefaultImport() {
		String username = buildUsername("xlsx-default");
		trackUserForCleanup(username);
		NodeRef xlsx = inWriteTx(() -> createXlsxImport(buildFileName("xlsx-default", ".xlsx"),
				new String[] { "username", "password", "cm:firstName", "cm:lastName", "cm:email" },
				new String[] { username, "SecurePwd12345!", "Matthieu", "Dupont", "matthieu.dupont@test.com" }));

		inWriteTx(() -> {
			userImporterService.importUser(xlsx);
			return null;
		});

		assertUserProperties(username, "Matthieu", "Dupont", "matthieu.dupont@test.com", false);
	}

	@Test
	public void testImportUserCSVShouldCreateUserWithDefaultImport() {
		String username = buildUsername("csv-default");
		trackUserForCleanup(username);
		String csvContent = createCsvContent(
				new String[] { "username", "password", "cm:firstName", "cm:lastName", "cm:email" },
				new String[] { username, "SecurePwd12345!", "Matthieu", "Dupont", "matthieu.dupont@test.com" });
		NodeRef csv = inWriteTx(() -> createCsvImport(buildFileName("csv-default", ".csv"), csvContent));

		inWriteTx(() -> {
			userImporterService.importUser(csv);
			return null;
		});

		assertUserProperties(username, "Matthieu", "Dupont", "matthieu.dupont@test.com", false);
	}

	@Test
	public void testUserCreationWithWeakPasswordShouldFail() {
		String username = buildUsername("weak-pwd");
		trackUserForCleanup(username);
		
		BeCPGUserAccount userAccount = new BeCPGUserAccount();
		userAccount.setUserName(username);
		userAccount.setPassword("Weak1");
		userAccount.setFirstName("Matthieu");
		userAccount.setLastName("Dupont");
		userAccount.setEmail("matthieu.dupont@test.com");

		try {
			transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
				beCPGUserAccountService.getOrCreateUser(userAccount, true);
				return null;
			}, false, true);
			org.junit.Assert.fail("User creation should have failed due to weak password policy violation");
		} catch (Exception e) {
			// Expected exception
			boolean matches = e.getMessage().contains("Password does not match the security policy") || 
					(e.getCause() != null && e.getCause().getMessage().contains("Password does not match the security policy"));
			org.junit.Assert.assertTrue(matches);
		}
	}

	@Test
	public void testImportUserShouldKeepExistingValues() {
		assertMissingColumnDoesNotEraseValue("cm:firstName", false);
		assertMissingColumnDoesNotEraseValue("cm:lastName", false);
		assertMissingColumnDoesNotEraseValue("cm:email", false);
	}
	
	
	@Test
	public void testImportUserShouldKeepExistingValuesWithIDS() {
		assertMissingColumnDoesNotEraseValue("cm:firstName", true);
		assertMissingColumnDoesNotEraseValue("cm:lastName", true);
		assertMissingColumnDoesNotEraseValue("cm:email", true);
	}

	@Test
	public void testImportUserCSVShouldCreateIdsUserWhenIdentityServiceIsEnabled() {
		IdentityServiceAccountProvider originalProvider = (IdentityServiceAccountProvider) ReflectionTestUtils
				.getField(beCPGUserAccountService, "identityServiceAccountProvider");
		IdentityServiceAccountProvider mockProvider = createIdentityServiceAccountProviderMock();
		ReflectionTestUtils.setField(beCPGUserAccountService, "identityServiceAccountProvider", mockProvider);

		try {
			String username = buildUsername("ids-default");
			trackUserForCleanup(username);
			String csvContent = createCsvContent(
					new String[] { "username", "cm:firstName", "cm:lastName", "cm:email", "is_ids_user" },
					new String[] { username, "Ids", "User", "ids.user@test.com", "true" });
			NodeRef csv = inWriteTx(() -> createCsvImport(buildFileName("ids-default", ".csv"), csvContent));

			inWriteTx(() -> {
				userImporterService.importUser(csv);
				return null;
			});

			ArgumentCaptor<BeCPGUserAccount> userAccountCaptor = ArgumentCaptor.forClass(BeCPGUserAccount.class);
			Mockito.verify(mockProvider).registerAccount(userAccountCaptor.capture());
			BeCPGUserAccount userAccount = userAccountCaptor.getValue();

			assertEquals(username, userAccount.getUserName());
			assertEquals("Ids", userAccount.getFirstName());
			assertEquals("User", userAccount.getLastName());
			assertEquals("ids.user@test.com", userAccount.getEmail());
			assertUserProperties(username, "Ids", "User", "ids.user@test.com", true);
		} finally {
			ReflectionTestUtils.setField(beCPGUserAccountService, "identityServiceAccountProvider", originalProvider);
		}
	}

	@Test
	public void testImportUserShouldSendGeneratedPasswordMailRegardlessOfNotify() {
		BeCPGMailService originalMailService = (BeCPGMailService) ReflectionTestUtils.getField(beCPGUserAccountService,
				"beCPGMailService");
		BeCPGMailService mockMailService = Mockito.mock(BeCPGMailService.class);
		ReflectionTestUtils.setField(beCPGUserAccountService, "beCPGMailService", mockMailService);

		try {
			assertGeneratedPasswordMailSent(mockMailService, false);
			assertGeneratedPasswordMailSent(mockMailService, true);
		} finally {
			ReflectionTestUtils.setField(beCPGUserAccountService, "beCPGMailService", originalMailService);
		}
	}

	@Test
	public void testCreateNewUserWithGeneratedPasswordShouldSendSingleMailWithGeneratedPassword() {
		BeCPGMailService originalMailService = (BeCPGMailService) ReflectionTestUtils.getField(beCPGUserAccountService,
				"beCPGMailService");
		BeCPGMailService mockMailService = Mockito.mock(BeCPGMailService.class);
		ReflectionTestUtils.setField(beCPGUserAccountService, "beCPGMailService", mockMailService);

		try {
			String username = buildUsername("new-user-gen-pwd");
			trackUserForCleanup(username);

			String csvContent = createCsvContent(
					new String[] { "username", "cm:firstName", "cm:lastName", "cm:email", "should_generate_password", "notify" },
					new String[] { username, "NewFirst", "NewLast", "new.user@test.com", "true", "true" });
			NodeRef csv = inWriteTx(() -> createCsvImport(buildFileName("new-user-gen-pwd", ".csv"), csvContent));

			inWriteTx(() -> {
				userImporterService.importUser(csv);
				return null;
			});

			assertUserProperties(username, "NewFirst", "NewLast", "new.user@test.com", false);

			ArgumentCaptor<String> passwordCaptor = ArgumentCaptor.forClass(String.class);
			Mockito.verify(mockMailService, Mockito.times(1)).sendMailNewUser(Mockito.any(NodeRef.class), Mockito.eq(username), passwordCaptor.capture());
			Mockito.verify(mockMailService, Mockito.never()).sendMailNewPassword(Mockito.any(NodeRef.class), Mockito.anyString(), Mockito.anyString());

			String generatedPassword = passwordCaptor.getValue();
			assertNotNull("Generated password should not be null", generatedPassword);
			assertFalse("Generated password should not be empty", generatedPassword.isBlank());
			assertTrue("Generated password should be at least 14 characters", generatedPassword.length() >= 14);
		} finally {
			ReflectionTestUtils.setField(beCPGUserAccountService, "beCPGMailService", originalMailService);
		}
	}

	/**
	 * A synchronous import rule used to import the users inside the upload transaction: rows locked
	 * until that transaction ended, and every retry of the upload sent the account mails again. The
	 * import must start only once the upload is committed, and send one mail per account.
	 */
	@Test
	public void testImportUserRuleShouldImportOnlyOnceTheUploadIsCommitted() throws InterruptedException {
		BeCPGMailService originalMailService = (BeCPGMailService) ReflectionTestUtils.getField(beCPGUserAccountService,
				"beCPGMailService");
		BeCPGMailService mockMailService = Mockito.mock(BeCPGMailService.class);
		ReflectionTestUtils.setField(beCPGUserAccountService, "beCPGMailService", mockMailService);

		try {
			String username = buildUsername("deferred");
			trackUserForCleanup(username);
			String csvContent = createCsvContent(
					new String[] { "username", "cm:firstName", "cm:lastName", "cm:email", "should_generate_password", "notify" },
					new String[] { username, "DeferredFirst", "DeferredLast", "deferred.user@test.com", "true", "true" });

			inWriteTx(() -> {
				NodeRef csv = createCsvImport(buildFileName("deferred", ".csv"), csvContent);
				Action importUserAction = actionService.createAction(UserImporterActionExecuter.NAME);
				actionService.executeAction(importUserAction, csv, false, false);
				assertFalse("Users must not be imported inside the upload transaction", personService.personExists(username));
				return null;
			});

			waitForUser(username);
			assertUserProperties(username, "DeferredFirst", "DeferredLast", "deferred.user@test.com", false);
			Mockito.verify(mockMailService, Mockito.times(1)).sendMailNewUser(Mockito.any(NodeRef.class), Mockito.eq(username), Mockito.anyString());
		} finally {
			ReflectionTestUtils.setField(beCPGUserAccountService, "beCPGMailService", originalMailService);
		}
	}

	@Test
	public void testImportUserShouldAcceptAnyVisibleSpecialCharacterInPassword() {
		String username = buildUsername("unlisted-special");
		trackUserForCleanup(username);

		String csvContent = createCsvContent(new String[] { "username", "cm:firstName", "cm:lastName", "cm:email", "password" },
				new String[] { username, "Unlisted", "Special", "unlisted.special@test.com", PASSWORD_WITH_UNLISTED_SPECIAL });
		NodeRef csv = inWriteTx(() -> createCsvImport(buildFileName("unlisted-special", ".csv"), csvContent));

		try {
			inWriteTx(() -> {
				userImporterService.importUser(csv);
				return null;
			});
		} catch (RuntimeException e) {
			Throwable rootCause = e.getCause() != null ? e.getCause() : e;
			fail("Import should accept a password whose special character is '?': " + rootCause.getMessage());
		}

		assertUserProperties(username, "Unlisted", "Special", "unlisted.special@test.com", false);
	}

	@Test
	public void testImportUserWithSpaceInPasswordShouldFail() {
		String username = buildUsername("space-pwd");
		trackUserForCleanup(username);

		String csvContent = createCsvContent(new String[] { "username", "cm:firstName", "cm:lastName", "cm:email", "password" },
				new String[] { username, "Space", "Password", "space.password@test.com", PASSWORD_WITH_SPACE });
		NodeRef csv = inWriteTx(() -> createCsvImport(buildFileName("space-pwd", ".csv"), csvContent));

		try {
			inWriteTx(() -> {
				userImporterService.importUser(csv);
				return null;
			});
			fail("Import should reject a password containing a space");
		} catch (RuntimeException e) {
			assertTrue("Unexpected failure: " + e.getMessage(), hasMessageInCauseChain(e, PASSWORD_POLICY_VIOLATION));
		}

		assertFalse("No user must be created", inReadTx(() -> personService.personExists(username)));
	}

	@Test
	public void testImportUserMailTemplatesShowPasswordUnaltered() {
		Map<String, String> shownMailByTemplate = inReadTx(() -> {
			Map<String, String> shownMails = new HashMap<>();
			for (FileInfo template : findImportUserMailTemplates()) {
				shownMails.put(template.getName(), renderImportUserMailAsShown(template.getNodeRef(), HTML_SENSITIVE_PASSWORD));
			}
			return shownMails;
		});

		assertFalse("Import user mail templates should be deployed", shownMailByTemplate.isEmpty());
		for (Map.Entry<String, String> shownMail : shownMailByTemplate.entrySet()) {
			assertTrue("Mail template " + shownMail.getKey() + " should show the password unaltered",
					shownMail.getValue().contains(HTML_SENSITIVE_PASSWORD));
		}
	}

	@Test
	public void testImportUserShouldRenameUserNameToLowerCase() {
		String originalUsername = QName.createValidLocalName(name.getMethodName() + "-User");
		String lowerCaseUsername = originalUsername.toLowerCase();
		trackUserForCleanup(lowerCaseUsername);
		createExistingUser(originalUsername, "ExistingFirst", "ExistingLast", "existing@test.com");

		String csvContent = createCsvContent(
				new String[] { "username", "new_username", "cm:firstName", "cm:lastName", "cm:email" },
				new String[] { originalUsername, lowerCaseUsername, "ExistingFirst", "ExistingLast", "existing@test.com" });
		NodeRef csv = inWriteTx(() -> createCsvImport(buildFileName("rename-to-lowercase", ".csv"), csvContent));

		inWriteTx(() -> {
			userImporterService.importUser(csv);
			return null;
		});

		inReadTx(() -> {
			assertTrue(personService.personExists(lowerCaseUsername));
			NodeRef personNodeRef = personService.getPerson(lowerCaseUsername);
			assertEquals(lowerCaseUsername, nodeService.getProperty(personNodeRef, ContentModel.PROP_USERNAME));
			assertEquals(lowerCaseUsername, nodeService.getProperty(personNodeRef, ContentModel.PROP_OWNER));
			assertUserProperties(lowerCaseUsername, "ExistingFirst", "ExistingLast", "existing@test.com", false);
			return null;
		});
	}

	@Test
	public void testImportUserShouldRenameHomeFolderWhenTargetDeletedUserFolderAlreadyExists() {
		String user1 = "user-" + System.currentTimeMillis() + "-1";
		String user2 = "user-" + System.currentTimeMillis() + "-2";
		trackUserForCleanup(user1);

		NodeRef user1NodeRef = createExistingUser(user1, "User", "One", "user1@test.com");
		NodeRef user2NodeRef = createExistingUser(user2, "User", "Two", "user2@test.com");

		NodeRef user1HomeFolder = inReadTx(() -> (NodeRef) nodeService.getProperty(user1NodeRef, ContentModel.PROP_HOMEFOLDER));
		NodeRef user2HomeFolder = inReadTx(() -> (NodeRef) nodeService.getProperty(user2NodeRef, ContentModel.PROP_HOMEFOLDER));

		inWriteTx(() -> {
			personService.deletePerson(user1NodeRef);
			return null;
		});

		String csvContent = createCsvContent(
				new String[] { "username", "new_username", "cm:firstName", "cm:lastName", "cm:email" },
				new String[] { user2, user1, "User", "Two", "user2@test.com" });
		NodeRef csv = inWriteTx(() -> createCsvImport(buildFileName("rename-home-folder-conflict", ".csv"), csvContent));

		inWriteTx(() -> {
			userImporterService.importUser(csv);
			return null;
		});

		inReadTx(() -> {
			assertTrue(personService.personExists(user1));
			NodeRef renamedUserNodeRef = personService.getPerson(user1);
			assertEquals(user2NodeRef, renamedUserNodeRef);
			assertFalse(personService.personExists(user2));

			assertEquals(user1, nodeService.getProperty(user2HomeFolder, ContentModel.PROP_NAME));
			assertEquals(user1, nodeService.getProperty(user2HomeFolder, ContentModel.PROP_OWNER));
			assertEquals(user1 + " (1)", nodeService.getProperty(user1HomeFolder, ContentModel.PROP_NAME));
			return null;
		});
	}

	@Test
	public void testExportThenImportShouldLeaveUsersUnchanged() {
		String searchTerm = buildUsername("rt");
		String enabledUser = searchTerm + "-enabled";
		String disabledUser = searchTerm + "-disabled";
		createExistingUser(enabledUser, "EnabledFirst", "EnabledLast", "enabled@test.com");
		createExistingUser(disabledUser, "DisabledFirst", "DisabledLast", "disabled@test.com");
		List<String> groups = createNestedGroupsWithMember(searchTerm, enabledUser);
		inWriteTx(() -> {
			AuthorityHelper.disableAccount(disabledUser);
			return null;
		});

		try {
			Map<String, UserSnapshot> before = inReadTx(() -> snapshotUsers(enabledUser, disabledUser));
			assertFalse("Disabled user should be disabled before export", before.get(disabledUser).enabled());

			byte[] exportedUsers = inReadTx(() -> exportUsers(searchTerm));
			NodeRef xlsx = inWriteTx(() -> createImportFile(buildFileName("rt", ".xlsx"), XLSX_MIMETYPE,
					new ByteArrayInputStream(exportedUsers)));
			inWriteTx(() -> {
				userImporterService.importUser(xlsx);
				return null;
			});

			assertEquals(before, inReadTx(() -> snapshotUsers(enabledUser, disabledUser)));
		} finally {
			deleteGroupsCreatedFor(enabledUser, groups);
		}
	}

	/**
	 * State of a user that an export followed by an import of the same file must leave unchanged.
	 */
	private record UserSnapshot(boolean enabled, Set<String> directGroups, Map<QName, Serializable> properties) {
	}

	private Map<String, UserSnapshot> snapshotUsers(String... usernames) {
		Map<String, UserSnapshot> snapshots = new HashMap<>();
		for (String username : usernames) {
			NodeRef personNodeRef = personService.getPerson(username);
			Map<QName, Serializable> properties = new HashMap<>();
			for (QName property : List.of(ContentModel.PROP_FIRSTNAME, ContentModel.PROP_LASTNAME, ContentModel.PROP_EMAIL,
					ContentModel.PROP_TELEPHONE, ContentModel.PROP_ORGANIZATION, BeCPGModel.PROP_IS_SSO_USER)) {
				properties.put(property, nodeService.getProperty(personNodeRef, property));
			}
			snapshots.put(username, new UserSnapshot(AuthorityHelper.isAccountEnabled(username),
					authorityService.getContainingAuthorities(AuthorityType.GROUP, username, true), properties));
		}
		return snapshots;
	}

	/**
	 * Creates a parent group holding a child group, plus a sibling group, and puts the user in the child and the sibling.
	 *
	 * @return the full names of the created groups
	 */
	private List<String> createNestedGroupsWithMember(String prefix, String username) {
		return inWriteTx(() -> {
			String parent = authorityService.createAuthority(AuthorityType.GROUP, prefix + "-parent");
			String child = authorityService.createAuthority(AuthorityType.GROUP, prefix + "-child");
			String sibling = authorityService.createAuthority(AuthorityType.GROUP, prefix + "-sibling");
			authorityService.addAuthority(parent, child);
			authorityService.addAuthority(child, username);
			authorityService.addAuthority(sibling, username);
			return List.of(parent, child, sibling);
		});
	}

	private void deleteGroupsCreatedFor(String username, List<String> groups) {
		inWriteTx(() -> {
			Set<String> toDelete = new LinkedHashSet<>(groups);
			if (personService.personExists(username)) {
				toDelete.addAll(authorityService.getContainingAuthorities(AuthorityType.GROUP, username, true));
			}
			for (String group : toDelete) {
				if (authorityService.authorityExists(group)) {
					authorityService.deleteAuthority(group);
				}
			}
			return null;
		});
	}

	private byte[] exportUsers(String searchTerm) throws IOException {
		ExportUsersWebScript exportUsersWebScript = new ExportUsersWebScript();
		exportUsersWebScript.setNodeService(nodeService);
		exportUsersWebScript.setPersonService(personService);
		exportUsersWebScript.setAuthorityService(authorityService);

		WebScriptRequest req = Mockito.mock(WebScriptRequest.class);
		WebScriptResponse res = Mockito.mock(WebScriptResponse.class);
		ByteArrayOutputStream exportedUsers = new ByteArrayOutputStream();
		Mockito.when(req.getParameter("search")).thenReturn(searchTerm);
		Mockito.when(res.getOutputStream()).thenReturn(exportedUsers);
		exportUsersWebScript.execute(req, res);
		return exportedUsers.toByteArray();
	}

	private void assertMissingColumnDoesNotEraseValue(String missingColumn, boolean idsEnabled) {
		String userSuffix = missingColumn.replace(':', '-');
		String username = buildUsername(userSuffix + (idsEnabled ? "-ids" : "-std"));
		trackUserForCleanup(username);
		createExistingUser(username, "ExistingFirst", "ExistingLast", "existing@test.com");

		IdentityServiceAccountProvider originalProvider = null;
		IdentityServiceAccountProvider mockProvider = null;
		if (idsEnabled) {
			originalProvider = (IdentityServiceAccountProvider) ReflectionTestUtils.getField(beCPGUserAccountService,
					"identityServiceAccountProvider");
			mockProvider = createIdentityServiceAccountProviderMock();
			ReflectionTestUtils.setField(beCPGUserAccountService, "identityServiceAccountProvider", mockProvider);
		}

		try {
			List<String> headers = new ArrayList<>();
			List<String> values = new ArrayList<>();

			headers.add("username");
			values.add(username);
			if (idsEnabled) {
				headers.add("is_ids_user");
				values.add("true");
			}
			if (!"cm:firstName".equals(missingColumn)) {
				headers.add("cm:firstName");
				values.add("UpdatedFirst");
			}
			if (!"cm:lastName".equals(missingColumn)) {
				headers.add("cm:lastName");
				values.add("UpdatedLast");
			}
			if (!"cm:email".equals(missingColumn)) {
				headers.add("cm:email");
				values.add("updated@test.com");
			}

			String csvContent = createCsvContent(headers.toArray(new String[0]), values.toArray(new String[0]));
			NodeRef csv = inWriteTx(() -> createCsvImport(buildFileName(userSuffix, ".csv"), csvContent));

			inWriteTx(() -> {
				userImporterService.importUser(csv);
				return null;
			});

			String expectedFirstName = "cm:firstName".equals(missingColumn) ? "ExistingFirst" : "UpdatedFirst";
			String expectedLastName = "cm:lastName".equals(missingColumn) ? "ExistingLast" : "UpdatedLast";
			String expectedEmail = "cm:email".equals(missingColumn) ? "existing@test.com" : "updated@test.com";
			assertUserProperties(username, expectedFirstName, expectedLastName, expectedEmail, idsEnabled);

			if (mockProvider != null) {
				Mockito.verify(mockProvider).registerAccount(Mockito.any(BeCPGUserAccount.class));
			}
		} finally {
			if (originalProvider != null) {
				ReflectionTestUtils.setField(beCPGUserAccountService, "identityServiceAccountProvider", originalProvider);
			}
		}
	}

	private List<FileInfo> findImportUserMailTemplates() {
		NodeRef defaultTemplate = BeCPGQueryBuilder.createQuery().selectNodeByPath(repositoryHelper.getCompanyHome(),
				RepoConsts.EMAIL_NEW_USER_TEMPLATE);
		NodeRef templatesFolder = nodeService.getPrimaryParent(defaultTemplate).getParentRef();
		List<FileInfo> templates = new ArrayList<>();
		for (FileInfo file : fileFolderService.listFiles(templatesFolder)) {
			if (file.getName().startsWith(IMPORT_USER_MAIL_TEMPLATE_PREFIX)) {
				templates.add(file);
			}
		}
		return templates;
	}

	/**
	 * Renders the mail template, then reads it the way a mail client shows it: entities are decoded
	 * following the HTML5 rules, even without a trailing semicolon, and whitespace is collapsed.
	 */
	private String renderImportUserMailAsShown(NodeRef templateNodeRef, String password) {
		Map<String, Object> model = new HashMap<>();
		model.put("person", new TemplateNode(personService.getPerson(AuthenticationUtil.getAdminUserName()), serviceRegistry, null));
		model.put("username", AuthenticationUtil.getAdminUserName());
		model.put("password", password);
		model.put("shareUrl", "");
		model.put("mailLogoUrl", "");
		return Jsoup.parse(templateService.processTemplate(FREEMARKER_ENGINE, templateNodeRef.toString(), model)).body().text();
	}

	private void assertGeneratedPasswordMailSent(BeCPGMailService mockMailService, boolean notify) {
		String suffix = notify ? "generate-password-notify" : "generate-password-no-notify";
		String username = buildUsername(suffix);
		trackUserForCleanup(username);
		createExistingUser(username, "ExistingFirst", "ExistingLast", "existing@test.com");

		String csvContent = createCsvContent(
				new String[] { "username", "cm:firstName", "cm:lastName", "cm:email", "should_generate_password", "notify" },
				new String[] { username, "UpdatedFirst", "UpdatedLast", "updated@test.com", "true", String.valueOf(notify) });
		NodeRef csv = inWriteTx(() -> createCsvImport(buildFileName(suffix, ".csv"), csvContent));

		inWriteTx(() -> {
			userImporterService.importUser(csv);
			return null;
		});

		assertUserProperties(username, "UpdatedFirst", "UpdatedLast", "updated@test.com", false);
		Mockito.verify(mockMailService).sendMailNewPassword(Mockito.any(NodeRef.class), Mockito.eq(username), Mockito.anyString());
		Mockito.reset(mockMailService);
	}

	private NodeRef createExistingUser(String username, String firstName, String lastName, String email) {
		return inWriteTx(() -> {
			trackUserForCleanup(username);
			NodeRef personNodeRef = BeCPGPLMTestHelper.createUser(username);
			nodeService.setProperty(personNodeRef, ContentModel.PROP_FIRSTNAME, firstName);
			nodeService.setProperty(personNodeRef, ContentModel.PROP_LASTNAME, lastName);
			nodeService.setProperty(personNodeRef, ContentModel.PROP_EMAIL, email);
			trackHomeFolderForCleanup((NodeRef) nodeService.getProperty(personNodeRef, ContentModel.PROP_HOMEFOLDER));
			return personNodeRef;
		});
	}

	private void waitForUser(String username) throws InterruptedException {
		long deadline = System.currentTimeMillis() + DEFERRED_IMPORT_TIMEOUT_MS;
		while (Boolean.FALSE.equals(inReadTx(() -> personService.personExists(username)))) {
			assertTrue("User not imported after the upload commit: " + username, System.currentTimeMillis() < deadline);
			Thread.sleep(DEFERRED_IMPORT_POLL_MS);
		}
	}

	private void trackUserForCleanup(String username) {
		usersToCleanup.add(username);
	}

	private void trackHomeFolderForCleanup(NodeRef homeFolder) {
		if (homeFolder != null) {
			homeFoldersToCleanup.add(homeFolder);
		}
	}

	private static boolean hasMessageInCauseChain(Throwable throwable, String expectedMessage) {
		for (Throwable current = throwable; current != null; current = current.getCause()) {
			if (current.getMessage() != null && current.getMessage().contains(expectedMessage)) {
				return true;
			}
		}
		return false;
	}

	private void assertUserProperties(String username, String firstName, String lastName, String email, boolean idsEnabled) {
		inReadTx(() -> {
			assertTrue(personService.personExists(username));
			NodeRef personNodeRef = personService.getPerson(username);
			assertEquals(firstName, nodeService.getProperty(personNodeRef, ContentModel.PROP_FIRSTNAME));
			assertEquals(lastName, nodeService.getProperty(personNodeRef, ContentModel.PROP_LASTNAME));
			assertEquals(email, nodeService.getProperty(personNodeRef, ContentModel.PROP_EMAIL));
			assertEquals(Boolean.valueOf(idsEnabled), Boolean.valueOf(Boolean.TRUE.equals(nodeService.getProperty(personNodeRef, BeCPGModel.PROP_IS_SSO_USER))));
			return null;
		});
	}

	private IdentityServiceAccountProvider createIdentityServiceAccountProviderMock() {
		IdentityServiceAccountProvider mockProvider = Mockito.mock(IdentityServiceAccountProvider.class);
		Mockito.when(mockProvider.isEnabled()).thenReturn(Boolean.TRUE);
		Mockito.when(mockProvider.registerAccount(Mockito.any(BeCPGUserAccount.class))).thenReturn(true);
		Mockito.when(mockProvider.getZoneId()).thenReturn("AUTH.EXT.TEST");
		return mockProvider;
	}

	private NodeRef createCsvImport(String fileName, String csvContent) throws IOException {
		return createImportFile(fileName, CSV_MIMETYPE,
				new ByteArrayInputStream(csvContent.getBytes(StandardCharsets.UTF_8)));
	}

	private NodeRef createXlsxImport(String fileName, String[] headers, String[] rowValues) throws IOException {
		try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
			Sheet sheet = workbook.createSheet("Users");
			Row headerRow = sheet.createRow(0);
			for (int i = 0; i < headers.length; i++) {
				headerRow.createCell(i).setCellValue(headers[i]);
			}

			Row row = sheet.createRow(1);
			for (int i = 0; i < rowValues.length; i++) {
				row.createCell(i).setCellValue(rowValues[i]);
			}

			workbook.write(outputStream);
			return createImportFile(fileName, XLSX_MIMETYPE, new ByteArrayInputStream(outputStream.toByteArray()));
		}
	}

	private NodeRef createImportFile(String fileName, String mimetype, InputStream inputStream) throws IOException {
		ChildAssociationRef assocRef = nodeService.createNode(getTestFolderNodeRef(), ContentModel.ASSOC_CONTAINS,
				QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, QName.createValidLocalName(fileName)), ContentModel.TYPE_CONTENT);
		NodeRef nodeRef = assocRef.getChildRef();
		nodeService.setProperty(nodeRef, ContentModel.PROP_NAME, fileName);
		nodeService.setProperty(nodeRef, ContentModel.PROP_TITLE, fileName);
		nodeService.setProperty(nodeRef, ContentModel.PROP_DESCRIPTION, fileName);

		ContentWriter writer = contentService.getWriter(nodeRef, ContentModel.PROP_CONTENT, true);
		if (writer == null) {
			throw new IOException("Cannot write import file: " + fileName);
		}

		try (InputStream stream = inputStream) {
			writer.setMimetype(mimetype);
			writer.putContent(stream);
		}

		if (logger.isDebugEnabled()) {
			logger.debug("Import file successfully created: " + fileName);
		}
		return nodeRef;
	}

	private String createCsvContent(String[] headers, String[] rowValues) {
		return String.join(";", headers) + "\n" + String.join(";", rowValues);
	}

	private String buildUsername(String suffix) {
		return QName.createValidLocalName((name.getMethodName() + "-" + suffix).toLowerCase());
	}

	private String buildFileName(String suffix, String extension) {
		return QName.createValidLocalName(name.getMethodName() + "-" + suffix) + extension;
	}

}
