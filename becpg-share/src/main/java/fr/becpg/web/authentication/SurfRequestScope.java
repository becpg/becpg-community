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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License along with beCPG.
 *  If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.web.authentication;

import org.springframework.extensions.surf.RequestContext;
import org.springframework.extensions.surf.ServletUtil;
import org.springframework.extensions.surf.exception.RequestContextException;
import org.springframework.extensions.surf.support.ThreadLocalRequestContext;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Binds a Surf request context to the current thread for the duration of a block run by the AIMS filter, then puts
 * the request and the thread back as they were.
 *
 * Refreshing the access token or renewing the Alfresco ticket reaches Surf services that need a request context,
 * while the AIMS filter runs before Share builds one. Left in place, the context built for the refresh leaks into
 * the rest of the request: the Surf view request stored on it makes the web script runtime believe the request is
 * already initialised, so a <code>/service</code> web script such as the edit form runs without its user and the
 * repository answers 401 (#38446). Page and proxy requests build their own context and were not affected.
 *
 * Not thread-safe: a scope belongs to the request thread that opened it.
 *
 * @author matthieu
 */
public final class SurfRequestScope implements AutoCloseable {

    /**
     * Builds the request context of a request, the way the Surf request context factory does.
     */
    @FunctionalInterface
    public interface RequestContextBuilder {

        /**
         * Builds a request context for the request.
         *
         * @param request the HTTP request
         * @return the new request context, bound to the current thread
         * @throws RequestContextException if the context cannot be built
         */
        RequestContext build(HttpServletRequest request) throws RequestContextException;
    }

    private final HttpServletRequest request;

    private final RequestAttributes previousAttributes;

    private final boolean bindsViewRequest;

    private RequestContext createdContext;

    private SurfRequestScope(HttpServletRequest request) {
        this.request = request;
        this.previousAttributes = RequestContextHolder.getRequestAttributes();
        this.bindsViewRequest = request.getAttribute(ServletUtil.VIEW_REQUEST_ATTRIBUTE_NAME) == null;
    }

    /**
     * Binds a request context, the Spring request attributes and the Surf view request for the request.
     *
     * A request context already bound to the thread is reused and left in place on close.
     *
     * @param request the HTTP request
     * @param response the HTTP response
     * @param builder builds the request context when none is bound yet
     * @return the scope to close once the block is done
     * @throws RequestContextException if the request context cannot be built
     */
    public static SurfRequestScope open(HttpServletRequest request, HttpServletResponse response,
            RequestContextBuilder builder) throws RequestContextException {
        SurfRequestScope scope = new SurfRequestScope(request);
        scope.bindRequestContext(builder);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request, response));
        if (scope.bindsViewRequest) {
            ServletUtil.setRequest(request);
        }
        return scope;
    }

    private void bindRequestContext(RequestContextBuilder builder) throws RequestContextException {
        if (ThreadLocalRequestContext.getRequestContext() == null) {
            createdContext = builder.build(request);
            request.setAttribute(RequestContext.ATTR_REQUEST_CONTEXT, createdContext);
        }
    }

    /**
     * Unbinds what {@link #open} bound, so that Share builds and initialises its own request context afterwards.
     */
    @Override
    public void close() {
        if (bindsViewRequest) {
            request.removeAttribute(ServletUtil.VIEW_REQUEST_ATTRIBUTE_NAME);
        }
        if (createdContext != null) {
            request.removeAttribute(RequestContext.ATTR_REQUEST_CONTEXT);
            createdContext.release();
        }
        RequestContextHolder.setRequestAttributes(previousAttributes);
    }
}
