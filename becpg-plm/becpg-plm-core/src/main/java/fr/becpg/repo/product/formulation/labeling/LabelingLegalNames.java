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
 * You should have received a copy of the GNU Lesser General Public License along with beCPG.
 *  If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.repo.product.formulation.labeling;

import java.util.regex.Pattern;

import org.springframework.util.StringUtils;

/**
 * Formatting rules applied to ingredient legal names, shared by the labeling
 * formulation and the labeling details rendering.
 *
 * @author matthieu
 */
public final class LabelingLegalNames {

    private static final Pattern KEEP_CAPITAL_PATTERN = Pattern.compile("^([A-Z]{2}|[A-Z][1-9]|[A-Z]\\-|[A-Z]_).*$");

    private LabelingLegalNames() {
    }

    /**
     * Lower-cases the first letter of a legal name, unless it starts like an
     * acronym or a code (E-numbers, "UHT", ...).
     *
     * @param legalName the legal name
     * @return the uncapitalized legal name, or the input when it must be kept
     */
    public static String uncapitalize(String legalName) {
        if ((legalName == null) || legalName.isEmpty() || KEEP_CAPITAL_PATTERN.matcher(legalName).find()) {
            return legalName;
        }
        return StringUtils.uncapitalize(legalName);
    }

}
