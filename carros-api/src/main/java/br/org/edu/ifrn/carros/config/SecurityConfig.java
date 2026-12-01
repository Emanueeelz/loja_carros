package br.org.edu.ifrn.carros.config;

import jakarta.servlet.DispatcherType;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.List;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            String perfil = jwt.getClaimAsString("perfil");

            if (!"ADMIN".equals(perfil) && !"CLIENTE".equals(perfil)) {
                return List.of();
            }

            return List.of(new SimpleGrantedAuthority("ROLE_" + perfil));
        });

        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)

                .authorizeHttpRequests(auth -> auth

                        // erros
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/error").permitAll()

                        // paginas e arquivos publicos
                        .requestMatchers(HttpMethod.GET,
                                "/", "/index.html", "/detalhes.html",
                                "/login.html", "/cadastro.html", "/admin.html",
                                "/agendamentos.html",
                                "/css/**", "/js/**").permitAll()

                        // login e cadastro
                        .requestMatchers(HttpMethod.POST,
                                "/auth/login", "/usuarios").permitAll()

                        // catalogo publico
                        .requestMatchers(HttpMethod.GET,
                                "/carros", "/carros/*", "/carros/*/foto",
                                "/carros/*/fotos/*").permitAll()

                        // test-drive

                        // consulta publica de horarios
                        .requestMatchers(HttpMethod.GET,
                                "/test-drives/disponibilidade")
                        .permitAll()

                        // admin - lista agendamentos
                        .requestMatchers(HttpMethod.GET, "/test-drives")
                        .hasRole("ADMIN")

                        // cliente - lista agendamentos
                        .requestMatchers(HttpMethod.GET, "/test-drives/me")
                        .hasRole("CLIENTE")

                        // cliente - consulta proprios agendamentos
                        // admin - consulta qualquer agendamento
                        .requestMatchers(HttpMethod.GET, "/test-drives/*")
                        .hasAnyRole("ADMIN", "CLIENTE")

                        // cliente - cria agendamentos
                        .requestMatchers(HttpMethod.POST, "/test-drives")
                        .hasRole("CLIENTE")

                        // cliente - atualiza seus agendamentos
                        .requestMatchers(HttpMethod.PUT, "/test-drives/*")
                        .hasRole("CLIENTE")

                        // cliente e admin - cancelar
                        .requestMatchers(HttpMethod.PATCH,
                                "/test-drives/*/cancelar")
                        .hasAnyRole("ADMIN", "CLIENTE")

                        // admin - concluir test-drive
                        .requestMatchers(HttpMethod.PATCH,
                                "/test-drives/*/realizar")
                        .hasRole("ADMIN")

                        // bloqueia outras operacoes de test-drive
                        .requestMatchers("/test-drives/**").denyAll()

                        // gerenciamento admin
                        .requestMatchers("/carros/**", "/usuarios/**", "/adm/**")
                        .hasRole("ADMIN")

                        // demais rotas bloqueadas
                        .anyRequest().denyAll()
                )

                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt ->
                        jwt.jwtAuthenticationConverter(converter)))

                .build();
    }
}
