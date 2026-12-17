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
package fr.becpg.repo.web.scripts.search;

import java.io.Serializable;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;

import org.alfresco.model.ContentModel;
import org.alfresco.service.namespace.QName;

/**
 * Labels the values of the facets on properties holding a user name, such as the creator or the last modifier, with
 * the name of the person ("First Last") instead of the login, the login staying the value picked in the search.
 *
 * <p>The properties are those the Alfresco faceted search shows with a user name display handler.</p>
 */
public class PersonFacetLabels {

	/** The properties holding a user name. */
	static final Set<QName> PERSON_PROPERTIES = Set.of(ContentModel.PROP_CREATOR, ContentModel.PROP_MODIFIER, ContentModel.PROP_OWNER,
			ContentModel.PROP_LOCK_OWNER, ContentModel.PROP_WORKING_COPY_OWNER);

	private final UnaryOperator<String> displayNames;

	/**
	 * Creates the labels.
	 *
	 * @param displayNames gives the display name of a user from the login, blank or the login itself when the person is
	 *            unknown
	 */
	public PersonFacetLabels(UnaryOperator<String> displayNames) {
		this.displayNames = displayNames;
	}

	/**
	 * Tells whether a facet field holds user names.
	 *
	 * @param field the facet field
	 * @return {@code true} for a property holding a user name
	 */
	public boolean isPersonField(QName field) {
		return PERSON_PROPERTIES.contains(field);
	}

	/**
	 * Gives the label of a value of a facet field holding user names.
	 *
	 * @param field the facet field
	 * @param value the value, a login
	 * @return the name of the person, the login when the person has no name, empty for another field
	 */
	public Optional<String> labelOf(QName field, Serializable value) {
		if (!isPersonField(field) || (value == null)) {
			return Optional.empty();
		}
		String login = value.toString();
		String displayName = displayNames.apply(login);
		return Optional.of((displayName != null) && !displayName.isBlank() ? displayName : login);
	}
}
