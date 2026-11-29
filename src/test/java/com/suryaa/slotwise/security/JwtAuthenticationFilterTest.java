
package com.suryaa.slotwise.security;

import io.jsonwebtoken.MalformedJwtException;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private CustomUserDetailsService userDetailsService;

    @Mock
    private FilterChain filterChain;

    @InjectMocks
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();

        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
    }

    @Test
    void shouldContinueFilterChainWhenAuthorizationHeaderIsMissing()
            throws Exception {

        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(jwtService, userDetailsService);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldAuthenticateUserWhenTokenIsValid()
            throws Exception {

        request.addHeader("Authorization", "Bearer valid-token");

        UserDetails userDetails = mock(UserDetails.class);

        when(jwtService.extractUsername("valid-token"))
                .thenReturn("patient@example.com");
        when(userDetailsService.loadUserByUsername("patient@example.com"))
                .thenReturn(userDetails);
        when(userDetails.isEnabled()).thenReturn(true);
        when(jwtService.isTokenValid("valid-token", userDetails))
                .thenReturn(true);

        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals(
                userDetails,
                SecurityContextHolder.getContext()
                        .getAuthentication().getPrincipal()
        );

        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldNotAuthenticateUserWhenTokenIsInvalid()
            throws Exception {

        request.addHeader("Authorization", "Bearer invalid-token");

        UserDetails userDetails = mock(UserDetails.class);

        when(jwtService.extractUsername("invalid-token"))
                .thenReturn("patient@example.com");
        when(userDetailsService.loadUserByUsername("patient@example.com"))
                .thenReturn(userDetails);
        when(userDetails.isEnabled()).thenReturn(true);
        when(jwtService.isTokenValid("invalid-token", userDetails))
                .thenReturn(false);

        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldNotAuthenticateDisabledUser()
            throws Exception {

        request.addHeader("Authorization", "Bearer valid-token");

        UserDetails userDetails = mock(UserDetails.class);

        when(jwtService.extractUsername("valid-token"))
                .thenReturn("inactive@example.com");
        when(userDetailsService.loadUserByUsername("inactive@example.com"))
                .thenReturn(userDetails);
        when(userDetails.isEnabled()).thenReturn(false);

        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());

        verify(jwtService, never()).isTokenValid(anyString(), any());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldContinueFilterChainWhenTokenIsMalformed()
            throws Exception {

        request.addHeader("Authorization", "Bearer malformed-token");

        when(jwtService.extractUsername("malformed-token"))
                .thenThrow(new MalformedJwtException("Invalid token"));

        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldClearContextWhenUserIsNotFound()
            throws Exception {

        request.addHeader("Authorization", "Bearer valid-token");

        when(jwtService.extractUsername("valid-token"))
                .thenReturn("missing@example.com");
        when(userDetailsService.loadUserByUsername("missing@example.com"))
                .thenThrow(new UsernameNotFoundException("User not found"));

        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }
}
