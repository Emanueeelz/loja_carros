
import { readFileSync } from "node:fs";
import { resolve } from "node:path";

// caminho dos arquivos do frontend

const pastaFrontend = resolve(
    process.cwd(),
    "src",
    "main",
    "resources",
    "static"
);

// carregar html original

export function carregarPagina(arquivo) {
    const caminho = resolve(pastaFrontend, arquivo);

    const html = readFileSync(caminho, "utf8");

    const corpo = html.match(
        /<body[^>]*>([\s\S]*?)<\/body>/i
    )?.[1];

    if (!corpo) {
        throw new Error(`Pagina sem body: ${arquivo}`);
    }

    document.body.innerHTML = corpo;
}

// executar javascript original

export function executarScript(arquivo) {
    const caminho = resolve(
        pastaFrontend,
        "js",
        arquivo
    );

    const codigo = readFileSync(caminho, "utf8");

    new Function(codigo)();
}

// simular resposta da api

export function respostaJson(dados, status = 200) {
    return {
        ok: status >= 200 && status < 300,
        status,
        json: async () => dados
    };
}