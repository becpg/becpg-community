package fr.becpg.repo.regulatory;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.alfresco.repo.policy.BehaviourFilter;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.security.AuthorityService;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import fr.becpg.model.SystemGroup;
import fr.becpg.repo.license.ModuleAccessGuard;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;

/**
 * Unit tests of the access control of the regulatory check: a user without the regulatory module runs no check.
 */
public class RegulatoryRouterServiceTest {

	private static final String USER = "alice";

	private static final NodeRef PRODUCT = new NodeRef("workspace://SpacesStore/0e3b5e0e-6b4a-4c79-9d53-b2d2f7d6a1c4");

	private final AbstractRegulatoryService decernisRegulatoryService = mock(AbstractRegulatoryService.class);

	private final AbstractRegulatoryService becpgRegulatoryService = mock(AbstractRegulatoryService.class);

	@SuppressWarnings("unchecked")
	private final AlfrescoRepository<RepositoryEntity> alfrescoRepository = mock(AlfrescoRepository.class);

	private final AuthorityService authorityService = mock(AuthorityService.class);

	private final ModuleAccessGuard moduleAccessGuard = mock(ModuleAccessGuard.class);

	private final RegulatoryRouterService router = new RegulatoryRouterService(decernisRegulatoryService, becpgRegulatoryService,
			alfrescoRepository, mock(BehaviourFilter.class), authorityService, moduleAccessGuard);

	private MockedStatic<AuthenticationUtil> authenticationUtil;

	@Before
	public void setUp() {
		authenticationUtil = mockStatic(AuthenticationUtil.class);
		authenticationUtil.when(AuthenticationUtil::isRunAsUserTheSystemUser).thenReturn(false);
		authenticationUtil.when(AuthenticationUtil::getRunAsUser).thenReturn(USER);
		when(authorityService.hasAdminAuthority()).thenReturn(false);
	}

	@After
	public void tearDown() {
		authenticationUtil.close();
	}

	@Test
	public void userWithoutTheRegulatoryModuleRunsNoCheck() {
		when(moduleAccessGuard.isGranted(SystemGroup.RegulatoryUser, USER)).thenReturn(false);

		ComplianceResult result = router.checkCompliance(PRODUCT, false);

		Assert.assertEquals(ComplianceResult.Status.NOT_AUTHORIZED, result.getStatus());
		verifyNoInteractions(becpgRegulatoryService, decernisRegulatoryService, alfrescoRepository);
	}
}
