package fr.becpg.repo.activity.unsubscribe;

import java.io.Serializable;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import java.util.Optional;
import java.util.function.UnaryOperator;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.admin.SysAdminParams;
import org.alfresco.repo.tenant.TenantAdminService;
import org.alfresco.repo.tenant.TenantService;
import org.alfresco.repo.tenant.TenantUtil;
import org.alfresco.service.cmr.attributes.AttributeService;
import org.alfresco.service.cmr.attributes.DuplicateAttributeException;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.PersonService;
import org.alfresco.service.transaction.TransactionService;
import org.alfresco.util.UrlUtil;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import fr.becpg.common.BeCPGException;

/**
 * One-click unsubscribe from the activity emails (RFC 8058).
 * <p>
 * Gives the email notifier the unsubscribe URL of each recipient, as a {@link UnaryOperator} (the patched Alfresco
 * notifier takes it as a {@code Function<String, String>}) so that the patched Alfresco
 * notifier needs no beCPG class, and disables the activity emails of the user designated by a valid token.
 * <p>
 * The secret key of the instance is created on the first email sent, in a transaction of its own, and stored as a
 * repository attribute, so that it survives restarts and is shared by every node of a cluster. Reading a token never creates it: an anonymous request
 * cannot write anything but the activity email setting of the user designated by a valid token.
 * <p>
 * Thread-safe: the key is cached in a volatile field once read.
 *
 * @author valentin
 */
@Service("activitiesUnsubscribeService")
public class ActivitiesUnsubscribeService implements UnaryOperator<String> {

	private static final Log logger = LogFactory.getLog(ActivitiesUnsubscribeService.class);

	/** Repository attribute holding the Base64 secret key of the instance. */
	static final String KEY_ATTRIBUTE = "becpg.activities.unsubscribe.key";

	/**
	 * Path of the unsubscribe webscript through the unauthenticated proxy of Share, relative to the Share URL: Share is
	 * the URL every user can reach, whereas the repository is often not exposed.
	 */
	static final String UNSUBSCRIBE_PATH = "/proxy/alfresco-noauth/becpg/activities/unsubscribe?token=";

	private static final int KEY_LENGTH = 32;

	private static final SecureRandom RANDOM = new SecureRandom();

	@Autowired
	private AttributeService attributeService;

	@Autowired
	private NodeService nodeService;

	@Autowired
	private PersonService personService;

	@Autowired
	private SysAdminParams sysAdminParams;

	@Autowired
	private TenantAdminService tenantAdminService;

	@Autowired
	private TransactionService transactionService;

	private volatile byte[] cachedKey;

	/**
	 * Builds the unsubscribe URL of a user.
	 *
	 * @param userName the recipient of the activity email
	 * @return the absolute unsubscribe URL
	 */
	@Override
	public String apply(String userName) {
		String token = codec(readStoredKey().orElseGet(this::createKey)).createToken(userName);
		return UrlUtil.getShareUrl(sysAdminParams) + UNSUBSCRIBE_PATH + token;
	}

	/**
	 * Disables the activity emails of the user designated by the token. An invalid, expired or unknown token
	 * changes nothing and raises nothing, so that the caller cannot tell the cases apart.
	 *
	 * @param token the token of the unsubscribe link
	 */
	public void unsubscribe(String token) {
		Optional<String> userName = readStoredKey().flatMap(key -> codec(key).readUserName(token));
		if (userName.isPresent()) {
			disableActivityEmails(userName.get());
		} else if (logger.isDebugEnabled()) {
			logger.debug("Ignored an invalid or expired activities unsubscribe token");
		}
	}

	private void disableActivityEmails(String userName) {
		TenantUtil.runAsSystemTenant(() -> {
			NodeRef person = personService.getPersonOrNull(userName);
			if (person != null) {
				nodeService.setProperty(person, ContentModel.PROP_EMAIL_FEED_DISABLED, true);
				logger.info("Activity emails disabled through the unsubscribe link for user: " + userName);
			}
			return null;
		}, tenantDomainOf(userName));
	}

	private String tenantDomainOf(String userName) {
		return tenantAdminService.isEnabled() ? tenantAdminService.getUserDomain(userName) : TenantService.DEFAULT_DOMAIN;
	}

	private UnsubscribeTokenCodec codec(byte[] key) {
		return new UnsubscribeTokenCodec(key, sysAdminParams.getAlfrescoHost(), Clock.systemUTC());
	}

	private Optional<byte[]> readStoredKey() {
		if (cachedKey == null) {
			Serializable storedKey = attributeService.getAttribute(KEY_ATTRIBUTE);
			if (storedKey instanceof String encodedKey) {
				cachedKey = Base64.getDecoder().decode(encodedKey);
			}
		}
		return Optional.ofNullable(cachedKey);
	}

	/**
	 * Creates the key of the instance in a transaction of its own, committed before any token is signed with it: a
	 * rollback of the caller transaction must not leave emails signed with a key that was never stored.
	 */
	private byte[] createKey() {
		byte[] key = new byte[KEY_LENGTH];
		RANDOM.nextBytes(key);
		try {
			transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
				attributeService.createAttribute(Base64.getEncoder().encodeToString(key), KEY_ATTRIBUTE);
				return null;
			}, false, true);
			cachedKey = key;
			return key;
		} catch (DuplicateAttributeException e) {
			logger.debug("Activities unsubscribe key created concurrently by another node, reading it back");
			return readStoredKey().orElseThrow(() -> new BeCPGException("Activities unsubscribe key cannot be read back", e));
		}
	}
}
