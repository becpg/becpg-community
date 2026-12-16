package org.alfresco.repo.security.authentication.identityservice;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.Before;
import org.junit.Test;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Unit tests of the beCPG trust of the proxy user header by {@link IdentityServiceRemoteUserMapper}.
 */
public class IdentityServiceRemoteUserMapperTest {

	private static final String PROXY_HEADER = "X-Alfresco-Remote-User";

	private static final String PROXIED_USER = "proxied.user";

	private IdentityServiceRemoteUserMapper mapper;

	private HttpServletRequest request;

	@Before
	public void setUp() {
		BearerTokenResolver bearerTokenResolver = mock(BearerTokenResolver.class);
		IdentityServiceJITProvisioningHandler jitProvisioningHandler = mock(IdentityServiceJITProvisioningHandler.class);
		when(jitProvisioningHandler.extractUserInfoAndCreateUserIfNeeded(null)).thenReturn(Optional.empty());

		mapper = new IdentityServiceRemoteUserMapper();
		mapper.setActive(true);
		mapper.setValidationFailureSilent(true);
		mapper.setBearerTokenResolver(bearerTokenResolver);
		mapper.setJitProvisioningHandler(jitProvisioningHandler);

		request = mock(HttpServletRequest.class);
		when(request.getHeader(PROXY_HEADER)).thenReturn(PROXIED_USER);
	}

	@Test
	public void proxyHeaderIsIgnoredByDefault() {
		assertNull(mapper.getRemoteUser(request));
	}

	@Test
	public void proxyHeaderIsTrustedWhenEnabled() {
		mapper.setRemoteUserHeaderEnabled(true);

		assertEquals(PROXIED_USER, mapper.getRemoteUser(request));
	}

	@Test
	public void containerRemoteUserIsKeptWhenTheHeaderIsIgnored() {
		when(request.getRemoteUser()).thenReturn("container.user");

		assertEquals("container.user", mapper.getRemoteUser(request));
	}
}
