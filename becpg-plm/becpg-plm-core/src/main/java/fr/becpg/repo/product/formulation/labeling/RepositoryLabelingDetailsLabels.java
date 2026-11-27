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

import java.util.Locale;
import java.util.Optional;

import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.namespace.QName;
import org.springframework.extensions.surf.util.I18NUtil;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.helper.MLTextHelper;

/**
 * Reads the labeling details labels from the repository, in a given locale,
 * falling back on the closest locale available. A node the reader cannot
 * read gives no label.
 *
 * @author matthieu
 */
public class RepositoryLabelingDetailsLabels implements LabelingDetailsLabels {

    private final NodeService mlNodeService;

    private final PermissionService permissionService;

    private final Locale locale;

    /**
     * Creates a label source for one reader.
     *
     * @param mlNodeService a multilingual aware node service
     * @param permissionService the permission service, checking the reader's rights
     * @param locale the locale of the reader
     */
    public RepositoryLabelingDetailsLabels(NodeService mlNodeService, PermissionService permissionService, Locale locale) {
        this.mlNodeService = mlNodeService;
        this.permissionService = permissionService;
        this.locale = locale;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<String> findLegalName(NodeRef nodeRef, boolean plural) {
        if (plural) {
            Optional<String> pluralLegalName = findText(nodeRef, BeCPGModel.PROP_PLURAL_LEGAL_NAME);
            if (pluralLegalName.isPresent()) {
                return pluralLegalName;
            }
        }
        return findText(nodeRef, BeCPGModel.PROP_LEGAL_NAME);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<String> findCharactName(NodeRef nodeRef) {
        return findText(nodeRef, BeCPGModel.PROP_CHARACT_NAME);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<String> findCharactLabel(NodeRef nodeRef) {
        return findText(nodeRef, BeCPGModel.PROP_LEGAL_NAME).or(() -> findCharactName(nodeRef));
    }

    /** {@inheritDoc} */
    @Override
    public Optional<String> findDeclarationTypeLabel(String declarationType) {
        return Optional.ofNullable(I18NUtil.getMessage(LabelingFormulaContext.DECLARATION_TYPE_MESSAGE_PREFIX + declarationType, locale));
    }

    private Optional<String> findText(NodeRef nodeRef, QName property) {
        if (!mlNodeService.exists(nodeRef) || (permissionService.hasReadPermission(nodeRef) != AccessStatus.ALLOWED)) {
            return Optional.empty();
        }
        return Optional.ofNullable(toText(mlNodeService.getProperty(nodeRef, property))).filter(t -> !t.isBlank());
    }

    private String toText(Object value) {
        if (value instanceof MLText mlText) {
            return MLTextHelper.getClosestValue(mlText, locale);
        }
        return (value instanceof String s) ? s : null;
    }

}
