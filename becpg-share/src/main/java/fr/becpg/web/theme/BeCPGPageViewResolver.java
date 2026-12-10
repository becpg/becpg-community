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

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.alfresco.web.site.SlingshotPageViewResolver;
import org.springframework.extensions.surf.mvc.PageView;
import org.springframework.extensions.surf.support.ThreadLocalRequestContext;
import org.springframework.extensions.surf.types.Page;
import org.springframework.web.servlet.view.AbstractUrlBasedView;

/**
 * Replaces the Share page view resolver (bean <code>pageViewResolver</code>) so that every page is rendered by
 * {@link BeCPGPageView}, which applies the theme the user chose.
 */
public class BeCPGPageViewResolver extends SlingshotPageViewResolver {

	private final UserDisplayPreferencesStore preferencesStore = new UserDisplayPreferencesStore();

	private Set<String> darkModeThemes = Set.of();

	/**
	 * Sets the themes that offer a dark rendering.
	 *
	 * @param darkModeThemes the theme ids
	 */
	public void setDarkModeThemes(List<String> darkModeThemes) {
		this.darkModeThemes = Set.copyOf(new HashSet<>(darkModeThemes));
	}

	/** {@inheritDoc} */
	@Override
	protected AbstractUrlBasedView buildView(String viewName) {
		Page page = ThreadLocalRequestContext.getRequestContext().getPage();
		if (page == null) {
			return null;
		}
		PageView view = new BeCPGPageView(new BeCPGPageView.PageViewServices(getWebframeworkConfigElement(), getModelObjectService(),
				getWebFrameworkResourceService(), getWebFrameworkRenderService(), getTemplatesContainer()), preferencesStore, darkModeThemes);
		view.setUrl(viewName);
		view.setPage(page);
		view.setUriTokens(ThreadLocalRequestContext.getRequestContext().getUriTokens());
		view.setUrlHelperFactory(getUrlHelperFactory());
		return view;
	}
}
