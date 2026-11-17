package fr.becpg.web.filter;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.Before;
import org.junit.Test;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Covers which Share resource URLs are cached for a year: only those whose path or query carries the
 * content checksum Surf generates.
 *
 * @author matthieu
 */
public class VersionedResourceCacheFilterTest {

    private static final String CHECKSUM = "85fe398e5deaf2958d87495ebd1e083d";

    private VersionedResourceCacheFilter filter;

    @Before
    public void setUp() {
        filter = new VersionedResourceCacheFilter();
    }

    @Test
    public void versionsFileNameWithChecksumSuffix() {
        assertTrue(filter.isVersioned(request("/share/res/js/yui-common_" + CHECKSUM + ".js", null)));
    }

    @Test
    public void versionsAggregateNamedAfterItsChecksum() {
        assertTrue(filter.isVersioned(request("/share/res/" + CHECKSUM + ".css", null)));
    }

    @Test
    public void versionsChecksumQueryParameter() {
        assertTrue(filter.isVersioned(request("/share/res/modules/editors/tinymce/tinymce.min.js", CHECKSUM)));
    }

    @Test
    public void ignoresPlainResource() {
        assertFalse(filter.isVersioned(request("/share/res/components/preview/pdfjs/pdf.worker.js", null)));
    }

    @Test
    public void ignoresBlankChecksumParameter() {
        assertFalse(filter.isVersioned(request("/share/res/js/alfresco.js", " ")));
    }

    @Test
    public void ignoresHashNotFollowedByExtension() {
        assertFalse(filter.isVersioned(request("/share/res/components/" + CHECKSUM + "/readme", null)));
    }

    @Test
    public void setsImmutableHeaderBeforeTheChainRuns() throws Exception {
        HttpServletResponse response = mock(HttpServletResponse.class);
        HttpServletRequest request = request("/share/res/css/beCPG_" + CHECKSUM + ".css", null);
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(response).setHeader(VersionedResourceCacheFilter.CACHE_CONTROL_HEADER, VersionedResourceCacheFilter.IMMUTABLE_CACHE_CONTROL);
        verify(chain).doFilter(request, response);
    }

    @Test
    public void leavesPlainResourceToSurf() throws Exception {
        HttpServletResponse response = mock(HttpServletResponse.class);
        HttpServletRequest request = request("/share/res/css/beCPG.css", null);

        filter.doFilter(request, response, mock(FilterChain.class));

        verify(response, never()).setHeader(anyString(), anyString());
    }

    private static HttpServletRequest request(String uri, String checksum) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn(uri);
        when(request.getParameter("checksum")).thenReturn(checksum);
        return request;
    }
}
