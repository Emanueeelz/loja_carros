package br.org.edu.ifrn.carros.selenium.tests;

import br.org.edu.ifrn.carros.selenium.config.BaseTest;
import br.org.edu.ifrn.carros.selenium.pages.AdminPage;
import br.org.edu.ifrn.carros.selenium.pages.AuthPage;
import br.org.edu.ifrn.carros.selenium.pages.CatalogoPage;
import br.org.edu.ifrn.carros.selenium.pages.DetalhesPage;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import javax.imageio.ImageIO;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import java.nio.file.Path;
import java.time.Duration;
import java.math.BigDecimal;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AdminVeiculosIT extends BaseTest {

    @TempDir
    Path pastaFotos;

    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();

    private String modelo;
    private String token;
    private boolean tentouCadastrar;

    private AdminPage admin;

    @BeforeEach
    void preparar() {

        wait = new WebDriverWait(driver, Duration.ofSeconds(30));

        modelo = "Teste-" + UUID.randomUUID();
        tentouCadastrar = false;
    }

    @Test
    void deveAcessarPainelAdministrativo() {

        entrarComoAdmin();

        assertTrue(admin.painelVisivel());
        assertTrue(admin.quantidadeVeiculos() > 0);

        assertTrue(driver.findElement(
                By.id("novo-carro")
        ).isDisplayed());

        assertTrue(driver.findElement(
                By.id("secao-test-drives-admin")
        ).isDisplayed());

        assertTrue(driver.getCurrentUrl().endsWith("/admin.html"));
    }

    @Test
    void deveCadastrarVeiculo() throws Exception {

        entrarComoAdmin();

        JsonNode carro = cadastrarVeiculo();

        assertEquals("Selenium", carro.get("marca").asText());
        assertEquals(modelo, carro.get("modelo").asText());
        assertEquals("DISPONIVEL", carro.get("situacao").asText());
        assertEquals(3, carro.get("quantidadeFotos").asInt());

        assertEquals(0, new BigDecimal("65000").compareTo(
                carro.get("preco").decimalValue()
        ));

        assertTrue(admin.obterDadosVeiculo(modelo)
                .contains("DISPONIVEL"));

        CatalogoPage catalogo = new CatalogoPage(driver, wait);

        catalogo.abrir(urlBase);
        catalogo.aguardarCarregamento();
        catalogo.filtrar("Selenium", modelo, "");

        assertEquals(1, catalogo.quantidadeCarros());

        assertEquals(
                "Selenium " + modelo,
                catalogo.obterNomePrimeiroCarro()
        );
    }

    @Test
    void deveEditarVeiculo() throws Exception {

        entrarComoAdmin();

        cadastrarVeiculo();

        admin.abrirEdicao(modelo);

        admin.preencher("cor", "Branco");
        admin.preencher("preco", "72000");
        admin.preencher("quilometragem", "30000");

        admin.salvarEdicao();

        JsonNode carro = buscarVeiculo();

        assertEquals("Branco", carro.get("cor").asText());
        assertEquals(30000, carro.get("quilometragem").asInt());

        assertEquals(0, new BigDecimal("72000").compareTo(
                carro.get("preco").decimalValue()
        ));

        driver.get(urlBase + "/detalhes.html?id="
                + carro.get("id").asLong());

        DetalhesPage detalhes = new DetalhesPage(driver, wait);
        detalhes.aguardarCarregamento();

        assertEquals("Branco", driver.findElement(
                By.id("carro-cor")
        ).getText());
    }

    @Test
    void deveAtualizarGaleriaDeFotos() throws Exception {

        entrarComoAdmin();

        cadastrarVeiculo();

        admin.abrirEdicao(modelo);

        Path novaFoto = criarFoto("foto4.png", Color.YELLOW);

        admin.adicionarFotos(List.of(novaFoto), 4);

        admin.salvarEdicao();

        JsonNode carro = buscarVeiculo();

        assertEquals(4, carro.get("quantidadeFotos").asInt());

        driver.get(urlBase + "/detalhes.html?id="
                + carro.get("id").asLong());

        DetalhesPage detalhes = new DetalhesPage(driver, wait);
        detalhes.aguardarCarregamento();

        By miniaturas = By.cssSelector(".miniatura-botao");

        wait.until(
                ExpectedConditions.numberOfElementsToBe(miniaturas, 4)
        );

        WebElement ultimaFoto = driver.findElements(miniaturas).get(3);

        JavascriptExecutor js = (JavascriptExecutor) driver;

        js.executeScript(
                "arguments[0].scrollIntoView({behavior: 'instant', block: 'center'});",
                ultimaFoto
        );

        js.executeScript("arguments[0].click();", ultimaFoto);

        By imagem = By.cssSelector("#imagem-detalhes img");

        wait.until(d -> {

            WebElement foto = d.findElement(imagem);

            return foto.getDomAttribute("src").endsWith("/fotos/3")
                    && Integer.parseInt(
                            foto.getDomProperty("naturalWidth")
                    ) > 0;
        });

        assertEquals("true", ultimaFoto.getDomAttribute("aria-pressed"));
    }

    @Test
    void deveDesativarVeiculo() throws Exception {

        entrarComoAdmin();

        cadastrarVeiculo();

        admin.desativar(modelo);

        JsonNode carro = buscarVeiculo();

        assertEquals("INATIVO", carro.get("situacao").asText());

        CatalogoPage catalogo = new CatalogoPage(driver, wait);

        catalogo.abrir(urlBase);
        catalogo.aguardarCarregamento();

        catalogo.filtrar("Selenium", modelo, "");

        assertEquals(0, catalogo.quantidadeCarros());
    }

    // autenticacao

    private void entrarComoAdmin() {

        String email = System.getenv("SELENIUM_ADMIN_EMAIL");
        String senha = System.getenv("SELENIUM_ADMIN_PASSWORD");

        assertNotNull(email, "Informe o e-mail do administrador.");
        assertNotNull(senha, "Informe a senha do administrador.");

        assertFalse(email.isBlank());
        assertFalse(senha.isBlank());

        AuthPage auth = new AuthPage(driver, wait);

        driver.get(urlBase + "/login.html");

        auth.entrar(email, senha);
        auth.aguardarLogin();

        token = auth.obterToken();

        assertNotNull(token);

        admin = new AdminPage(driver, wait);
        admin.abrirPainel();
    }

    // preparar veiculo para o teste

    private JsonNode cadastrarVeiculo() throws Exception {

        List<Path> fotos = List.of(
                criarFoto("foto1.png", Color.BLUE),
                criarFoto("foto2.png", Color.RED),
                criarFoto("foto3.png", Color.GREEN)
        );

        admin.abrirCadastro();
        admin.preencherVeiculo(modelo);
        admin.adicionarFotos(fotos, 3);

        tentouCadastrar = true;

        admin.salvarCadastro();

        return buscarVeiculo();
    }

    private Path criarFoto(String nome, Color cor) throws Exception {

        BufferedImage imagem = new BufferedImage(
                200, 150, BufferedImage.TYPE_INT_RGB
        );

        Graphics2D desenho = imagem.createGraphics();

        desenho.setColor(cor);
        desenho.fillRect(0, 0, 200, 150);
        desenho.dispose();

        Path arquivo = pastaFotos.resolve(nome);

        ImageIO.write(imagem, "png", arquivo.toFile());

        return arquivo;
    }

    // consulta administrativa

    private JsonNode listarVeiculos() throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(urlBase + "/adm/carros"))
                .header("Authorization", "Bearer " + token)
                .timeout(Duration.ofSeconds(30))
                .GET()
                .build();

        HttpResponse<String> resposta = http.send(
                request, HttpResponse.BodyHandlers.ofString()
        );

        assertEquals(200, resposta.statusCode());

        return mapper.readTree(resposta.body());
    }

    private JsonNode buscarVeiculo() throws Exception {

        for (JsonNode carro : listarVeiculos()) {

            if ("Selenium".equals(carro.get("marca").asText())
                    && modelo.equals(carro.get("modelo").asText())) {

                return carro;
            }
        }

        throw new IllegalStateException(
                "Veiculo de teste nao encontrado."
        );
    }

    // desativar apenas o veiculo criado pelo teste

    @AfterEach
    void limparDados() throws Exception {

        if (token == null || !tentouCadastrar) {
            return;
        }

        for (JsonNode carro : listarVeiculos()) {

            if (!"Selenium".equals(carro.get("marca").asText())
                    || !modelo.equals(carro.get("modelo").asText())) {

                continue;
            }

            if ("INATIVO".equals(carro.get("situacao").asText())) {
                continue;
            }

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(urlBase + "/carros/"
                            + carro.get("id").asLong()))
                    .header("Authorization", "Bearer " + token)
                    .timeout(Duration.ofSeconds(30))
                    .DELETE()
                    .build();

            HttpResponse<Void> resposta = http.send(
                    request, HttpResponse.BodyHandlers.discarding()
            );

            assertEquals(204, resposta.statusCode());
        }
    }
}