package br.org.edu.ifrn.carros.services;

import br.org.edu.ifrn.carros.dto.CadastroUsuarioRequest;
import br.org.edu.ifrn.carros.dto.UsuarioRequest;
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
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository repository;

    @Mock
    private ApplicationEventPublisher publisher;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UsuarioService service;

    // criar usuario de teste com identificador

    private Usuario criarUsuario() {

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

    // teste 1 - listar usuarios cadastrados

    @Test
    void deveListarUsuarios() {

        Usuario usuario = criarUsuario();

        when(repository.findAll())
                .thenReturn(List.of(usuario));

        List<Usuario> resultado = service.listar();

        assertEquals(1, resultado.size());

        assertEquals(
                "Cliente Teste",
                resultado.get(0).getNome()
        );

        verify(repository).findAll();
    }

    // teste 2 - buscar usuario existente

    @Test
    void deveBuscarUsuarioExistente() {

        Usuario usuario = criarUsuario();

        when(repository.findById(1L))
                .thenReturn(Optional.of(usuario));

        Usuario resultado = service.buscar(1L);

        assertNotNull(resultado);

        assertEquals(
                "cliente@teste.local",
                resultado.getEmail()
        );

        verify(repository).findById(1L);
    }

    // teste 3 - impedir consulta de usuario inexistente

    @Test
    void naoDeveBuscarUsuarioInexistente() {

        when(repository.findById(99L))
                .thenReturn(Optional.empty());

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.buscar(99L)
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                erro.getStatusCode()
        );

        verifyNoInteractions(publisher);
    }

    // teste 4 - criar usuario com dados validos

    @Test
    void deveCriarUsuarioValido() {

        CadastroUsuarioRequest request =
                new CadastroUsuarioRequest(
                        " Cliente Teste ",
                        " Cliente@EXEMPLO.COM ",
                        "SenhaTeste123"
                );

        when(passwordEncoder.encode("SenhaTeste123"))
                .thenReturn("hash-protegido");

        when(repository.save(any(Usuario.class)))
                .thenAnswer(invocacao -> {

                    Usuario usuario = invocacao.getArgument(0);

                    ReflectionTestUtils.setField(
                            usuario,
                            "id",
                            5L
                    );

                    return usuario;
                });

        Usuario resultado = service.criar(request);

        // verifica dados e perfil do novo usuario

        assertNotNull(resultado);
        assertEquals(5L, resultado.getId());
        assertEquals("Cliente Teste", resultado.getNome());

        assertEquals(
                "cliente@exemplo.com",
                resultado.getEmail()
        );

        assertEquals(
                PerfilUsuario.CLIENTE,
                resultado.getPerfil()
        );

        // verifica se a senha foi enviada para codificacao

        assertEquals(
                "hash-protegido",
                resultado.getSenhaHash()
        );

        verify(passwordEncoder).encode("SenhaTeste123");

        verify(repository).existsByEmailIgnoreCase(
                "Cliente@EXEMPLO.COM"
        );

        verify(repository).save(any(Usuario.class));

        // verifica publicacao do evento de cadastro

        ArgumentCaptor<ModuloEvento> captor =
                ArgumentCaptor.forClass(ModuloEvento.class);

        verify(publisher).publishEvent(captor.capture());

        ModuloEvento evento = captor.getValue();

        assertEquals("USUARIOS", evento.modulo());
        assertEquals("USUARIO_CRIADO", evento.acao());
        assertEquals(5L, evento.entidadeId());
        assertEquals("Cliente Teste", evento.descricao());

        assertNotNull(evento.eventoId());
        assertNotNull(evento.ocorridoEm());
    }

    // teste 5 - impedir cadastro com email duplicado

    @Test
    void naoDeveCriarUsuarioComEmailDuplicado() {

        CadastroUsuarioRequest request =
                new CadastroUsuarioRequest(
                        "Outro Cliente",
                        "cliente@teste.local",
                        "SenhaTeste123"
                );

        when(repository.existsByEmailIgnoreCase(
                "cliente@teste.local"
        )).thenReturn(true);

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.criar(request)
        );

        assertEquals(
                HttpStatus.CONFLICT,
                erro.getStatusCode()
        );

        verify(repository, never()).save(any());

        verifyNoInteractions(passwordEncoder, publisher);
    }

    // teste 6 - atualizar dados de usuario existente

    @Test
    void deveAtualizarUsuarioExistente() {

        Usuario usuario = criarUsuario();

        when(repository.findById(1L))
                .thenReturn(Optional.of(usuario));

        UsuarioRequest request = new UsuarioRequest(
                "Cliente Atualizado",
                " NOVO@EXEMPLO.COM "
        );

        Usuario resultado = service.atualizar(1L, request);

        // verifica atualizacao de nome e email

        assertEquals(
                "Cliente Atualizado",
                resultado.getNome()
        );

        assertEquals(
                "novo@exemplo.com",
                resultado.getEmail()
        );

        verify(repository).existsByEmailIgnoreCaseAndIdNot(
                "NOVO@EXEMPLO.COM",
                1L
        );

        // verifica publicacao do evento de atualizacao

        ArgumentCaptor<ModuloEvento> captor =
                ArgumentCaptor.forClass(ModuloEvento.class);

        verify(publisher).publishEvent(captor.capture());

        assertEquals(
                "USUARIO_ATUALIZADO",
                captor.getValue().acao()
        );
    }

    // teste 7 - impedir atualizacao com email duplicado

    @Test
    void naoDeveAtualizarUsuarioComEmailDuplicado() {

        Usuario usuario = criarUsuario();

        when(repository.findById(1L))
                .thenReturn(Optional.of(usuario));

        when(repository.existsByEmailIgnoreCaseAndIdNot(
                "outro@teste.local",
                1L
        )).thenReturn(true);

        UsuarioRequest request = new UsuarioRequest(
                "Nome Alterado",
                "outro@teste.local"
        );

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.atualizar(1L, request)
        );

        assertEquals(
                HttpStatus.CONFLICT,
                erro.getStatusCode()
        );

        // confirma que os dados originais foram preservados

        assertEquals(
                "Cliente Teste",
                usuario.getNome()
        );

        assertEquals(
                "cliente@teste.local",
                usuario.getEmail()
        );

        verifyNoInteractions(publisher);
    }

    // teste 8 - excluir usuario existente

    @Test
    void deveExcluirUsuarioExistente() {

        Usuario usuario = criarUsuario();

        when(repository.findById(1L))
                .thenReturn(Optional.of(usuario));

        service.excluir(1L);

        // verifica exclusao no repositorio

        verify(repository).delete(usuario);

        // verifica publicacao do evento de exclusao

        ArgumentCaptor<ModuloEvento> captor =
                ArgumentCaptor.forClass(ModuloEvento.class);

        verify(publisher).publishEvent(captor.capture());

        ModuloEvento evento = captor.getValue();

        assertEquals(
                "USUARIO_EXCLUIDO",
                evento.acao()
        );

        assertEquals("USUARIOS", evento.modulo());
        assertEquals(1L, evento.entidadeId());
    }

    // teste 9 - impedir exclusao de usuario inexistente

    @Test
    void naoDeveExcluirUsuarioInexistente() {

        when(repository.findById(99L))
                .thenReturn(Optional.empty());

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.excluir(99L)
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                erro.getStatusCode()
        );

        verify(repository, never()).delete(any());

        verifyNoInteractions(publisher);
    }
}
