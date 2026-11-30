# ADR 0003: Padronização de Tratamento de Erros com RFC 9457 (Problem Details)

- **Status:** Aceito
- **Data:** 2026-11-30

## Contexto

Respostas de erro heterogêneas entre validação de payloads, exceções de domínio, conflitos de concorrência otimista (`@Version`), filtros de *rate limiting* e falhas de autenticação/autorização dificultam a integração de clientes HTTP, a observabilidade e podem expor detalhes internos da infraestrutura.

## Decisão

Adotar integralmente a **RFC 9457 (`application/problem+json`)** usando `org.springframework.http.ProblemDetail` de forma consistente em `GlobalExceptionHandler`, `SecurityConfig` e `RateLimitingFilter`:

1. **Envelope único:** todos os erros retornam `type` (`https://komilles.ocartaxo.com.br/problems/{code}`), `title`, `status`, `detail`, `instance` e a propriedade estendida `timestamp`.
2. **Mapeamento semântico de status HTTP:**
   - `400 Bad Request`: `MethodArgumentNotValidException` e `ConstraintViolationException` enriquecidos com o mapa `fieldErrors`, além de `InvalidMediaException` e payloads malformados.
   - `401 Unauthorized` / `403 Forbidden`: gerados pelos handlers do Resource Server OAuth2/JWT preservando cabeçalhos `WWW-Authenticate` (RFC 6750) junto ao corpo `ProblemDetail`.
   - `404 Not Found`: `DestinationNotFoundException`, `ReviewNotFoundException`, `DestinationPhotoNotFoundException` e rotas inexistentes.
   - `409 Conflict`: `ObjectOptimisticLockingFailureException` e violações de integridade relacional.
   - `429 Too Many Requests`: `RateLimitExceededException` com cabeçalho `Retry-After` e propriedade `retryAfterSeconds`.
   - `503 Service Unavailable` / `500 Internal Server Error`: falhas de provedores externos ou erros inesperados, registrados em log estruturado sem vazamento de *stack trace* ao cliente.

## Consequências

- **Positivas:**
  - Contrato previsível, autodocumentado e aderente a padrão aberto da IETF para todos os consumidores da API.
  - Prevenção de vazamento de informações internas (classes, SQL ou *stack traces*).
- **Negativas / Trade-offs:**
  - Exige manutenção disciplinada do mapeamento de novas subclasses de `DomainException` no `GlobalExceptionHandler`.
