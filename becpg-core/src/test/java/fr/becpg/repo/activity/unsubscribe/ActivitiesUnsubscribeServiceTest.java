package fr.becpg.repo.activity.unsubscribe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Base64;
import java.util.Optional;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.admin.SysAdminParams;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.repo.tenant.TenantAdminService;
import org.alfresco.repo.transaction.RetryingTransactionHelper;
import org.alfresco.repo.transaction.RetryingTransactionHelper.RetryingTransactionCallback;
import org.alfresco.service.transaction.TransactionService;
import org.alfresco.service.cmr.attributes.AttributeService;
import org.alfresco.service.cmr.attributes.DuplicateAttributeException;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.PersonService;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

/**
 * Unit tests of the one-click unsubscribe of the activity emails.
 *
 * @author valentin
 */
public class ActivitiesUnsubscribeServiceTest {

	private static final byte[] KEY = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.US_ASCII);

	private static final String STORED_KEY = Base64.getEncoder().encodeToString(KEY);

	private static final String HOST = "plm.example.com";

	private static final String USER = "jdoe";

	private static final String URL_PREFIX = "https://plm.example.com/share/proxy/alfresco-noauth/becpg/activities/unsubscribe?token=";

	private static final NodeRef PERSON = new NodeRef("workspace://SpacesStore/jdoe-person");

	@Mock
	private AttributeService attributeService;

	@Mock
	private NodeService nodeService;

	@Mock
	private PersonService personService;

	@Mock
	private SysAdminParams sysAdminParams;

	@Mock
	private TenantAdminService tenantAdminService;

	@Mock
	private TransactionService transactionService;

	@Mock
	private RetryingTransactionHelper transactionHelper;

	@InjectMocks
	private ActivitiesUnsubscribeService service;

	private AutoCloseable mocks;

	@BeforeClass
	public static void initAuthenticationUtil() throws Exception {
		AuthenticationUtil authenticationUtil = new AuthenticationUtil();
		authenticationUtil.setDefaultAdminUserName("admin");
		authenticationUtil.setDefaultGuestUserName("guest");
		authenticationUtil.afterPropertiesSet();
	}

	@Before
	public void initMocks() {
		mocks = MockitoAnnotations.openMocks(this);
		when(sysAdminParams.getAlfrescoProtocol()).thenReturn("https");
		when(sysAdminParams.getAlfrescoHost()).thenReturn(HOST);
		when(sysAdminParams.getAlfrescoPort()).thenReturn(443);
		when(sysAdminParams.getAlfrescoContext()).thenReturn("alfresco");
		when(sysAdminParams.getShareProtocol()).thenReturn("https");
		when(sysAdminParams.getShareHost()).thenReturn(HOST);
		when(sysAdminParams.getSharePort()).thenReturn(443);
		when(sysAdminParams.getShareContext()).thenReturn("share");
		when(personService.getPersonOrNull(USER)).thenReturn(PERSON);
		when(transactionService.getRetryingTransactionHelper()).thenReturn(transactionHelper);
		when(transactionHelper.doInTransaction(any(), anyBoolean(), anyBoolean()))
				.thenAnswer(invocation -> ((RetryingTransactionCallback<?>) invocation.getArgument(0)).execute());
	}

	@After
	public void closeMocks() throws Exception {
		AuthenticationUtil.clearCurrentSecurityContext();
		mocks.close();
	}

	private static String tokenOf(String url) {
		assertTrue(url, url.startsWith(URL_PREFIX));
		return url.substring(URL_PREFIX.length());
	}

	private static Optional<String> readWithKey(byte[] key, String url) {
		return new UnsubscribeTokenCodec(key, HOST, Clock.systemUTC()).readUserName(tokenOf(url));
	}

	private static String validToken() {
		return new UnsubscribeTokenCodec(KEY, HOST, Clock.systemUTC()).createToken(USER);
	}

	@Test
	public void buildsTheUnsubscribeUrlOnTheShareProxy() {
		when(attributeService.getAttribute(ActivitiesUnsubscribeService.KEY_ATTRIBUTE)).thenReturn(STORED_KEY);

		String url = service.apply(USER);

		assertTrue(url, url.startsWith(URL_PREFIX));
		assertEquals(Optional.of(USER), readWithKey(KEY, url));
	}

	@Test
	public void reusesTheStoredKey() {
		when(attributeService.getAttribute(ActivitiesUnsubscribeService.KEY_ATTRIBUTE)).thenReturn(STORED_KEY);

		service.apply(USER);
		service.apply("jsmith");

		verify(attributeService, never()).createAttribute(any(), any());
		assertEquals(Optional.of(USER), readWithKey(KEY, service.apply(USER)));
	}

	@Test
	public void createsAndStoresAKeyWhenNoneExists() {
		ArgumentCaptor<Serializable> createdKey = ArgumentCaptor.forClass(Serializable.class);

		String url = service.apply(USER);

		verify(attributeService).createAttribute(createdKey.capture(), eq(ActivitiesUnsubscribeService.KEY_ATTRIBUTE));
		byte[] key = Base64.getDecoder().decode((String) createdKey.getValue());
		assertEquals(32, key.length);
		assertEquals(Optional.of(USER), readWithKey(key, url));
	}

	@Test
	public void commitsTheNewKeyInItsOwnTransaction() {
		String url = service.apply(USER);

		verify(transactionHelper).doInTransaction(any(), eq(false), eq(true));
		assertTrue(url, url.startsWith(URL_PREFIX));
	}

	@Test
	public void keepsTheKeyCreatedConcurrentlyByAnotherNode() {
		when(attributeService.getAttribute(ActivitiesUnsubscribeService.KEY_ATTRIBUTE)).thenReturn(null, STORED_KEY);
		doThrow(new DuplicateAttributeException(ActivitiesUnsubscribeService.KEY_ATTRIBUTE, null, null, null)).when(attributeService)
				.createAttribute(any(), eq(ActivitiesUnsubscribeService.KEY_ATTRIBUTE));

		String url = service.apply(USER);

		assertTrue(url, url.startsWith(URL_PREFIX));
		assertEquals(Optional.of(USER), readWithKey(KEY, url));
	}

	@Test
	public void disablesTheActivityEmailsOfAValidToken() {
		when(attributeService.getAttribute(ActivitiesUnsubscribeService.KEY_ATTRIBUTE)).thenReturn(STORED_KEY);

		service.unsubscribe(validToken());

		verify(nodeService).setProperty(PERSON, ContentModel.PROP_EMAIL_FEED_DISABLED, true);
	}

	@Test
	public void ignoresAnAlteredToken() {
		when(attributeService.getAttribute(ActivitiesUnsubscribeService.KEY_ATTRIBUTE)).thenReturn(STORED_KEY);
		String token = validToken();
		service.unsubscribe(token);
		verify(nodeService, times(1)).setProperty(PERSON, ContentModel.PROP_EMAIL_FEED_DISABLED, true);

		service.unsubscribe(token.substring(0, token.length() - 2));
		service.unsubscribe("garbage");
		service.unsubscribe(null);
		verify(nodeService, times(1)).setProperty(any(), any(), any());
	}

	@Test
	public void ignoresAValidTokenOfAnUnknownUser() {
		when(attributeService.getAttribute(ActivitiesUnsubscribeService.KEY_ATTRIBUTE)).thenReturn(STORED_KEY);
		String deletedUserToken = new UnsubscribeTokenCodec(KEY, HOST, Clock.systemUTC()).createToken("deleted.user");

		service.unsubscribe(deletedUserToken);
		verify(nodeService, never()).setProperty(any(), any(), any());

		service.unsubscribe(validToken());
		verify(nodeService).setProperty(eq(PERSON), eq(ContentModel.PROP_EMAIL_FEED_DISABLED), any());
	}

	@Test
	public void neverCreatesAKeyToReadAToken() {
		service.unsubscribe(validToken());

		verify(attributeService, never()).createAttribute(any(), anyString());
		verify(nodeService, never()).setProperty(any(), any(), any());
		when(attributeService.getAttribute(ActivitiesUnsubscribeService.KEY_ATTRIBUTE)).thenReturn(STORED_KEY);
		service.unsubscribe(validToken());
		verify(nodeService).setProperty(PERSON, ContentModel.PROP_EMAIL_FEED_DISABLED, true);
	}
}
