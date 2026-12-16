package org.alfresco.repo.security.authentication.identityservice;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.Properties;

import org.junit.Test;
import org.springframework.beans.factory.config.PropertyPlaceholderConfigurer;
import org.springframework.context.support.GenericXmlApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Checks that the beCPG identity-service subsystem files apply the remote user header property to the remoteUserMapper bean.
 */
public class IdentityServiceRemoteUserHeaderContextTest {

	private static final String SUBSYSTEM_PATH = "alfresco/subsystems/Authentication/identity-service/";

	private static final String HEADER_PROPERTY = "identity-service.authentication.remote-user-header.enabled";

	@Test
	public void headerIsIgnoredWithTheDefaultProperty() throws Exception {
		Properties properties = PropertiesLoaderUtils.loadProperties(new ClassPathResource(SUBSYSTEM_PATH + "becpg-identity-service-authentication.properties"));

		assertNull(remoteUserWith(properties));
	}

	@Test
	public void headerIsTrustedWhenThePropertyIsEnabled() {
		Properties properties = new Properties();
		properties.setProperty(HEADER_PROPERTY, "true");

		assertEquals("proxied.user", remoteUserWith(properties));
	}

	@SuppressWarnings("deprecation")
	private String remoteUserWith(Properties properties) {
		try (GenericXmlApplicationContext context = new GenericXmlApplicationContext()) {
			context.getBeanFactory().registerSingleton("remoteUserMapper", newMapper());
			PropertyPlaceholderConfigurer placeholders = new PropertyPlaceholderConfigurer();
			placeholders.setProperties(properties);
			context.addBeanFactoryPostProcessor(placeholders);
			context.load(new ClassPathResource(SUBSYSTEM_PATH + "becpg-identity-service-authentication-context.xml"));
			context.refresh();

			HttpServletRequest request = mock(HttpServletRequest.class);
			when(request.getHeader("X-Alfresco-Remote-User")).thenReturn("proxied.user");
			return context.getBean("remoteUserMapper", IdentityServiceRemoteUserMapper.class).getRemoteUser(request);
		}
	}

	private IdentityServiceRemoteUserMapper newMapper() {
		IdentityServiceJITProvisioningHandler jitProvisioningHandler = mock(IdentityServiceJITProvisioningHandler.class);
		when(jitProvisioningHandler.extractUserInfoAndCreateUserIfNeeded(null)).thenReturn(Optional.empty());
		IdentityServiceRemoteUserMapper mapper = new IdentityServiceRemoteUserMapper();
		mapper.setActive(true);
		mapper.setValidationFailureSilent(true);
		mapper.setBearerTokenResolver(mock(BearerTokenResolver.class));
		mapper.setJitProvisioningHandler(jitProvisioningHandler);
		return mapper;
	}
}
