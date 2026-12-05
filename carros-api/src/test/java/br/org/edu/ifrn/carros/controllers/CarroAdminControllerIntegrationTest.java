package br.org.edu.ifrn.carros.controllers;

import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.model.SituacaoCarro;
import br.org.edu.ifrn.carros.repository.CarroRepository;
import br.org.edu.ifrn.carros.repository.TestDriveRepository;
import br.org.edu.ifrn.carros.services.FotoService;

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
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class CarroAdminControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private CarroRepository carroRepository;

    @Autowired
    private TestDriveRepository testDriveRepository;

    @Autowired
    private FotoService fotoService;

    // impedir conexoes reais com RabbitMQ durante os testes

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

        for (String arquivo : arquivosCriados) {
            fotoService.apagar(arquivo);
        }

        arquivosCriados.clear();
    }

    // criar veiculo de teste com situacao definida

    private Carro criarCarro(SituacaoCarro situacao) {

        return new Carro(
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
                situacao
        );
    }

    // gerar jwt assinado conforme perfil do usuario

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

    // gerar dados de fotografia para testes

    private byte[] criarImagem(String formato) {

        if ("png".equals(formato)) {

            return Base64.getDecoder().decode(
                    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwC" +
                            "AAAAC0lEQVR42mP8/x8AAwMCAO+jWZcAAAAASUVORK5CYII="
            );
        }

        if ("jpg".equals(formato)) {

            return new byte[]{
                    (byte) 0xFF,
                    (byte) 0xD8,
                    (byte) 0xFF,
                    (byte) 0xD9
            };
        }

        if ("webp".equals(formato)) {

            return "RIFF0000WEBP".getBytes(
                    StandardCharsets.US_ASCII
            );
        }

        throw new IllegalArgumentException(
                "Formato nao suportado pelo teste."
        );
    }

    // salvar veiculo com fotografia de teste

    private Carro criarCarroComFoto(
            SituacaoCarro situacao,
            String formato
    ) {

        String tipo = "jpg".equals(formato)
                ? "image/jpeg"
                : "image/" + formato;

        MockMultipartFile foto = new MockMultipartFile(
                "foto",
                "teste." + formato,
                tipo,
                criarImagem(formato)
        );

        String arquivo = fotoService.salvar(foto);

        arquivosCriados.add(arquivo);

        Carro carro = criarCarro(situacao);
        carro.definirFoto(arquivo);

        return carroRepository.save(carro);
    }

    // teste 1 - administrador lista veiculos de todas as situacoes

    @Test
    void administradorPodeListarTodosOsVeiculos()
            throws Exception {

        carroRepository.save(
                criarCarro(SituacaoCarro.DISPONIVEL)
        );

        carroRepository.save(
                criarCarro(SituacaoCarro.VENDIDO)
        );

        carroRepository.save(
                criarCarro(SituacaoCarro.INATIVO)
        );

        mockMvc.perform(
                        get("/adm/carros")
                                .header(
                                        "Authorization",
                                        "Bearer " + gerarToken("ADMIN")
                                )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(content().string(
                        containsString("\"INATIVO\"")
                ))
                .andExpect(content().string(
                        containsString("\"VENDIDO\"")
                ));
    }

    // teste 2 - administrador consulta veiculo inativo

    @Test
    void administradorPodeConsultarVeiculoInativo()
            throws Exception {

        Carro carro = carroRepository.save(
                criarCarro(SituacaoCarro.INATIVO)
        );

        mockMvc.perform(
                        get("/adm/carros/{id}", carro.getId())
                                .header(
                                        "Authorization",
                                        "Bearer " + gerarToken("ADMIN")
                                )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.marca").value("Honda"))
                .andExpect(jsonPath("$.modelo").value("Civic"))
                .andExpect(jsonPath("$.situacao").value("INATIVO"));
    }

    // teste 3 - impedir consulta de veiculo inexistente

    @Test
    void naoDeveConsultarVeiculoInexistente()
            throws Exception {

        mockMvc.perform(
                        get("/adm/carros/{id}", 99999L)
                                .header(
                                        "Authorization",
                                        "Bearer " + gerarToken("ADMIN")
                                )
                )
                .andExpect(status().isNotFound());
    }

    // teste 4 - visitante nao pode listar veiculos administrativos

    @Test
    void visitanteNaoPodeListarVeiculosAdministrativos()
            throws Exception {

        mockMvc.perform(
                        get("/adm/carros")
                )
                .andExpect(status().isUnauthorized());
    }

    // teste 5 - cliente nao pode listar veiculos administrativos

    @Test
    void clienteNaoPodeListarVeiculosAdministrativos()
            throws Exception {

        mockMvc.perform(
                        get("/adm/carros")
                                .header(
                                        "Authorization",
                                        "Bearer " + gerarToken("CLIENTE")
                                )
                )
                .andExpect(status().isForbidden());
    }

    // teste 6 - cliente nao pode acessar fotografias administrativas

    @Test
    void clienteNaoPodeConsultarFotoAdministrativa()
            throws Exception {

        Carro carro = criarCarroComFoto(
                SituacaoCarro.INATIVO,
                "png"
        );

        mockMvc.perform(
                        get("/adm/carros/{id}/fotos/{indice}",
                                carro.getId(), 0)
                                .header(
                                        "Authorization",
                                        "Bearer " + gerarToken("CLIENTE")
                                )
                )
                .andExpect(status().isForbidden());
    }

    // teste 7 - administrador consulta fotografia jpg

    @Test
    void administradorPodeConsultarFotografiaJpg()
            throws Exception {

        Carro carro = criarCarroComFoto(
                SituacaoCarro.INATIVO,
                "jpg"
        );

        mockMvc.perform(
                        get("/adm/carros/{id}/fotos/{indice}",
                                carro.getId(), 0)
                                .header(
                                        "Authorization",
                                        "Bearer " + gerarToken("ADMIN")
                                )
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.IMAGE_JPEG
                ))
                .andExpect(header().string(
                        "X-Content-Type-Options",
                        "nosniff"
                ))
                .andExpect(content().bytes(
                        criarImagem("jpg")
                ));
    }

    // teste 8 - administrador consulta fotografia png

    @Test
    void administradorPodeConsultarFotografiaPng()
            throws Exception {

        Carro carro = criarCarroComFoto(
                SituacaoCarro.DISPONIVEL,
                "png"
        );

        mockMvc.perform(
                        get("/adm/carros/{id}/fotos/{indice}",
                                carro.getId(), 0)
                                .header(
                                        "Authorization",
                                        "Bearer " + gerarToken("ADMIN")
                                )
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.IMAGE_PNG
                ))
                .andExpect(content().bytes(
                        criarImagem("png")
                ));
    }

    // teste 9 - administrador consulta fotografia webp

    @Test
    void administradorPodeConsultarFotografiaWebp()
            throws Exception {

        Carro carro = criarCarroComFoto(
                SituacaoCarro.VENDIDO,
                "webp"
        );

        mockMvc.perform(
                        get("/adm/carros/{id}/fotos/{indice}",
                                carro.getId(), 0)
                                .header(
                                        "Authorization",
                                        "Bearer " + gerarToken("ADMIN")
                                )
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.parseMediaType("image/webp")
                ))
                .andExpect(content().bytes(
                        criarImagem("webp")
                ));
    }

    // teste 10 - impedir consulta de fotografia inexistente

    @Test
    void naoDeveConsultarFotografiaInexistente()
            throws Exception {

        Carro carro = carroRepository.save(
                criarCarro(SituacaoCarro.DISPONIVEL)
        );

        mockMvc.perform(
                        get("/adm/carros/{id}/fotos/{indice}",
                                carro.getId(), 0)
                                .header(
                                        "Authorization",
                                        "Bearer " + gerarToken("ADMIN")
                                )
                )
                .andExpect(status().isNotFound());
    }

    // teste 11 - impedir consulta de indice de foto invalido

    @Test
    void naoDeveConsultarIndiceDeFotoInvalido()
            throws Exception {

        Carro carro = criarCarroComFoto(
                SituacaoCarro.DISPONIVEL,
                "png"
        );

        mockMvc.perform(
                        get("/adm/carros/{id}/fotos/{indice}",
                                carro.getId(), 9)
                                .header(
                                        "Authorization",
                                        "Bearer " + gerarToken("ADMIN")
                                )
                )
                .andExpect(status().isNotFound());
    }
}
