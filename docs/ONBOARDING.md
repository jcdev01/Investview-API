# Onboarding — Investview-API

Resumo do projeto para colaboradores e desenvolvedores.

## Visão Geral

API REST para gestão e análise de investimentos, construída com Java 25 e Spring Boot 4.1.2.
A aplicação conta com autenticação híbrida (Google OAuth2 + JWT local com refresh token rotacionado), controle de acesso RBAC (`ROLE_ADMIN` vs `ROLE_USER`), proteção contra IDOR, gerenciamento de ativos favoritos, carteira de cotas (portfolio) e geração de grafo global de coocorrência de ativos.

- **Repositório:** https://github.com/jcdev01/Investview-API.git
- **Branch principal:** `main`
- **Pacote base:** `jairo.investviewapi`

## Stack em Uso

- Java 25 + Spring Boot 4.1.2 (Maven)
- Spring Web MVC (REST)
- Spring Data JPA (PostgreSQL / Neon em prod, H2 em test)
- Spring Data Redis (Upstash em prod, Redis 7 local)
- Spring Security + OAuth2 Resource Server
- Bean Validation
- SpringDoc OpenAPI (Swagger UI no profile test)
- Lombok

## Estrutura Atual

```
src/main/java/jairo/investviewapi/
├── config/              -> configurações de segurança (DevSecurityConfig, ProdSecurityConfig, SecurityConfig)
├── controller/          -> endpoints REST (AuthController, UserController, FavoriteController, PortfolioController, GraphController)
├── dto/                 -> DTOs records de entrada e saída com validação
├── entity/              -> entidades JPA (User, Role, Favorite, Portfolio, PortfolioItem)
├── exception/           -> tratamento de exceções (GlobalExceptionHandler, ErrorResponse)
├── graph/               -> algoritmos de grafos puros (Graph, AdjacencyListGraph)
├── repository/          -> interfaces Spring Data JPA
├── security/            -> componentes de segurança (CurrentUserProvider, GoogleUserSyncFilter, etc.)
└── service/             -> regras de negócio e persistência de tokens
src/main/resources/
├── application.properties
├── application-test.properties
└── application-prod.properties
src/test/java/           -> suíte com 49 testes isolados no profile test
docker-compose.yml       -> PostgreSQL 17 + Redis 7 local
Dockerfile               -> build multi-stage configurado com profile prod
AGENTS.md                -> convenções e regras para agentes de IA
docs/AI_CONTEXT.md       -> memória persistente das conversas e decisões
```

## Como Rodar

Pré-requisitos: JDK 25, Maven (ou `./mvnw`) e Docker (opcional para Postgres/Redis locais).

1. Configurar o `.env` na raiz do projeto (ignorado pelo Git).
2. Rodar a aplicação:
   ```bash
   ./mvnw spring-boot:run
   ```
3. Acessar:
   - API: http://localhost:8080
   - Swagger UI: http://localhost:8080/swagger-ui.html (no profile `test`)
   - Console H2: http://localhost:8080/h2-console/ (no profile `test`)

4. Rodar a suíte de testes:
   ```bash
   ./mvnw test
   ```
   *(No Windows/WSL: `cmd.exe /c mvnw.cmd test`)*

Os testes rodam isolados com `@ActiveProfiles("test")` usando H2 em memória e não conectam ao ambiente de produção (Neon/Upstash).

## Ambientes e Perfis

- **`test`:** Perfil ativo em testes automatizados e dev rápido. Utiliza H2 em memória, console web liberado e refresh token store em memória (`memory`).
- **`prod`:** Perfil de produção configurado por padrão no `Dockerfile`. Conecta ao PostgreSQL (Neon) via `DB_URL` e ao Redis (Upstash) via `REDIS_URL` com TLS (`rediss://`). Swagger e console H2 desabilitados.

## Principais Variáveis de Ambiente

| Variável | Descrição / Uso |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | Profile ativo (`prod` ou `test`) |
| `DB_URL` | JDBC do PostgreSQL (Neon em prod) |
| `DB_USERNAME` | Usuário do banco de dados |
| `DB_PASSWORD` | Senha do banco de dados |
| `REDIS_URL` | URL de conexão Redis TLS em prod (`rediss://default:token@host:port`) |
| `REDIS_HOST` | Host Redis local (default `localhost`) |
| `REDIS_PORT` | Porta Redis local (default `6379`) |
| `REDIS_PASSWORD` | Senha do Redis local (Docker Compose) |
| `APP_JWT_SECRET` | Chave secreta HMAC-SHA256 (mínimo 32 bytes) para JWT local |
| `APP_JWT_ISSUER` | Emissor do JWT local (`investview-api`) |
| `APP_JWT_AUDIENCE` | Audiência do JWT local (`investview-api`) |
| `APP_JWT_TTL` | TTL do access token (ex.: `PT1H`) |
| `APP_JWT_REFRESH_TTL` | TTL do refresh token (ex.: `P7D`) |
| `APP_REFRESH_TOKEN_STORE`| `redis` ou `memory` |
| `APP_OAUTH_GOOGLE_CLIENT_ID` | Client ID do Google OAuth2 |
| `APP_OAUTH_GOOGLE_ISSUER` | Issuer Google (`https://accounts.google.com`) |
| `APP_OAUTH_GOOGLE_JWK_SET_URI`| JWK Set do Google |
| `APP_SECURITY_ADMIN_EMAILS` | E-mails com permissão de administrador (`ROLE_ADMIN`) |
| `APP_CORS_ALLOWED_ORIGINS` | Origens web permitidas no CORS |
