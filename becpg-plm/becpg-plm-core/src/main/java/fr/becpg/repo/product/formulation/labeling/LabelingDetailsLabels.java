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

import java.util.Optional;

import org.alfresco.service.cmr.repository.NodeRef;

/**
 * Source of the labels displayed in the labeling details, in the locale of
 * the user reading them.
 *
 * @author matthieu
 */
public interface LabelingDetailsLabels {

    /**
     * Finds the legal name of a labeling component.
     *
     * @param nodeRef the component (ingredient, ingredient type, product)
     * @param plural whether the plural legal name is wanted
     * @return the legal name, empty when the node has none in any locale
     */
    Optional<String> findLegalName(NodeRef nodeRef, boolean plural);

    /**
     * Finds the characteristic name of a labeling component.
     *
     * @param nodeRef the component
     * @return the characteristic name, empty when the node has none
     */
    Optional<String> findCharactName(NodeRef nodeRef);

    /**
     * Finds the name of a characteristic listed on a component: allergen,
     * geographic origin or bio origin. The legal name comes first, then the
     * characteristic name.
     *
     * @param nodeRef the characteristic
     * @return the displayed name, empty when the node has none
     */
    Optional<String> findCharactLabel(NodeRef nodeRef);

    /**
     * Finds the label of a declaration type.
     *
     * @param declarationType the declaration type code (e.g. {@code Detail})
     * @return the translated label, empty when the code is unknown
     */
    Optional<String> findDeclarationTypeLabel(String declarationType);

}
