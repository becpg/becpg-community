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
package fr.becpg.repo.search.impl;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Map;

/**
 * Minimal HTTP access to the beCPG search indexer, kept behind an interface so the service
 * using it can be unit tested without a server.
 */
@FunctionalInterface
public interface SearchIndexerHttpClient {

    /**
     * Sends a GET request and returns the status code of the answer.
     *
     * @param uri the full request URI
     * @param headers the request headers
     * @param requestTimeout how long the whole request may take
     * @return the HTTP status code
     * @throws IOException when the server cannot be reached or the request times out
     * @throws InterruptedException when the calling thread is interrupted while waiting
     */
    int get(URI uri, Map<String, String> headers, Duration requestTimeout) throws IOException, InterruptedException;
}
