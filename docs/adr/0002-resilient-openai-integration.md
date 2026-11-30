# ADR 0002: Integração Resiliente com OpenAI para Geração de Descrições

- **Status:** Aceito
- **Data:** 2026-11-30

## Contexto

Quando um destino é cadastrado sem descrição manual (`POST /api/v1/destinations`), o sistema gera automaticamente um texto descritivo via API de Chat Completions da OpenAI. Chamadas síncronas a provedores externos de LLM estão sujeitas a latência variável, *rate limiting* (`429 Too Many Requests`), falhas transitórias (`5xx`), *timeouts* de rede e risco de *prompt injection* no nome do destino.

## Decisão

Isolar a integração atrás da porta `DestinationDescriptionGenerator`, implementada por `OpenAiDescriptionGenerator` utilizando `RestClient` do Spring Boot 3.4 e **Resilience4j**:

1. **Timeouts explícitos:** configuração de `connect-timeout` e `read-timeout` dedicados no `SimpleClientHttpRequestFactory` do `openAiRestClient`.
2. **Ordenação determinística de aspectos (`CircuitBreaker` externo -> `Retry` interno):** via `BeanPostProcessor` (`circuitBreakerAspectOrder = 1`, `retryAspectOrder = 2`), garantindo que tentativas de *retry* com *exponential backoff* ocorram antes de contabilizar uma falha consolidada na janela do disjuntor.
3. **Degradação graciosa (Fallback):** quando `app.ai.openai.fallback-enabled=true` (ou na ausência de `apiKey` em ambientes locais), falhas exauridas ou circuito aberto retornam uma descrição determinística segura em vez de indisponibilizar o cadastro de destinos; quando desabilitado, lança `DescriptionGenerationException` mapeada para `503 Service Unavailable`.
4. **Sanitização de entrada:** remoção de caracteres de controle, limitação de comprimento e separação estrita entre instruções `system` e conteúdo `user`.

## Consequências

- **Positivas:**
  - Proteção das Virtual Threads e conexões de banco contra lentidão ou queda da OpenAI.
  - Recuperação automática de falhas transitórias (`429`/`5xx`/timeout) testada por contrato HTTP com WireMock.
  - Domínio desacoplado de SDKs proprietários de terceiros.
- **Negativas / Trade-offs:**
  - Em modo de fallback, a descrição inicial é genérica e pode demandar atualização posterior via `PATCH`/`PUT`.
