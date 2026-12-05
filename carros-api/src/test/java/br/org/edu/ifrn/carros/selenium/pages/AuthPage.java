package br.org.edu.ifrn.carros.selenium.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.ElementClickInterceptedException;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

public class AuthPage {

    private final WebDriver driver;
    private final WebDriverWait wait;

    public AuthPage(WebDriver driver, WebDriverWait wait) {
        this.driver = driver;
        this.wait = wait;
    }

    // cadastro

    public void cadastrar(String nome, String email, String senha) {

        preencher("nome", nome);
        preencher("email", email);
        preencher("senha", senha);
        preencher("confirmar-senha", senha);

        clicar(By.cssSelector("#form-cadastro button[type='submit']"));
    }

    // login

    public void entrar(String email, String senha) {

        preencher("email", email);
        preencher("senha", senha);

        clicar(By.cssSelector("#form-login button[type='submit']"));
    }

    public void sair() {
        clicar(By.id("botao-sair"));
    }

    public void aguardarMensagem(String mensagem) {

        wait.until(ExpectedConditions.textToBePresentInElementLocated(
                By.id("mensagem-auth"), mensagem
        ));
    }

    public void aguardarLogin() {

        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.id("botao-sair")
        ));
    }

    public String obterToken() {

        JavascriptExecutor js = (JavascriptExecutor) driver;

        return (String) js.executeScript(
                "return sessionStorage.getItem('garagem_token');"
        );
    }

    private void preencher(String id, String valor) {

        WebElement campo = wait.until(
                ExpectedConditions.visibilityOfElementLocated(By.id(id))
        );

        campo.clear();
        campo.sendKeys(valor);
    }

    private void clicar(By seletor) {

        wait.until(d -> {

            WebElement elemento = d.findElement(seletor);

            if (!elemento.isDisplayed() || !elemento.isEnabled()) {
                return false;
            }

            JavascriptExecutor js = (JavascriptExecutor) d;

            js.executeScript(
                    "arguments[0].scrollIntoView({behavior: 'instant', block: 'center'});",
                    elemento
            );

            try {
                elemento.click();
                return true;

            } catch (ElementClickInterceptedException e) {
                return false;
            }
        });
    }
}
