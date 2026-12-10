/*******************************************************************************
 *  Copyright (C) 2010-2026 beCPG.
 *
 *  This file is part of beCPG
 *
 *  beCPG is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU Lesser General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  beCPG is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU Lesser General Public License for more details.
 *
 *  You should have received a copy of the GNU Lesser General Public License along with beCPG.
 *   If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.web.theme;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.simple.parser.ParseException;
import org.springframework.extensions.surf.RequestContext;
import org.springframework.extensions.surf.exception.ConnectorServiceException;
import org.springframework.extensions.surf.site.AuthenticationUtil;
import org.springframework.extensions.surf.util.URLEncoder;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.connector.Connector;
import org.springframework.extensions.webscripts.connector.Response;

/**
 * Keeps the display preferences of the user in the HTTP session: the repository is asked once per session,
 * on the first page, and again only when a page is opened with {@link #RELOAD_PARAMETER} (right after the
 * user saved new preferences). Every other page reads the session, so that choosing a theme costs no
 * remote call per page. Thread-safe: it holds no state of its own.
 */
public class UserDisplayPreferencesStore {

	private static final Log logger = LogFactory.getLog(UserDisplayPreferencesStore.class);

	/** Session attribute holding the preferences of the user */
	public static final String SESSION_ATTRIBUTE = "fr.becpg.userDisplayPreferences";

	/** Page parameter that reloads the preferences from the repository */
	public static final String RELOAD_PARAMETER = "becpgReloadDisplay";

	private static final String ENDPOINT = "alfresco";

	private static final String PREFERENCES_URL = "/api/people/%s/preferences?pf=" + UserDisplayPreferences.PREFERENCE_FILTER;

	/**
	 * Returns the display preferences of the user of the request.
	 *
	 * @param context the request context
	 * @param request the HTTP request
	 * @return the preferences, {@link UserDisplayPreferences#NONE} for a guest or when they cannot be read
	 */
	public UserDisplayPreferences get(RequestContext context, HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		String userId = context.getUserId();
		if ((session == null) || (userId == null) || AuthenticationUtil.isGuest(userId)) {
			return UserDisplayPreferences.NONE;
		}
		if ((session.getAttribute(SESSION_ATTRIBUTE) instanceof UserDisplayPreferences cached) && (request.getParameter(RELOAD_PARAMETER) == null)) {
			return cached;
		}
		UserDisplayPreferences loaded = load(context, userId, session);
		session.setAttribute(SESSION_ATTRIBUTE, loaded);
		return loaded;
	}

	/**
	 * Reads the preferences from the repository. A failure is cached as "no preference" for the session:
	 * retrying on every page would cost a remote call per page, the very thing the session cache avoids.
	 */
	private UserDisplayPreferences load(RequestContext context, String userId, HttpSession session) {
		try {
			Connector connector = context.getServiceRegistry().getConnectorService().getConnector(ENDPOINT, userId, session);
			Response response = connector.call(String.format(PREFERENCES_URL, URLEncoder.encode(userId)));
			if (response.getStatus().getCode() != Status.STATUS_OK) {
				logger.warn("Unable to read the display preferences of " + userId + ", status " + response.getStatus().getCode());
				return UserDisplayPreferences.NONE;
			}
			return UserDisplayPreferences.fromJson(response.getResponse());
		} catch (ConnectorServiceException | ParseException e) {
			logger.warn("Unable to read the display preferences of " + userId, e);
			return UserDisplayPreferences.NONE;
		}
	}
}
