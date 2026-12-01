// @vitest-environment jsdom

import { expect, test, vi } from "vitest";
import { carregarPagina, executarScript, respostaJson } from "./suporte.js";

test("exibe os veiculos retornados pela api", async () => {
    carregarPagina("index.html");

    const carros = [{
        id: 4,
        marca: "Honda",
        modelo: "Civic",
        anoModelo: 2023,
        quilometragem: 15000,
        preco: 105000,
        fotoPrincipal: "foto.jpg"
    }];

    const buscar = vi.fn().mockResolvedValue(respostaJson(carros));
    vi.stubGlobal("fetch", buscar);

    executarScript("catalogo.js");

    await vi.waitFor(() => {
        expect(document.querySelectorAll(".card-carro")).toHaveLength(1);
    });

    const cartao = document.querySelector(".card-carro");

    expect(buscar).toHaveBeenCalledWith("/carros");
    expect(cartao.getAttribute("href")).toBe("/detalhes.html?id=4");
    expect(cartao.querySelector("h3").textContent).toBe("Honda Civic");
    expect(cartao.textContent).toContain("15.000 km");
    expect(cartao.textContent).toContain("105.000,00");
    expect(cartao.querySelector("img").getAttribute("src"))
        .toBe("/carros/4/foto");
});
