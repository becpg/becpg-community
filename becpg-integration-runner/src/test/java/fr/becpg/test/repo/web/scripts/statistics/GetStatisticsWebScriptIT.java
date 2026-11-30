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
package fr.becpg.test.repo.web.scripts.statistics;

import java.io.IOException;

import org.junit.Test;
import org.springframework.extensions.webscripts.Status;

import fr.becpg.test.BeCPGTestHelper;
import fr.becpg.test.PLMBaseTestCase;
import fr.becpg.test.utils.TestWebscriptExecuters;
import fr.becpg.test.utils.TestWebscriptExecuters.GetRequest;

/**
 * Reading the audit through {@code GET /becpg/stats/{type}} is reserved to administrators, in the deployed webscript.
 */
public class GetStatisticsWebScriptIT extends PLMBaseTestCase {

	private static final String PLAIN_USER = "audit_reader_test";
	private static final String PLAIN_USER_PASSWORD = "PWD";
	private static final String STATISTICS_URL = "/becpg/stats/formulation";

	@Test
	public void readingTheAuditIsReservedToAdministrators() throws IOException {
		inWriteTx(() -> {
			BeCPGTestHelper.createUser(PLAIN_USER);
			return null;
		});

		TestWebscriptExecuters.sendRequest(new GetRequest(STATISTICS_URL), Status.STATUS_UNAUTHORIZED, PLAIN_USER, PLAIN_USER_PASSWORD);

		TestWebscriptExecuters.sendRequest(new GetRequest(STATISTICS_URL), Status.STATUS_OK);
	}
}
