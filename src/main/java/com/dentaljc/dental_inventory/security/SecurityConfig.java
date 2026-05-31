package com.dentaljc.dental_inventory.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

// @Configuration indica que esta clase define beans de Spring.
// @EnableWebSecurity activa el motor de seguridad y reemplaza la config por defecto
// (que bloquea todo con un formulario de login que no sirve para una API REST).
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtFilter jwtFilter;

    public SecurityConfig(JwtFilter jwtFilter) {
        this.jwtFilter = jwtFilter;
    }

    // Define la cadena de filtros de seguridad que Spring aplica a cada petición HTTP.
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // Activa CORS con la configuración definida en corsConfigurationSource().
            // Sin esto el navegador bloquea peticiones del frontend (puerto 3000)
            // al microservicio (puerto 8081) porque son orígenes distintos.
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))

            // CSRF protege formularios HTML con sesiones de servidor.
            // Una API REST stateless con JWT no la necesita: el token ya protege
            // contra ese ataque. Si se deja activa, todos los POST/PUT/DELETE fallan.
            .csrf(csrf -> csrf.disable())

            // Cada petición se autentica solo con su token, sin sesiones HTTP.
            // Sin esto Spring guardaría estado por usuario en memoria, lo que
            // complica el escalado horizontal y rompe el modelo de microservicio.
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            .authorizeHttpRequests(auth ->
                // Las OPTIONS son preflight CORS: pasan siempre sin autenticación.
                auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                    // /error es la ruta interna de Spring Boot para manejar errores.
                    // Si se protege, los 401 del JwtFilter se convierten en 403.
                    .requestMatchers("/error").permitAll()
                    // Cualquier otro endpoint requiere un token JWT válido.
                    .anyRequest().authenticated())

            // Registra JwtFilter antes del filtro estándar de usuario/contraseña,
            // para que el token se valide antes de cualquier otra autenticación.
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    // Define qué orígenes, métodos y headers acepta el servidor.
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        // Acepta peticiones desde cualquier origen.
        // En producción conviene restringir al dominio real del frontend.
        config.setAllowedOriginPatterns(List.of("*"));

        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        config.setAllowedHeaders(List.of("*"));

        // false porque se usan tokens JWT en headers, no cookies con credenciales.
        config.setAllowCredentials(false);

        // Aplica esta configuración CORS a todas las rutas del microservicio.
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
