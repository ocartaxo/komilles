# ADR 0001: Upload de Fotos via Presigned URLs em Object Storage Compatível com S3

- **Status:** Aceito
- **Data:** 2026-11-30

## Contexto

O serviço `komilles` gerencia destinos turísticos com galerias de fotos (`destination_photos`). Na arquitetura anterior, binários ou referências acopladas exigiam tráfego direto pela aplicação ou armazenamento sem isolamento claro de infraestrutura, aumentando o consumo de memória/threads da JVM, o acoplamento com provedores específicos e a superfície de ataque em uploads `multipart/form-data`.

## Decisão

Adotar o padrão **Direct-to-Object-Storage com Presigned PUT URLs** sobre API compatível com Amazon S3 (AWS S3 em produção e MinIO em desenvolvimento local), mediado pela porta de domínio `PhotoStoragePort` e pelo adaptador `S3PhotoStorageAdapter`:

1. **Solicitação de URL pré-assinada (`POST /api/v1/destinations/{id}/photos/presign`):** valida tipo MIME (`image/jpeg`, `image/png`, `image/webp`), tamanho máximo (`app.storage.s3.max-file-size-bytes`), existência do destino e autorização (`SCOPE_destinations:write` ou `ROLE_ADMIN`), emitindo uma URL temporária (`presign-ttl`) restrita à chave `destinations/{destinationId}/{uuid}.{ext}`.
2. **Upload direto pelo cliente:** o cliente realiza o `PUT` binário diretamente no bucket S3/MinIO sem transitar o payload pela API Spring Boot.
3. **Confirmação de metadados (`POST /api/v1/destinations/{id}/photos`):** valida estritamente o prefixo `destinations/{destinationId}/` contra *path traversal* e chaves externas antes de persistir o registro relacional e controlar unicidade da foto de capa (`isCover`).

## Consequências

- **Positivas:**
  - Zero tráfego de bytes de imagem pela JVM, reduzindo latência, pressão de GC e largura de banda do backend.
  - Portabilidade integral entre MinIO local e AWS S3/Cloudflare R2 via `StorageProperties`.
  - Controle estrito de segurança (TTL curto, headers assinados, validação de prefixo e rate limiting no endpoint de presign).
- **Negativas / Trade-offs:**
  - Fluxo em duas etapas para clientes frontend (`presign` -> `PUT` no storage -> `register`).
  - Possibilidade de objetos órfãos caso o cliente faça upload e não conclua o registro, mitigável por políticas de *lifecycle* no bucket.
