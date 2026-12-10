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

import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;

import org.alfresco.web.site.SlingshotPageView;
import org.springframework.extensions.config.WebFrameworkConfigElement;
import org.springframework.extensions.surf.ModelObject;
import org.springframework.extensions.surf.ModelObjectService;
import org.springframework.extensions.surf.RequestContext;
import org.springframework.extensions.surf.TemplatesContainer;
import org.springframework.extensions.surf.render.RenderService;
import org.springframework.extensions.surf.resource.ResourceService;
import org.springframework.extensions.surf.types.Configuration;
import org.springframework.extensions.surf.types.Page;

/**
 * Share page view that lets each user choose a theme. Share applies the global theme, then the site theme;
 * this view then applies the order of {@link ThemeResolver}, which puts the choice of the user above the site
 * and the global theme unless one of them is imposed. It also hands the color scheme to the page template
 * as the request value {@link #COLOR_SCHEME_VALUE}.
 * Every setting is read from objects Surf keeps in memory and from the HTTP session: no remote call per page.
 */
public class BeCPGPageView extends SlingshotPageView {

	/** Request value read by alfresco-template.ftl for the data-bc-color-scheme attribute */
	public static final String COLOR_SCHEME_VALUE = "becpgColorScheme";

	/** Surf property holding a theme id, on the site configuration and on a site dashboard */
	public static final String THEME_PROPERTY = "theme";

	/** Surf property telling that the theme beside it is imposed */
	public static final String THEME_FORCED_PROPERTY = "themeForced";

	private static final String SITE_TOKEN = "site";

	private static final String SITE_DASHBOARD_PAGE = "site/%s/dashboard";

	private static final String TRUE = "true";

	private final UserDisplayPreferencesStore preferencesStore;

	private final Set<String> darkModeThemes;

	/**
	 * Creates the view of one page request.
	 *
	 * @param context the services of the stock Share page view
	 * @param preferencesStore the session cache of the user display preferences
	 * @param darkModeThemes the ids of the themes that offer a dark rendering
	 */
	public BeCPGPageView(PageViewServices context, UserDisplayPreferencesStore preferencesStore, Set<String> darkModeThemes) {
		super(context.config(), context.modelObjectService(), context.resourceService(), context.renderService(), context.templatesContainer());
		this.preferencesStore = preferencesStore;
		this.darkModeThemes = darkModeThemes;
	}

	/** {@inheritDoc} */
	@Override
	protected void validateRequestContext(RequestContext context, HttpServletRequest request) throws Exception {
		super.validateRequestContext(context, request);
		UserDisplayPreferences preferences = preferencesStore.get(context, request);
		applyTheme(context, preferences);
		context.setValue(COLOR_SCHEME_VALUE, colorScheme(context.getThemeId(), preferences).attributeValue());
	}

	private void applyTheme(RequestContext context, UserDisplayPreferences preferences) {
		ThemeResolver resolver = new ThemeResolver(themeId -> getObjectService().getTheme(themeId) != null);
		resolver.resolve(readSettings(context, preferences)).filter(themeId -> !themeId.equals(context.getThemeId()))
				.map(getObjectService()::getTheme).ifPresent(context::setTheme);
	}

	private ThemeSettings readSettings(RequestContext context, UserDisplayPreferences preferences) {
		Configuration global = context.getSiteConfiguration();
		Page siteDashboard = siteDashboard(context);
		return new ThemeSettings(property(global, THEME_PROPERTY), TRUE.equals(property(global, THEME_FORCED_PROPERTY)),
				property(siteDashboard, THEME_PROPERTY), TRUE.equals(property(siteDashboard, THEME_FORCED_PROPERTY)), preferences.theme());
	}

	private Page siteDashboard(RequestContext context) {
		String siteId = context.getUriTokens().get(SITE_TOKEN);
		return siteId == null ? null : getObjectService().getPage(String.format(SITE_DASHBOARD_PAGE, siteId));
	}

	private static String property(ModelObject object, String name) {
		return object == null ? null : object.getProperty(name);
	}

	private ColorScheme colorScheme(String themeId, UserDisplayPreferences preferences) {
		return darkModeThemes.contains(themeId) ? preferences.colorScheme() : ColorScheme.LIGHT;
	}

	/**
	 * The services the stock Share page view is built with.
	 *
	 * @param config the web framework configuration
	 * @param modelObjectService the Surf model objects
	 * @param resourceService the Surf resources
	 * @param renderService the Surf rendering
	 * @param templatesContainer the page templates
	 */
	public record PageViewServices(WebFrameworkConfigElement config, ModelObjectService modelObjectService, ResourceService resourceService,
			RenderService renderService, TemplatesContainer templatesContainer) {
	}
}
