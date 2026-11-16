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

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.extensions.surf.RequestContext;
import org.springframework.extensions.surf.ServletUtil;
import org.springframework.extensions.surf.exception.RequestContextException;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class SurfRequestScopeTest {

    private HttpServletRequest request;

    private HttpServletResponse response;

    private RequestContext builtContext;

    @Before
    public void setUp() {
        request = requestWithAttributes();
        response = mock(HttpServletResponse.class);
        builtContext = mock(RequestContext.class);
        RequestContextHolder.resetRequestAttributes();
    }

    @After
    public void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    public void bindsTheSurfViewRequestWhileOpen() throws RequestContextException {
        try (SurfRequestScope scope = SurfRequestScope.open(request, response, req -> builtContext)) {
            assertSame(request, ServletUtil.getRequest());
            assertSame(builtContext, request.getAttribute(RequestContext.ATTR_REQUEST_CONTEXT));
        }
    }

    @Test
    public void leavesNoSurfViewRequestOnTheRequestOnceClosed() throws RequestContextException {
        SurfRequestScope.open(request, response, req -> builtContext).close();

        assertNull(request.getAttribute(ServletUtil.VIEW_REQUEST_ATTRIBUTE_NAME));
        assertNull(request.getAttribute(RequestContext.ATTR_REQUEST_CONTEXT));
    }

    @Test
    public void releasesTheContextItBuilt() throws RequestContextException {
        SurfRequestScope.open(request, response, req -> builtContext).close();

        verify(builtContext).release();
    }

    @Test
    public void restoresThePreviousRequestAttributes() throws RequestContextException {
        RequestAttributes previous = mock(RequestAttributes.class);
        RequestContextHolder.setRequestAttributes(previous);

        SurfRequestScope.open(request, response, req -> builtContext).close();

        assertSame(previous, RequestContextHolder.getRequestAttributes());
    }

    @Test
    public void unbindsTheRequestAttributesWhenNoneWereBound() throws RequestContextException {
        SurfRequestScope.open(request, response, req -> builtContext).close();

        assertNull(RequestContextHolder.getRequestAttributes());
    }

    @Test
    public void keepsASurfViewRequestBoundBeforeTheScope() throws RequestContextException {
        HttpServletRequest viewRequest = mock(HttpServletRequest.class);
        request.setAttribute(ServletUtil.VIEW_REQUEST_ATTRIBUTE_NAME, viewRequest);

        SurfRequestScope.open(request, response, req -> builtContext).close();

        assertSame(viewRequest, request.getAttribute(ServletUtil.VIEW_REQUEST_ATTRIBUTE_NAME));
    }

    @Test
    public void bindsNothingWhenTheContextCannotBeBuilt() {
        RequestContextException failure = new RequestContextException("unavailable");
        try {
            SurfRequestScope.open(request, response, req -> {
                throw failure;
            });
            fail("The build failure must reach the caller");
        } catch (RequestContextException e) {
            assertSame(failure, e);
        }

        assertNull(RequestContextHolder.getRequestAttributes());
        verify(builtContext, never()).release();
    }

    private static HttpServletRequest requestWithAttributes() {
        Map<String, Object> attributes = new HashMap<>();
        HttpServletRequest httpRequest = mock(HttpServletRequest.class);
        when(httpRequest.getAttribute(anyString())).thenAnswer(invocation -> attributes.get(invocation.getArgument(0, String.class)));
        doAnswer(invocation -> attributes.put(invocation.getArgument(0), invocation.getArgument(1))).when(httpRequest)
                .setAttribute(anyString(), any());
        doAnswer(invocation -> attributes.remove(invocation.getArgument(0, String.class))).when(httpRequest)
                .removeAttribute(anyString());
        return httpRequest;
    }
}
