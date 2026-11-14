# Contexto de IA — Investview-API

> Memória persistente das nossas conversas. Mantido automaticamente pelo agente
> conforme as regras do `AGENTS.md`. Não apague o histórico; apenas acrescente.
>
> **Status: em desenvolvimento ativo (retomado em 2026-11-08).**
> Autenticação Google OAuth2 Resource Server, tratamento de exceções, proteção
> contra IDOR, controle de acesso RBAC (`ROLE_ADMIN` vs `ROLE_USER`), grafo
> global de ativos por coocorrência de favoritos e carteira implementados.
> Login local por e-mail/senha emitindo JWT próprio, funcionando e testado;
> reset de senha ainda com pendência de segurança (token de reset).

## Resumo do projeto

API REST para gestão de investimentos, construída com Java 25 + Spring Boot
4.1.2 (Maven). Possui infraestrutura de persistência, autenticação Google
(OAuth2 Resource Server via JWT), entidades de domínio (`User` e `Favorite`),
controle de acesso por dono e RBAC (`ROLE_ADMIN` vs `ROLE_USER`).

- **Repositório:** https://github.com/jcdev01/Investview-API.git
- **Branch principal:** `main`
- **Pacote base:** `jairo.investviewapi`
- **Porta padrão da aplicação:** `8080`

## Stack

- Java 25
- Spring Boot 4.1.2 (Maven)
- Spring Web MVC (REST)
- Spring Data JPA (PostgreSQL / H2 em dev)
- Spring Data Redis
- Spring Security + OAuth2 Client
- Bean Validation
- SpringDoc OpenAPI (Swagger UI)
- Lombok
- Testes: JUnit 5 + Spring Boot Test
- Infra local: Docker Compose (PostgreSQL 17 + Redis 7)

## Como rodar e comandos

```bash
docker compose up -d          # sobe PostgreSQL + Redis (necessário no perfil prod)
./mvnw spring-boot:run        # roda a aplicação em http://localhost:8080 (perfil test/H2)
./mvnw spring-boot:run -Dspring-boot.run.profiles=prod   # perfil prod (Postgres)
./mvnw test                   # testes (perfil test/H2 em memória)
./mvnw package                # empacota
./mvnw compile                # compila
```

URLs úteis:

- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs

## Credenciais e variáveis de ambiente

> Os valores sensíveis **não** ficam no código/documentação. Ficam apenas no
> arquivo `.env` (na raiz, ignorado pelo Git). As variáveis necessárias estão documentadas na tabela abaixo.
> Não usar os valores de dev em produção.

Variáveis esperadas (algumas com default de dev/test; não usar defaults em produção):

| Variável                | Uso                                              |
| ----------------------- | ------------------------------------------------ |
| `POSTGRES_DB`           | nome do banco do container Postgres              |
| `POSTGRES_USER`         | usuário do container Postgres                    |
| `POSTGRES_PASSWORD`     | senha do container Postgres                      |
| `DB_URL`                | JDBC do Postgres (perfil `prod`)                 |
| `DB_USERNAME`           | usuário do banco (perfil `prod`)                 |
| `DB_PASSWORD`           | senha do banco (perfil `prod`)                   |
| `REDIS_HOST`            | host do Redis                                    |
| `REDIS_PORT`            | porta do Redis                                   |
| `REDIS_PASSWORD`        | senha do Redis (usada pelo compose e pela API)   |
| `REDIS_URL`             | URL de conexão TLS do Redis Upstash no perfil `prod` (`rediss://default:<token>@<host>:6379`) |
| `APP_SECURITY_USERNAME` | usuário do login de dev                          |
| `APP_SECURITY_PASSWORD` | senha do login de dev                            |
| `APP_SECURITY_ADMIN_EMAILS` | emails de admins separados por vírgula        |
| `SPRING_PROFILES_ACTIVE`| profile ativo (`test` por padrão)                |
| `APP_OAUTH_GOOGLE_CLIENT_ID` | client ID do OAuth2/Google (audience do token)   |
| `APP_OAUTH_GOOGLE_ISSUER`    | issuer do JWT (`https://accounts.google.com`)    |
| `APP_OAUTH_GOOGLE_JWK_SET_URI` | JWK Set URI do Google (`https://www.googleapis.com/oauth2/v3/certs`) |
| `APP_JWT_SECRET` | segredo HMAC do JWT local (obrigatório em `prod`) |
| `APP_JWT_ISSUER` | issuer do JWT local (default `investview-api`) |
| `APP_JWT_AUDIENCE` | audience do JWT local (default `investview-api`) |
| `APP_JWT_TTL` | TTL do access token local (default `PT1H`) |
| `APP_JWT_REFRESH_TTL` | TTL do refresh token (default `P7D`) |
| `APP_REFRESH_TOKEN_STORE` | storage do refresh token: `redis` (default) ou `memory` |
| `APP_CORS_ALLOWED_ORIGINS` | origens permitidas no CORS (separadas por vírgula) |

O Docker Compose carrega `.env` automaticamente. O Spring Boot lê o `.env` via
`spring.config.import=optional:file:.env[.properties]` em `application.properties`.

## Estrutura atual

```
src/main/java/jairo/investviewapi/
├── InvestviewApiApplication.java   -> classe principal
├── config/
│   ├── SecurityConfig.java         -> beans comuns (PasswordEncoder, JwtDecoder, CORS)
│   ├── DevSecurityConfig.java      -> chain dev/test (form login + Basic + JWT)
│   └── ProdSecurityConfig.java     -> chain prod (somente JWT resource server)
├── security/GoogleUserSyncFilter.java -> JIT para Google; para token local só busca no banco (401 se excluído)
├── security/CurrentUserProvider.java -> resolve o User do JWT e exige que seja o dono do recurso
├── security/UserDetailsServiceImpl.java -> UserDetailsService que busca o User por email (login local)
├── security/RestAuthenticationEntryPoint.java -> 401 do filter chain no contrato ErrorResponse
├── security/RestAccessDeniedHandler.java -> 403 do filter chain no contrato ErrorResponse
├── controller/
│   ├── AuthController.java         -> /auth/me (Google) e /auth/login (local)
│   ├── UserController.java         -> CRUD REST de usuário (/users)
│   ├── FavoriteController.java     -> favoritos por usuário (Swagger documentado)
│   ├── PortfolioController.java    -> carteira do usuário (/users/{userId}/portfolio)
│   └── GraphController.java        -> endpoints /graph (Swagger documentado)
├── dto/
│   ├── LoginRequest.java           -> record de entrada do login local (email, password)
│   ├── RefreshTokenRequest.java    -> record de entrada do refresh/logout (refreshToken) + validação
│   ├── TokenResponse.java          -> access token + refresh token + expirações
│   ├── UserCreateRequest.java      -> record de entrada (create) + validação
│   ├── UserUpdateRequest.java      -> record de entrada (update) + validação
│   ├── UserResponse.java           -> record de saída (sem senha)
│   ├── FavoriteRequest.java        -> record de entrada (symbol, name) + validação
│   ├── FavoriteResponse.java       -> record de saída (id, symbol, name)
│   ├── GraphNode.java              -> nó do grafo (id = symbol, symbol, name)
│   ├── GraphEdge.java              -> aresta (source, target, weight)
│   ├── GraphResponse.java          -> { nodes, edges } do GET /graph
│   ├── NeighborResponse.java       -> vizinho com peso (id, symbol, name, weight)
│   ├── PathResponse.java           -> resultado do BFS (found, path, length)
│   ├── PortfolioResponse.java      -> carteira (id, name, items)
│   ├── PortfolioItemResponse.java  -> cota (id, symbol, name, quantity)
│   ├── PortfolioRenameRequest.java -> record de entrada (name) + validação
│   ├── PortfolioItemRequest.java   -> record de entrada (symbol, name, quantity) + validação
│   └── PortfolioItemUpdateRequest.java -> record de entrada (quantity, name) + validação
├── entity/
│   ├── User.java                   -> entidade JPA de usuário (1:N favorites, role USER/ADMIN)
│   ├── Role.java                   -> enum de perfis de acesso (USER, ADMIN)
│   ├── Favorite.java               -> favorito do usuário (user, symbol, name)
│   ├── Portfolio.java              -> carteira do usuário (1:1 com User, 1:N items)
│   └── PortfolioItem.java          -> cota da carteira (symbol, name, quantity)
├── exception/
│   ├── ResourceNotFoundException.java -> recurso não encontrado (404)
│   ├── ConflictException.java      -> conflito de duplicidade (409)
│   ├── ErrorResponse.java          -> payload padrão de erro (timestamp/status/erro/mensagem/path/errors)
│   └── GlobalExceptionHandler.java -> @RestControllerAdvice com mapeamento de erros → HTTP
├── repository/
│   ├── UserRepository.java         -> JpaRepository<User, Long>
│   ├── FavoriteRepository.java     -> JpaRepository<Favorite, Long> + findAllWithUserId (projeção)
│   ├── FavoriteView.java           -> projeção (userId, symbol, name) para montar o grafo
│   ├── PortfolioRepository.java    -> JpaRepository<Portfolio, Long> + findByUserId
│   └── PortfolioItemRepository.java -> JpaRepository<PortfolioItem, Long> + consultas por carteira/usuário
├── graph/
│   ├── Graph.java                  -> interface (addNode, addEdge, neighbors, edges, weight, shortestPath, components)
│   └── AdjacencyListGraph.java     -> implementação com Maps (BFS, DFS e EdgeKey normalizado)
└── service/
    ├── UserService.java            -> CRUD de usuário + hash de senha
    ├── GoogleUserService.java      -> provisiona/vincula usuário do Google por email
    ├── TokenService.java           -> emite access token (JWT), orquestra refresh e logout
    ├── RefreshTokenService.java    -> gera/hasheia/consome/revoga refresh tokens
    ├── RefreshTokenStore.java      -> interface do storage de refresh tokens
    ├── RedisRefreshTokenStore.java -> implementação Redis (default fora de test)
    ├── InMemoryRefreshTokenStore.java -> implementação em memória (profile test)
    ├── GraphService.java           -> monta o grafo a partir dos favoritos (agregados, sem expor usuários)
    ├── FavoriteService.java        -> adicionar/listar/remover favoritos
    └── PortfolioService.java       -> carteira: get/rename + adicionar/listar/atualizar/remover cotas
src/main/resources/application.properties
src/test/java/jairo/investviewapi/
├── InvestviewApiApplicationTests.java -> teste de contexto
├── controller/
│   ├── AuthControllerTest.java        -> testes de login Google via MockMvc + jwt()
│   ├── LocalLoginTest.java            -> testes do login local (JWT próprio)
│   ├── ErrorResponseContractTest.java -> contrato de erro 400/401/403/404
│   ├── OwnerAuthorizationTest.java    -> testes de IDOR e RBAC (USER vs ADMIN)
│   └── PortfolioControllerTest.java   -> testes da carteira (CRUD de cotas, upsert, 400/401/403/404)
└── graph/
    └── GraphControllerTest.java       -> testes do grafo (nós/arestas/pesos, vizinhos, BFS, componentes, 400/404/401)
docker-compose.yml                  -> PostgreSQL + Redis
Dockerfile                          -> build multi-stage da API (só a app; banco/Redis externos via env)
.dockerignore                       -> exclui .env/target/docs do contexto de build
README.md                           -> instruções gerais
AGENTS.md                           -> convenções para agentes de IA
docs/AI_CONTEXT.md                  -> este arquivo (memória)
docs/ONBOARDING.md                  -> resumo para novo colaborador
docs/FRONT_TEST_PROMPT.md           -> prompt p/ IA construir front de testes das rotas
docs/GRAPH_PROMPT.md                -> prompt/especificação do grafo de ativos (Ideia 1)
docs/GRAPH_VIEW_PROMPT.md           -> prompt p/ outra IA criar front visual de testes do grafo
docs/GRAFO_EXPLICACAO.txt           -> explicação em texto puro dos conceitos (vértice, aresta, peso, vizinho, grau, caminho, componente)
docs/REQUISITOS.md                  -> requisitos funcionais, não funcionais e de domínio (RF/RNF/RD) consolidados
docs/USER_STORIES.md                -> requisitos funcionais como estórias de usuário (US01-13) com critérios de aceite e rastreabilidade
docs/BDD.md                          -> user stories transformadas em cenários BDD/Gherkin (Dado/Quando/Então) com rastreabilidade
docs/PLANILHA_DE_TESTES.md           -> planilha de teste estruturada (48 casos, TC-001..TC-048) por módulo, pronta p/ converter em Excel/Sheets
```

## Estado atual

Pronto:

- [x] Projeto Spring Boot criado (Maven, Java 25)
- [x] Dependências configuradas no `pom.xml`
- [x] Classe principal `InvestviewApiApplication`
- [x] Teste de carregamento de contexto
- [x] Infra local com Docker (`docker-compose.yml`) para PostgreSQL 17 e Redis 7
- [x] Configuração de conexão com banco e Redis no `application.properties`
- [x] Segurança de dev (`SecurityConfig`) com Swagger público
- [x] README, `AGENTS.md`, `docs/AI_CONTEXT.md` e `docs/ONBOARDING.md`
- [x] Repositório Git com `origin` e commits enviados para `main`
- [x] Estrutura de pacotes em camadas criada (`entity`, `repository`, `service`,
  `controller`, `dto`, `exception`)
- [x] Entidade `User` (JPA) criada
- [x] Relacionamento `User` 1:N `Favorite` (bidirecional) criado
- [x] `UserRepository` (Spring Data JPA)
- [x] `FavoriteRepository` (Spring Data JPA)
- [x] `UserService` com CRUD e hash de senha (BCrypt via `PasswordEncoder`)
- [x] `ResourceNotFoundException` para recurso inexistente
- [x] DTOs `record` de usuário (create/update/response) com Bean Validation
- [x] `UserController` com CRUD REST em `/users`
- [x] H2 em memória para dev + console em `/h2-console`
- [x] Favoritos simplificados: `Favorite` armazena diretamente `symbol` e `name` (opcional), com constraint unique `(user_id, symbol)`. Remoção da entidade `Asset` e de `AssetRepository`.
- [x] `FavoriteController`/`FavoriteService`: adicionar (normalização de symbol + prevenção de duplicidade 409), listar por usuário e remover (404); Swagger documentado com `@Tag` e `@Operation`.
- [x] Tratamento global de exceções (`GlobalExceptionHandler` + `ErrorResponse`) com respostas de erro padronizadas; email duplicado agora retorna 409 (`ConflictException`).
- [x] `GlobalExceptionHandler` agora estende `ResponseEntityExceptionHandler`, mapeando exceções padrão do Spring MVC (400/405/406/415) em vez de caírem no 500 genérico; inclui `ConstraintViolationException` → 400.
- [x] Autenticação com Google (OAuth2 Resource Server / JWT): `JwtDecoder` valida issuer + audience; `GoogleUserSyncFilter` provisiona/vincula `User` por email (JIT) com `google_sub`; `GET /auth/me`; chains separadas por profile (dev/test com form login + Basic; prod só JWT); CORS configurável.
- [x] `AuthControllerTest` (integração com MockMvc + `jwt()`): valida provisionamento via `/auth/me` e rejeição de token sem email verificado (2 testes passando).
- [x] Login Google validado ponta a ponta no front (ID token aceito pela API; usuário provisionado) em 2026-11-08.
- [x] Autorização por dono: `CurrentUserProvider` deriva o `User` do JWT (email verificado) e bloqueia com 403 o acesso a favoritos de outro usuário.
- [x] Controle de acesso baseado em papéis (RBAC): criado enum `Role` (`USER`, `ADMIN`), bloqueio de `/users/**` exclusivamente para `ADMIN` (impedindo que usuários comuns logados pelo Google deletem ou gerenciem usuários) e permissão de favoritos `/users/*/favorites/**` para `USER` e `ADMIN`. Configuração de admins via `APP_SECURITY_ADMIN_EMAILS`. Testes atualizados em `OwnerAuthorizationTest` (10 testes passando no total da suíte).
- [x] `GET /users` (listagem) mantido, porém restrito a `ADMIN` (o `UserController` inteiro é `@PreAuthorize("hasRole('ADMIN')")`); `UserService.findAll` permanece em uso.
- [x] Swagger documentado em todos os controllers (`AuthController`, `UserController` e `FavoriteController`) com `@Tag`, `@Operation` e `@ApiResponse`.
- [x] Favoritos: `FavoriteController` usa `requireOwnerOrAdmin`, alinhando com as security chains (que permitem `USER` e `ADMIN` em `/users/*/favorites/**`). Dono acessa os próprios favoritos; `ADMIN` pode acessar/gerenciar favoritos de qualquer usuário.
- [x] Grafo global de ativos por coocorrência de favoritos (Ideia 1): `GET /graph` (nós/arestas/pesos), `GET /graph/assets/{symbol}/neighbors` (peso desc), `GET /graph/path?from=SYMBOL&to=SYMBOL` (BFS) e `GET /graph/components` (componentes conexos). Pacote `graph` (`Graph`, `AdjacencyListGraph`, `GraphService`, `GraphController`) + projeção `FavoriteView` no `FavoriteRepository` (sem N+1). Sem mudança de schema e sem dependências novas. `GraphControllerTest` com 10 testes; suíte completa com 20 testes passando.
- [x] Carteira do usuário (simulação): `Portfolio` 1:1 `User` (default "Minha carteira") e `PortfolioItem` (`symbol`, `name`, `quantity` `BigDecimal` 19,8) com unique `(portfolio_id, symbol)`. Endpoints `/users/{userId}/portfolio` (GET/PUT) e `/items` (GET/POST/PUT/DELETE). `POST /items` soma a quantidade quando a cota já existe; `PUT` define a quantidade absoluta. Rotas liberadas para `USER`/`ADMIN` via `requireOwnerOrAdmin`. Sem cálculo de valor/cotação no backend. `PortfolioControllerTest` com 12 testes; suíte completa com 33 testes passando.
- [x] Login local por e-mail/senha (`POST /auth/login`): criados `LoginRequest`, `UserDetailsServiceImpl` (mapeia o `User` para `org.springframework.security.core.userdetails.User`, com `@Primary`), `TokenService` e `AuthenticationManager` explícito em `SecurityConfig` (ver Decisões). `/auth/login` liberado nas chains dev/prod; `AuthenticationException` mapeada para 401. `LocalLoginTest` com 3 testes (login OK, senha errada 401, email inexistente 401); suíte completa com 36 testes passando.
- [x] **Rota de troca de senha removida (2026-11-14):** `POST /auth/forgot-password`, `PasswordResetRequest` e `UserService.resetPassword` foram eliminados a pedido do usuário (não será mais necessária). `permitAll` ajustado para apenas `/auth/login` nas chains dev/prod.
- [x] **Login local agora emite JWT próprio** (`TokenResponse` com `token`/`tokenType`/`expiresIn`): `TokenService` assina HMAC-SHA256 (`NimbusJwtEncoder`, segredo `app.jwt.secret`, TTL `app.jwt.ttl`, issuer `app.jwt.issuer`) com claims `email`, `email_verified`, `name` e `role` (sem `sub`, para o `GoogleUserSyncFilter` não gravar `googleSub`). O `JwtDecoder` roteia pelo `iss` (local vs Google) e o token local funciona como Bearer nas rotas protegidas. `LocalLoginTest` valida login + `/auth/me` + `/users/{id}/favorites` com o token; 36 testes passando.
- [x] Corrigido o `StackOverflowError` no `/auth/login`: o bean `AuthenticationManager` usava `AuthenticationConfiguration.getAuthenticationManager()` e, como há dois `UserDetailsService` (`UserDetailsServiceImpl` + `InMemoryUserDetailsManager`), caía num bean lazy autorreferente. Agora o manager é um `ProviderManager` construído com um `DaoAuthenticationProvider` por `UserDetailsService` existente.
- [x] **Exceptions melhoradas e contrato de erro unificado (2026-11-14):** criados `RestAuthenticationEntryPoint` (401) e `RestAccessDeniedHandler` (403) para o filter chain responder `ErrorResponse` (antes devolvia HTML/basic); ambos serializam com o `ObjectMapper` do Jackson 3 (`tools.jackson.databind`) e foram ligados via `.exceptionHandling(...)` em `DevSecurityConfig` e `ProdSecurityConfig`. `GlobalExceptionHandler` ganhou logger SLF4J: `handleGeneric` registra `log.error` com stack trace; `AuthenticationException` loga warn e retorna "Credenciais inválidas" para `BadCredentialsException`; `handleExceptionInternal` não vaza mensagem em 5xx. Novo `ErrorResponseContractTest` com 4 testes (401/403/400/404). Suíte completa com **40 testes** passando.
- [x] **Riscos críticos do JWT local resolvidos (2026-11-14):** (1) token local de usuário excluído agora retorna 401 — o `GoogleUserSyncFilter` usa `iss` para distinguir local de Google e, no caso local, apenas busca o usuário no banco (sem JIT/recriação); Google continua com provisionamento JIT; (2) login local de conta sem senha (usuário só-Google) retorna 401 sem cair no `BCrypt`; (3) JWT local ganhou claim `aud` (`app.jwt.audience`/`APP_JWT_AUDIENCE`, default `investview-api`) e o decoder local valida audience. Tokens locais antigos (sem `aud`) passam a ser rejeitados. `LocalLoginTest` com 6 testes; suíte completa com **43 testes** passando.
- [x] **Swagger desabilitado no profile `prod` (2026-11-14):** propriedades do SpringDoc desligadas em `application-prod.properties` e `permitAll` removido do `ProdSecurityConfig`.
- [x] **Access + refresh tokens (2026-11-14):** `POST /auth/login` agora devolve `{token, tokenType, expiresIn, refreshToken, refreshExpiresIn}`. Criados `POST /auth/refresh` (consome o refresh e emite novo par, com rotação — o antigo é invalidado) e `POST /auth/logout` (revoga o refresh, 204). Refresh é opaco (32 bytes aleatórios), só o hash SHA-256 vai para o storage. Storage: Redis (`StringRedisTemplate`, TTL nativo, `getAndDelete` atômico) por padrão; em `test`, in-memory (`app.refresh-token.store=memory`), configurável por `APP_REFRESH_TOKEN_STORE`. Refresh de usuário excluído retorna 401. `LocalLoginTest` com 11 testes; suíte completa com **48 testes** passando.
- [x] **Migração para Neon (Postgres) e Upstash (Redis) em `prod` (2026-11-14):**
  - `.env` atualizado com `SPRING_PROFILES_ACTIVE=prod`, `DB_URL` apontando para o Neon com `sslmode=require&channelBinding=require&prepareThreshold=0`, e `REDIS_URL` apontando para o Upstash (`rediss://`).
  - `application.properties` com defaults seguros `REDIS_HOST=localhost` e `REDIS_PORT=6379`.
  - `application-prod.properties` configurado com `spring.data.redis.url=${REDIS_URL}`.
  - `Dockerfile` atualizado com `ENV SPRING_PROFILES_ACTIVE=prod`.
  - Testes isolados com `@ActiveProfiles("test")` em todos os 8 arquivos de testes que faltavam; 49 testes passando sem tocar no Neon/Upstash.
  - Conexão HikariPool e TLS Upstash validados em execução local no perfil `prod`.
  - CORS/preflight validado para `https://testeapi-weld.vercel.app` e `https://investview-d4861.web.app`.
  - `README.md` e `docs/ONBOARDING.md` atualizados.

Pendente:

- [ ] **JWT local**: access + refresh implementados em 2026-11-14 (rotação, logout/revogação e storage Redis). Resta avaliar rotação de `APP_JWT_SECRET` (múltiplos segredos/`kid`) e rate limiting em `/auth/login` e `/auth/refresh`.
- [ ] Avaliar/eliminar o aviso `Found 2 UserDetailsService beans ...` (inofensivo: no profile `prod` não ocorre; no `!prod` o manager foi construído explicitamente). Opções: remover o `InMemoryUserDetailsManager` de dev ou unificar a estratégia de usuários.
- [x] **`Dockerfile` com `SPRING_PROFILES_ACTIVE=prod` (2026-11-14):** migrado de `test` para `prod` conforme planejado para deploy de produção com Neon e Upstash.
- [x] **Redis em uso (2026-11-14)**: `RedisRefreshTokenStore` persiste os refresh tokens (hash SHA-256 com TTL e `getAndDelete` atômico). Em `prod`, conecta ao Upstash via `REDIS_URL` com TLS. No profile `test`, roda in-memory ou contra Redis local.
- [x] **Redis com senha (2026-11-14):** `REDIS_PASSWORD` usada no compose local e `REDIS_URL` com token no Upstash em produção.
- [ ] **`/auth/me` provisiona o usuário duas vezes** (o `GoogleUserSyncFilter` já provisiona antes); reaproveitar o atributo `currentUser` (hoje setado e nunca lido) ou remover a duplicação.
- [ ] **Tratamento de erros**: melhorias concluídas em 2026-11-14 (logging + 401/403 no contrato). Resta revisar logs de encoding no console Windows (acentos aparecem corrompidos na saída do Maven; não afeta o corpo JSON).
- [ ] **Normalização de e-mail** (trim/lowercase) em criação, login e provisionamento Google, para evitar contas duplicadas e falhas por caixa.
- [x] **CORS** (validado 2026-11-14): `APP_CORS_ALLOWED_ORIGINS` cobre Vite local, Vercel e Firebase; preflight testado e aprovado com HTTP 200.
- [ ] **Concorrência na carteira**: `getOrCreatePortfolio` e `addItem` fazem check-then-act (corrida pode gerar 409/500); considerar upsert/tratamento de conflito.
- [ ] **Exclusão de usuário**: `User` não mapeia `Portfolio`; a remoção depende do cascade do banco (`@OnDelete`) — validar/testar exclusão de usuário com carteira.
- [x] Atualizar docs desatualizados: `README.md` e `ONBOARDING.md` atualizados em 2026-11-14 com Neon/Upstash, REDIS_URL e Dockerfile em `prod`. Rota antiga do grafo em docs históricos permanece como registro.
- [ ] Cache do grafo no Redis (hoje o grafo é recalculado em memória a cada request)
- [ ] Entidade `Favorite` evoluir com campos de negócio (se necessário)
- [x] **Migrations** (decidido 2026-11-14): não usar Flyway/Liquibase; o schema continua com `ddl-auto=update`.
- [ ] Testes de integração dos demais endpoints (`/users`, favoritos); o fluxo de refresh com Redis real já está coberto por `RedisRefreshTokenStoreIntegrationTest`.

## Git

- Remote `origin` -> https://github.com/jcdev01/Investview-API.git
- Branch `main` com upstream configurado.
- Commits já enviados:
  - `88eb5a3` chore: configura projeto Spring Boot com Docker, Swagger e contexto de IA
  - `bf8ae87` docs: registra commit inicial e remote no contexto de IA
  - `f804dfa` docs: adiciona README do projeto
  - `fc6e782` feat:Implementação do crud da entity User
  - `3ee221e` feat: implementa gerenciamento de favoritos simplificado e documentação Swagger
  - `c99c050` feat: implementa autenticacao Google, controle RBAC e tratamento global de excecoes

## Decisões

- **Contexto de IA:** usar `AGENTS.md` para instruções do projeto e
  `docs/AI_CONTEXT.md` como memória viva, atualizada automaticamente a cada
  tarefa relevante.
- **Infra local:** PostgreSQL 17 e Redis 7 via `docker-compose.yml`, com volumes
  nomeados e healthchecks. **Redis com autenticação (2026-11-14):** `--requirepass`
  vindo de `REDIS_PASSWORD` (gerada aleatoriamente no `.env`, não versionada) e a
  API conecta com `spring.data.redis.password=${REDIS_PASSWORD:}`. O healthcheck
  usa `REDISCLI_AUTH` para autenticar. Em deploy que use Redis, definir
  `REDIS_PASSWORD` no ambiente.. Credenciais padrão de dev sobrescrevíveis por env.
- **Ambientes por profile:** `application.properties` guarda o comum e ativa
  `test` por padrão (`SPRING_PROFILES_ACTIVE`). `application-test.properties` usa
  H2 em memória + console; `application-prod.properties` usa o Postgres principal
  via `DB_URL`/`DB_USERNAME`/`DB_PASSWORD` (H2 console desligado). Motivo: separar
  desenvolvimento rápido (H2) do banco principal (Postgres) sem editar arquivos.
- **Conexão da app (test):** H2 em memória (`jdbc:h2:mem:investview`), console em
  `/h2-console` (liberado no `SecurityConfig`, frames `sameOrigin`). Redis
  configurado, porém ainda não utilizado.
- **H2:** dependência `com.h2database:h2` (runtime). URL em memória com
  `DB_CLOSE_DELAY=-1`; `ddl-auto=update`. Console H2 habilitado para inspecionar
  o schema sem banco externo.
- **H2 Console no Spring Boot 4:** o auto-config do console saiu do
  `spring-boot-autoconfigure` e virou o módulo `spring-boot-h2console`. Sem essa
  dependência, `spring.h2.console.enabled=true` é ignorado e `/h2-console` dá
  404. Adicionada em `pom.xml` (runtime).
- **`ddl-auto=update`:** escolhido para facilitar o desenvolvimento inicial;
  deve ser revisto antes de produção (preferir Flyway/Liquibase).
- **Segredos via `.env`:** `.env` (na raiz) centraliza credenciais de dev
  (`POSTGRES_*`, `DB_*`, `REDIS_*`, `APP_SECURITY_*`, `SPRING_PROFILES_ACTIVE`).
  O Docker Compose carrega `.env` automaticamente. O Spring Boot passa a ler o
  `.env` via `spring.config.import=optional:file:.env[.properties]`. O `.env` é
  ignorado pelo Git; só o `.env.example` é versionado.
- **Sem defaults sensíveis:** removidos os valores-padrão embutidos de
  `docker-compose.yml`, `application.properties`, `application-prod.properties` e
  `SecurityConfig` (`${VAR}` sem fallback). Assim os segredos existem apenas no
  `.env`; sem ele, Docker/Spring falham em vez de usar credenciais fixas.
- **Segurança dev:** `SecurityConfig` com `InMemoryUserDetailsManager`
  (`admin`/`admin`), CSRF desabilitado (API REST), form login + HTTP Basic.
  Swagger liberado em `/swagger-ui.html`, `/swagger-ui/**`, `/v3/api-docs/**` e
  H2 console em `/h2-console/**`; demais rotas exigem autenticação. Trocar por
  OAuth2/DB antes de produção.
- **OpenAPI:** SpringDoc expõe `/swagger-ui.html` e `/v3/api-docs` por padrão.
- **Arquitetura em camadas:** pacotes por responsabilidade (`entity`,
  `repository`, `service`, `controller`, `dto`, `exception`, `config`).
- **DTOs com `record`:** conversões entre entidade e DTO serão feitas via
  construtores/factories nos próprios `record`s. Por isso a pasta `mapper/` foi
  descartada (sem MapStruct nem mapeadores dedicados).
- **Entidade `User`:** tabela `tb_users`, PK `Long` gerada por
  `GenerationType.IDENTITY`, `name`, `email` único e `password` (hash). Por ora
  sem `enabled`/`role`/timestamps — serão avaliados depois. Anotações Lombok
  (`@Getter/@Setter/@Builder`).
- **Sem roles (SUPERADO em 2026-11-08):** decisão inicial de ter apenas usuário
  comum, sem papel/admin (`Role` descartado). Foi revertida pela decisão de RBAC
  (`ROLE_ADMIN` vs `ROLE_USER`) registrada abaixo, após constatar que qualquer
  usuário autenticado podia gerenciar `/users`. Mantida aqui apenas como histórico.
- **`User` 1:N `Favorite`:** `User.favorites` com `@OneToMany(mappedBy = "user",
  cascade = ALL, orphanRemoval = true)` e `List<Favorite>` inicializada. Do outro
  lado, `Favorite.user` com `@ManyToOne(fetch = LAZY, optional = false)` e
  `@JoinColumn(name = "user_id")`.
- **Favoritos simplificados (sem Asset nem chamadas externas):** O backend NÃO
  chama APIs externas e NÃO armazena cotações. Guarda apenas a identidade do ativo
  favorito (`symbol` normalizado com `trim().toUpperCase()` e `name` opcional para
  exibição). O frontend consulta as cotações diretamente na brapi usando o `symbol`.
  A API CoinGecko foi descartada, pois criptomoedas também são consultadas na brapi
  (`/api/v2/crypto?coin=BTC`). A entidade `Asset` e o `AssetRepository` foram
  removidos. A tabela `tb_favorites` guarda diretamente os dados do ativo com unique
  `(user_id, symbol)`.
  Duplicidade lança `ConflictException` (409) e exclusão/consulta inexistente lança
  `ResourceNotFoundException` (404). Endpoints em `/users/{userId}/favorites`
  estão documentados com anotações OpenAPI/Swagger.
- **Chaves primárias `Long`:** a partir de 2026-11-07 as PKs usam `Long` com
  `GenerationType.IDENTITY` (em vez de `UUID`), por simplicidade e performance em
  banco único.
- **`UserService`:** recebe/retorna DTOs `record`; usa `PasswordEncoder` (BCrypt)
  para hashear a senha na criação e somente re-hasheia no update se uma nova
  senha for informada. `create` valida email duplicado (`existsByEmail`).
  Escritas com `@Transactional`, leituras com `readOnly = true`. `getUser` lança
  `ResourceNotFoundException`. `UserResponse.from(User)` converte entidade→DTO e
  `UserCreateRequest.toEntity()` converte DTO→entidade.
- **DTOs de usuário:** `UserCreateRequest` (name/email/password obrigatórios,
  senha `min = 6`), `UserUpdateRequest` (senha opcional) e `UserResponse`
  (id/name/email, nunca expõe senha). Validação com Bean Validation.
- **`UserController`:** base `/users`. `POST` (201 + `Location`), `GET` (lista),
  `GET /{id}`, `PUT /{id}`, `DELETE /{id}` (204). Usa `@Valid` nos DTOs de
  entrada. `ResourceNotFoundException` anotada com `@ResponseStatus(NOT_FOUND)`
  para retornar 404.
- **Tratamento global de exceções:** `GlobalExceptionHandler`
  (`@RestControllerAdvice`) padroniza o corpo de erro via `ErrorResponse`
  (`timestamp`, `status`, `error`, `message`, `path`, `errors`). Mapeamentos:
  `ResourceNotFoundException`→404, `ConflictException`→409,
  `DataIntegrityViolationException`→409 (rede de segurança para unique/FK),
  `MethodArgumentNotValidException`→400 com lista de erros por campo,
  `IllegalArgumentException`→400, `HttpMessageNotReadableException`→400 (JSON/enum
  inválido), `NoResourceFoundException`→404 e `Exception`→500 (mensagem genérica,
  sem vazar detalhes). `UserService.create`/`update` passaram a lançar
  `ConflictException` para email duplicado (antes era `IllegalArgumentException`,
  que virava 500). As anotações `@ResponseStatus` das exceções foram mantidas
  (o handler tem precedência, mas o status é o mesmo).
- **Exceções padrão do Spring MVC:** `GlobalExceptionHandler` passou a estender
  `ResponseEntityExceptionHandler` (Spring 7) para mapear automaticamente
  `MethodArgumentTypeMismatch`→400, `HttpRequestMethodNotSupported`→405,
  `HttpMediaTypeNotSupported`→415, `HttpMediaTypeNotAcceptable`→406,
  `MissingServletRequestParameter`→400, entre outros, evitando que caiam no
  `@ExceptionHandler(Exception.class)` como 500. O corpo continua padronizado via
  `ErrorResponse` (override de `handleExceptionInternal`). Foram sobrescritos
  `handleMethodArgumentNotValid` (lista de erros por campo),
  `handleHttpMessageNotReadable` e `handleNoResourceFoundException` (mensagens em
  português). Adicionado handler de `ConstraintViolationException`→400 (para
  `@Validated` em parâmetros). Importante: não se deve ter `@ExceptionHandler`
  duplicado para tipos já cobertos pelo `ResponseEntityExceptionHandler` (gera
  mapeamento ambíguo); nesses casos, sobrescrever o método `handleXxx`.
     Em Spring Framework 7 a anotação de nulidade é `org.jspecify.annotations.Nullable`.
- **Erros do filter chain:** 401/403 gerados antes do MVC não passam pelo
  `@RestControllerAdvice`; por isso `RestAuthenticationEntryPoint` e
  `RestAccessDeniedHandler` montam o `ErrorResponse` diretamente e são ligados em
  `.exceptionHandling(...)` nas duas chains. **Jackson:** no Spring Boot 4 o
  auto-config é Jackson 3 (`tools.jackson.databind.ObjectMapper`); o Jackson 2
  (`com.fasterxml`) só existe transitivamente via SpringDoc e **não** é bean —
  injetar `com.fasterxml...ObjectMapper` causa falha de contexto.
- **Decisões de deploy e infraestrutura em nuvem (2026-11-14):**
  - O perfil de produção (`prod`) foi ativado para uso com **Neon (PostgreSQL)** e **Upstash (Redis)**.
  - **Neon (Postgres):** conectado via `DB_URL` com `sslmode=require&channelBinding=require&prepareThreshold=0` no host pooler (validado localmente com sucesso). O schema segue gerenciado via `ddl-auto=update` (sem migrations Flyway/Liquibase).
  - **Upstash (Redis):** configurado exclusivamente no perfil `prod` através de `spring.data.redis.url=${REDIS_URL}` com protocolo `rediss://` (TLS habilitado nativamente). Em dev/test, `application.properties` mantém fallbacks locais seguros (`REDIS_HOST=localhost`, `REDIS_PORT=6379`).
  - **Isolamento de testes:** todos os 9 arquivos de testes declaram `@ActiveProfiles("test")`, rodando contra H2 em memória e Redis local/mock, sem tocar nos serviços de produção (Neon/Upstash).
  - **Dockerfile:** `ENV SPRING_PROFILES_ACTIVE=prod` definido como padrão na imagem de container final.
  - **Swagger desabilitado em `prod`:** desabilitado via propriedades e rotas fechadas no `ProdSecurityConfig`.
  - **CORS:** `APP_CORS_ALLOWED_ORIGINS` configurado para as origens locais e fronts em produção (`https://testeapi-weld.vercel.app`, `https://investview-d4861.web.app`), validado via requisições de preflight (HTTP 200).
- **Autenticação com Google (Resource Server):** adotado OAuth2 Resource Server com
  JWT (o front faz login no Google e envia `Authorization: Bearer <id_token>`).
  A API não usa sessão/cookie em produção (`SessionCreationPolicy.STATELESS`).
  `JwtDecoder` usa `jwk-set-uri` do Google (sem chamada de rede no startup) e valida
  issuer (`https://accounts.google.com`) + audience (`APP_OAUTH_GOOGLE_CLIENT_ID`) + timestamp.
  A dependência `spring-boot-starter-security-oauth2-client` foi trocada por
  `spring-boot-starter-security-oauth2-resource-server`.
- **Provisionamento JIT do usuário:** `GoogleUserSyncFilter` roda após o
  `BearerTokenAuthenticationFilter`; para cada request com `JwtAuthenticationToken`
  com `email` e `email_verified=true`, chama `GoogleUserService.provision`, que
  busca o `User` por email, cria se não existir (senha nula) e grava o `google_sub`.
  Isso mantém o vínculo com favoritos (FK `user_id`). `User.password` passou a ser
  nullable e foi adicionado `google_sub` (único, nullable).
  **Atualização (2026-11-14):** o JIT vale apenas para token **Google**. Se o `iss`
  for o local (`app.jwt.issuer`), o filtro só busca o usuário existente e responde
  401 se ele foi excluído — evitando que um token local recrie a conta.
  **Correção (2026-11-09):** `provision` é atômico contra corrida de INSERT
  concorrente — executa via `TransactionTemplate` e, se violar o unique de email,
  refaz a busca em transação nova (padrão insert-then-reselect).
- **Profiles de segurança:** `DevSecurityConfig` (`@Profile("!prod")`) mantém
  `admin`/`admin` via `InMemoryUserDetailsManager` + form login + HTTP Basic + JWT,
  e libera H2/Swagger. `ProdSecurityConfig` (`@Profile("prod")`) aceita somente JWT,
  sem usuário em memória e sem H2. `SecurityConfig` guarda beans comuns
  (`PasswordEncoder`, `JwtDecoder`, `CorsConfigurationSource`).
- **CORS:** `CorsConfigurationSource` libera origens de `APP_CORS_ALLOWED_ORIGINS`
  (default `http://localhost:3000,http://localhost:5173`), métodos REST e headers,
  com `allowCredentials=true`. Necessário para a SPA chamar a API com Bearer token.
- **Autorização por dono (IDOR):** `CurrentUserProvider` (pacote `security`) resolve
  o `User` a partir do `JwtAuthenticationToken` no `SecurityContext`, exigindo
  `email` presente e `email_verified=true`, e `requireOwner(userId)` compara o `id`
  do usuário do token com o `userId` da rota. `FavoriteController` (todos os endpoints)
  chama `requireOwnerOrAdmin` antes do service: o dono acessa os próprios favoritos e
  `ADMIN` pode acessar/gerenciar os de qualquer usuário, alinhado às security chains.
  Violação lança `AccessDeniedException`, mapeada para 403 no `GlobalExceptionHandler`.
- **Controle de papéis (RBAC - `ROLE_ADMIN` vs `ROLE_USER`):** para impedir que qualquer
  usuário comum autenticado com Google acesse endpoints administrativos (`/users/**`) e
  possa deletar usuários, foi criado o enum `Role` (`USER`, `ADMIN`) na entidade `User`.
  Usuários provisionados via Google recebem por padrão `Role.USER`. O sistema permite
  configurar e-mails de administradores via `APP_SECURITY_ADMIN_EMAILS` (em `application.properties`
  e `.env`), atribuindo `Role.ADMIN` aos e-mails correspondentes. As security chains
  (`DevSecurityConfig` e `ProdSecurityConfig`) e o `UserController` exigem `hasRole('ADMIN')`
  para `/users/**`, enquanto `/users/*/favorites/**` permanece liberado para `USER` e `ADMIN`
  (com `requireOwner`). O `GoogleUserSyncFilter` injeta a autoridade `ROLE_<ROLE>` no
  `SecurityContextHolder`. O `UserResponse` passa a exportar o campo `role`.
- **Grafo global de ativos (Ideia 1):** grafo derivado apenas dos favoritos (backend não chama
  APIs externas; o front continua consultando cotações apenas na brapi). Nó = ativo com id
  igual ao `symbol`; aresta não direcionada = dois ativos favoritados pelo mesmo usuário
  (ordem dos ids normalizada em `EdgeKey`); peso = nº de usuários distintos do par
  (unique `(user_id, symbol)` garante pares únicos por usuário). Montagem no
  `GraphService` via projeção `FavoriteView` (`findAllWithUserId` ordenado por user/id,
  sem N+1), agrupamento por usuário em `LinkedHashMap` (ordem determinística) e combinação
  de pares; `name` do nó = primeiro não nulo encontrado. Algoritmos em Java puro (sem libs):
  BFS com predecessores para caminho mínimo, DFS iterativo para componentes conexos.
  Endpoints em `/graph` exigem apenas autenticação (caem no `anyRequest().authenticated()`)
  e expõem só agregados, nunca quem favoritou. Erros: `from`/`to` vazio → 400
  (`IllegalArgumentException` via `GlobalExceptionHandler`); ativo inexistente no grafo →
  404 (`ResourceNotFoundException`)
  — escolha documentada no Swagger; sem caminho → 200 com `found=false`. Vizinhos ordenados
  por peso desc (desempate por id); componentes ordenados por tamanho desc. Pacote `graph`
  separado (`Graph`, `AdjacencyListGraph`, `GraphService`, `GraphController`) conforme
  `docs/GRAPH_PROMPT.md`; DTOs em `dto/`. Cache no Redis é evolução futura.
- **Carteira do usuário (simulação):** `Portfolio` 1:1 `User` (unique `user_id`,
  criada sob demanda com nome padrão "Minha carteira") e `PortfolioItem`
  (`symbol`, `name`, `quantity` `BigDecimal` 19,8; unique `(portfolio_id, symbol)`).
  `POST /items` soma a quantidade quando a cota já existe (upsert), `PUT /items/{itemId}`
  define a quantidade absoluta. Rotas `/users/*/portfolio/**`
  liberadas para `USER` e `ADMIN` (dono ou admin) com `requireOwnerOrAdmin`,
  alinhadas às chains. Sem cálculo de valor: o backend não busca cotações; devolve
  apenas `symbol`, `name` e `quantity`. Deleção de usuário/carteira usa
  `@OnDelete(CASCADE)` no FK. Testes em `PortfolioControllerTest` (12).
- **Remoção do `AssetType` (2026-11-12):** a brapi não separa os ativos em
  FII/STOCK/ETF/CRYPTO, então o tipo deixou de ser útil. `AssetType` foi removido e
  a identidade do ativo passou a ser apenas o `symbol` em favoritos, carteira e
  grafo. Rotas do grafo simplificadas para `/graph/assets/{symbol}/neighbors` e
  `/graph/path?from=SYMBOL&to=SYMBOL`. Em bancos existentes, remover a coluna
  `type` manualmente (o `ddl-auto=update` não dropa colunas).
- **Login local (2026-11-12) e remoção do reset de senha (2026-11-14):**
  `AuthController` expõe `POST /auth/login` (valida credenciais via
  `AuthenticationManager` e emite um JWT próprio). A rota `POST /auth/forgot-password`
  (que trocava a senha apenas com o e-mail, sem token de reset) foi **removida** a
  pedido do usuário, junto com `PasswordResetRequest`, `UserService.resetPassword`
  e o `permitAll` correspondente. Criados `LoginRequest` e `UserDetailsServiceImpl`. O
  `UserDetailsServiceImpl` (`@Primary`) busca o `User` por e-mail e o mapeia para
  `org.springframework.security.core.userdetails.User` (com `roles(role.name())`),
  evitando acoplar a entidade ao Spring Security.
  **Fix do `StackOverflowError` (2026-11-12):** o bean `AuthenticationManager` não
  usa mais `AuthenticationConfiguration.getAuthenticationManager()`. Como existem
  dois `UserDetailsService` (`UserDetailsServiceImpl` e o `InMemoryUserDetailsManager`
  de dev), o auto-config não conseguia montar o manager e devolvia um bean lazy que
  chamava a si mesmo em `authenticate` (recursão). O manager agora é um
  `ProviderManager` montado no `SecurityConfig` com um `DaoAuthenticationProvider`
  por `UserDetailsService` (`ObjectProvider<UserDetailsService>`), permitindo tanto
  usuários do banco quanto o admin em memória de dev. Apenas `/auth/login` fica
  liberado nas chains (`permitAll`) e `AuthenticationException` passou a retornar
  401 pelo `GlobalExceptionHandler`.
  **JWT local (2026-11-12):** em vez de sessão/cookie, o login local emite um JWT
  HMAC-SHA256 (`TokenService` + `NimbusJwtEncoder`), mantendo o padrão Bearer e o
  prod stateless. O `JwtDecoder` inspeciona o `iss` e delega para o decoder local
  ou o do Google. Claims: `email`, `email_verified`, `name`, `role` e `aud`; sem
  `sub` para não confundir o `GoogleUserSyncFilter` (que grava `googleSub`). Config:
  `app.jwt.secret` (obrigatório em prod via `APP_JWT_SECRET`), `app.jwt.issuer`,
  `app.jwt.audience` (`APP_JWT_AUDIENCE`, default `investview-api`) e `app.jwt.ttl`
  (default `PT1H`); o decoder local valida issuer **e** audience. Usuário sem senha
  não autentica no login local (401, sem chamar BCrypt).
  **Refresh token (2026-11-14):** o login emite também um refresh opaco (32 bytes,
  Base64 URL-safe) com TTL `app.jwt.refresh-ttl` (default `P7D`); só o hash SHA-256
  é persistido. `POST /auth/refresh` consome o refresh de forma atômica (rotação: o
  antigo é invalidado), valida se o usuário ainda existe e emite novo access +
  refresh. `POST /auth/logout` revoga o refresh (204). Storage padrão Redis
  (`app.refresh-token.store=redis`, `APP_REFRESH_TOKEN_STORE`), com in-memory no
  profile `test` (`memory`). O access token continua stateless e não é revogado
  individualmente — a mitigação é o TTL curto; refresh de usuário excluído → 401.
  O fluxo de autenticação principal continua sendo Google OAuth2 (Bearer JWT).

## Observações do ambiente

- **Migração 2026-11-12 (remoção de `type`):** em bancos já existentes, remover a
  coluna `type` de `tb_favorites` e `tb_portfolio_items` (o Hibernate não dropa
  colunas). Exemplo PostgreSQL: `ALTER TABLE tb_favorites DROP COLUMN type;` e
  `ALTER TABLE tb_portfolio_items DROP COLUMN type;`; reinicie a app para o
  Hibernate criar as constraints novas `(user_id, symbol)` e
  `(portfolio_id, symbol)`. Se houver símbolos duplicados por usuário/carteira,
  deduplicar antes.
- **Deploy de teste (2026-11-10):** `https://investview-api-9abc6.containers.snapdeploy.app`
  (snapdeploy), rodando com `SPRING_PROFILES_ACTIVE=test` (smoke test). H2 console em
  `/h2-console/` (exige `spring.h2.console.settings.web-allow-others=true` para acesso
  remoto, adicionado em 2026-11-10). JDBC `jdbc:h2:mem:investview`, usuário `sa`, senha vazia.
- O desenvolvimento/execução acontece no **Windows (IntelliJ IDEA)**, com o
  projeto em `C:\Users\Jairo\IdeaProjects\Investview-API` refletido no WSL em
  `/mnt/c/...`.
- O **WSL não tem Java, Maven nem Docker CLI** configurados; por isso a app roda
  no IntelliJ e o Docker pelo Docker Desktop (integracao WSL opcional).
- O **push pelo WSL falha por falta de credenciais do GitHub** (`could not read
  Username`). O push foi feito no PowerShell. Para push pelo WSL, configurar o
  Git Credential Manager do Windows ou autenticar no WSL.
- A identidade Git do Windows (`Jairo` / `Jairocostanascimento@gmail.com`) não
  está configurada no WSL; usamos `git -c user.name=... -c user.email=...` por
  commit quando necessário.
- O log do Spring Boot 4.1.2 **não exibe** `Using generated security password`;
  por isso foi criada a `SecurityConfig` com credenciais fixas de dev.

## Histórico de conversas

### 2026-11-14
- **Releitura completa do projeto e do contexto** a pedido do usuário (pom,
  properties test/prod, configurações de segurança, entidades, repositórios,
  DTOs, services, controllers, pacote `graph` e os 7 arquivos de teste). Working
  tree limpo em `main` (último commit `3b57a09`). Suíte com 36 testes.
- **Removida a rota de troca de senha** (`POST /auth/forgot-password`) a pedido do
  usuário, por não ser mais necessária. Alterações: removido o endpoint de
  `AuthController` (e a dependência `UserService`, que ficou sem uso); removido o
  record `PasswordResetRequest`; removido `UserService.resetPassword`; ajustado o
  `permitAll` para apenas `/auth/login` em `DevSecurityConfig` e
  `ProdSecurityConfig`. Validado com `cmd.exe /c mvnw.cmd test`: **36 testes
  passando**. Observação: `docs/RELATORIO_BASE.md` ainda cita a rota removida
  (documento histórico, não atualizado).
- **Pendências de revisão levantadas** (a resolver nas próximas etapas):
  refresh token/rotação de `APP_JWT_SECRET`; Redis sem uso; Swagger público em
  prod; H2 exposto no profile `test`; `/auth/me` provisiona o usuário duas vezes;
  `handleGeneric` não loga exceção; 401/403 do filter chain não seguem
  `ErrorResponse`; normalização de e-mail; CORS vazio bloqueia origens; corridas em
  `getOrCreatePortfolio`/`addItem`; exclusão de usuário com carteira; falta de
  Flyway; docs `README`/`ONBOARDING` desatualizados; aviso de 2
  `UserDetailsService`.
- **Exceptions melhoradas** (segunda etapa): criados `RestAuthenticationEntryPoint`
  (401) e `RestAccessDeniedHandler` (403) para o filter chain devolver
  `ErrorResponse`, ligados em `DevSecurityConfig` e `ProdSecurityConfig`;
  `GlobalExceptionHandler` agora loga (`log.error` com stack trace no genérico e
  warn nos demais), retorna "Credenciais inválidas" para `BadCredentialsException`
  e não vaza mensagem em 5xx. Inicialmente os handlers injetavam
  `com.fasterxml.jackson.databind.ObjectMapper`, o que quebrou o contexto: no Boot
  4 o bean auto-configurado é o Jackson 3 (`tools.jackson.databind`), confirmado via
  `dependency:tree` (`tools.jackson.core:jackson-databind:3.1.7`); imports
  corrigidos. Novo `ErrorResponseContractTest` (4 testes). Suíte completa com **40
  testes** passando.
- **Decisões de deploy registradas** (a pedido do usuário): Docker mantém profile
  `test` até o fim do projeto; Swagger será removido depois; CORS já cobre Vite +
  front principal no `.env`; migrations não serão usadas. Contexto atualizado.
- **JWT local explicado** (sem alteração de código): detalhado o fluxo de emissão
  (`POST /auth/login` → `AuthenticationManager` → `TokenService`), claims
  (`iss`/`iat`/`exp`/`email`/`email_verified`/`name`/`role`, sem `sub`), HS256 com
  `app.jwt.secret` (mín. 32 bytes), TTL `PT1H`, roteamento do `JwtDecoder` por
  `iss` e limitações (sem refresh/revogação/rotação, logout só no cliente, token
  sobrevive à exclusão do usuário até expirar).
- **Riscos críticos do JWT local resolvidos** (escopo escolhido pelo usuário:
  "críticos rápidos"; storage de revogação/refresh definido como Redis para depois):
  `GoogleUserSyncFilter` distingue token local pelo `iss`, busca o usuário no banco
  em vez de provisionar e retorna 401 se ele não existe (fim da recriação de conta
  excluída); `UserDetailsServiceImpl` rejeita usuário sem senha antes do BCrypt;
  `TokenService` emite `aud` (`app.jwt.audience`, default `investview-api`) e o
  decoder local valida a audience. Config nova: `APP_JWT_AUDIENCE`. Tokens locais
  antigos sem `aud` são invalidados. `LocalLoginTest` ganhou 3 testes (sem senha,
  usuário excluído, audience errada): **43 testes** passando via `mvnw.cmd test`.
- **Swagger desabilitado em prod** (a pedido do usuário): em
  `application-prod.properties`, `springdoc.api-docs.enabled=false` e
  `springdoc.swagger-ui.enabled=false`; no `ProdSecurityConfig` foi removido o
  `permitAll` de `/swagger-ui.html`, `/swagger-ui/**` e `/v3/api-docs/**`. O usuário
  vai subir temporariamente com o profile `test` para integrar com o front; nesse
  caso o Swagger permanece disponível. Suíte segue com **43 testes** passando.
- **Access + refresh tokens implementados** (a pedido do usuário): `TokenResponse`
  ganhou `refreshToken`/`refreshExpiresIn` (o campo `token` continua sendo o access
  token, sem quebrar o front). `TokenService` agora orquestra `issue`, `refresh` e
  `logout`; `RefreshTokenService` gera tokens opacos de 32 bytes e persiste apenas
  o hash SHA-256; `RefreshTokenStore` tem impl Redis (default, `getAndDelete` para
  rotação atômica) e in-memory (test). Novos endpoints públicos `/auth/refresh` e
  `/auth/logout`; refresh de usuário excluído → 401. Novas configs:
  `APP_JWT_REFRESH_TTL` (default `P7D`) e `APP_REFRESH_TOKEN_STORE`
  (`redis` default, `memory` em test). 5 testes novos em `LocalLoginTest`
  (refresh+rotação, token inválido, validação, logout, usuário excluído):
  **48 testes** passando via `mvnw.cmd test`.
- **Redis validado de ponta a ponta (2026-11-14):** o Redis do `docker-compose` já
  estava no ar (`investview-redis`, porta 6379); criado
  `RedisRefreshTokenStoreIntegrationTest` (`@SpringBootTest` com
  `app.refresh-token.store=redis` + MockMvc, condicional via `@EnabledIf` quando o
  Redis está acessível em `localhost:6379`). O teste confirma que o login grava
  somente o hash no Redis, que `/auth/me` aceita o access token, que o refresh
  rotaciona (chave antiga removida, nova criada, reuso do antigo → 401) e que o
  logout remove a chave (novo refresh → 401). Sem Redis, o teste é pulado. Suíte
  completa: **49 testes** passando (1 novo).
- **Senha no Redis (2026-11-14):** gerada `REDIS_PASSWORD` (64 hex) e gravada no
  `.env` (ignorado pelo Git), sem expor o valor em logs/docs. O `docker-compose`
  passou a subir o Redis com `--requirepass ${REDIS_PASSWORD}` e
  `REDISCLI_AUTH` para o healthcheck; a API lê
  `spring.data.redis.password=${REDIS_PASSWORD:}`. Validado sem auth → `NOAUTH`,
  senha errada → `WRONGPASS`, correta → OK; a suíte segue com **49 testes**
  passando.
- **Transição para produção com Neon (Postgres) e Upstash (Redis) (2026-11-14):**
  - Executado plano de ação aprovado pelo usuário.
  - `.env` atualizado com `SPRING_PROFILES_ACTIVE=prod`, Neon JDBC com SSL/channelBinding/prepareThreshold=0, Upstash com `rediss://` e CORS para Vercel e Firebase.
  - `application.properties`: adicionados defaults seguros `REDIS_HOST=localhost` e `REDIS_PORT=6379`.
  - `application-prod.properties`: adicionada configuração `spring.data.redis.url=${REDIS_URL}`.
  - `Dockerfile`: atualizado para `ENV SPRING_PROFILES_ACTIVE=prod`.
  - Adicionado `@ActiveProfiles("test")` nos 8 arquivos de testes que faltavam (`InvestviewApiApplicationTests`, `AuthControllerTest`, `OwnerAuthorizationTest`, `PortfolioControllerTest`, `LocalLoginTest`, `ErrorResponseContractTest`, `GraphControllerTest`, `GoogleUserServiceConcurrencyTest`), totalizando 9/9 classes de testes isoladas.
  - Execução da suíte completa via `cmd.exe /c mvnw.cmd test`: **49 testes passando**.
  - Validação da aplicação local rodando em profile `prod`:
    - HikariPool conectou ao pooler do Neon com `channelBinding=require` sem necessidade de fallback.
    - JPA inicializou com `ddl-auto=update` no Neon.
    - Upstash Redis validado via chamada de refresh token em `/auth/refresh` com TLS (`rediss://`), confirmando o consumo sem erro de conexão/TLS.
    - CORS preflight testado e aprovado com HTTP 200 para `https://testeapi-weld.vercel.app` e `https://investview-d4861.web.app`.
  - Atualizados `README.md` e `docs/ONBOARDING.md`. Checklist do SnapDeploy gerada.

### 2026-11-12
- **`.env` local atualizado** (a pedido): adicionados `APP_JWT_SECRET` (gerado
  aleatoriamente, 32 bytes em hex), `APP_JWT_ISSUER=investview-api` e
  `APP_JWT_TTL=PT1H`. O `.env` continua ignorado pelo Git; valores não são
  documentados.
- **Login local com JWT próprio** (escolha do usuário; sessão descartada por exigir
  cookies e prod stateful). Implementado: `TokenResponse`, `TokenService`
  (HMAC-SHA256 com `NimbusJwtEncoder`, TTL `app.jwt.ttl`, issuer `app.jwt.issuer`),
  `JwtEncoder` e `JwtDecoder` roteador por `iss` no `SecurityConfig` (local vs
  Google), `/auth/login` retornando `{token, tokenType, expiresIn}` e propriedades
  `app.jwt.*` (default de dev/test; `APP_JWT_SECRET` obrigatório em prod).
  `LocalLoginTest` agora usa o token em `/auth/me` e `/users/{id}/favorites`.
  Compilado e 36 testes passando via `mvnw.cmd test`.
- **Revisão de erros/inconsistências** (sem alterar código). Achados principais:
  (1) `/auth/login` só valida credenciais: não cria sessão nem emite token, e o
  `CurrentUserProvider` só aceita JWT, então o login local não dá acesso às rotas
  protegidas; (2) `/auth/forgot-password` é público, redefine a senha só com o
  e-mail e revela existência da conta (404); (3) `Dockerfile` está com
  `SPRING_PROFILES_ACTIVE=test` (H2 em memória, H2 console exposto, formLogin/
  httpBasic e admin in-memory); (4) Swagger público em prod; (5) Redis no
  `pom.xml`/properties sem uso; (6) `/auth/me` provisiona o usuário de novo (o
  `GoogleUserSyncFilter` já provisionou) e o atributo `currentUser` nunca é lido;
  (7) `GlobalExceptionHandler` genérico não loga a exceção; (8) 401/403 do filter
  chain não seguem o contrato `ErrorResponse`; (9) e-mails sem normalização
  (trim/lowercase); (10) CORS vazio bloqueia origens; (11) corridas em
  `getOrCreatePortfolio`/`addItem`; (12) exclusão de usuário depende do cascade do
  banco para `Portfolio`; (13) sem paginação; (14) rota do grafo e README/
  ONBOARDING desatualizados.
- **Fix do `StackOverflowError` no `/auth/login`** (relatado pelo usuário):
  causa era o bean `AuthenticationManager` via
  `AuthenticationConfiguration.getAuthenticationManager()` com dois
  `UserDetailsService` (banco + admin em memória), gerando bean lazy
  autorreferente (`JdkDynamicAopProxy` recursando em `authenticate`).
  Correções: (1) `SecurityConfig` agora cria `ProviderManager` explícito com um
  `DaoAuthenticationProvider` por `UserDetailsService`; (2)
  `UserDetailsServiceImpl` mapeia a entidade para
  `org.springframework.security.core.userdetails.User` e foi marcado `@Primary`;
  (3) `/auth/login` e `/auth/forgot-password` liberados nas chains dev/prod; (4)
  `GlobalExceptionHandler` mapeia `AuthenticationException` para 401; (5) novo
  `LocalLoginTest` (3 testes). Compilado e suíte completa com **36 testes**
  passando via `mvnw.cmd test`. Aviso residual (inofensivo) do Spring Security
  sobre 2 `UserDetailsService` registrado como pendência.
- Releitura completa do `docs/AI_CONTEXT.md` e do projeto a pedido do usuário
  (pom, properties test/prod, segurança, entidades, DTOs, repositórios, services,
  controllers, pacote `graph` e todos os testes). Contexto atualizado para refletir
  o **login local** (`POST /auth/login`, `POST /auth/forgot-password`,
  `LoginRequest`, `PasswordResetRequest`, `UserDetailsServiceImpl`,
  `AuthenticationManager` e `UserService.resetPassword`), que não constava aqui.
  Achados registrados como pendência: (1) `UserDetailsServiceImpl` faz cast de
  `User` para `UserDetails` sem `User` implementar a interface (ClassCastException);
  (2) dois `UserDetailsService` no profile `!prod` (`UserDetailsServiceImpl` +
  `InMemoryUserDetailsManager`) tornam o `AuthenticationManager` ambíguo;
  (3) `/auth/forgot-password` é público e troca a senha só pelo e-mail;
  (4) `/auth/login` não emite token. Nenhuma alteração de código feita;
  suíte segue em 33 testes (login local sem testes). `git status` limpo em `main`.
- Releitura do projeto e do contexto de IA (pom, properties test/prod, Docker,
  segurança dev/prod, entidades, DTOs, repositórios, services, controllers,
  pacote `graph` e testes). Confirmado: 21 `@Test`; arquitetura em camadas e
  funcionalidades (Google OAuth2/JIT, RBAC, IDOR, favoritos, grafo) batem com
  este contexto. Divergências conhecidas seguem: `README.md`/`ONBOARDING.md`
  desatualizados (sem entidades/endpoints, citam OAuth2 Client e credenciais
  padrão embutidas); `spring.profiles.active` e `APP_CORS_ALLOWED_ORIGINS` sem
  default; `requireAdmin()` sem uso; Swagger público em `prod`; H2 exposto no
  profile `test`. `.env` não lido em conteúdo.
- Criado (a pedido) `docs/FRONT_TEST_PROMPT.md`: prompt completo para uma IA
  construir uma SPA de testes (React + Vite + TS) cobrindo login Google,
  `/auth/me`, favoritos, grafo (vizinhos, caminho e componentes), CRUD admin de
  usuários e uma página de diagnóstico de todas as rotas. Inclui contratos,
  regras de negócio, configuração de CORS/Google, formato de erro e checklist
  de aceite. Nenhuma alteração no backend.
- Implementada a entidade de carteira (a pedido): `Portfolio` 1:1 `User` +
  `PortfolioItem` (type/symbol/name/quantity `BigDecimal`). Endpoints
  `/users/{userId}/portfolio` (GET/PUT) e `/items` (GET/POST/PUT/DELETE);
  `POST` soma a quantidade de uma cota existente e `PUT` define a absoluta.
  Segurança `USER`/`ADMIN` + `requireOwnerOrAdmin`; `@OnDelete(CASCADE)` nos FKs.
  Criado `PortfolioControllerTest` (12 testes). Suíte total: 33 testes passando
  via `cmd.exe /c mvnw.cmd test`.
- Criado `docs/FRONT_TEST_CARTEIRA_PROMPT.md` com um prompt curto para adicionar
  a tela de carteira ao front de testes (contrato, UI e checklist).
- Removido o `AssetType` (a pedido): a brapi não separa FII/STOCK/ETF/CRYPTO.
  `Favorite` e `PortfolioItem` passaram a usar só `symbol` (unique
  `(user_id, symbol)` e `(portfolio_id, symbol)`); DTOs, repositórios, services e
  testes ajustados. Grafo agora usa o próprio `symbol` como id do nó, com rotas
  `/graph/assets/{symbol}/neighbors` e `/graph/path?from=SYMBOL&to=SYMBOL`.
  Prompts do front e contexto atualizados. Suíte: 33 testes passando.

### 2026-11-11
- Leitura completa do projeto (pom, properties, Docker, docs, todo o código-fonte
  e os 5 arquivos de teste) para carregar o contexto. Confirmado: 21 testes
  (`contextLoads` + 2 Auth + 7 Owner + 10 Graph + 1 concorrência). O `.env` não
  foi lido em conteúdo (apenas os nomes das variáveis), por conter segredos.
- Divergências observadas (docs desatualizados, sem alteração de código):
  `README.md` e `docs/ONBOARDING.md` ainda dizem que não há entidades/endpoints
  de negócio, citam "OAuth2 Client", credenciais padrão embutidas e testes que
  exigem PostgreSQL — o código atual usa OAuth2 Resource Server, H2 no profile
  `test` e já possui `User`/`Favorite`/grafo. `ONBOARDING.md` também lista
  defaults de env que não existem mais. Pendências já conhecidas seguem:
  `spring.profiles.active` e `APP_CORS_ALLOWED_ORIGINS` sem default,
  `requireAdmin()` sem uso, Swagger público em `prod` e H2 console exposto no
  profile `test`.

### 2026-11-10
- Orientado deploy no hosting: usuário havia subido com `SPRING_PROFILES_ACTIVE=test`
  (riscos: H2 volátil perdendo dados em restart, H2 console público, login dev
  form+Basic exigindo `APP_SECURITY_*`, CORS default localhost). Recomendado
  `prod` (ou apagar a variável para usar o default da imagem), `DB_*` no Postgres
  externo, `REDIS_*`, `APP_CORS_ALLOWED_ORIGINS` com a URL real do front e remoção
  das `APP_SECURITY_*` do painel. Esclarecido depois que o deploy em `test` é
  intencional (smoke test do hosting): aceito como uso legítimo, com ressalvas
  (dados voláteis por restart, H2 console público, CORS default cobre
  localhost:5173/3000 para testar do front local).
- Erro "Failed to fetch" no front (GET /auth/me) diagnosticado: backend local
  fora do ar (nada na 8080) e o front apontava para `localhost:8080` em vez da
  URL do hosting. Resolvido pelo usuário ao corrigir a URL base do front para
  o provedor. Lição para o front de testes: URL da API deve ser configurável
  (local vs deploy).
- Análise do projeto x contexto (a pedido): código e contexto batem em quase tudo
  (camadas, auth Google/JIT, RBAC, IDOR, favoritos, grafo, 21 testes). Divergências
  encontradas:
  - **Docs referenciados não existem no repositório:** a estrutura deste arquivo
    lista `docs/REQUISITOS.md`, `USER_STORIES.md`, `BDD.md`, `PLANILHA_DE_TESTES.md`,
    `GRAPH_PROMPT.md`, `GRAPH_VIEW_PROMPT.md` e `GRAFO_EXPLICACAO.txt`, mas `docs/`
    contém apenas `AI_CONTEXT.md` e `ONBOARDING.md` (nunca foram commitados ou se
    perderam). Precisa recriar ou remover as referências.
  - **CORS:** este arquivo ainda diz default `localhost:3000/5173`, porém
    `app.cors.allowed-origins=${APP_CORS_ALLOWED_ORIGINS:}` está sem default
    (lista vazia se a env faltar).
  - **Profile default:** este arquivo diz `test` por padrão, mas
    `spring.profiles.active=${SPRING_PROFILES_ACTIVE}` está sem default (falha no
    startup sem a env; a imagem Docker define `prod`).
  - **`.env.example`:** uma decisão diz que ele é versionado, mas outra registra
    sua remoção do Git (hoje ele não existe). Texto precisa ser unificado.
  - `requireAdmin()` em `CurrentUserProvider` está sem uso; Swagger é público
    também no profile `prod` (avaliar se é intencional).
  - WSL segue sem Java/Maven/Docker, então não foi possível rodar `./mvnw test`
    nesta análise (só leitura de código/contagem: 21 `@Test`).
- Diagnóstico "Failed to fetch" no front (`GET /auth/me`) no deploy:
  `https://investview-api-9abc6.containers.snapdeploy.app`. Backend está no ar
  (`/auth/me` sem token → 401; `/v3/api-docs` → 200), porém QUALQUER `Origin`
  (localhost:5173, localhost:3000, example.com) recebe **403 "Invalid CORS request"**
  sem `Access-Control-Allow-Origin`. Causa: `APP_CORS_ALLOWED_ORIGINS` vazio/ausente
  no painel do provedor (o default no código é vazio). Correção: definir
  `APP_CORS_ALLOWED_ORIGINS` com a(s) origem(ns) do front (ex.:
  `http://localhost:5173`) e reiniciar/redeploy; depois validar com
  `curl -H "Origin: ..."`.
- H2 console no deploy: `GET /h2-console/` abre (200), mas o login (`POST
  /h2-console/login.do`) retorna **403 "Invalid CORS request"**. Causa: o browser
  envia `Origin: https://investview-api-9abc6.containers.snapdeploy.app` no POST e
  essa origem não está em `APP_CORS_ALLOWED_ORIGINS` (não tem a ver com o
  `jsessionid`/URL mudar). Validado: POST sem `Origin` → 200; POST com `Origin` do
  deploy → 403. **Decisão do usuário:** isentar o H2 do CORS em vez de adicionar a
  URL da API à lista. Implementado em `SecurityConfig`: registro dedicado de
  `/h2-console/**` no `CorsConfigurationSource` com origens/métodos/headers
  permissivos (`allowedOriginPatterns=*`, `allowCredentials=false`), mantendo o
  `/**` restrito a `APP_CORS_ALLOWED_ORIGINS`. Requer redeploy para valer; WSL sem
  Java, então não compilado/testado aqui.
- Informada a URL do provedor de deploy: `https://investview-api-9abc6.containers.snapdeploy.app`.
  Ao tentar acessar `/h2-console/`, o H2 respondeu "Sorry, remote connections
  ('webAllowOthers') are disabled on this server." (HTTP 200). Corrigido adicionando
  `spring.h2.console.settings.web-allow-others=true` em `application-test.properties`
  (só profile test, deploy de smoke test). Requer rebuild/redeploy da imagem para valer.
- Criado (a pedido) `docs/REQUISITOS.md` consolidando os principais requisitos
  do projeto: 17 funcionais (auth Google/JIT, `/auth/me`, CRUD admin de
  `/users`, favoritos com 409/404, grafo completo), 16 não funcionais
  (segurança stateless/RBAC/IDOR, segredos em `.env`, sem N+1, camadas,
  profiles test/prod, Docker, testes) e 12 de domínio (enum `AssetType`,
  identidade `(type, symbol)`, normalização de symbol, peso = usuários
  distintos, BFS não ponderado, anonimato no grafo, papéis USER/ADMIN).
  Requisitos derivados do código/décisões existentes; seção de pendências
  relacionadas (cache Redis, Flyway, testes) incluída ao final.
- Criado (a pedido) `docs/USER_STORIES.md` com os principais requisitos
  funcionais reescritos como 13 estórias de usuário (US01-13) em 5 épicos
  (autenticação/identidade, usuários-admin, favoritos, grafo, experiência do
  desenvolvedor), formato "Como/Quero/Para" com critérios de aceite
  verificáveis e tabela de rastreabilidade US → RF → endpoint.
- Criado (a pedido) `docs/PLANILHA_DE_TESTES.md`: planilha de teste em
  markdown estruturada para conversão posterior em Excel/Sheets (tabelas por
  aba: Auth, Users, Favorites, Security/IDOR, Graph, Docs, Resumo). 48 casos
  (TC-001..TC-048) com colunas ID, caso, rastreabilidade (US/RF), pré-condições,
  passos/dados, resultado esperado, prioridade, status ("Não executado") e obs.
  Baseada nos cenários BDD; inclui massa de teste sugerida para o grafo,
  legenda de status/prioridade e resumo executivo com contadores.
- Criados (a pedido) `Dockerfile` e `.dockerignore` para hospedar **somente a
  API** (o banco ficará hospedado em outro lugar): build multi-stage com
  `maven:3.9-eclipse-temurin-25` (build) e runtime `eclipse-temurin:25-jre-alpine`
  (usuário não-root `spring`, `EXPOSE 8080`, `JAVA_OPTS` opcional em runtime).
  A imagem define `SPRING_PROFILES_ACTIVE=prod` como padrão (overridável com
  `-e`); `JAVA_OPTS` não é declarado como `ENV` para o serviço de hospedagem
  não exigi-lo — se informado no painel/`docker run -e`, o ENTRYPOINT o aplica
  (ex.: `-XX:MaxRAMPercentage=75.0`). Conexões
  com Postgres/Redis externos entram por env (`DB_URL`, `DB_USERNAME`,
  `DB_PASSWORD`, `REDIS_HOST`, `REDIS_PORT`, `APP_OAUTH_GOOGLE_CLIENT_ID`,
  `APP_CORS_ALLOWED_ORIGINS`, `APP_SECURITY_ADMIN_EMAILS`). O `.dockerignore`
  garante que `.env`, `target`, `.git`, `docs` etc. não entrem na imagem.
  Build/run a validar no Windows (Docker Desktop): `docker build -t investview-api .`
  e `docker run -p 8080:8080 --env-file .env.docker investview-api` (com as env
  apontando para o banco externo). Não executável no WSL (sem Docker CLI).
- Configuração OAuth do Google movida para o ambiente (a pedido do usuário):
  `application.properties` agora apenas referencia `APP_OAUTH_GOOGLE_ISSUER`,
  `APP_OAUTH_GOOGLE_JWK_SET_URI` e `APP_OAUTH_GOOGLE_CLIENT_ID` — sem defaults
  embutidos e sem os antigos nomes `GOOGLE_*` (nomes derivados das props
  `app.oauth.google.*`, exigidos pelo serviço de hospedagem). O `.env` local foi
  atualizado para os novos nomes (valor do client ID preservado; issuer
  `https://accounts.google.com`; JWK Set
  `https://www.googleapis.com/oauth2/v3/certs`; corrigida colagem acidental de
  linha por falta de newline no final do arquivo). Env vars do hosting têm
  precedência sobre o `application.properties`; sem `.env`/env vars a
  aplicação falha no startup (fail fast), alinhado à convenção de "sem
  defaults embutidos". No hosting também são obrigatórias `DB_*`,
  `REDIS_HOST/PORT` e `APP_CORS_ALLOWED_ORIGINS` (URL do front real).
  Validado com `cmd.exe /c mvnw.cmd test`: 21 testes passando.
- Criado (a pedido) `docs/BDD.md` com as user stories transformadas em
  comportamento BDD (Gherkin em português: Funcionalidade/Cenário/
  Dado/Quando/Então): 6 funcionalidades (auth Google + JIT, CRUD admin,
  favoritos, proteção IDOR, grafo com Contexto de dados de exemplo, dev
  experience), ~35 cenários cobrindo caminhos felizes e erros (401/403/404/
  409/400), rastreabilidade BDD → US → RF. Documentação apenas; nenhum teste
  automatizado de Gherkin implementado.

### 2026-11-09
- Implementado o grafo global de ativos por coocorrência de favoritos (Ideia 1 do
  `docs/GRAPH_PROMPT.md`): pacote `graph` com `Graph` (interface), `AdjacencyListGraph`
  (Maps + BFS + DFS), `GraphService` (montagem via projeção `FavoriteView`, sem N+1) e
  `GraphController` (`GET /graph`, `GET /graph/assets/{type}/{symbol}/neighbors`,
  `GET /graph/path`, `GET /graph/components`, todos autenticados, Swagger documentado).
  DTOs `GraphNode`, `GraphEdge`, `GraphResponse`, `NeighborResponse`, `PathResponse`.
  Sem mudança de schema e sem dependências novas; backend segue sem chamar APIs
  externas (cotações continuam só na brapi, no front). Erros: formato `TYPE:SYMBOL`
  inválido → 400; ativo inexistente no grafo → 404; sem caminho → 200 com `found=false`.
  Criado `GraphControllerTest` (10 testes: grafo vazio, nós/arestas/pesos somados por
  usuários distintos, ativo isolado, vizinhos por peso desc, BFS, desconexão, 404, 400,
  componentes, 401). Suíte completa: 20 testes passando via `cmd.exe /c mvnw.cmd test`.
- Reposicionados `GraphService` → `service/` e `GraphController` → `controller/`
  para padronizar com a arquitetura em camadas do resto do projeto (o
  `docs/GRAPH_PROMPT.md` sugeria tudo em `graph/`). O pacote `graph/` ficou apenas
  com a estrutura de dados e algoritmos (`Graph`, `AdjacencyListGraph`), que não tem
  camada equivalente (não são entity/dto/service/controller). Imports ajustados;
  20 testes continuam passando.
- Criado (a pedido) o prompt `docs/GRAPH_VIEW_PROMPT.md` para outra IA gerar um
  front visual de testes do grafo: SPA única React+Vite+TS com login Google
  (Bearer) ou Basic (dev), painel para popular usuários/favoritos, grafo
  renderizado (cores por `AssetType`, espessura/label por peso), vizinhos ao
  clicar no nó, menor caminho com highlight, componentes, tratamento de
  401/400/404/409 e checklist de aceite. Cotações brapi opcionais. Nenhuma
  alteração no backend.
- Criado `docs/GRAFO_EXPLICACAO.txt` (a pedido) com a explicação em texto puro
  do funcionamento do grafo: vértice, aresta, peso (usuários distintos com o
  par), vizinho, grau, menor caminho (BFS) e componente conexo.
- **Fix de condição de corrida no provisionamento JIT (Google):** o front
  disparava requests simultâneos (ex.: `/auth/me` + `/graph` no login) e duas
  threads passavam pelo `findByEmail` antes de qualquer commit; ambas tentavam
  INSERT e uma violava o unique de `email` em `tb_users`
  (`DataIntegrityViolationException` 500, estourando no `GoogleUserSyncFilter`,
  fora do alcance do `GlobalExceptionHandler`). Correção em
  `GoogleUserService.provision`: sem `@Transactional` no método público; a
  lógica roda via `TransactionTemplate` e, em caso de
  `DataIntegrityViolationException`, repete a busca/insert em transação NOVA
  (quem perde a corrida acha a linha de quem ganhou). Teste novo
  `GoogleUserServiceConcurrencyTest` (8 threads simultâneas no mesmo email,
  sem duplicar/falhar). Suíte: 21 testes passando.
- Corrigidas divergências entre o código e este contexto (análise do projeto):
  - `UserController` documentado no Swagger (`@Tag`, `@Operation`, `@ApiResponse`
    em todos os endpoints). A pendência de documentação de `AuthController` já
    estava concluída antes.
  - `FavoriteController` passou a usar `requireOwnerOrAdmin` (antes `requireOwner`),
    alinhando com as security chains que permitem `USER` e `ADMIN` em
    `/users/*/favorites/**`. Assim o `ADMIN` deixa de receber 403 ao acessar
    favoritos de outro usuário.
  - Contexto corrigido: `GET /users` e `UserService.findAll` **não** foram removidos
    (a entrada de 2026-11-08 estava desatualizada); a listagem existe e é restrita a
    `ADMIN`. `UserController` é protegido por RBAC (`@PreAuthorize`), e não por
    `requireOwner` como constava. Referência ao inexistente `docs/FRONT_TEST_PROMPT.md`
    removida da estrutura. Decisão "Sem roles" marcada como superada.
  - Adicionado teste `shouldAllowAdminToAccessAnotherUserFavorites` em
    `OwnerAuthorizationTest`, cobrindo o acesso de `ADMIN` aos favoritos de outro
    usuário. Suíte com 10 testes passando.
  - Validação via Windows (`cmd.exe /c mvnw.cmd test`): `compile` OK e 10 testes
    passando (1 contexto + 2 Auth + 7 autorização).
- Discutida a implementação de uma estrutura de grafos no projeto. Escolhida a
  **Ideia 1 — grafo global de ativos por coocorrência de favoritos**: nós = ativos
  (`TYPE:SYMBOL`), arestas entre ativos favoritados pelo mesmo usuário e peso = nº de
  usuários distintos que favoritaram o par. Sem mudança de schema e sem dependências
  novas. Gerado um prompt detalhado de implementação (contratos dos endpoints `/graph`,
  BFS para caminho mínimo, componentes conexos e testes), salvo em `docs/GRAPH_PROMPT.md`.

### 2026-11-08
- Removido o arquivo `.env.example` do repositório Git e enviado push para o GitHub a
  pedido do usuário, mantendo a documentação das variáveis apenas no contexto de IA.
- Implementado controle de papéis (RBAC: `ROLE_ADMIN` vs `ROLE_USER`) para resolver o
  problema em que qualquer usuário autenticado com Google tinha acesso às rotas de `/users`
  e podia deletar usuários. Criado enum `Role` (`USER`, `ADMIN`), adicionado campo `role`
  na entidade `User` e em `UserResponse`. O `GoogleUserService` atribui `Role.ADMIN` caso
  o e-mail conste em `APP_SECURITY_ADMIN_EMAILS` (ou `Role.USER` como padrão). O
  `GoogleUserSyncFilter` popula `ROLE_<ROLE>` nas authorities do `SecurityContext`.
  `UserController` foi anotado com `@PreAuthorize("hasRole('ADMIN')")`, e as chains de
  segurança foram configuradas para exigir `hasRole('ADMIN')` em `/users/**` e permitir
  `hasAnyRole('USER', 'ADMIN')` em `/users/*/favorites/**`. O `OwnerAuthorizationTest`
  foi atualizado validando que usuários comuns recebem 403 Forbidden ao tentar deletar ou
  acessar `/users/**`, enquanto administradores conseguem gerenciar e deletar usuários.
  Todos os 9 testes passando com sucesso.
- Implementada autorização por dono (correção de IDOR): criado `CurrentUserProvider`
  que resolve o `User` do JWT (email + `email_verified=true`) e `requireOwner(userId)`
  para comparar com o `id` da rota. Aplicado em `UserController` (GET/PUT/DELETE
  `/users/{id}`) e `FavoriteController` (adicionar/listar/remover). Adicionado handler
  de `AccessDeniedException`→403 no `GlobalExceptionHandler`. Removido `GET /users`
  (listagem de todos) e `UserService.findAll`, por expor dados de todos e não haver
  admin. Criado `OwnerAuthorizationTest` (MockMvc + `jwt()`) com 6 testes: acesso ao
  próprio perfil/favoritos OK, acesso a outro usuário/favoritos 403, PUT/DELETE de
  outro 403 e token sem email verificado 403. `mvnw.cmd test` no Windows: 9 testes
  passando (1 contexto + 2 Auth + 6 autorização). `docs/FRONT_TEST_PROMPT.md`
  atualizado (sem `GET /users`, com 403).
- Implementada autenticação com Google via OAuth2 Resource Server (JWT), conforme
  decisões do usuário: front envia `Bearer <id_token>`; usuários persistidos em
  `tb_users` (provisionamento JIT por email + `google_sub`); login de dev
  `admin`/`admin` mantido apenas fora de `prod`. Adicionados: `GoogleUserService`,
  `GoogleUserSyncFilter`, `AuthController` (`GET /auth/me`), `DevSecurityConfig`,
  `ProdSecurityConfig`, `JwtDecoder` com issuer+audience, CORS configurável e
  `.env.example` (`GOOGLE_CLIENT_ID`, `APP_CORS_ALLOWED_ORIGINS`). Removido o
  starter `oauth2-client`. `User.password` agora é nullable. Compilado e testado
  (`mvnw.cmd compile`/`test`) com sucesso. Adicionado `GOOGLE_CLIENT_ID` ao `.env`
  (client_id do projeto `api-investview`); o `client_secret` **não** foi armazenado
  e deve ser rotacionado (foi exposto no chat). Criado `AuthControllerTest` (MockMvc
  + `jwt()`): 2 testes passando (provisionamento e rejeição de email não verificado).
- `GlobalExceptionHandler` refatorado para estender `ResponseEntityExceptionHandler`:
  exceções padrão do Spring MVC passam a retornar 400/405/406/415 corretamente (antes
  caíam no 500 genérico do `@ExceptionHandler(Exception.class)`). Overrides de
  `handleExceptionInternal` (corpo `ErrorResponse`), `handleMethodArgumentNotValid`
  (erros por campo), `handleHttpMessageNotReadable` e `handleNoResourceFoundException`
  (mensagens em PT). Adicionado `ConstraintViolationException`→400. Compilado e
  testado via `mvnw.cmd` no Windows (WSL sem Java): `compile` e `test` OK.
- Discutido o papel do Redis: hoje só provisionado (dependência + `REDIS_*`), sem
  uso. Papel previsto: cache de leitura (favoritos/usuário) via Spring Cache +
  Redis, cache de cotações com TTL curto (só se o backend passar a chamar a
  brapi) e sessão/segurança quando a auth migrar para OAuth2/banco. Confirmado
  que Redis é server-side: se o front chama a brapi direto, o cache é no browser,
  não no Redis.
- Discutido atributo de "logado/ativo" no `User`: "logado" é estado de sessão
  (não deve ir para a entidade; se quiser "online", usar Redis com TTL). "Ativo"
  (`enabled`) só faz sentido junto com a migração da auth para o banco, pois hoje
  a auth é `InMemoryUserDetailsManager`. Decisão adiada.
- Implementado tratamento global de exceções: criados `ErrorResponse` (record) e
  `GlobalExceptionHandler` (`@RestControllerAdvice`). `UserService.create`/`update`
  agora lançam `ConflictException` (409) em email duplicado. Handlers para 400
  (Bean Validation, JSON inválido, `IllegalArgumentException`), 404, 409
  (inclui `DataIntegrityViolationException`) e 500 genérico.
- Não foi possível compilar/testar no WSL (sem Java/Maven); validar no IntelliJ
  com `./mvnw test`.
- Criado (a pedido) um prompt para gerar um front-end **mínimo** de testes
  (React + Vite + TypeScript, tela única) cobrindo login Google via ID token
  (Bearer), `/auth/me`, CRUD básico de `/users` e favoritos, com contrato da API,
  configuração de CORS/Google Cloud e checklist de aceite. Salvo em
  `docs/FRONT_TEST_PROMPT.md`. Nenhuma alteração no backend.
- **Login Google validado ponta a ponta:** front (OAuth Client ID tipo Web +
  `http://localhost:5173` como origem autorizada) obteve o ID token e a API o
  aceitou (issuer/audience), provisionando o usuário. Auth via Google confirmada
  como funcionando.

### 2026-11-07
- Definida arquitetura em camadas por responsabilidade.
- Criados os pacotes vazios `entity`, `repository`, `service`, `controller`,
  `dto` e `exception` (sem código ainda). Pasta `mapper` descartada.
- Acordado que a primeira entidade de domínio será `User`.
- Acordado que os DTOs serão `record`s (conversão via construtores/factories).
- Criada a entidade `User` (tabela `tb_users`). Sem compilação no WSL
  (sem Java/Maven); validação deve ser feita no IntelliJ/Windows.
- Removido o enum `Role` e o campo `role`: sistema terá apenas usuário comum,
  sem admin.
- Removidos `enabled`, `createdAt` e `updatedAt` da entidade `User` (não
  necessários por enquanto). `User` ficou com `id`, `name`, `email`, `password`.
- Criada a entidade `Favorite` (tabela `tb_favorites`, `id` + `user`) e o
  relacionamento bidirecional `User` 1:N `Favorite`.
- Padronizadas as PKs como `Long` com `GenerationType.IDENTITY` (decisão do
  usuário, válida a partir de agora).
- Criados `UserRepository`, `UserService` (CRUD + hash BCrypt da senha) e
  `ResourceNotFoundException`.
- Criados os DTOs `record` `UserCreateRequest`, `UserUpdateRequest` e
  `UserResponse` (com Bean Validation) e adaptado o `UserService` para usá-los.
- Criado o `UserController` com CRUD REST em `/users`; `ResourceNotFoundException`
  passou a retornar 404 via `@ResponseStatus`.
- Adicionada dependência do H2 e trocado o `application.properties` para rodar em
  H2 em memória (console em `/h2-console`); Postgres/Docker ficam para depois.
  O Redis já estava como dependência e segue configurado, mas sem uso ainda.
- Separados os ambientes por profile: `test` (padrão, H2 em memória) e `prod`
  (Postgres principal). Comum em `application.properties`; sem editar arquivos
  para alternar.
- Criado `.env` com as credenciais de dev e `.env.example` como modelo;
  `.env` adicionado ao `.gitignore`.
- Removidos os defaults sensíveis de `docker-compose.yml`, `application.properties`,
  `application-prod.properties` e `SecurityConfig`; segredos agora só no `.env`.
- Fix do H2 Console: adicionado `spring-boot-h2console` (módulo separado no Boot
  4). Acessar com barra final: `/h2-console/`.
- Definido o modelo de favoritos: `Asset` (ação/cripto/fundo) + `Favorite` como
  vínculo User N:1 Asset, único por usuário. Implementados entity, repositórios,
  DTOs (`record`), `FavoriteService` e `FavoriteController`
  (`/users/{userId}/favorites`).
- Simplificado: sem brapi/CoinGecko no backend. `Asset` e `AssetRepository` removidos.
- Modelo de favoritos simplificado: `Favorite` armazena diretamente `symbol`, `type` (`STOCK, FII, ETF, CRYPTO`) e `name` (opcional), com constraint unique `(user_id, type, symbol)`.
- `FavoriteRequest` e `FavoriteResponse` ajustados (com validação Bean Validation).
- `FavoriteService` atualizado para normalizar `symbol` (`trim().toUpperCase()`) e lançar 409 em duplicidade.
- `FavoriteController` documentado com Swagger / OpenAPI annotations.

### 2026-11-05
- Criado o contexto de IA do projeto (`AGENTS.md` + `docs/AI_CONTEXT.md`) com
  regras para atualização automática das informações das conversas.
- Adicionado `docker-compose.yml` com PostgreSQL 17 e Redis 7 (volumes,
  healthchecks e credenciais via env).
- Configurado `application.properties` para conectar ao PostgreSQL e Redis
  locais, com variáveis de ambiente e valores padrão.
- Infra Docker validada pelo usuário (`docker compose up -d` funcionou).
- App iniciado com sucesso no IntelliJ (Java 25, porta 8080, Postgres 17
  conectado).
- Criada `SecurityConfig` com usuário de dev `admin`/`admin` e Swagger público.
- Login e acesso ao Swagger validados pelo usuário.
- Repositório Git inicializado, remote `origin` adicionado e branch renomeada
  para `main`; push concluído após autenticar no PowerShell.
- Criado `README.md` com stack, infra Docker, execução, Swagger e testes.
- Criado `docs/ONBOARDING.md` (resumo para novo colaborador, com stack,
  execução, credenciais de dev e próximos passos).
- Consolidada esta memória antes da pausa do projeto.

## Próximos passos

1. ~~Criar credenciais no Google Cloud Console e validar o login no front.~~
   **Concluído em 2026-11-08:** login Google validado ponta a ponta.
2. ~~Implementar autorização por dono e RBAC (`ROLE_ADMIN` vs `ROLE_USER`).~~
   **Concluído em 2026-11-08:** `CurrentUserProvider` protege favoritos contra IDOR e
   `/users/**` é restrito a administradores (usuários normais recebem 403 Forbidden).
3. ~~Escrever testes de integração com JWT mockado.~~
   **Concluído em 2026-11-08:** 9 testes automatizados cobrindo provisionamento, token
   inválido, controle de dono e isolamento administrativo. **Atualizado em 2026-11-09:**
   10 testes (adicionado `shouldAllowAdminToAccessAnotherUserFavorites`).
4. ~~Commitar as alterações acumuladas.~~
   **Concluído em 2026-11-08:** commit `c99c050`.
5. ~~Documentar `UserController` e `AuthController` no Swagger.~~
   **Concluído em 2026-11-09:** todos os controllers (`AuthController`, `UserController`,
   `FavoriteController`) documentados com `@Tag`, `@Operation` e `@ApiResponse`.
6. ~~Avaliar Flyway/Liquibase e remover `ddl-auto=update` antes de produção.~~
   **Decidido em 2026-11-14:** não usar migrations; manter `ddl-auto=update`.
7. Implementar cache Redis de favoritos/usuário (quando fizer sentido); incluir o grafo
   (`/graph/**`) como candidato ao cache, já que hoje é recalculado a cada request.
8. ~~Implementar o grafo global de ativos por coocorrência de favoritos (Ideia 1),
    conforme `docs/GRAPH_PROMPT.md` (endpoints `/graph`, BFS, componentes e testes).~~
    **Concluído em 2026-11-09:** endpoints `/graph`, `/graph/assets/{symbol}/neighbors`,
    `/graph/path` e `/graph/components` implementados e testados (20 testes passando).
9. Consumir a carteira no front de testes: seção adicionada ao
   `docs/FRONT_TEST_PROMPT.md` e prompt curto em
   `docs/FRONT_TEST_CARTEIRA_PROMPT.md` (2026-11-12).
10. Login local: **feito** o fix do `StackOverflowError`, o mapeamento
    `User` → `UserDetails`, o `AuthenticationManager` explícito, o `permitAll` de
    `/auth/login`, os testes de `/auth/login` e a **emissão de JWT próprio** (Bearer,
    HMAC-SHA256, roteamento por `iss`) — 36 testes passando em 2026-11-12.
    `/auth/forgot-password` foi **removido em 2026-11-14** (não será mais necessário).
    Resta: definir refresh token/rotação de `APP_JWT_SECRET` se necessário e, se
    desejado, remover o `InMemoryUserDetailsManager` de dev para eliminar o aviso de
    2 `UserDetailsService`.
11. Tratamento de exceções: **concluído em 2026-11-14** (logging no
    `GlobalExceptionHandler`, 401/403 do filter chain no contrato `ErrorResponse`,
    Jackson 3 nos handlers e `ErrorResponseContractTest`) — 40 testes passando.
12. Riscos críticos do JWT local: **concluídos em 2026-11-14** (sem recriação de
    usuário excluído, login sem senha bloqueado, `aud` validado) — 43 testes
    passando.
13. Access + refresh tokens: **concluídos em 2026-11-14** (rotação, logout,
    revogação e storage Redis/in-memory); validação com Redis real via
    `RedisRefreshTokenStoreIntegrationTest` — **49 testes** passando. Próximos:
    rotação de
    `APP_JWT_SECRET` (múltiplos segredos/`kid`), rate limiting em `/auth/login` e
    `/auth/refresh`, e as pendências funcionais (normalização de e-mail,
    concorrência na carteira, aviso de 2 `UserDetailsService`).
14. Migração para Neon (Postgres) e Upstash (Redis): **concluída em 2026-11-14** (defaults
    locais seguros, `spring.data.redis.url`, Dockerfile com `prod`, testes isolados com
    `@ActiveProfiles("test")`, HikariPool no pooler com SSL e TLS Upstash validados). Próximo:
    revisar diff, commit/push, configurar SnapDeploy e login do primeiro admin pelo Google.
