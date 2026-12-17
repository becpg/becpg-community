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
package fr.becpg.repo.web.scripts.remote.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Collection;
import java.util.List;
import java.util.StringJoiner;

import org.alfresco.service.namespace.NamespaceException;
import org.alfresco.service.namespace.NamespacePrefixResolver;
import org.alfresco.service.namespace.QName;
import org.junit.Test;
import org.springframework.extensions.webscripts.WebScriptException;

public class AiRequestParametersTest {

    private static final String BCPG = "http://www.bcpg.fr/model/becpg/1.0";

    private final NamespacePrefixResolver namespaces = new NamespacePrefixResolver() {
        @Override
        public String getNamespaceURI(String prefix) {
            if ("bcpg".equals(prefix)) {
                return BCPG;
            }
            throw new NamespaceException("Unknown prefix " + prefix);
        }

        @Override
        public Collection<String> getPrefixes(String namespaceURI) {
            return List.of("bcpg");
        }

        @Override
        public Collection<String> getPrefixes() {
            return List.of("bcpg");
        }

        @Override
        public Collection<String> getURIs() {
            return List.of(BCPG);
        }
    };

    @Test
    public void readsTheAspectNamesWithoutBlanks() {
        assertEquals(List.of("composition", "sensory"), AiRequestParameters.aspects(" composition, ,sensory "));
        assertTrue(AiRequestParameters.aspects(null).isEmpty());
    }

    @Test
    public void skipsTheUnknownFieldsAndCapsTheProjection() {
        StringJoiner fields = new StringJoiner(",");
        fields.add("foo:bar");
        for (int i = 0; i < 30; i++) {
            fields.add("bcpg:field" + i);
        }

        assertEquals(AiRequestParameters.MAX_PROJECTION_FIELDS, AiRequestParameters.fields(fields.toString(), namespaces).size());
    }

    @Test
    public void readsTheTypeOrRefusesAnUnknownOne() {
        assertEquals(QName.createQName(BCPG, "rawMaterial"), AiRequestParameters.type("bcpg:rawMaterial", namespaces).orElseThrow());
        assertTrue(AiRequestParameters.type(" ", namespaces).isEmpty());
        assertThrows(WebScriptException.class, () -> AiRequestParameters.type("foo:bar", namespaces));
    }
}
