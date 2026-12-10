# Lexone

Plataforma SaaS para escritórios de advocacia. O cliente conversa com o advogado em um chat jurídico em tempo real, envia documentos e acompanha a assinatura. O escritório gerencia advogados, clientes e atendimentos em portais separados por perfil.

## Funcionalidades

- **Chat jurídico em tempo real** com WebSocket (STOMP), histórico paginado e cache no Redis.
- **Anexos privados** em armazenamento compatível com S3 (MinIO localmente), com limite de tamanho e quantidade por mensagem.
- **Leitura de documentos**: extração de texto de PDF (PDFBox) e Word (Apache POI) para apoiar o atendimento.
- **Respostas assistidas por IA** a partir da conversa e dos documentos enviados.
- **Autenticação JWT** com cookie, limite de tentativas de login, verificação de e-mail e código por e-mail ou SMS (Twilio).
- **Perfis e permissões**: administrador, dono do escritório, advogado e cliente, cada um com seu portal.
- **Planos e assinaturas**, com checkout via Pagar.me (desligado por padrão).

## Stack

| Camada | Tecnologias |
| --- | --- |
| Back-end | Java 17, Spring Boot 3.5, Spring Security, Spring Data JPA, WebSocket, Redis, PostgreSQL, AWS SDK S3, PDFBox, Apache POI, springdoc-openapi |
| Front-end | React 18, TypeScript, Vite, Tailwind CSS, shadcn/ui, TanStack Query, Vitest |
| Infraestrutura | Docker, Docker Compose, MinIO, Nginx, systemd |

## Estrutura

```text
.
├── backend/            # API Spring Boot (context path /api)
│   └── src/main/java/com/advocacychat/backend/
│       ├── config/       # segurança, JWT, WebSocket, S3, usuários iniciais
│       ├── controlller/  # endpoints REST
│       ├── service/      # regras de negócio (chat, anexos, IA, e-mail, SMS, pagamentos)
│       ├── model/        # entidades JPA
│       └── repository/   # acesso a dados
├── frontend/           # SPA React (portais público, cliente, advogado, dono e admin)
└── docker-compose.yml  # Redis e MinIO para desenvolvimento
```

## Rodando localmente

Pré-requisitos: JDK 17, Node 20, Docker e um PostgreSQL acessível.

1. Suba o Redis e o MinIO:

   ```bash
   docker compose up -d
   ```

   O console do MinIO fica em http://localhost:9001, com as credenciais de desenvolvimento do `docker-compose.yml`.

2. Configure o back-end a partir do modelo (o `application.properties` é ignorado pelo Git):

   ```bash
   cp backend/src/main/resources/application.properties.example backend/src/main/resources/application.properties
   ```

   Defina as variáveis de ambiente usadas no modelo. As obrigatórias para subir são `SPRING_DATASOURCE_PASSWORD`, `JWT_SECRET` (gere com `openssl rand -base64 48`), `STORAGE_S3_ACCESS_KEY` e `STORAGE_S3_SECRET_KEY`. A IA, o e-mail, o SMS e os pagamentos dependem das chaves de cada serviço.

3. Rode o back-end:

   ```bash
   cd backend
   ./mvnw spring-boot:run
   ```

   A API responde em http://localhost:8080/api e a documentação Swagger em http://localhost:8080/api/swagger-ui.html.

4. Rode o front-end:

   ```bash
   cd frontend
   npm install
   npm run dev
   ```

   Sem `VITE_API_URL`, o front usa `http://localhost:8080/api`.

### Usuários iniciais

Com `APP_BOOTSTRAP_ENABLED=true`, a primeira subida cria um administrador e um dono de escritório com as senhas de `APP_BOOTSTRAP_ADMIN_PASSWORD` e `APP_BOOTSTRAP_DONO_PASSWORD`. Desligue depois do primeiro acesso.

## Testes

```bash
cd backend && ./mvnw test
cd frontend && npm test
```

## Produção

O front-end é publicado como arquivos estáticos (`npm run build`) atrás do Nginx, que encaminha `/api` para o back-end rodando como serviço do systemd, com HTTPS pelo Certbot. Os segredos ficam só em variáveis de ambiente ou num `application.properties` fora do repositório.

## Autores

João Gabriel Brito Checchia e Guilherme Fiorelli.
