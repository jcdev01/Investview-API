# Investview-API

API REST para gestão de investimentos, construída com Java 25 e Spring Boot 4.1.2.

## Stack

- Java 25
- Spring Boot 4.1.2 (Maven)
- Spring Web MVC (REST)
- Spring Data JPA (PostgreSQL / H2 em testes)
- Spring Data Redis (Upstash em produção / Redis 7 local)
- Spring Security + OAuth2 Resource Server (Google JWT + JWT local HMAC-SHA256)
- Bean Validation
- SpringDoc OpenAPI (Swagger UI disponível em dev/test)
- Lombok

## Perfis de Execução

- **`test` (padrão para testes e desenvolvimento rápido):** banco de dados H2 em memória (`jdbc:h2:mem:investview`), console H2 em `/h2-console`, Swagger habilitado e refresh token store em memória (`memory`).
- **`prod` (produção):** PostgreSQL externo (ex.: Neon via `DB_URL`), Redis externo com TLS (ex.: Upstash via `REDIS_URL`), Swagger desabilitado e refresh token store no Redis (`redis`).

## Infraestrutura Local

O projeto inclui um `docker-compose.yml` com PostgreSQL 17 e Redis 7 com autenticação para desenvolvimento local:

```bash
docker compose up -d
```

Serviços expostos:

| Serviço    | Porta | Credenciais / Autenticação |
| ---------- | ----- | -------------------------- |
| PostgreSQL | 5432  | db `investview`, user/senha `investview` |
| Redis      | 6379  | protegido por senha (`REDIS_PASSWORD` no `.env`) |

Para encerrar: `docker compose down` (use `-v` para remover os volumes).

## Como Rodar

```bash
./mvnw spring-boot:run
```

A aplicação sobe em `http://localhost:8080`.

As configurações sensíveis ficam no arquivo `.env` (ignorado pelo Git), lido automaticamente via `spring.config.import=optional:file:.env[.properties]`.

## Documentação da API

- Swagger UI: http://localhost:8080/swagger-ui.html (apenas no profile `test`/dev)
- OpenAPI JSON: http://localhost:8080/v3/api-docs

No perfil `prod`, o Swagger e o console H2 ficam desabilitados por segurança.

## Testes

```bash
./mvnw test
```

No Windows/WSL:
```cmd
cmd.exe /c mvnw.cmd test
```

Todos os testes utilizam `@ActiveProfiles("test")` com H2 em memória, garantindo isolamento total em relação ao ambiente de produção (Neon/Upstash).

## Build e Docker

Build do jar:
```bash
./mvnw package
```

A imagem Docker oficial (`Dockerfile`) utiliza build multi-stage e runtime com `SPRING_PROFILES_ACTIVE=prod`.
