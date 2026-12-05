package br.org.edu.ifrn.carros.selenium.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.ElementClickInterceptedException;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.util.List;

public class CatalogoPage {

    private final WebDriver driver;
    private final WebDriverWait wait;

    private final By catalogo = By.id("catalogo");
    private final By tituloCatalogo = By.cssSelector("#catalogo h2");
    private final By listaCarros = By.id("lista-carros");
    private final By cards = By.cssSelector(".card-carro");
    private final By mensagemCatalogo = By.cssSelector(".mensagem-catalogo");

    private final By resultado = By.cssSelector(
            ".card-carro, .mensagem-catalogo"
    );

    private final By marca = By.id("marca");
    private final By modelo = By.id("modelo");
    private final By precoMax = By.id("precoMax");
    private final By buscar = By.cssSelector(".botao-buscar");
    private final By limpar = By.id("limpar-filtros");

    public CatalogoPage(WebDriver driver, WebDriverWait wait) {
        this.driver = driver;
        this.wait = wait;
    }

    // abrir catalogo

    public void abrir(String urlBase) {

        driver.get(urlBase);

        JavascriptExecutor js = (JavascriptExecutor) driver;

        js.executeScript(
                "document.documentElement.style.scrollBehavior = 'auto';"
        );
    }

    public String obterTituloPagina() {
        return driver.getTitle();
    }

    public String obterTituloCatalogo() {

        return wait.until(
                ExpectedConditions.visibilityOfElementLocated(tituloCatalogo)
        ).getText();
    }

    public boolean catalogoVisivel() {

        return wait.until(
                ExpectedConditions.visibilityOfElementLocated(catalogo)
        ).isDisplayed();
    }

    // aguardar carregamento dos veiculos

    public void aguardarCarregamento() {

        wait.until(
                ExpectedConditions.visibilityOfElementLocated(listaCarros)
        );

        wait.until(d -> {

            String texto = d.findElement(listaCarros).getText();

            if (texto.contains("Não foi possível carregar os veículos.")) {

                throw new IllegalStateException(
                        "Erro ao carregar os veiculos do catalogo."
                );
            }

            return !d.findElements(cards).isEmpty()
                    || !d.findElements(mensagemCatalogo).isEmpty();
        });
    }

    public int quantidadeCarros() {
        return driver.findElements(cards).size();
    }

    public String obterNomePrimeiroCarro() {

        return driver.findElement(cards)
                .findElement(By.tagName("h3"))
                .getText();
    }

    public String obterPrecoPrimeiroCarro() {

        return driver.findElement(cards)
                .findElement(By.tagName("strong"))
                .getText();
    }

    public String obterLinkPrimeiroCarro() {

        return driver.findElement(cards)
                .getDomAttribute("href");
    }

    // filtros

    public void filtrar(String marcaCarro, String modeloCarro, String preco) {

        preencher(marca, marcaCarro);
        preencher(modelo, modeloCarro);
        preencher(precoMax, preco);

        WebElement anterior = driver.findElement(resultado);

        JavascriptExecutor js = (JavascriptExecutor) driver;

        Boolean formularioValido = (Boolean) js.executeScript(
                "return document.getElementById('filtros').checkValidity();"
        );

        if (!Boolean.TRUE.equals(formularioValido)) {

            throw new IllegalStateException(
                    "Formulario de pesquisa invalido."
            );
        }

        System.out.println("[SELENIUM] Pesquisando veiculos...");
        System.out.println("[SELENIUM] Marca: " + marcaCarro);
        System.out.println("[SELENIUM] Modelo: " + modeloCarro);
        System.out.println("[SELENIUM] Preco maximo: " + preco);

        clicar(buscar);

        // alternativa caso o clique nao envie o formulario

        if (!Boolean.TRUE.equals(
                ExpectedConditions.stalenessOf(anterior).apply(driver)
        )) {

            System.out.println(
                    "[SELENIUM] Enviando pesquisa pelo formulario."
            );

            js.executeScript("""
                    const form = document.getElementById('filtros');
                    const botao = form.querySelector('.botao-buscar');

                    form.requestSubmit(botao);
                    """);
        }

        wait.until(ExpectedConditions.stalenessOf(anterior));

        aguardarCarregamento();

        System.out.println(
                "[SELENIUM] Veiculos encontrados: " + quantidadeCarros()
        );
    }

    // preencher campo

    private void preencher(By seletor, String valor) {

        WebElement campo = wait.until(
                ExpectedConditions.visibilityOfElementLocated(seletor)
        );

        centralizar(campo);

        campo.clear();

        if (!valor.isBlank()) {
            campo.sendKeys(valor);
        }

        // alternativa caso a digitacao nao funcione

        if (!valor.equals(campo.getDomProperty("value"))) {

            JavascriptExecutor js = (JavascriptExecutor) driver;

            js.executeScript(
                    "arguments[0].value = arguments[1];" +
                    "arguments[0].dispatchEvent(new Event('input', {bubbles: true}));" +
                    "arguments[0].dispatchEvent(new Event('change', {bubbles: true}));",
                    campo,
                    valor
            );
        }

        if (!valor.equals(campo.getDomProperty("value"))) {

            throw new IllegalStateException(
                    "Falha ao preencher filtro: " + seletor
            );
        }
    }

    // limpar filtros

    public void limparFiltros() {

        WebElement anterior = driver.findElement(resultado);

        clicar(limpar);

        if (!Boolean.TRUE.equals(
                ExpectedConditions.stalenessOf(anterior).apply(driver)
        )) {

            JavascriptExecutor js = (JavascriptExecutor) driver;

            js.executeScript(
                    "document.getElementById('limpar-filtros').click();"
            );
        }

        wait.until(ExpectedConditions.stalenessOf(anterior));

        aguardarCarregamento();
    }

    public boolean filtrosVazios() {

        return driver.findElement(marca)
                .getDomProperty("value").isEmpty()

                && driver.findElement(modelo)
                .getDomProperty("value").isEmpty()

                && driver.findElement(precoMax)
                .getDomProperty("value").isEmpty();
    }

    public List<String> obterLinksCarros() {

        return driver.findElements(cards)
                .stream()
                .map(card -> card.getDomAttribute("href"))
                .toList();
    }

    // abrir detalhes

    public void abrirPrimeiroCarro() {
        clicar(cards);
    }

    // centralizar elemento

    private void centralizar(WebElement elemento) {

        JavascriptExecutor js = (JavascriptExecutor) driver;

        js.executeScript(
                "arguments[0].scrollIntoView({behavior: 'instant', block: 'center', inline: 'center'});",
                elemento
        );
    }

    // clicar elemento

    private void clicar(By seletor) {

        wait.until(d -> {

            try {

                WebElement elemento = d.findElement(seletor);

                if (!elemento.isDisplayed() || !elemento.isEnabled()) {
                    return false;
                }

                centralizar(elemento);

                elemento.click();

                return true;

            } catch (ElementClickInterceptedException |
                     StaleElementReferenceException e) {

                return false;
            }
        });
    }
}