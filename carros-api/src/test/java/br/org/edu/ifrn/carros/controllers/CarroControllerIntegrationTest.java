
package br.org.edu.ifrn.carros.controllers;

import br.org.edu.ifrn.carros.dto.CarroRequest;
import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.model.SituacaoCarro;
import br.org.edu.ifrn.carros.repository.CarroRepository;
import br.org.edu.ifrn.carros.repository.TestDriveRepository;
import br.org.edu.ifrn.carros.services.FotoService;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class CarroControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private CarroRepository carroRepository;

    @Autowired
    private TestDriveRepository testDriveRepository;

    @Autowired
    private FotoService fotoService;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    private final List<String> arquivosCriados = new ArrayList<>();

    // preparar banco de testes

    @BeforeEach
    void prepararDados() {
        testDriveRepository.deleteAll();
        carroRepository.deleteAll();
    }

    // remover fotografias criadas durante os testes

    @AfterEach
    void limparFotografias() {

        carroRepository.findAll().forEach(carro ->
                carro.getNomesDasFotos().forEach(fotoService::apagar)
        );

        arquivosCriados.forEach(fotoService::apagar);
        arquivosCriados.clear();
    }

    // criar dados validos de veiculo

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

    // criar veiculo para persistencia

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

    // gerar jwt assinado conforme perfil

    private String gerarToken(String perfil) {

        Instant agora = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("carros-api")
                .subject("1")
                .issuedAt(agora)
                .expiresAt(agora.plusSeconds(3600))
                .claim("perfil", perfil)
                .build();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }

    // gerar fotografia png para testes

    private MockMultipartFile criarFoto(String campo, String nome) {

        byte[] imagem = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwC" +
                        "AAAAC0lEQVR42mP8/x8AAwMCAO+jWZcAAAAASUVORK5CYII="
        );

        return new MockMultipartFile(
                campo,
                nome,
                "image/png",
                imagem
        );
    }

    // gerar parte json do cadastro

    private MockMultipartFile criarDadosJson() throws Exception {

        return new MockMultipartFile(
                "dados",
                "",
                "application/json",
                objectMapper.writeValueAsBytes(criarRequest())
        );
    }

    // salvar fotografia de teste

    private String salvarFoto(String nome) {

        String arquivo = fotoService.salvar(
                criarFoto("fotos", nome)
        );

        arquivosCriados.add(arquivo);

        return arquivo;
    }

    // criar veiculo com galeria de fotografias

    private Carro criarCarroComFotos() {

        Carro carro = criarCarro(SituacaoCarro.DISPONIVEL);

        carro.definirGaleria(List.of(
                salvarFoto("foto1.png"),
                salvarFoto("foto2.png"),
                salvarFoto("foto3.png")
        ));

        return carroRepository.save(carro);
    }

    // teste 1 - listar veiculos disponiveis

    @Test
    void deveListarVeiculosDisponiveis() throws Exception {

        carroRepository.save(
                criarCarro(SituacaoCarro.DISPONIVEL)
        );

        carroRepository.save(
                criarCarro(SituacaoCarro.VENDIDO)
        );

        mockMvc.perform(get("/carros"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].marca").value("Honda"))
                .andExpect(jsonPath("$[0].modelo").value("Civic"));
    }

    // teste 2 - consultar detalhes de veiculo disponivel

    @Test
    void deveConsultarVeiculoDisponivel() throws Exception {

        Carro carro = carroRepository.save(
                criarCarro(SituacaoCarro.DISPONIVEL)
        );

        mockMvc.perform(
                        get("/carros/{id}", carro.getId())
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.marca").value("Honda"))
                .andExpect(jsonPath("$.modelo").value("Civic"))
                .andExpect(jsonPath("$.situacao")
                        .value("DISPONIVEL"));
    }

    // teste 3 - impedir consulta publica de veiculo vendido

    @Test
    void naoDeveExibirVeiculoVendido() throws Exception {

        Carro carro = carroRepository.save(
                criarCarro(SituacaoCarro.VENDIDO)
        );

        mockMvc.perform(
                        get("/carros/{id}", carro.getId())
                )
                .andExpect(status().isNotFound());
    }

    // teste 4 - consultar fotografia principal

    @Test
    void deveExibirFotografiaPrincipal() throws Exception {

        Carro carro = criarCarroComFotos();

        mockMvc.perform(
                        get("/carros/{id}/foto", carro.getId())
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.IMAGE_PNG
                ));
    }

    // teste 5 - consultar fotografia adicional

    @Test
    void deveExibirFotografiaAdicional() throws Exception {

        Carro carro = criarCarroComFotos();

        mockMvc.perform(
                        get("/carros/{id}/fotos/{indice}",
                                carro.getId(), 1)
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.IMAGE_PNG
                ));
    }

    // teste 6 - impedir cadastro sem autenticacao

    @Test
    void visitanteNaoPodeCadastrarVeiculo() throws Exception {

        mockMvc.perform(
                        post("/carros")
                )
                .andExpect(status().isUnauthorized());
    }

    // teste 7 - impedir cadastro realizado por cliente

    @Test
    void clienteNaoPodeCadastrarVeiculo() throws Exception {

        mockMvc.perform(
                        post("/carros")
                                .header(
                                        "Authorization",
                                        "Bearer " + gerarToken("CLIENTE")
                                )
                )
                .andExpect(status().isForbidden());
    }

    // teste 8 - administrador cadastra veiculo com tres fotos

    @Test
    void administradorPodeCadastrarVeiculo() throws Exception {

        mockMvc.perform(
                        multipart("/carros")
                                .file(criarDadosJson())
                                .file(criarFoto("fotos", "foto1.png"))
                                .file(criarFoto("fotos", "foto2.png"))
                                .file(criarFoto("fotos", "foto3.png"))
                                .header(
                                        "Authorization",
                                        "Bearer " + gerarToken("ADMIN")
                                )
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.marca").value("Honda"))
                .andExpect(jsonPath("$.modelo").value("Civic"))
                .andExpect(jsonPath("$.quantidadeFotos").value(3));

        assertEquals(1, carroRepository.count());
    }

    // teste 9 - impedir cadastro com menos de tres fotos

    @Test
    void naoDeveCadastrarVeiculoComPoucasFotos()
            throws Exception {

        mockMvc.perform(
                        multipart("/carros")
                                .file(criarDadosJson())
                                .file(criarFoto("fotos", "foto1.png"))
                                .file(criarFoto("fotos", "foto2.png"))
                                .header(
                                        "Authorization",
                                        "Bearer " + gerarToken("ADMIN")
                                )
                )
                .andExpect(status().isBadRequest());

        assertEquals(0, carroRepository.count());
    }

    // teste 10 - administrador atualiza dados de veiculo

    @Test
    void administradorPodeAtualizarVeiculo() throws Exception {

        Carro carro = carroRepository.save(
                criarCarro(SituacaoCarro.DISPONIVEL)
        );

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

        mockMvc.perform(
                        put("/carros/{id}", carro.getId())
                                .header(
                                        "Authorization",
                                        "Bearer " + gerarToken("ADMIN")
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.marca").value("Toyota"))
                .andExpect(jsonPath("$.modelo").value("Corolla"));

        Carro atualizado = carroRepository
                .findById(carro.getId())
                .orElseThrow();

        assertEquals("Toyota", atualizado.getMarca());
        assertEquals("Corolla", atualizado.getModelo());
    }

    // teste 11 - administrador atualiza galeria de fotografias

    @Test
    void administradorPodeAtualizarGaleria() throws Exception {

        Carro carro = criarCarroComFotos();

        String fotoAnterior = carro.getFotoPrincipal();

        mockMvc.perform(
                        multipart("/carros/{id}/fotos", carro.getId())
                                .file(criarFoto("fotos", "nova1.png"))
                                .file(criarFoto("fotos", "nova2.png"))
                                .file(criarFoto("fotos", "nova3.png"))
                                .with(requisicao -> {
                                    requisicao.setMethod("PUT");
                                    return requisicao;
                                })
                                .header(
                                        "Authorization",
                                        "Bearer " + gerarToken("ADMIN")
                                )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeFotos").value(3));

        Carro atualizado = carroRepository
                .findById(carro.getId())
                .orElseThrow();

        assertNotEquals(
                fotoAnterior,
                atualizado.getFotoPrincipal()
        );
    }

    // teste 12 - administrador substitui fotografia principal

    @Test
    void administradorPodeSubstituirFotografiaPrincipal()
            throws Exception {

        Carro carro = criarCarroComFotos();

        String fotoAnterior = carro.getFotoPrincipal();

        mockMvc.perform(
                        multipart("/carros/{id}/foto", carro.getId())
                                .file(criarFoto("foto", "nova.png"))
                                .with(requisicao -> {
                                    requisicao.setMethod("PUT");
                                    return requisicao;
                                })
                                .header(
                                        "Authorization",
                                        "Bearer " + gerarToken("ADMIN")
                                )
                )
                .andExpect(status().isOk());

        Carro atualizado = carroRepository
                .findById(carro.getId())
                .orElseThrow();

        assertNotEquals(
                fotoAnterior,
                atualizado.getFotoPrincipal()
        );
    }

    // teste 13 - administrador realiza exclusao logica

    @Test
    void administradorPodeDesativarVeiculo() throws Exception {

        Carro carro = carroRepository.save(
                criarCarro(SituacaoCarro.DISPONIVEL)
        );

        mockMvc.perform(
                        delete("/carros/{id}", carro.getId())
                                .header(
                                        "Authorization",
                                        "Bearer " + gerarToken("ADMIN")
                                )
                )
                .andExpect(status().isNoContent());

        Carro atualizado = carroRepository
                .findById(carro.getId())
                .orElseThrow();

        assertEquals(
                SituacaoCarro.INATIVO,
                atualizado.getSituacao()
        );

        // veiculo desativado nao deve aparecer no catalogo

        mockMvc.perform(
                        get("/carros/{id}", carro.getId())
                )
                .andExpect(status().isNotFound());
    }
}
