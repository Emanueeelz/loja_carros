const CHAVE_TOKEN = "garagem_token";

// Velocímetro compartilhado

window.criarVelocimetro = function (texto = "", classe = "") {
    const caixa = document.createElement("span");
    caixa.className = `velocimetro ${classe}`.trim();
    caixa.setAttribute("role", "status");

    caixa.innerHTML = `
        <svg viewBox="0 0 120 84" aria-hidden="true">
            <path class="velocimetro-arco" d="M17 61 A45 45 0 1 1 103 61"/>
            <path class="velocimetro-progresso" d="M17 61 A45 45 0 1 1 103 61"/>
            <path d="M24 46l7 3 M33 25l5 6 M60 14v8 M87 25l-5 6 M96 46l-7 3"/>
            <g class="velocimetro-ponteiro">
                <path d="M60 59 L33 35"/>
                <circle cx="60" cy="59" r="3" fill="#d6aa65"/>
            </g>
        </svg>
    `;

    caixa.append(document.createTextNode(texto));
    return caixa;
};

function carregamentoAuth(botao, texto) {
    botao.disabled = true;
    botao.setAttribute("aria-busy", "true");
    botao.replaceChildren(window.criarVelocimetro(texto, "auth-carga"));
}

function mostrarMensagemAuth(texto, tipo = "erro") {
    const mensagem = document.getElementById("mensagem-auth");
    if (!mensagem) return;

    mensagem.textContent = texto;
    mensagem.className = `mensagem-auth ${tipo}`;
}

// Token e navegação

function obterDadosToken(token) {
    if (!token) return null;

    try {
        const parte = token.split(".")[1]
            .replace(/-/g, "+").replace(/_/g, "/");

        const dados = JSON.parse(atob(parte));

        if (!dados.exp || dados.exp <= Date.now() / 1000) return null;

        return dados;
    } catch {
        return null;
    }
}

function atualizarMenu() {
    const token = sessionStorage.getItem(CHAVE_TOKEN);
    const dados = obterDadosToken(token);

    if (token && !dados) sessionStorage.removeItem(CHAVE_TOKEN);

    const visibilidade = {
        "link-entrar": !dados,
        "link-cadastro": !dados,
        "link-admin": dados?.perfil === "ADMIN",
        "link-agendamentos": dados?.perfil === "CLIENTE",
        "botao-sair": Boolean(dados)
    };

    Object.entries(visibilidade).forEach(([id, visivel]) => {
        const elemento = document.getElementById(id);
        if (elemento) elemento.hidden = !visivel;
    });

    document.getElementById("botao-sair")?.addEventListener("click", () => {
        sessionStorage.removeItem(CHAVE_TOKEN);
        window.location.href = "/";
    });
}

// Login e cadastro

function configurarAuth() {
    const form = document.getElementById("form-login")
        || document.getElementById("form-cadastro");

    if (!form) return;

    const cadastro = form.id === "form-cadastro";
    const botao = form.querySelector("button[type='submit']");
    const textoOriginal = botao.textContent.trim();

    form.querySelectorAll(".mostrar-senha").forEach(controle => {
        controle.addEventListener("click", () => {
            const campo = controle.parentElement.querySelector("input");
            const mostrar = campo.type === "password";

            campo.type = mostrar ? "text" : "password";
            controle.setAttribute("aria-pressed", String(mostrar));
        });
    });

    const parametros = new URLSearchParams(window.location.search);

    if (!cadastro && parametros.get("cadastrado") === "1") {
        mostrarMensagemAuth("Conta criada com sucesso! Agora faça login.", "sucesso");
    }

    form.addEventListener("submit", async evento => {
        evento.preventDefault();

        if (botao.disabled) return;

        const email = document.getElementById("email").value.trim();
        const senha = document.getElementById("senha").value;
        const nome = document.getElementById("nome")?.value.trim();

        mostrarMensagemAuth("");

        if (cadastro) {
            if (!nome) return mostrarMensagemAuth("Informe seu nome.");

            if (senha !== document.getElementById("confirmar-senha").value) {
                return mostrarMensagemAuth("As senhas não coincidem.");
            }
        }

        carregamentoAuth(botao,
            cadastro ? "Criando sua conta..." : "Entrando na sua conta..."
        );

        try {
            const resposta = await fetch(cadastro ? "/usuarios" : "/auth/login", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify(cadastro
                    ? { nome, email, senha }
                    : { email, senha })
            });

            if (!cadastro && resposta.status === 401) {
                return mostrarMensagemAuth("E-mail ou senha inválidos.");
            }

            if (cadastro && resposta.status === 409) {
                return mostrarMensagemAuth("Este e-mail já está cadastrado.");
            }

            if (cadastro && resposta.status === 400) {
                return mostrarMensagemAuth("Confira os dados informados.");
            }

            if (!resposta.ok) throw new Error("Erro na autenticação.");

            if (cadastro) {
                window.location.href = "/login.html?cadastrado=1";
            } else {
                const dados = await resposta.json();

                if (!dados.token) throw new Error("Token não recebido.");

                sessionStorage.setItem(CHAVE_TOKEN, dados.token);
                window.location.href = "/";
            }
        } catch (erro) {
            mostrarMensagemAuth(cadastro
                ? "Não foi possível criar sua conta. Tente novamente."
                : "Não foi possível entrar. Tente novamente.");

            console.error(erro);
        } finally {
            botao.disabled = false;
            botao.removeAttribute("aria-busy");
            botao.textContent = textoOriginal;
        }
    });
}

if (!document.getElementById("painel-admin")) {
    atualizarMenu();
    configurarAuth();
}
