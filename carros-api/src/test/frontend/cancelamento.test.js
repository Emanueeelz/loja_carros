// @vitest-environment jsdom

import { expect, test, vi } from "vitest";
import { carregarPagina, executarScript, respostaJson } from "./suporte.js";

test("cancela agendamento e atualiza o status exibido", async () => {
    carregarPagina("agendamentos.html");
    sessionStorage.setItem("garagem_token", "token-cliente");

    vi.stubGlobal("obterDadosToken", token =>
        token ? { perfil: "CLIENTE" } : null
    );

    vi.spyOn(window, "confirm").mockReturnValue(true);

    let cancelado = false;

    const buscar = vi.fn(async (url, opcoes = {}) => {
        if (url === "/test-drives/me") {
            return respostaJson([{
                id: 12,
                carroId: 4,
                usuarioId: 2,
                dataHora: "2099-05-04T14:00:00",
                status: cancelado ? "CANCELADO" : "CONFIRMADO"
            }]);
        }

        if (url === "/carros/4") {
            return respostaJson({
                marca: "Honda",
                modelo: "Civic"
            });
        }

        if (
            url === "/test-drives/12/cancelar" &&
            opcoes.method === "PATCH"
        ) {
            cancelado = true;
            return { ok: true, status: 204 };
        }

        throw new Error(`Requisicao inesperada: ${url}`);
    });

    vi.stubGlobal("fetch", buscar);
    executarScript("agendamentos.js");

    await vi.waitFor(() => {
        expect(document.querySelector(".botao-cancelar-agendamento"))
            .not.toBeNull();
    });

    document.querySelector(".botao-cancelar-agendamento").click();

    await vi.waitFor(() => {
        expect(document.querySelector(".status-agendamento")?.textContent)
            .toBe("Cancelado");
    });

    expect(buscar).toHaveBeenCalledWith(
        "/test-drives/12/cancelar",
        expect.objectContaining({
            method: "PATCH",
            headers: { Authorization: "Bearer token-cliente" }
        })
    );

    expect(document.querySelector(".botao-cancelar-agendamento"))
        .toBeNull();

    expect(document.getElementById("mensagem-agendamentos").textContent)
        .toContain("Agendamento cancelado com sucesso");
});
