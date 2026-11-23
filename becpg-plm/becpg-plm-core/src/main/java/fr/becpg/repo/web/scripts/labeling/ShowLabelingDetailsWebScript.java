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
package fr.becpg.repo.web.scripts.labeling;

import java.io.IOException;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.PermissionService;
import org.springframework.extensions.surf.util.I18NUtil;
import org.springframework.extensions.webscripts.AbstractWebScript;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptException;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.model.PLMModel;
import fr.becpg.repo.product.formulation.labeling.LabelingDetailsLocalizer;
import fr.becpg.repo.product.formulation.labeling.RepositoryLabelingDetailsLabels;

/**
 * Returns the labeling details tree of an ingredient labeling list item,
 * translated into the locale of the user.
 *
 * @author matthieu
 */
public class ShowLabelingDetailsWebScript extends AbstractWebScript {

    private static final String PARAM_NODEREF = "nodeRef";

    private static final String JSON_CONTENT_TYPE = "application/json";

    private static final String UTF_8 = "UTF-8";

    private NodeService nodeService;

    private NodeService mlNodeService;

    private PermissionService permissionService;

    /**
     * Sets the node service, with permission checks, used to read the
     * labeling list item.
     *
     * @param nodeService the secured node service
     */
    public void setNodeService(NodeService nodeService) {
        this.nodeService = nodeService;
    }

    /**
     * Sets the multilingual aware node service used to read the labels.
     *
     * @param mlNodeService the multilingual aware node service
     */
    public void setMlNodeService(NodeService mlNodeService) {
        this.mlNodeService = mlNodeService;
    }

    /**
     * Sets the permission service checking the rights of the reader on the
     * labeled nodes.
     *
     * @param permissionService the permission service
     */
    public void setPermissionService(PermissionService permissionService) {
        this.permissionService = permissionService;
    }

    /** {@inheritDoc} */
    @Override
    public void execute(WebScriptRequest req, WebScriptResponse res) throws IOException {
        String jsonTree = (String) nodeService.getProperty(parseNodeRef(req), PLMModel.PROP_ILL_LOG_VALUE);
        LabelingDetailsLocalizer localizer = new LabelingDetailsLocalizer(new RepositoryLabelingDetailsLabels(mlNodeService, permissionService,
                I18NUtil.getLocale()));

        res.setContentType(JSON_CONTENT_TYPE);
        res.setContentEncoding(UTF_8);
        if (jsonTree != null) {
            res.getWriter().write(localizer.localize(jsonTree));
        }
    }

    private NodeRef parseNodeRef(WebScriptRequest req) {
        String nodeRef = req.getParameter(PARAM_NODEREF);
        if ((nodeRef == null) || !NodeRef.isNodeRef(nodeRef)) {
            throw new WebScriptException(Status.STATUS_BAD_REQUEST, "Invalid nodeRef parameter");
        }
        return new NodeRef(nodeRef);
    }

}
