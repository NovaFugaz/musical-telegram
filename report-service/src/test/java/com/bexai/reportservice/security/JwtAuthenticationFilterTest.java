package com.bexai.reportservice.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import io.jsonwebtoken.JwtException;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private Claims claims;

    @Mock
    private FilterChain filterChain;

    @InjectMocks
    private JwtAuthenticationFilter filtro;

    @AfterEach
    void limpiarContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void doFilter_ConTokenValido_AutenticaConUsuarioYRol() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.addHeader("Authorization", "Bearer token-valido");

        when(jwtService.extractAllClaims("token-valido")).thenReturn(claims);
        when(claims.getSubject()).thenReturn("GER-001");
        when(claims.get("rol", String.class)).thenReturn("GERENCIA");

        filtro.doFilter(request, response, filterChain);

        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(autenticacion);
        assertEquals("GER-001", autenticacion.getName());
        assertTrue(autenticacion.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_GERENCIA")));

        verify(filterChain, times(1)).doFilter(request, response);
    }

    @Test
    void doFilter_SinTokenValido_NoAutenticaPeroContinuaLaCadena() throws Exception {
        MockHttpServletRequest sinEncabezado = new MockHttpServletRequest();

        MockHttpServletRequest sinBearer = new MockHttpServletRequest();
        sinBearer.addHeader("Authorization", "Basic dXN1YXJpbzpjbGF2ZQ==");

        MockHttpServletRequest conTokenInvalido = new MockHttpServletRequest();
        conTokenInvalido.addHeader("Authorization", "Bearer token-malo");
        when(jwtService.extractAllClaims("token-malo")).thenThrow(new JwtException("Token inválido"));

        MockHttpServletResponse response = new MockHttpServletResponse();

        filtro.doFilter(sinEncabezado, response, filterChain);
        filtro.doFilter(sinBearer, response, filterChain);
        filtro.doFilter(conTokenInvalido, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals(200, response.getStatus());

        verify(filterChain, times(1)).doFilter(sinEncabezado, response);
        verify(filterChain, times(1)).doFilter(sinBearer, response);
        verify(filterChain, times(1)).doFilter(conTokenInvalido, response);

        verify(jwtService, times(1)).extractAllClaims("token-malo");
        verifyNoMoreInteractions(jwtService);
    }

    @Test
    void doFilter_ConTokenValidoSinRolOSinUsuario_NoAutenticaYContinuaLaCadena() throws Exception {
        MockHttpServletRequest requestSinRol = new MockHttpServletRequest();
        requestSinRol.addHeader("Authorization", "Bearer token-sin-rol");

        MockHttpServletRequest requestSinUsuario = new MockHttpServletRequest();
        requestSinUsuario.addHeader("Authorization", "Bearer token-sin-usuario");

        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.extractAllClaims("token-sin-rol")).thenReturn(claims);
        when(jwtService.extractAllClaims("token-sin-usuario")).thenReturn(claims);

        when(claims.getSubject()).thenReturn("GER-001", (String) null);
        when(claims.get("rol", String.class)).thenReturn(null);

        filtro.doFilter(requestSinRol, response, filterChain);
        filtro.doFilter(requestSinUsuario, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());

        verify(filterChain, times(1)).doFilter(requestSinRol, response);
        verify(filterChain, times(1)).doFilter(requestSinUsuario, response);
    }
}
