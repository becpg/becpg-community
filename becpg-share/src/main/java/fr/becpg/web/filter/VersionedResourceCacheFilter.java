/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG.
 *
 * This file is part of beCPG
 *
 * beCPG is free software: you can redistribute it and/or modify it under the
 * terms of the GNU Lesser General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option) any
 * later version.
 *
 * beCPG is distributed in the hope that it will be useful, but WITHOUT ANY
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR
 * A PARTICULAR PURPOSE. See the GNU Lesser General Public License for more
 * details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.web.filter;

import java.io.IOException;
import java.util.regex.Pattern;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Lets browsers keep Share resources whose URL carries a content checksum for a year.
 *
 * Surf names a resource after the MD5 of its content ({@code name_<md5>.js}, {@code /res/<md5>.js} for
 * an aggregate, or {@code ?checksum=<md5>}), so a changed file always gets a new URL and the old one can
 * be cached forever. Surf's own {@code ResourceController} only sets {@code max-age=86400}, and only when
 * no {@code Cache-Control} header is present yet, which is why this filter sets its header before the
 * chain runs. Resources without a checksum keep Surf's behaviour.
 *
 * The responses are static files shared by every user, so {@code public} is safe here.
 *
 * Thread-safe: the filter holds no mutable state.
 *
 * @author matthieu
 */
public class VersionedResourceCacheFilter implements Filter {

    static final String CACHE_CONTROL_HEADER = "Cache-Control";

    static final String IMMUTABLE_CACHE_CONTROL = "public, max-age=31536000, immutable";

    private static final String CHECKSUM_PARAMETER = "checksum";

    private static final Pattern CHECKSUM_FILE_NAME = Pattern.compile("(^|[/_])[0-9a-f]{32}\\.[A-Za-z0-9]+$");

    /**
     * Marks checksummed resources as immutable, then hands the request on.
     *
     * @param request the incoming request
     * @param response the outgoing response
     * @param chain the remaining filter chain
     * @throws IOException if the chain fails to write the resource
     * @throws ServletException if the chain fails
     */
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
        if ((request instanceof HttpServletRequest httpRequest) && (response instanceof HttpServletResponse httpResponse)
                && isVersioned(httpRequest)) {
            httpResponse.setHeader(CACHE_CONTROL_HEADER, IMMUTABLE_CACHE_CONTROL);
        }
        chain.doFilter(request, response);
    }

    /**
     * Tells whether the requested URL changes whenever the resource content changes.
     *
     * @param request the incoming request
     * @return true when the path or the query carries a content checksum
     */
    boolean isVersioned(HttpServletRequest request) {
        String checksum = request.getParameter(CHECKSUM_PARAMETER);
        if ((checksum != null) && !checksum.isBlank()) {
            return true;
        }
        String uri = request.getRequestURI();
        return (uri != null) && CHECKSUM_FILE_NAME.matcher(uri).find();
    }
}
