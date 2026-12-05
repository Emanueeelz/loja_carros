package br.org.edu.ifrn.carros.selenium.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.ElementClickInterceptedException;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.LocalDate;
import java.time.DayOfWeek;

public class TestDrivePage {

    private final WebDriver driver;
    private final WebDriverWait wait;

    private final By horarios = By.cssSelector(".horario-botao");

    public TestDrivePage(WebDriver driver, WebDriverWait wait) {
        this.driver = driver;
        this.wait = wait;
    }

    public void abrirAgendamento() {

        clicar(By.id("abrir-test-drive"));

        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.id("modal-test-drive")
        ));
    }

    // procurar uma data com horarios disponiveis

    public void escolherHorarioDisponivel() {

        LocalDate data = LocalDate.now().plusDays(1);

        for (int i = 0; i < 10; i++, data = data.plusDays(1)) {

            if (data.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue;
            }

            selecionarData(data);

            wait.until(d ->
                    !d.findElements(horarios).isEmpty()
                    || d.findElement(By.id("horarios-test-drive"))
                            .getText().contains("Não há horários disponíveis")
            );

            if (!driver.findElements(horarios).isEmpty()) {
                clicar(horarios);
                return;
            }
        }

        throw new IllegalStateException(
                "Nenhum horario disponivel para o teste."
        );
    }

    private void selecionarData(LocalDate data) {

        WebElement campo = driver.findElement(By.id("data-test-drive"));

        JavascriptExecutor js = (JavascriptExecutor) driver;

        js.executeScript(
                "arguments[0].value = arguments[1];" +
                "arguments[0].dispatchEvent(new Event('change', {bubbles: true}));",
                campo, data.toString()
        );
    }

    public void confirmarAgendamento() {

        clicar(By.id("confirmar-test-drive"));

        wait.until(ExpectedConditions.textToBePresentInElementLocated(
                By.id("mensagem-test-drive"),
                "Test-drive agendado com sucesso"
        ));
    }

    public String obterStatus() {

        return wait.until(
                ExpectedConditions.visibilityOfElementLocated(
                        By.cssSelector(".status-agendamento")
                )
        ).getText();
    }

    public void cancelarAgendamento() {

        clicar(By.cssSelector(".botao-cancelar-agendamento"));

        wait.until(ExpectedConditions.alertIsPresent()).accept();

        wait.until(ExpectedConditions.textToBePresentInElementLocated(
                By.id("mensagem-agendamentos"),
                "Agendamento cancelado com sucesso!"
        ));

        wait.until(ExpectedConditions.textToBePresentInElementLocated(
                By.cssSelector(".status-agendamento"),
                "Cancelado"
        ));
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