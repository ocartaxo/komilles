# KoMilles

O objetivo final é fornecer informações sobre destinos de viagem, tais como foto do local e comentários de pessoas que o visitaram.
![Banner](https://github.com/ocartaxo/komilles/assets/23222759/acf95dd4-ee4a-45bd-81f2-ee1bebaa2cca#vitrinedev)



| :placard: Vitrine.Dev |     |
| -------------  | --- |
| :sparkles: Nome        | **KoMilles API**
| :label: Tecnologias | Kotlin 2.0, Java 21, Spring Boot 3.4, Spring Security (OAuth2/JWT), Spring Data JPA, PostgreSQL 16, Flyway, AWS SDK S3, MinIO, Resilience4j, OpenAI API, Springdoc OpenAPI, Micrometer/Prometheus, Testcontainers, WireMock, Docker

---

[![CI](https://github.com/ocartaxo/komilles/actions/workflows/ci.yml/badge.svg)](.github/workflows/ci.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)](build.gradle.kts)
[![Java](https://img.shields.io/badge/Java-21%20LTS-ED8B00?logo=openjdk&logoColor=white)](build.gradle.kts)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.4-6DB33F?logo=springboot&logoColor=white)](build.gradle.kts)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

## Visão Geral

**KoMilles** é uma API RESTful *production-grade* voltada ao catálogo de destinos turísticos, galerias de fotos e avaliações (*reviews*) de viajantes. Originalmente concebido a partir do domínio da **Jornada Milhas** (Alura Challenge Backend), o projeto foi arquitetado em **Kotlin 2.0 + Java 21 (Virtual Threads)** e **Spring Boot 3.4** com foco em resiliência operacional, desacoplamento de infraestrutura, segurança *stateless* e observabilidade nativa.

Principais capacidades da plataforma:

- **Gestão de Destinos (`/api/v1/destinations`):** CRUD completo com busca textual indexada (`LOWER(name)`), paginação controlada, *optimistic locking* (`@Version`) e enriquecimento automático de descrições via IA generativa quando omitidas no cadastro.
- **Galeria de Fotos Direct-to-Storage (`/api/v1/destinations/{destinationId}/photos`):** emissão de *Presigned PUT URLs* compatíveis com Amazon S3 / MinIO para upload direto pelo cliente, eliminando o tráfego de binários pela JVM.
- **Avaliações de Visitantes (`/api/v1/reviews`):** publicação, consulta paginada, atualização parcial e remoção de depoimentos e notas (`1` a `5`) vinculados aos destinos.

---

## Arquitetura e Decisões de Engenharia

O código-fonte segue uma estrutura modular orientada a domínio (*package-by-feature*) combinada ao padrão **Ports & Adapters** para isolar integrações externas (Object Storage e provedor de LLM) do núcleo de negócio:

```text
src/main/kotlin/br/com/ocartaxo/komilles/
├── destination/    # Agregado de destinos, DTOs, repositórios, serviço, controller e porta de IA
├── media/          # Galeria de fotos, fluxo de presigned upload e porta PhotoStoragePort
├── review/         # Domínio de avaliações de visitantes, paginação e endpoints
├── shared/domain/  # Entidade base auditável (AuditableEntity) e hierarquia DomainException
└── infra/          # Adaptadores técnicos (OpenAI, S3/MinIO, Security/JWT, Rate Limit, RFC 9457, OpenAPI)
```

```mermaid
flowchart LR
    Client["Cliente Web / Mobile"]
    subgraph API["KoMilles API (Spring Boot 3.4 + Java 21 Virtual Threads)"]
        Sec["SecurityFilterChain\nOAuth2 JWT + RateLimitingFilter"]
        Dom["Módulos de Domínio\ndestination | media | review"]
        S3Adapter["S3PhotoStorageAdapter\n(AWS SDK v2 Presigner)"]
        AiAdapter["OpenAiDescriptionGenerator\n(CircuitBreaker -> Retry)"]
    end
    PG[("PostgreSQL 16\n+ Flyway")]
    S3[("AWS S3 / MinIO\nBucket: komilles-photos")]
    OpenAI["OpenAI Chat Completions API"]

    Client -->|"HTTPS + Bearer JWT"| Sec --> Dom
    Dom --> PG
    Dom --> S3Adapter
    S3Adapter -.->|"Gera Presigned PUT URL"| S3
    Client ==>|"PUT binário direto"| S3
    Dom --> AiAdapter -->|"RestClient + Timeouts"| OpenAI
```

### Destaques Técnicos

- **Concorrência e Persistência Eficiente:** execução sobre **Virtual Threads** (`spring.threads.virtual.enabled=true`), `spring.jpa.open-in-view=false` para evitar retenção indevida de conexões JDBC, `default_batch_fetch_size=20` contra *N+1 queries*, migrações versionadas com **Flyway** (`ddl-auto: validate`) e controle de concorrência otimista (`409 Conflict` em colisão de versão).
- **Upload Direto via Presigned URLs:** validação prévia de MIME type (`image/jpeg`, `image/png`, `image/webp`), limite de tamanho (`S3_MAX_FILE_SIZE_BYTES`) e proteção contra *path traversal* na chave `destinations/{destinationId}/{uuid}.{ext}` antes do registro relacional e controle de unicidade da foto de capa (`isCover`).
- **Integração Resiliente com OpenAI:** cliente HTTP com `connect-timeout` e `read-timeout` estritos, ordenação determinística de aspectos do **Resilience4j** (`CircuitBreaker` externo -> `Retry` interno com *exponential backoff*), sanitização de entrada contra *prompt injection* e *fallback* determinístico configurável (`OPENAI_FALLBACK_ENABLED`).
- **Segurança Stateless e Rate Limiting:** Resource Server OAuth2/JWT compatível tanto com provedores OIDC externos (`JWT_ISSUER_URI`) quanto com assinatura simétrica HMAC-SHA256 (`JWT_HMAC_SECRET` com mínimo de 32 bytes), CORS explícito e filtro `RateLimitingFilter` em janela deslizante por usuário autenticado ou IP nas rotas de escrita (`429 Too Many Requests` + cabeçalho `Retry-After`).
- **Contrato de Erros Unificado (RFC 9457):** todas as falhas de validação, domínio, concorrência, autenticação/autorização (preservando `WWW-Authenticate` conforme RFC 6750) e *rate limit* retornam `application/problem+json` (`ProblemDetail`) sem vazamento de *stack traces*.

### Architecture Decision Records (ADRs)

| ADR | Decisão Arquitetural | Status |
| --- | --- | --- |
| [ADR 0001](docs/adr/0001-presigned-urls-photo-storage.md) | Upload de Fotos via Presigned URLs em Object Storage Compatível com S3 | Aceito |
| [ADR 0002](docs/adr/0002-resilient-openai-integration.md) | Integração Resiliente com OpenAI para Geração de Descrições | Aceito |
| [ADR 0003](docs/adr/0003-rfc9457-problem-detail-error-handling.md) | Padronização de Tratamento de Erros com RFC 9457 (Problem Details) | Aceito |

---

## Endpoints da API

A documentação interativa OpenAPI 3 é exposta automaticamente em:

- **Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **Especificação OpenAPI (JSON):** `http://localhost:8080/v3/api-docs`

### Destinos (`DestinationController`)

| Método | Rota | Autorização | Descrição |
| --- | --- | --- | --- |
| `POST` | `/api/v1/destinations` | `SCOPE_destinations:write` ou `ROLE_ADMIN` | Cadastra um destino (gera `description` via IA quando omitida). |
| `GET` | `/api/v1/destinations` | Público | Lista destinos paginados (`page`, `size`, `sort`) com filtro opcional `name`. |
| `GET` | `/api/v1/destinations/{id}` | Público | Retorna detalhes e galeria de fotos do destino. |
| `PUT` | `/api/v1/destinations/{id}` | `SCOPE_destinations:write` ou `ROLE_ADMIN` | Substitui integralmente os dados mutáveis de um destino. |
| `PATCH` | `/api/v1/destinations/{id}` | `SCOPE_destinations:write` ou `ROLE_ADMIN` | Atualiza parcialmente os campos informados do destino. |
| `DELETE` | `/api/v1/destinations/{id}` | `SCOPE_destinations:write` ou `ROLE_ADMIN` | Remove o destino e suas fotos e avaliações associadas. |

### Galeria de Fotos (`DestinationPhotoController`)

| Método | Rota | Autorização | Descrição |
| --- | --- | --- | --- |
| `POST` | `/api/v1/destinations/{destinationId}/photos/presign` | `SCOPE_destinations:write` ou `ROLE_ADMIN` | Emite URL `PUT` pré-assinada de curta duração no S3/MinIO. |
| `POST` | `/api/v1/destinations/{destinationId}/photos` | `SCOPE_destinations:write` ou `ROLE_ADMIN` | Registra no banco um `objectKey` previamente enviado ao bucket. |
| `GET` | `/api/v1/destinations/{destinationId}/photos` | Público | Lista fotos do destino ordenadas por `displayOrder` e `id`. |
| `DELETE` | `/api/v1/destinations/{destinationId}/photos/{photoId}` | `SCOPE_destinations:write` ou `ROLE_ADMIN` | Remove o vínculo relacional e exclui o objeto correspondente no storage. |

### Avaliações (`ReviewController`)

| Método | Rota | Autorização | Descrição |
| --- | --- | --- | --- |
| `POST` | `/api/v1/destinations/{destinationId}/reviews` | JWT Autenticado | Publica uma avaliação para o destino informado. |
| `GET` | `/api/v1/destinations/{destinationId}/reviews` | Público | Lista avaliações paginadas de um destino (mais recentes primeiro). |
| `GET` | `/api/v1/reviews/{id}` | Público | Consulta uma avaliação específica pelo identificador. |
| `PATCH` | `/api/v1/reviews/{id}` | JWT Autenticado | Atualiza parcialmente comentário, autor, foto ou nota (`1`–`5`). |
| `DELETE` | `/api/v1/reviews/{id}` | JWT Autenticado | Remove uma avaliação existente. |

### Fluxo de Upload de Foto em 2 Etapas

1. **Solicitar URL pré-assinada:**
   ```bash
   curl -X POST http://localhost:8080/api/v1/destinations/1/photos/presign \
     -H "Authorization: Bearer <JWT_TOKEN>" \
     -H "Content-Type: application/json" \
     -d '{"contentType": "image/webp", "contentLength": 245760}'
   ```
2. **Enviar o arquivo diretamente ao S3/MinIO** usando a `uploadUrl` e os `requiredHeaders` retornados, e em seguida **confirmar o metadado**:
   ```bash
   curl -X POST http://localhost:8080/api/v1/destinations/1/photos \
     -H "Authorization: Bearer <JWT_TOKEN>" \
     -H "Content-Type: application/json" \
     -d '{"objectKey": "destinations/1/<uuid>.webp", "isCover": true, "displayOrder": 0}'
   ```

---

## Como Executar Localmente

### Pré-requisitos

- **JDK 21** (ex.: Eclipse Temurin 21)
- **Docker** e **Docker Compose**

### 1. Subir a infraestrutura de apoio (PostgreSQL + MinIO)

```bash
docker compose up -d
```

O arquivo [`compose.yaml`](compose.yaml) inicializa:
- **PostgreSQL 16** na porta `5432` (banco `komilles`).
- **MinIO** na porta `9000` (API S3) e console administrativo em `http://localhost:9001` (`minioadmin` / `minioadmin123`).
- **`minio-init`**, que cria automaticamente o bucket `komilles-photos` com permissão pública de leitura (`download`) após o *healthcheck* do MinIO.

### 2. Executar a aplicação em modo de desenvolvimento

```bash
./gradlew bootRun --args='--spring.profiles.active=dev'
```

> O perfil `dev` ([`application-dev.yml`](src/main/resources/application-dev.yml)) configura automaticamente um segredo HMAC local de desenvolvimento para assinatura/validação de JWTs HS256 e habilita a formatação de SQL no console. Em outros perfis, é obrigatório definir `JWT_ISSUER_URI` ou `JWT_HMAC_SECRET` (mínimo de 32 bytes).

### 3. Build e execução via Container Docker

O [`Dockerfile`](Dockerfile) utiliza build *multi-stage* com extração de camadas (*Spring Boot Layered JAR*), JRE 21 enxuta, usuário não-root (`UID 10001`) e coletor de lixo **ZGC** (`-XX:MaxRAMPercentage=75.0 -XX:+UseZGC`):

```bash
docker build -t komilles:local .
```

---

## Variáveis de Ambiente

Todas as propriedades em [`application.yml`](src/main/resources/application.yml) e [`compose.yaml`](compose.yaml) possuem valores padrão seguros para desenvolvimento local e podem ser sobrescritas via ambiente em produção:

| Variável | Padrão (`application.yml` / `compose.yaml`) | Descrição |
| --- | --- | --- |
| `DB_HOST` | `localhost` | Host do servidor PostgreSQL. |
| `DB_PORT` | `5432` | Porta do PostgreSQL. |
| `DB_NAME` | `komilles` | Nome do banco de dados relacional. |
| `DB_USERNAME` | `komilles` | Usuário de conexão JDBC. |
| `DB_PASSWORD` | `komilles` | Senha de conexão JDBC. |
| `S3_ENDPOINT` | `http://localhost:9000` | Endpoint da API compatível com S3 (MinIO local ou endpoint AWS/R2). |
| `S3_PUBLIC_BASE_URL` | `http://localhost:9000/komilles-photos` | URL base pública usada para compor links de leitura das fotos. |
| `S3_REGION` | `us-east-1` | Região configurada no cliente AWS SDK v2. |
| `S3_BUCKET` | `komilles-photos` | Nome do bucket de armazenamento de fotos. |
| `S3_ACCESS_KEY` | `minioadmin` | Access key do Object Storage. |
| `S3_SECRET_KEY` | `minioadmin123` | Secret key do Object Storage. |
| `S3_PATH_STYLE_ACCESS` | `true` | Habilita *path-style access* (necessário para MinIO; `false` para virtual-hosted S3). |
| `S3_PRESIGN_TTL` | `15m` | Tempo de expiração das URLs `PUT` pré-assinadas. |
| `S3_MAX_FILE_SIZE_BYTES` | `5242880` | Tamanho máximo permitido por imagem em bytes (padrão: 5 MiB). |
| `S3_PORT` / `S3_CONSOLE_PORT` | `9000` / `9001` | Portas expostas pelo container MinIO no `compose.yaml`. |
| `OPENAI_API_KEY` | *(vazio)* | Chave de API da OpenAI (se vazia com fallback ativo, usa descrição padrão). |
| `OPENAI_BASE_URL` | `https://api.openai.com` | URL base da API compatível com OpenAI. |
| `OPENAI_MODEL` | `gpt-4o-mini` | Modelo utilizado na geração automática de descrições. |
| `OPENAI_CONNECT_TIMEOUT` | `3s` | Timeout de conexão HTTP para a OpenAI. |
| `OPENAI_READ_TIMEOUT` | `10s` | Timeout de leitura HTTP para a OpenAI. |
| `OPENAI_FALLBACK_ENABLED` | `true` | Ativa degradação graciosa caso a OpenAI esteja indisponível ou sem chave. |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000,http://localhost:5173` | Lista de origens permitidas via CORS (separadas por vírgula). |
| `JWT_ISSUER_URI` | *(vazio)* | URI do Authorization Server OIDC para descoberta automática de chaves públicas (`JWKS`). |
| `JWT_HMAC_SECRET` | *(vazio; definido em `dev`)* | Segredo simétrico HS256 (mínimo de 32 bytes) usado quando `JWT_ISSUER_URI` não está definido. |
| `RATE_LIMIT_ENABLED` | `true` | Habilita o filtro de *rate limiting* nas rotas de escrita. |
| `RATE_LIMIT_MAX_REQUESTS` | `10` | Número máximo de requisições mutáveis permitidas por cliente/rota na janela. |
| `RATE_LIMIT_WINDOW` | `1m` | Duração da janela deslizante do *rate limiter*. |

---

## Qualidade, Testes e Observabilidade

### Verificação Completa e Análise Estática

O pipeline de integração contínua ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)) executa a suíte completa a cada *push* ou *pull request*:

```bash
# Compilação, formatação (Spotless/ktlint), análise estática (Detekt) e suíte de testes
./gradlew clean check

# Formatar código automaticamente segundo as regras do ktlint 1.5.0
./gradlew spotlessApply
```

A estratégia de testes combina:
- **Testes Unitários (JUnit 5 + MockK):** validação rápida de regras de domínio, geração de descrições, unicidade de foto de capa e validações de prefixo de storage.
- **Testes de Integração Realistas (Testcontainers + PostgreSQL):** validação ponta a ponta de controllers, segurança JWT, migrações Flyway, paginação e *rate limiting* contra banco real efêmero.
- **Testes de Contrato e Resiliência HTTP (WireMock):** simulação determinística de respostas `200`, `429 Too Many Requests`, erros `5xx`, *timeouts* e abertura de circuito na integração com a OpenAI.

### Endpoints de Observabilidade (Actuator & Prometheus)

| Endpoint | Acesso | Finalidade |
| --- | --- | --- |
| `/actuator/health` | Público | Status geral da aplicação (`show-details: never` fora de `dev`). |
| `/actuator/health/liveness` | Público | Probe de *liveness* para Kubernetes / orquestradores de containers. |
| `/actuator/health/readiness` | Público | Probe de *readiness* para controle de recebimento de tráfego. |
| `/actuator/info` | Público | Metadados básicos da instância. |
| `/actuator/prometheus` | JWT Autenticado | Métricas JVM, HTTP, banco de dados e Resilience4j no formato Prometheus. |

---

## Licença

Distribuído sob a licença **MIT**. Consulte o arquivo [`LICENSE`](LICENSE) para mais informações.
