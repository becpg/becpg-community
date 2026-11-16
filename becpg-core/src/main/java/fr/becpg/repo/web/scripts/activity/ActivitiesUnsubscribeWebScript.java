package fr.becpg.repo.web.scripts.activity;

import java.util.HashMap;
import java.util.Map;

import org.springframework.extensions.surf.util.I18NUtil;
import org.springframework.extensions.webscripts.Cache;
import org.springframework.extensions.webscripts.DeclarativeWebScript;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptRequest;

import fr.becpg.repo.activity.unsubscribe.ActivitiesUnsubscribeService;

/**
 * Unauthenticated one-click unsubscribe link of the activity emails (RFC 8058).
 * <p>
 * The GET shows a confirmation page and changes nothing, since mail clients and security scanners open the links of
 * the emails they receive. The POST, sent by the mail client button or by the confirmation page, disables the activity
 * emails of the user designated by the token. Both answer the same page whatever the token, so that the endpoint tells
 * nothing about the users of the instance.
 *
 * @author valentin
 */
public class ActivitiesUnsubscribeWebScript extends DeclarativeWebScript {

	private static final String PARAM_TOKEN = "token";

	private static final String METHOD_POST = "POST";

	private static final String MESSAGE_PREFIX = "activities.unsubscribe.";

	private static final String[] MESSAGE_KEYS = { "title", "question", "button", "done" };

	private ActivitiesUnsubscribeService activitiesUnsubscribeService;

	/**
	 * <p>Setter for the field <code>activitiesUnsubscribeService</code>.</p>
	 *
	 * @param activitiesUnsubscribeService the service disabling the activity emails
	 */
	public void setActivitiesUnsubscribeService(ActivitiesUnsubscribeService activitiesUnsubscribeService) {
		this.activitiesUnsubscribeService = activitiesUnsubscribeService;
	}

	/** {@inheritDoc} */
	@Override
	protected Map<String, Object> executeImpl(WebScriptRequest req, Status status, Cache cache) {
		String token = req.getParameter(PARAM_TOKEN);
		if (METHOD_POST.equalsIgnoreCase(getDescription().getMethod())) {
			activitiesUnsubscribeService.unsubscribe(token);
		}
		cache.setNeverCache(true);
		return buildPageModel(token);
	}

	private static Map<String, Object> buildPageModel(String token) {
		Map<String, Object> model = new HashMap<>();
		model.put(PARAM_TOKEN, token == null ? "" : token);
		for (String key : MESSAGE_KEYS) {
			model.put(key, I18NUtil.getMessage(MESSAGE_PREFIX + key));
		}
		return model;
	}
}
