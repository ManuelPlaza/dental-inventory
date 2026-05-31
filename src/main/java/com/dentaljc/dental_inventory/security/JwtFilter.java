package com.dentaljc.dental_inventory.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

// Registra esta clase como bean de Spring y garantiza que corre una sola vez por petición HTTP.
@Component
public class JwtFilter extends OncePerRequestFilter {

    // Clave criptográfica derivada del secreto JWT. Debe coincidir con el secreto
    // del Go backend; si no coinciden, los tokens del Go fallan la verificación aquí.
    private final SecretKey signingKey;

    // Lee jwt.secret de application.properties y lo convierte a SecretKey.
    // UTF_8 fija la codificación para que sea igual en cualquier sistema operativo.
    public JwtFilter(@Value("${jwt.secret}") String secret) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    // Las peticiones OPTIONS son preflight CORS: el navegador las envía automáticamente
    // antes de cada petición real para preguntar si el servidor acepta ese origen.
    // No llevan token ni datos, nunca deben ser bloqueadas por autenticación.
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String header = request.getHeader("Authorization");

        // Sin header Authorization o sin el prefijo "Bearer ", rechazar con 401.
        // El return es necesario para cortar el flujo y no seguir ejecutando el método.
        if (header == null || !header.startsWith("Bearer ")) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Missing or invalid Authorization header");
            return;
        }

        // "Bearer " tiene 7 caracteres incluyendo el espacio. substring(7) deja solo el token.
        String token = header.substring(7);

        try {
            // Una sola llamada que hace tres cosas:
            // 1. Verifica la firma HS256 con signingKey.
            // 2. Verifica que el token no haya expirado según el claim "exp".
            // 3. Parsea el payload JSON a un objeto Claims consultable.
            // Si cualquiera falla, lanza excepción y cae al catch.
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            // El Go backend emite tokens tipo "access" (1 hora, para la API)
            // y "refresh" (7 días, solo para obtener un nuevo access token).
            // Un refresh token no debe poder autenticar peticiones a los endpoints.
            String tokenType = claims.get("type", String.class);
            if (!"access".equals(tokenType)) {
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid token type");
                return;
            }

            // JJWT deserializa números JSON pequeños como Integer, no como Long.
            // Castear a Number primero y llamar longValue() funciona con ambos tipos.
            Long userId = ((Number) claims.get("user_id")).longValue();

            // Comunica a Spring Security que este request está autenticado.
            // Argumento 1 (userId): el principal, recuperable desde cualquier controller.
            // Argumento 2 (null): credenciales, ya no se necesitan después de validar el token.
            // Argumento 3 (List.of()): roles/authorities, vacío porque el sistema no los usa.
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(userId, null, List.of());

            SecurityContextHolder.getContext().setAuthentication(authentication);

        } catch (Exception e) {
            // Captura firma inválida, token expirado o formato incorrecto.
            // Siempre devuelve 401 sin exponer el detalle del error al cliente.
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid or expired token");
            return;
        }

        // Solo llega aquí si el token era válido.
        // Pasa la petición al siguiente filtro y eventualmente al controller.
        filterChain.doFilter(request, response);
    }
}
