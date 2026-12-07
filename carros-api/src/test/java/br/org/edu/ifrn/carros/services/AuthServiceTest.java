package br.org.edu.ifrn.carros.services;

import br.org.edu.ifrn.carros.dto.LoginRequest;
import br.org.edu.ifrn.carros.dto.LoginResponse;
import br.org.edu.ifrn.carros.events.ModuloEvento;
import br.org.edu.ifrn.carros.model.PerfilUsuario;
import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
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

    @Mock
    private ApplicationEventPublisher publisher;

    @InjectMocks
    private AuthService service;

    private Usuario criarUsuarioCliente() {
        Usuario usuario = new Usuario(
                "Cliente Teste", "cliente@teste.local", "hash-da-senha");

        ReflectionTestUtils.setField(usuario, "id", 1L);
        return usuario;
    }

    private void configurarToken() {
        Jwt jwt = mock(Jwt.class);

        when(jwt.getTokenValue()).thenReturn("token-assinado");
        when(jwtEncoder.encode(any(JwtEncoderParameters.class)))
                .thenReturn(jwt);
    }

    private void configurarLoginValido() {
        when(usuarios.findByEmailIgnoreCase("cliente@teste.local"))
                .thenReturn(Optional.of(criarUsuarioCliente()));

        when(passwordEncoder.matches("SenhaTeste123", "hash-da-senha"))
                .thenReturn(true);

        configurarToken();
    }

    @Test
    void deveRealizarLoginComCredenciaisValidas() {
        configurarLoginValido();

        LoginResponse resultado = service.login(
                new LoginRequest("cliente@teste.local", "SenhaTeste123"));

        assertNotNull(resultado);
        assertEquals("token-assinado", resultado.token());
        assertEquals("Bearer", resultado.tipo());

        verify(usuarios).findByEmailIgnoreCase("cliente@teste.local");
        verify(passwordEncoder).matches("SenhaTeste123", "hash-da-senha");
        verify(jwtEncoder).encode(any(JwtEncoderParameters.class));

        ArgumentCaptor<ModuloEvento> captor =
                ArgumentCaptor.forClass(ModuloEvento.class);

        verify(publisher).publishEvent(captor.capture());

        ModuloEvento evento = captor.getValue();

        assertNotNull(evento.eventoId());
        assertNotNull(evento.ocorridoEm());
        assertEquals("AUTH", evento.modulo());
        assertEquals("LOGIN_REALIZADO", evento.acao());
        assertEquals(1L, evento.entidadeId());
        assertEquals(1L, evento.usuarioId());
        assertEquals("Login realizado com sucesso.", evento.descricao());
    }

    @Test
    void naoDevePermitirLoginComUsuarioInexistente() {
        when(usuarios.findByEmailIgnoreCase("inexistente@teste.local"))
                .thenReturn(Optional.empty());

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.login(new LoginRequest(
                        "inexistente@teste.local", "SenhaTeste123")));

        assertEquals(HttpStatus.UNAUTHORIZED, erro.getStatusCode());
        verifyNoInteractions(passwordEncoder, jwtEncoder, publisher);
    }

    @Test
    void naoDevePermitirLoginComSenhaIncorreta() {
        when(usuarios.findByEmailIgnoreCase("cliente@teste.local"))
                .thenReturn(Optional.of(criarUsuarioCliente()));

        when(passwordEncoder.matches("senha-incorreta", "hash-da-senha"))
                .thenReturn(false);

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.login(new LoginRequest(
                        "cliente@teste.local", "senha-incorreta")));

        assertEquals(HttpStatus.UNAUTHORIZED, erro.getStatusCode());
        verifyNoInteractions(jwtEncoder, publisher);
    }

    @Test
    void deveGerarTokenComPerfilEValidadeCorretos() {
        configurarLoginValido();

        LoginResponse resultado = service.login(
                new LoginRequest(" cliente@teste.local ", "SenhaTeste123"));

        assertEquals("token-assinado", resultado.token());

        ArgumentCaptor<JwtEncoderParameters> captor =
                ArgumentCaptor.forClass(JwtEncoderParameters.class);

        verify(jwtEncoder).encode(captor.capture());

        JwtClaimsSet claims = captor.getValue().getClaims();

        assertEquals("1", claims.getSubject());
        assertEquals(PerfilUsuario.CLIENTE.name(), claims.getClaim("perfil"));
        assertEquals("carros-api", claims.getClaim("iss"));

        assertEquals(Duration.ofHours(1),
                Duration.between(claims.getIssuedAt(), claims.getExpiresAt()));
    }
}