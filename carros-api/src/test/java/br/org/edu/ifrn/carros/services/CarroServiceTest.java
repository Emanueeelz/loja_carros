
package br.org.edu.ifrn.carros.services;

import br.org.edu.ifrn.carros.dto.CarroRequest;
import br.org.edu.ifrn.carros.events.CarroEvento;
import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.model.SituacaoCarro;
import br.org.edu.ifrn.carros.repository.CarroRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarroServiceTest {

    @Mock
    private CarroRepository repository;

    @Mock
    private ApplicationEventPublisher publisher;

    @Mock
    private FotoService fotos;

    @InjectMocks
    private CarroService service;

    // preparar sincronizacao das operacoes com fotografias

    @BeforeEach
    void prepararSincronizacao() {
        TransactionSynchronizationManager.initSynchronization();
    }

    // encerrar sincronizacao apos cada teste

    @AfterEach
    void encerrarSincronizacao() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    // criar dados validos de um veiculo

    private CarroRequest criarRequest() {
        return new CarroRequest(
                "Honda",
                "Civic",
                2022,
                2023,
                "Preto",
                15000,
                "Flex",
                "Automatico",
                new BigDecimal("105000.00"),
                "Veiculo utilizado nos testes",
                SituacaoCarro.DISPONIVEL
        );
    }

    // criar veiculo com situacao definida

    private Carro criarCarro(SituacaoCarro situacao) {
        CarroRequest request = criarRequest();

        return new Carro(
                request.marca(),
                request.modelo(),
                request.anoFabricacao(),
                request.anoModelo(),
                request.cor(),
                request.quilometragem(),
                request.combustivel(),
                request.transmissao(),
                request.preco(),
                request.descricao(),
                situacao
        );
    }

    // gerar fotografias simuladas

    private List<MultipartFile> criarImagens(int quantidade) {
        List<MultipartFile> imagens = new ArrayList<>();

        for (int i = 0; i < quantidade; i++) {
            imagens.add(mock(MultipartFile.class));
        }

        return imagens;
    }

    // teste 1 - listar veiculos utilizando filtros

    @Test
    void deveListarVeiculosComFiltros() {

        Carro carro = criarCarro(SituacaoCarro.DISPONIVEL);

        BigDecimal precoMin = new BigDecimal("50000.00");
        BigDecimal precoMax = new BigDecimal("120000.00");

        when(repository.pesquisar(
                "Honda",
                "Civic",
                precoMin,
                precoMax,
                2022
        )).thenReturn(List.of(carro));

        List<Carro> resultado = service.listar(
                " Honda ",
                " Civic ",
                precoMin,
                precoMax,
                2022
        );

        assertEquals(1, resultado.size());
        assertEquals("Honda", resultado.get(0).getMarca());
        assertEquals("Civic", resultado.get(0).getModelo());

        verify(repository).pesquisar(
                "Honda",
                "Civic",
                precoMin,
                precoMax,
                2022
        );
    }

    // teste 2 - ignorar filtros vazios

    @Test
    void deveIgnorarFiltrosVazios() {

        when(repository.pesquisar(
                null, null, null, null, null
        )).thenReturn(List.of());

        List<Carro> resultado = service.listar(
                " ",
                "",
                null,
                null,
                null
        );

        assertTrue(resultado.isEmpty());

        verify(repository).pesquisar(
                null, null, null, null, null
        );
    }

    // teste 3 - impedir preco minimo negativo

    @Test
    void naoDevePermitirPrecoMinimoNegativo() {

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.listar(
                        null,
                        null,
                        new BigDecimal("-100.00"),
                        null,
                        null
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                erro.getStatusCode()
        );

        verify(repository, never()).pesquisar(
                any(), any(), any(), any(), any()
        );
    }

    // teste 4 - impedir preco maximo negativo

    @Test
    void naoDevePermitirPrecoMaximoNegativo() {

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.listar(
                        null,
                        null,
                        null,
                        new BigDecimal("-500.00"),
                        null
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                erro.getStatusCode()
        );
    }

    // teste 5 - impedir faixa de preco invalida

    @Test
    void naoDevePermitirPrecoMinimoMaiorQueMaximo() {

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.listar(
                        null,
                        null,
                        new BigDecimal("100000.00"),
                        new BigDecimal("50000.00"),
                        null
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                erro.getStatusCode()
        );
    }

    // teste 6 - listar todos os veiculos para administrador

    @Test
    void deveListarTodosOsVeiculos() {

        Carro disponivel = criarCarro(
                SituacaoCarro.DISPONIVEL
        );

        Carro vendido = criarCarro(
                SituacaoCarro.VENDIDO
        );

        when(repository.findAll())
                .thenReturn(List.of(disponivel, vendido));

        List<Carro> resultado = service.listarTodos();

        assertEquals(2, resultado.size());

        verify(repository).findAll();
    }

    // teste 7 - buscar veiculo inexistente

    @Test
    void naoDeveBuscarVeiculoInexistente() {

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
    }

    // teste 8 - impedir consulta publica de veiculo vendido

    @Test
    void naoDeveExibirVeiculoVendido() {

        Carro carro = criarCarro(SituacaoCarro.VENDIDO);

        when(repository.findById(1L))
                .thenReturn(Optional.of(carro));

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.buscarDisponivel(1L)
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                erro.getStatusCode()
        );
    }

    // teste 9 - consultar fotografia de veiculo disponivel

    @Test
    void deveBuscarFotografiaDisponivel() {

        Carro carro = criarCarro(
                SituacaoCarro.DISPONIVEL
        );

        carro.definirGaleria(List.of(
                "foto1.jpg",
                "foto2.jpg",
                "foto3.jpg"
        ));

        when(repository.findById(1L))
                .thenReturn(Optional.of(carro));

        String resultado = service.buscarNomeFotoDisponivel(
                1L, 1
        );

        assertEquals("foto2.jpg", resultado);
    }

    // teste 10 - impedir consulta de fotografia inexistente

    @Test
    void naoDeveBuscarFotografiaInexistente() {

        Carro carro = criarCarro(
                SituacaoCarro.DISPONIVEL
        );

        when(repository.findById(1L))
                .thenReturn(Optional.of(carro));

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.buscarNomeFotoDisponivel(1L, 0)
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                erro.getStatusCode()
        );
    }

    // teste 11 - impedir cadastro com menos de tres fotos

    @Test
    void naoDeveCriarVeiculoComPoucasFotos() {

        List<MultipartFile> imagens = criarImagens(2);

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.criar(criarRequest(), imagens)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                erro.getStatusCode()
        );

        verify(repository, never()).save(any());
        verify(fotos, never()).salvar(any());
    }

    // teste 12 - impedir cadastro com mais de cinco fotos

    @Test
    void naoDeveCriarVeiculoComMuitasFotos() {

        List<MultipartFile> imagens = criarImagens(6);

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.criar(criarRequest(), imagens)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                erro.getStatusCode()
        );

        verify(repository, never()).save(any());
        verify(fotos, never()).salvar(any());
    }

    // teste 13 - criar veiculo com fotografias validas

    @Test
    void deveCriarVeiculoValido() {

        List<MultipartFile> imagens = criarImagens(3);

        when(fotos.salvar(any(MultipartFile.class)))
                .thenReturn(
                        "foto1.jpg",
                        "foto2.jpg",
                        "foto3.jpg"
                );

        when(repository.save(any(Carro.class)))
                .thenAnswer(invocacao ->
                        invocacao.getArgument(0)
                );

        Carro resultado = service.criar(
                criarRequest(),
                imagens
        );

        assertNotNull(resultado);

        assertEquals("Honda", resultado.getMarca());
        assertEquals("Civic", resultado.getModelo());

        assertEquals(
                SituacaoCarro.DISPONIVEL,
                resultado.getSituacao()
        );

        assertEquals(3, resultado.getQuantidadeFotos());
        assertEquals("foto1.jpg", resultado.getFotoPrincipal());

        assertEquals(
                List.of("foto1.jpg", "foto2.jpg", "foto3.jpg"),
                resultado.getNomesDasFotos()
        );

        verify(repository).save(any(Carro.class));

        verify(fotos, times(3))
                .salvar(any(MultipartFile.class));

        verify(publisher)
                .publishEvent(any(CarroEvento.class));
    }

    // teste 14 - remover fotografias se cadastro falhar

    @Test
    void deveApagarFotosQuandoTransacaoForRevertida() {

        List<MultipartFile> imagens = criarImagens(3);

        when(fotos.salvar(any(MultipartFile.class)))
                .thenReturn(
                        "foto1.jpg",
                        "foto2.jpg",
                        "foto3.jpg"
                );

        when(repository.save(any(Carro.class)))
                .thenAnswer(invocacao ->
                        invocacao.getArgument(0)
                );

        service.criar(criarRequest(), imagens);

        // simula rollback da transacao

        for (TransactionSynchronization sincronizacao :
                TransactionSynchronizationManager.getSynchronizations()) {

            sincronizacao.afterCompletion(
                    TransactionSynchronization.STATUS_ROLLED_BACK
            );
        }

        // verifica se os arquivos foram removidos

        verify(fotos).apagar("foto1.jpg");
        verify(fotos).apagar("foto2.jpg");
        verify(fotos).apagar("foto3.jpg");
    }

    // teste 15 - atualizar dados de veiculo existente

    @Test
    void deveAtualizarVeiculoExistente() {

        Carro carro = criarCarro(
                SituacaoCarro.DISPONIVEL
        );

        when(repository.findById(1L))
                .thenReturn(Optional.of(carro));

        CarroRequest request = new CarroRequest(
                "Toyota",
                "Corolla",
                2021,
                2022,
                "Branco",
                30000,
                "Flex",
                "Automatico",
                new BigDecimal("95000.00"),
                "Veiculo atualizado",
                SituacaoCarro.DISPONIVEL
        );

        Carro resultado = service.atualizar(1L, request);

        assertEquals("Toyota", resultado.getMarca());
        assertEquals("Corolla", resultado.getModelo());

        assertEquals(
                new BigDecimal("95000.00"),
                resultado.getPreco()
        );

        assertEquals(
                "Veiculo atualizado",
                resultado.getDescricao()
        );

        verify(publisher)
                .publishEvent(any(CarroEvento.class));
    }

    // teste 16 - realizar exclusao logica do veiculo

    @Test
    void deveDesativarVeiculoSemExcluirDoBanco() {

        Carro carro = criarCarro(
                SituacaoCarro.DISPONIVEL
        );

        when(repository.findById(1L))
                .thenReturn(Optional.of(carro));

        service.excluir(1L);

        assertEquals(
                SituacaoCarro.INATIVO,
                carro.getSituacao()
        );

        verify(repository, never()).delete(any(Carro.class));

        verify(publisher)
                .publishEvent(any(CarroEvento.class));
    }

    // teste 17 - atualizar galeria e remover fotos antigas apos commit

    @Test
    void deveAtualizarGaleriaAposConfirmarTransacao() {

        Carro carro = criarCarro(
                SituacaoCarro.DISPONIVEL
        );

        carro.definirGaleria(List.of(
                "antiga1.jpg",
                "antiga2.jpg",
                "antiga3.jpg"
        ));

        when(repository.findById(1L))
                .thenReturn(Optional.of(carro));

        when(fotos.salvar(any(MultipartFile.class)))
                .thenReturn(
                        "nova1.jpg",
                        "nova2.jpg",
                        "nova3.jpg"
                );

        List<MultipartFile> imagens = criarImagens(3);

        Carro resultado = service.atualizarGaleria(
                1L, imagens
        );

        assertEquals("nova1.jpg", resultado.getFotoPrincipal());
        assertEquals(3, resultado.getQuantidadeFotos());

        // fotografias antigas nao devem ser apagadas antes do commit

        verify(fotos, never()).apagar(anyString());

        // simula confirmacao da transacao

        for (TransactionSynchronization sincronizacao :
                TransactionSynchronizationManager.getSynchronizations()) {

            sincronizacao.afterCommit();
        }

        // verifica se as fotografias antigas foram removidas

        verify(fotos).apagar("antiga1.jpg");
        verify(fotos).apagar("antiga2.jpg");
        verify(fotos).apagar("antiga3.jpg");

        verify(publisher)
                .publishEvent(any(CarroEvento.class));
    }

    // teste 18 - substituir fotografia principal apos commit

    @Test
    void deveSubstituirFotografiaPrincipal() {

        Carro carro = criarCarro(
                SituacaoCarro.DISPONIVEL
        );

        carro.definirFoto("antiga.jpg");

        when(repository.findById(1L))
                .thenReturn(Optional.of(carro));

        MultipartFile imagem = mock(MultipartFile.class);

        when(fotos.salvar(imagem))
                .thenReturn("nova.jpg");

        Carro resultado = service.atualizarFoto(1L, imagem);

        assertEquals("nova.jpg", resultado.getFotoPrincipal());

        // fotografia antiga deve permanecer ate confirmar a transacao

        verify(fotos, never()).apagar(anyString());

        // simula confirmacao da transacao

        for (TransactionSynchronization sincronizacao :
                TransactionSynchronizationManager.getSynchronizations()) {

            sincronizacao.afterCompletion(
                    TransactionSynchronization.STATUS_COMMITTED
            );
        }

        verify(fotos).apagar("antiga.jpg");

        verify(fotos, never()).apagar("nova.jpg");

        verify(publisher)
                .publishEvent(any(CarroEvento.class));
    }
}
