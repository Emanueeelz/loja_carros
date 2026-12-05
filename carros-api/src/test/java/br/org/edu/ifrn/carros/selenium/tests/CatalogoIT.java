package br.org.edu.ifrn.carros.selenium.tests;

import br.org.edu.ifrn.carros.selenium.config.BaseTest;
import br.org.edu.ifrn.carros.selenium.pages.CatalogoPage;
import br.org.edu.ifrn.carros.selenium.pages.DetalhesPage;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CatalogoIT extends BaseTest {

    @Test
    void deveAcessarCatalogo() {

        CatalogoPage pagina = new CatalogoPage(driver, wait);

        pagina.abrir(urlBase);

        assertEquals("GARAGEM | Loja de Veículos", pagina.obterTituloPagina());

        assertTrue(pagina.catalogoVisivel());

        assertEquals("Veículos disponíveis", pagina.obterTituloCatalogo());

        pagina.aguardarCarregamento();
    }

    @Test
    void deveExibirVeiculosCadastrados() {

        CatalogoPage pagina = new CatalogoPage(driver, wait);

        pagina.abrir(urlBase);
        pagina.aguardarCarregamento();

        assertTrue(pagina.quantidadeCarros() > 0);

        String nome = pagina.obterNomePrimeiroCarro();
        String preco = pagina.obterPrecoPrimeiroCarro();
        String link = pagina.obterLinkPrimeiroCarro();

        assertFalse(nome.isBlank());
        assertTrue(preco.startsWith("R$"));

        assertNotNull(link);
        assertTrue(link.startsWith("/detalhes.html?id="));
    }

    @Test
    void deveFiltrarPorMarca() throws Exception {

        List<JsonNode> carros = carrosDisponiveis();

        String marca = carros.get(0).get("marca").asText();

        List<String> esperados = carros.stream()
                .filter(carro -> contem(carro.get("marca").asText(), marca))
                .map(this::linkCarro)
                .toList();

        CatalogoPage pagina = new CatalogoPage(driver, wait);

        pagina.abrir(urlBase);
        pagina.aguardarCarregamento();

        pagina.filtrar(marca, "", "");

        assertEquals(esperados, pagina.obterLinksCarros());
    }

    @Test
    void deveFiltrarPorModelo() throws Exception {

        List<JsonNode> carros = carrosDisponiveis();

        String modelo = carros.get(0).get("modelo").asText();

        List<String> esperados = carros.stream()
                .filter(carro -> contem(carro.get("modelo").asText(), modelo))
                .map(this::linkCarro)
                .toList();

        CatalogoPage pagina = new CatalogoPage(driver, wait);

        pagina.abrir(urlBase);
        pagina.aguardarCarregamento();

        pagina.filtrar("", modelo, "");

        assertEquals(esperados, pagina.obterLinksCarros());
    }

    @Test
    void deveFiltrarPorPreco() throws Exception {

        List<JsonNode> carros = carrosDisponiveis();

        BigDecimal limite = carros.stream()
                .map(carro -> carro.get("preco").decimalValue())
                .min(BigDecimal::compareTo)
                .orElseThrow();

        List<String> esperados = carros.stream()
                .filter(carro ->
                        carro.get("preco").decimalValue().compareTo(limite) <= 0
                )
                .map(this::linkCarro)
                .toList();

        CatalogoPage pagina = new CatalogoPage(driver, wait);

        pagina.abrir(urlBase);
        pagina.aguardarCarregamento();

        pagina.filtrar("", "", limite.toPlainString());

        assertEquals(esperados, pagina.obterLinksCarros());
    }

    @Test
    void deveLimparFiltros() {

        CatalogoPage pagina = new CatalogoPage(driver, wait);

        pagina.abrir(urlBase);
        pagina.aguardarCarregamento();

        List<String> carros = pagina.obterLinksCarros();

        assertFalse(carros.isEmpty());

        pagina.filtrar("selenium-" + UUID.randomUUID(), "", "");

        assertEquals(0, pagina.quantidadeCarros());

        pagina.limparFiltros();

        assertTrue(pagina.filtrosVazios());
        assertEquals(carros, pagina.obterLinksCarros());
    }

    @Test
    void deveVisualizarDetalhesDoVeiculo() {

        CatalogoPage catalogo = new CatalogoPage(driver, wait);

        catalogo.abrir(urlBase);
        catalogo.aguardarCarregamento();

        assertTrue(catalogo.quantidadeCarros() > 0);

        String nome = catalogo.obterNomePrimeiroCarro();
        String preco = catalogo.obterPrecoPrimeiroCarro();
        String link = catalogo.obterLinkPrimeiroCarro();

        catalogo.abrirPrimeiroCarro();

        DetalhesPage detalhes = new DetalhesPage(driver, wait);

        detalhes.aguardarCarregamento();

        assertTrue(driver.getCurrentUrl().endsWith(link));

        assertEquals(nome, detalhes.obterNome());
        assertEquals(preco, detalhes.obterPreco());

        assertFalse(detalhes.obterAnoModelo().isBlank());
        assertFalse(detalhes.obterQuilometragem().isBlank());
        assertFalse(detalhes.obterDescricao().isBlank());

        assertTrue(detalhes.botaoAgendarVisivel());
    }

    // dados do catalogo

    private List<JsonNode> carrosDisponiveis() throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(urlBase + "/carros"))
                .GET()
                .build();

        HttpResponse<String> resposta = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, resposta.statusCode());

        ObjectMapper mapper = new ObjectMapper();

        List<JsonNode> carros = mapper.readValue(
                resposta.body(),
                new TypeReference<List<JsonNode>>() {}
        );

        assertFalse(carros.isEmpty());

        return carros;
    }

    private String linkCarro(JsonNode carro) {
        return "/detalhes.html?id=" + carro.get("id").asText();
    }

    private boolean contem(String texto, String filtro) {

        return texto.toLowerCase(Locale.ROOT)
                .contains(filtro.toLowerCase(Locale.ROOT));
    }
}