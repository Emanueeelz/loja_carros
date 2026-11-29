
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

                        // ERROS
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/error").permitAll()

                        // PAGINAS E ARQUIVOS PUBLICOS
                        .requestMatchers(HttpMethod.GET,
                                "/", "/index.html", "/detalhes.html",
                                "/login.html", "/cadastro.html", "/admin.html",
                                "/css/**", "/js/**").permitAll()

                        // LOGIN E CADASTRO
                        .requestMatchers(HttpMethod.POST,
                                "/auth/login", "/usuarios").permitAll()

                        // CATALOGO PUBLICO
                        .requestMatchers(HttpMethod.GET,
                                "/carros", "/carros/*", "/carros/*/foto",
                                "/carros/*/fotos/*").permitAll()

                        // TEST-DRIVES

                        // ADMIN lista todos os agendamentos
                        .requestMatchers(HttpMethod.GET, "/test-drives")
                        .hasRole("ADMIN")

                        // CLIENTE lista seus proprios agendamentos
                        .requestMatchers(HttpMethod.GET, "/test-drives/me")
                        .hasRole("CLIENTE")

                        // CLIENTE consulta somente agendamentos proprios
                        // ADMIN pode consultar qualquer agendamento
                        .requestMatchers(HttpMethod.GET, "/test-drives/*")
                        .hasAnyRole("ADMIN", "CLIENTE")

                        // CLIENTE cria agendamentos
                        .requestMatchers(HttpMethod.POST, "/test-drives")
                        .hasRole("CLIENTE")

                        // CLIENTE atualiza seus agendamentos
                        .requestMatchers(HttpMethod.PUT, "/test-drives/*")
                        .hasRole("CLIENTE")

                        // CLIENTE cancela seus agendamentos
                        .requestMatchers(HttpMethod.PATCH,
                                "/test-drives/*/cancelar")
                        .hasRole("CLIENTE")

                        // Somente ADMIN pode concluir um test-drive
                        .requestMatchers(HttpMethod.PATCH,
                                "/test-drives/*/realizar")
                        .hasRole("ADMIN")

                        // Bloqueia outras operacoes de test-drive
                        .requestMatchers("/test-drives/**").denyAll()

                        // GERENCIAMENTO ADMINISTRATIVO
                        .requestMatchers("/carros/**", "/usuarios/**", "/adm/**")
                        .hasRole("ADMIN")

                        // DEMAIS ROTAS BLOQUEADAS
                        .anyRequest().denyAll()
                )

                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt ->
                        jwt.jwtAuthenticationConverter(converter)))

                .build();
    }
}