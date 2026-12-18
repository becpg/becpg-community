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
package fr.becpg.test.repo.web.scripts.entity;

import java.util.Locale;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.security.PermissionService;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Assert;
import org.junit.Test;

import fr.becpg.model.BeCPGModel;
import fr.becpg.test.BeCPGPLMTestHelper;
import fr.becpg.test.PLMBaseTestCase;
import fr.becpg.test.utils.TestWebscriptExecuters;
import fr.becpg.test.utils.TestWebscriptExecuters.PostRequest;
import fr.becpg.test.utils.TestWebscriptExecuters.Request;

/**
 * Checks that the picker items web script, which renders an association in a read-only form, shows
 * an entity template under its multilingual title, and still renders people and groups, which reach
 * the template as plain objects rather than nodes.
 */
public class EntityTemplatePickerItemsWebScriptIT extends PLMBaseTestCase {

    private static final String PICKER_ITEMS_URL = "/api/forms/picker/items";
    private static final String JSON_CONTENT_TYPE = "application/json";
    private static final String ENGLISH_READER = "templatePickerEnglishReader";
    private static final String FRENCH_READER = "templatePickerFrenchReader";
    private static final String READER_PASSWORD = "PWD";
    private static final String ENGLISH_TITLE = "Finished Product";
    private static final String FRENCH_TITLE = "Produit fini libellé";
    private static final String ADMINISTRATORS_GROUP = "GROUP_ALFRESCO_ADMINISTRATORS";
    private static final String ADMINISTRATORS_DISPLAY_NAME = "ALFRESCO_ADMINISTRATORS";

    @Test
    public void testTitledTemplateIsShownUnderTitleOfUserLanguage() throws Exception {
        NodeRef templateNodeRef = createTemplate("Template picker titled", titleInEnglishAndFrench());

        Assert.assertEquals(ENGLISH_TITLE, fetchPickerItemName(templateNodeRef, ENGLISH_READER));
        Assert.assertEquals(FRENCH_TITLE, fetchPickerItemName(templateNodeRef, FRENCH_READER));
    }

    @Test
    public void testTemplateWithoutTitleKeepsItsName() throws Exception {
        String name = "Template picker untitled";
        NodeRef templateNodeRef = createTemplate(name, null);

        Assert.assertEquals(name, fetchPickerItemName(templateNodeRef, ENGLISH_READER));
    }

    @Test
    public void testTitledEntityThatIsNotTemplateKeepsItsName() throws Exception {
        String name = "Raw material picker titled";
        NodeRef rawMaterialNodeRef = inWriteTx(() -> {
            NodeRef nodeRef = BeCPGPLMTestHelper.createRawMaterial(getTestFolderNodeRef(), name);
            nodeService.setProperty(nodeRef, ContentModel.PROP_TITLE, titleInEnglishAndFrench());
            return nodeRef;
        });

        Assert.assertEquals(name, fetchPickerItemName(rawMaterialNodeRef, ENGLISH_READER));
    }

    @Test
    public void testPersonIsShownUnderItsFullName() throws Exception {
        NodeRef personNodeRef = inReadTx(() -> personService.getPerson(FRENCH_READER));

        Assert.assertEquals("firstName lastName (" + FRENCH_READER + ")", fetchPickerItemName(personNodeRef, ENGLISH_READER));
    }

    @Test
    public void testGroupIsShownUnderItsDisplayName() throws Exception {
        NodeRef groupNodeRef = inReadTx(() -> authorityService.getAuthorityNodeRef(ADMINISTRATORS_GROUP));

        Assert.assertEquals(ADMINISTRATORS_DISPLAY_NAME, fetchPickerItemName(groupNodeRef, ENGLISH_READER));
    }

    @Override
    public void setUp() throws Exception {
        super.setUp();
        inWriteTx(() -> {
            createReader(ENGLISH_READER, Locale.ENGLISH);
            createReader(FRENCH_READER, Locale.FRENCH);
            return null;
        });
    }

    private void createReader(String userName, Locale contentLocale) {
        NodeRef personNodeRef = BeCPGPLMTestHelper.createUser(userName);
        nodeService.setProperty(personNodeRef, ContentModel.PROP_FIRSTNAME, "firstName");
        nodeService.setProperty(personNodeRef, ContentModel.PROP_LASTNAME, "lastName");
        nodeService.setProperty(personNodeRef, BeCPGModel.PROP_USER_CONTENT_LOCAL, contentLocale.getLanguage());
        permissionService.setPermission(getTestFolderNodeRef(), userName, PermissionService.CONSUMER, true);
    }

    private NodeRef createTemplate(String name, MLText title) {
        return inWriteTx(() -> {
            NodeRef nodeRef = BeCPGPLMTestHelper.createRawMaterial(getTestFolderNodeRef(), name);
            nodeService.addAspect(nodeRef, BeCPGModel.ASPECT_ENTITY_TPL, null);
            if (title != null) {
                nodeService.setProperty(nodeRef, ContentModel.PROP_TITLE, title);
            }
            return nodeRef;
        });
    }

    private static MLText titleInEnglishAndFrench() {
        MLText title = new MLText();
        title.addValue(Locale.ENGLISH, ENGLISH_TITLE);
        title.addValue(Locale.FRENCH, FRENCH_TITLE);
        return title;
    }

    private static String fetchPickerItemName(NodeRef nodeRef, String userName) throws Exception {
        String body = new JSONObject().put("items", new JSONArray().put(nodeRef.toString())).toString();
        Request request = new PostRequest(PICKER_ITEMS_URL, body, JSON_CONTENT_TYPE);
        JSONObject response = new JSONObject(
                TestWebscriptExecuters.sendRequest(request, 200, userName, READER_PASSWORD).getContentAsString());
        return response.getJSONObject("data").getJSONArray("items").getJSONObject(0).getString("name");
    }
}
