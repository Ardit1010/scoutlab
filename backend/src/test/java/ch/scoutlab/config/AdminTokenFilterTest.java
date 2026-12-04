package ch.scoutlab.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class AdminTokenFilterTest {

    private MockHttpServletResponse call(AdminTokenFilter filter, String uri, String token) throws Exception {
        var req = new MockHttpServletRequest("POST", uri);
        req.setRequestURI(uri);
        if (token != null) req.addHeader(AdminTokenFilter.HEADER, token);
        var res = new MockHttpServletResponse();
        filter.doFilter(req, res, new MockFilterChain());
        return res;
    }

    @Test
    void adminIsOpenWhenNoTokenConfigured() throws Exception {
        assertThat(call(new AdminTokenFilter(""), "/api/admin/reset", null).getStatus()).isEqualTo(200);
    }

    @Test
    void adminNeedsTheRightToken() throws Exception {
        var filter = new AdminTokenFilter("s3cret");
        assertThat(call(filter, "/api/admin/reset", null).getStatus()).isEqualTo(401);
        assertThat(call(filter, "/api/admin/reset", "wrong").getStatus()).isEqualTo(401);
        assertThat(call(filter, "/api/admin/reset", "s3cret").getStatus()).isEqualTo(200);
    }

    @Test
    void publicPagesStayOpen() throws Exception {
        assertThat(call(new AdminTokenFilter("s3cret"), "/api/compare", null).getStatus()).isEqualTo(200);
    }
}
