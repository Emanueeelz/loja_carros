
package br.org.edu.ifrn.carros.services;

import br.org.edu.ifrn.carros.dto.LoginRequest;
import br.org.edu.ifrn.carros.dto.LoginResponse;
import br.org.edu.ifrn.carros.model.PerfilUsuario;
import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.repository.UsuarioRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtEncoder jwtEncoder;

    @InjectMocks
    private AuthService service;

    // criar usuario de teste com identificador

    private Usuario criarUsuarioCliente() {

        Usuario usuario = new Usuario(
                "Cliente Teste",
                "cliente@teste.local",
                "hash-da-senha"
        );

        ReflectionTestUtils.setField(
                usuario,
                "id",
                1L
        );

        return usuario;
    }

    // configurar token retornado pelo gerador jwt

    private void configurarToken() {

        Jwt jwt = mock(Jwt.class);

        when(jwt.getTokenValue())
                .thenReturn("token-assinado");

        when(jwtEncoder.encode(any(JwtEncoderParameters.class)))
                .thenReturn(jwt);
    }

    // teste 1 - realizar login com credenciais validas

    @Test
    void deveRealizarLoginComCredenciaisValidas() {

        Usuario usuario = criarUsuarioCliente();

        when(usuarios.findByEmailIgnoreCase("cliente@teste.local"))
                .thenReturn(Optional.of(usuario));

        when(passwordEncoder.matches(
                "SenhaTeste123",
                "hash-da-senha"
        )).thenReturn(true);

        configurarToken();

        LoginRequest request = new LoginRequest(
                "cliente@teste.local",
                "SenhaTeste123"
        );

        LoginResponse resultado = service.login(request);

        assertNotNull(resultado);
        assertEquals("token-assinado", resultado.token());
        assertEquals("Bearer", resultado.tipo());

        verify(usuarios).findByEmailIgnoreCase(
                "cliente@teste.local"
        );

        verify(passwordEncoder).matches(
                "SenhaTeste123",
                "hash-da-senha"
        );

        verify(jwtEncoder).encode(
                any(JwtEncoderParameters.class)
        );
    }

    // teste 2 - impedir login com usuario inexistente

    @Test
    void naoDevePermitirLoginComUsuarioInexistente() {

        when(usuarios.findByEmailIgnoreCase(
                "inexistente@teste.local"
        )).thenReturn(Optional.empty());

        LoginRequest request = new LoginRequest(
                "inexistente@teste.local",
                "SenhaTeste123"
        );

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.login(request)
        );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                erro.getStatusCode()
        );

        verifyNoInteractions(passwordEncoder, jwtEncoder);
    }

    // teste 3 - impedir login com senha incorreta

    @Test
    void naoDevePermitirLoginComSenhaIncorreta() {

        Usuario usuario = criarUsuarioCliente();

        when(usuarios.findByEmailIgnoreCase("cliente@teste.local"))
                .thenReturn(Optional.of(usuario));

        when(passwordEncoder.matches(
                "senha-incorreta",
                "hash-da-senha"
        )).thenReturn(false);

        LoginRequest request = new LoginRequest(
                "cliente@teste.local",
                "senha-incorreta"
        );

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.login(request)
        );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                erro.getStatusCode()
        );

        verifyNoInteractions(jwtEncoder);
    }

    // teste 4 - gerar jwt com perfil e validade corretos

    @Test
    void deveGerarTokenComPerfilEValidadeCorretos() {

        Usuario usuario = criarUsuarioCliente();

        when(usuarios.findByEmailIgnoreCase("cliente@teste.local"))
                .thenReturn(Optional.of(usuario));

        when(passwordEncoder.matches(
                "SenhaTeste123",
                "hash-da-senha"
        )).thenReturn(true);

        configurarToken();

        LoginRequest request = new LoginRequest(
                " cliente@teste.local ",
                "SenhaTeste123"
        );

        LoginResponse resultado = service.login(request);

        assertEquals("token-assinado", resultado.token());

        // captura os dados enviados ao gerador jwt

        ArgumentCaptor<JwtEncoderParameters> captor =
                ArgumentCaptor.forClass(
                        JwtEncoderParameters.class
                );

        verify(jwtEncoder).encode(captor.capture());

        JwtClaimsSet claims = captor.getValue().getClaims();

        // verifica identificador e perfil do usuario

        assertEquals("1", claims.getSubject());

        assertEquals(
                PerfilUsuario.CLIENTE.name(),
                claims.getClaim("perfil")
        );

        // verifica emissor e duracao de uma hora

        assertEquals(
                "carros-api",
                claims.getClaim("iss")
        );

        assertEquals(
                Duration.ofHours(1),
                Duration.between(
                        claims.getIssuedAt(),
                        claims.getExpiresAt()
                )
        );
    }
}
