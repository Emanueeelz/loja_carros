// @vitest-environment jsdom

import { expect, test, vi } from "vitest";
import { carregarPagina, executarScript } from "./suporte.js";

test("mostra erro quando as credenciais do login sao invalidas", async () => {
    carregarPagina("login.html");
    sessionStorage.clear();

    const buscar = vi.fn().mockResolvedValue({ ok: false, status: 401 });
    vi.stubGlobal("fetch", buscar);

    executarScript("auth.js");

    document.getElementById("email").value = "cliente@teste.com";
    document.getElementById("senha").value = "senha-incorreta";

    document.getElementById("form-login").dispatchEvent(
        new Event("submit", { bubbles: true, cancelable: true })
    );

    await vi.waitFor(() => {
        expect(document.getElementById("mensagem-auth").textContent)
            .toBe("E-mail ou senha inválidos.");
    });

    expect(buscar).toHaveBeenCalledWith(
        "/auth/login",
        expect.objectContaining({
            method: "POST",
            headers: { "Content-Type": "application/json" }
        })
    );

    expect(JSON.parse(buscar.mock.calls[0][1].body)).toEqual({
        email: "cliente@teste.com",
        senha: "senha-incorreta"
    });

    expect(sessionStorage.getItem("garagem_token")).toBeNull();
});
