# GARAGEM — Loja de Veículos

Sistema web de gerenciamento e comercialização de veículos, desenvolvido como trabalho final da disciplina de Desenvolvimento Web para a Nuvem do IFRN.

## Funcionalidades

### Visitante
- Consulta ao catálogo de veículos disponíveis.
- Pesquisa e filtragem de veículos.
- Visualização de detalhes e fotografias.
- Cadastro e autenticação.

### Cliente
- Consulta de horários disponíveis.
- Agendamento de test-drives.
- Consulta e cancelamento dos próprios agendamentos.

### Administrador
- Cadastro, atualização e desativação de veículos.
- Gerenciamento das fotografias.
- Consulta e gerenciamento dos agendamentos.
- Cancelamento e confirmação de realização de test-drives.

### Auditoria
- Registro das operações realizadas.
- Identificação do usuário responsável.
- Comunicação assíncrona através do RabbitMQ.
- Armazenamento dos registros em banco de dados.

## Tecnologias utilizadas

| Categoria | Tecnologias |
|---|---|
| Backend | Java 17 e Spring Boot 3.5.7 |
| Frontend | HTML5, CSS3 e JavaScript |
| Banco de dados | MySQL |
| Administração do banco | phpMyAdmin |
| Persistência | Spring Data JPA e Hibernate |
| Segurança | Spring Security, JWT e BCrypt |
| Mensageria | RabbitMQ |
| Testes | JUnit 5, Mockito, MockMvc, H2, Selenium e Vitest |
| Cobertura | JaCoCo |
| Gerenciamento | Maven, Git e GitHub |
| Publicação | AWS EC2 |

## Arquitetura

O sistema possui dois microserviços:

- `carros-api`: responsável pelo gerenciamento de veículos, usuários, autenticação, agendamentos e disponibilização do frontend.
- `logs-api`: responsável pelo recebimento, processamento e armazenamento dos eventos de auditoria.

O backend utiliza arquitetura em camadas, separando controllers, services, repositories, entidades, DTOs e configurações.

O frontend utiliza arquivos estáticos integrados ao Spring Boot, realizando requisições à API REST.

```mermaid
flowchart TD
    A[Navegador] --> B[Carros API]
    B --> C[(MySQL - emanuel)]
    B --> D[Diretorio IMG]
    B --> E[RabbitMQ - fila emanuel]
    E --> F[Logs API]
    F --> C
```

Os dois microserviços utilizam o banco de dados `emanuel` no ambiente de apresentação, mantendo suas respectivas tabelas.

## Estrutura do projeto

```text
loja_carros/
├── carros-api/
│   ├── src/main/java/
│   ├── src/main/resources/
│   │   ├── static/
│   │   └── application.properties
│   ├── src/test/
│   ├── pom.xml
│   └── package.json
├── logs-api/
│   ├── src/main/java/
│   ├── src/main/resources/
│   ├── src/test/
│   └── pom.xml
└── README.md
```

## Pré-requisitos

### Ambiente de desenvolvimento
- Java JDK 17.
- Git.
- MySQL para execução local da aplicação.
- Node.js e npm para os testes do frontend.
- Google Chrome para os testes Selenium.

### Ambiente de publicação
- Java 17.
- MySQL.
- RabbitMQ.

O projeto utiliza Maven Wrapper, dispensando a instalação independente do Maven.

O MySQL e o RabbitMQ utilizados na apresentação são disponibilizados pela infraestrutura do professor.

## Banco de dados

A estrutura das tabelas é gerenciada pelo Hibernate a partir das entidades Java, utilizando:

```properties
spring.jpa.hibernate.ddl-auto=update
```

### Ambiente de apresentação

Criar o banco de dados pelo phpMyAdmin disponibilizado no servidor:

```sql
CREATE DATABASE IF NOT EXISTS emanuel
CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

As tabelas serão criadas automaticamente durante a inicialização dos microserviços, desde que o usuário MySQL possua as permissões necessárias.

Não é necessária a importação dos bancos utilizados durante o desenvolvimento. A aplicação utilizará um banco novo no ambiente de apresentação.

## Configuração da publicação

| Configuração | Valor |
|---|---|
| Banco de dados | emanuel |
| Host MySQL | localhost |
| Porta MySQL | 3306 |
| Usuário MySQL | aluno |
| Senha MySQL | Fornecida pelo professor |
| Host RabbitMQ | localhost |
| Porta RabbitMQ | 5672 |
| Usuário RabbitMQ | aluno |
| Senha RabbitMQ | Fornecida pelo professor |
| Fila RabbitMQ | emanuel |
| Publicação de eventos | true |
| Porta carros-api | 8080 |
| Porta logs-api | 8081 |
| Diretório de fotografias | IMG |

A publicação de eventos está habilitada por padrão no `application.properties` do carros-api:

```properties
app.rabbitmq.publicacao.habilitada=${APP_RABBITMQ_PUBLICACAO_HABILITADA:true}
```

Os executáveis preparados para a apresentação utilizam as credenciais fornecidas pelo professor e uma chave JWT previamente gerada.

Não será necessário informar manualmente essas credenciais durante a inicialização dos executáveis.

A aplicação utiliza os serviços existentes no servidor, sem exigir alterações nas configurações do MySQL ou RabbitMQ.

## Variáveis de ambiente

As configurações da aplicação podem ser sobrescritas pelas seguintes variáveis de ambiente:

| Variável | Finalidade |
|---|---|
| DB_USERNAME | Usuário MySQL |
| DB_PASSWORD | Senha MySQL |
| DB_CARROS | Banco da aplicação |
| DB_LOGS | Banco de auditoria |
| JWT_SECRET | Chave de assinatura JWT |
| RABBITMQ_HOST | Host RabbitMQ |
| RABBITMQ_USERNAME | Usuário RabbitMQ |
| RABBITMQ_PASSWORD | Senha RabbitMQ |
| RABBITMQ_FILA | Fila de auditoria |
| APP_RABBITMQ_PUBLICACAO_HABILITADA | Publicação de eventos |
| IMG_DIR | Diretório das fotografias |
| PORT_CARROS | Porta da aplicação |
| PORT_LOGS | Porta do serviço de auditoria |

Essas variáveis permitem adaptar a aplicação a diferentes ambientes.

Os executáveis da apresentação já possuem as configurações necessárias para o ambiente disponibilizado pelo professor.

As credenciais confidenciais e a chave JWT não devem ser publicadas no repositório. Os executáveis preparados com essas informações devem ser entregues privadamente.

## Execução do projeto

Clone o repositório:

```bash
git clone https://github.com/Emanueeelz/loja_carros.git
cd loja_carros
```

Para executar o projeto a partir do código-fonte, configurar as conexões com MySQL e RabbitMQ e fornecer uma chave JWT válida através das variáveis de ambiente.

### Carros API

Dentro do módulo `carros-api`:

```powershell
.\mvnw.cmd spring-boot:run
```

### Logs API

Dentro do módulo `logs-api`:

```powershell
.\mvnw.cmd spring-boot:run
```

A execução completa dos microserviços requer uma conexão válida com MySQL e RabbitMQ.

### Frontend

O frontend é disponibilizado automaticamente pelo Spring Boot em:

http://localhost:8080

Não é necessário iniciar um servidor frontend independente ou instalar dependências JavaScript para utilizar a aplicação.

Os arquivos HTML, CSS e JavaScript estão localizados em:

```text
carros-api/src/main/resources/static/
```

## Geração dos executáveis

### Carros API

Dentro do módulo `carros-api`:

```powershell
.\mvnw.cmd clean package
```

Executável gerado:

```text
target/carros-api-0.0.1-SNAPSHOT.jar
```

### Logs API

Dentro do módulo `logs-api`:

```powershell
.\mvnw.cmd clean package
```

Executável gerado:

```text
target/logs-api-0.0.1-SNAPSHOT.jar
```

Os executáveis podem ser renomeados para `carros-api.jar` e `logs-api.jar`, respectivamente.

### Frontend

Dentro do módulo `carros-api`:

```powershell
Compress-Archive -Path ".\src\main\resources\static\*" `
-DestinationPath ".\frontend.zip" -Force
```

O frontend é entregue separadamente em formato ZIP e também está incorporado ao executável principal.

## Publicação na AWS EC2

A publicação será realizada na infraestrutura disponibilizada pelo professor, utilizando os serviços MySQL e RabbitMQ existentes no servidor.

### Arquivos de entrega

```text
GARAGEM/
├── carros-api.jar
├── logs-api.jar
└── frontend.zip
```

### Inicialização

Após criar o banco `emanuel` pelo phpMyAdmin, iniciar os microserviços em processos separados.

Primeiramente, iniciar o microserviço de auditoria:

```bash
java -Duser.timezone=America/Fortaleza -jar logs-api.jar
```

Em seguida, iniciar a aplicação principal:

```bash
java -Duser.timezone=America/Fortaleza -jar carros-api.jar
```

O Hibernate será responsável pela criação das tabelas e o RabbitMQ pela comunicação entre os microserviços.

As fotografias serão armazenadas no diretório externo `IMG`, utilizado pela aplicação durante sua execução.

### Endereços de acesso

| Serviço | Endereço |
|---|---|
| Aplicação no servidor | http://localhost:8080 |
| Auditoria no servidor | http://localhost:8081/logs |
| Aplicação publicada | A definir após o deploy |

O endereço público será informado após a publicação na AWS EC2.

As portas dos microserviços poderão ser ajustadas conforme a disponibilidade no servidor, sem alterar a configuração dos serviços MySQL e RabbitMQ.

O endpoint de auditoria permanece restrito à interface de loopback do servidor.

## Usuários de demonstração

O cadastro público cria exclusivamente usuários com perfil CLIENTE.

Para preparar uma conta administrativa, cadastrar um usuário pela aplicação e alterar seu perfil através do phpMyAdmin:

```sql
UPDATE usuario
SET perfil = 'ADMIN'
WHERE email = 'admin.demo@exemplo.com';
```

Contas previstas para demonstração:

| Perfil | E-mail |
|---|---|
| ADMIN | admin.demo@exemplo.com |
| CLIENTE | cliente.demo@exemplo.com |

As contas e suas respectivas senhas de demonstração serão cadastradas no ambiente de apresentação.

O catálogo de veículos pode ser acessado sem autenticação.

As funcionalidades administrativas e de agendamento exigem autenticação conforme o perfil do usuário.

## Segurança

- Autenticação JWT com validade de uma hora.
- Autorização de endpoints por perfil.
- Armazenamento de senhas utilizando BCrypt.
- Validação dos dados recebidos.
- Controle de acesso aos agendamentos.
- Validação das fotografias enviadas.
- Identificação do responsável pelas operações auditadas.
- Restrição do acesso externo ao microserviço de logs.

## Testes automatizados

O projeto possui testes unitários, de integração e de interface.

| Categoria | Quantidade |
|---|---:|
| Backend — carros-api | 75 |
| Backend — logs-api | 5 |
| Selenium | 20 |
| Vitest | 5 |
| Total | 105 |

Os 105 testes foram aprovados em suas respectivas execuções durante o desenvolvimento.

### Testes do carros-api

Dentro do módulo `carros-api`:

```powershell
.\mvnw.cmd clean verify
```

Os testes de integração utilizam um banco H2 temporário.

### Testes do logs-api

Dentro do módulo `logs-api`:

```powershell
.\mvnw.cmd clean test
```

Os testes do consumidor utilizam Mockito, não dependendo de uma conexão real com MySQL ou RabbitMQ.

### Testes do frontend

Dentro do módulo `carros-api`:

```powershell
npm install
npm test
```

### Testes Selenium

Com a aplicação de desenvolvimento em execução, configurar as credenciais de teste:

```powershell
$env:SELENIUM_ADMIN_EMAIL = "EMAIL_ADMIN"
$env:SELENIUM_ADMIN_PASSWORD = "SENHA_ADMIN"
$env:SELENIUM_DB_PASSWORD = "SENHA_MYSQL"
```

Executar:

```powershell
.\mvnw.cmd verify -Pselenium
```

Os testes Selenium verificam o comportamento da aplicação através do navegador.

Esses testes utilizam o ambiente de desenvolvimento e não devem ser executados sobre o banco de apresentação.

### Cobertura de código

O JaCoCo gera automaticamente o relatório de cobertura do backend principal durante a fase verify.

```powershell
.\mvnw.cmd clean verify
```

Relatório gerado:

```text
carros-api/target/site/jacoco/index.html
```

Para visualizar o relatório pelo PowerShell:

```powershell
Start-Process ".\target\site\jacoco\index.html"
```

O relatório deve ser preservado antes de executar novos comandos de limpeza e empacotamento.

### Relatórios de execução

| Relatório | Localização |
|---|---|
| Testes Java do carros-api | carros-api/target/surefire-reports/ |
| Testes Java do logs-api | logs-api/target/surefire-reports/ |
| Testes Selenium | carros-api/target/failsafe-reports/ |
| Cobertura JaCoCo | carros-api/target/site/jacoco/ |
| Testes Vitest | Resultado da execução no terminal |

### Principais cenários testados

- Cadastro e atualização de veículos.
- Desativação de veículos.
- Validação de fotografias.
- Pesquisa e filtragem.
- Autenticação e autorização.
- Geração de tokens JWT.
- Consulta de horários disponíveis.
- Prevenção de agendamentos conflitantes.
- Cancelamento e realização de test-drives.
- Navegação e interação com as interfaces.
- Processamento de eventos de auditoria.
- Prevenção de registros de auditoria duplicados.

## Auditoria

Os eventos são publicados pelo carros-api após a conclusão bem-sucedida das transações.

O logs-api recebe os eventos através da fila `emanuel` do RabbitMQ e armazena os registros na tabela `log_operacao`.

Cada novo registro pode conter:

- Identificador do evento.
- Módulo e ação realizada.
- Usuário responsável.
- Entidade afetada.
- Descrição da operação.
- Horário da ocorrência.
- Horário do recebimento.

São auditadas operações de autenticação bem-sucedida, gerenciamento de usuários, veículos e test-drives.

A publicação utiliza mensagens persistentes e uma fila durável.

O consumidor verifica o identificador do evento para impedir registros duplicados.

A comunicação real entre os microserviços será validada no ambiente AWS EC2 disponibilizado pelo professor.

## Autor

Emanuel Tavares

Instituto Federal de Educação, Ciência e Tecnologia do Rio Grande do Norte — IFRN.

Disciplina: Desenvolvimento Web para a Nuvem.
