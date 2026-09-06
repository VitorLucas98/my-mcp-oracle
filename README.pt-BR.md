# mcp-oracle

*[Read this in English](README.md)*

Um servidor MCP (Model Context Protocol), exposto via stdio, que permite a
clientes de IA (Claude Desktop, Claude Code) descobrir a estrutura de um ou
mais bancos de dados Oracle e executar consultas `SELECT` somente leitura e
governadas — **sem nunca entregar ao cliente as credenciais diretas do
banco**. Toda requisição passa por um pipeline de validação → autorização →
limites → execução antes de chegar a um usuário Oracle somente leitura,
configurado como uma camada extra de defesa (defense in depth).

Os perfis de conexão Oracle e de provedores de LLM (OpenAI, compatível com
OpenAI, Ollama, com Anthropic/Gemini configuráveis como evolução futura) são
configurados **dinamicamente em tempo de execução**, através de ferramentas
MCP dedicadas — sem necessidade de reiniciar o servidor para adicionar um
banco ou trocar de provedor. Uma implantação legada da Spec 001 (um único
`ORACLE_URL`/`ORACLE_USERNAME`/`ORACLE_PASSWORD`) continua funcionando sem
nenhuma alteração: ela é automaticamente convertida em um perfil de conexão
`"default"` ativo, já na inicialização.

## Arquitetura

Arquitetura Hexagonal: `domain`/`application` são livres de framework; todo
código específico de Spring/JDBC/Oracle fica confinado em
`adapter`/`infrastructure`.

```mermaid
flowchart LR
    Client["Cliente MCP\n(Claude Desktop / Claude Code)"] -- stdio --> Tool

    subgraph Adapter-In["adapter.in.mcp"]
        Tool["Métodos @Tool\n(ListTablesTool, DescribeTableTool,\nFindColumnsTool, ExecuteQueryTool)"]
    end

    subgraph Application["application"]
        UseCase["Casos de uso\n(ListTablesUseCase, DescribeTableUseCase,\nFindColumnsUseCase, ExecuteQueryUseCase)"]
        Service["Services\n(orquestração do pipeline)"]
    end

    subgraph Domain["domain (zero dependências de framework)"]
        Policy["AccessPolicy /\nMaskingStrategy"]
        Model["Query / QueryResult /\nTableMetadata / ..."]
        Exceptions["Exceções de domínio"]
    end

    subgraph Adapter-Out["adapter.out.oracle"]
        QueryAdapter["OracleQueryAdapter"]
        MetadataAdapter["OracleMetadataAdapter"]
    end

    subgraph Infra["infrastructure"]
        SqlValidator["SqlValidator (JSqlParser)"]
        IdentifierValidator["IdentifierValidator"]
        ErrorMapper["ExceptionToErrorMapper"]
        Audit["LoggingAuditAdapter"]
        Metrics["MetricsAspect / OracleHealthIndicator"]
        ConnMgr["ConnectionManager\n(DataSourceResolver, pools Hikari por perfil)"]
    end

    Tool --> UseCase --> Service
    Service --> Policy
    Service --> SqlValidator
    Service --> IdentifierValidator
    Service --> QueryAdapter
    Service --> MetadataAdapter
    Service --> Audit
    Tool --> ErrorMapper
    Metrics -.envolve.-> Service
    QueryAdapter -- "resolve(connectionId)" --> ConnMgr
    MetadataAdapter -- "resolve(connectionId)" --> ConnMgr
    ConnMgr --> OracleDB[("N Bancos Oracle\n(um pool por perfil,\ncada um com usuário somente leitura)")]
```

O `ConnectionContext` (um `connectionId` explícito, ou o perfil ativo como
alternativa) flui de cada `@Tool`, passando pelo seu caso de uso, até o
`OracleQueryAdapter`/`OracleMetadataAdapter`, que resolvem um `DataSource`
ativo a cada chamada via `ConnectionManager` — veja
[Gerenciamento dinâmico de conexões](#gerenciamento-dinâmico-de-conexões)
abaixo.

### O pipeline do `execute_query`

A ferramenta de maior risco — cada etapa roda estritamente em ordem, e uma
rejeição em qualquer etapa significa que o SQL nunca chega ao banco:

```mermaid
flowchart TD
    A[Recebe o texto SQL] --> B{Não vazio e dentro\nde max-sql-length?}
    B -- não --> R1[QUERY_LIMIT_EXCEEDED / INVALID_INPUT]
    B -- sim --> C{Faz o parse como\nexatamente um SELECT?}
    C -- não --> R2[INVALID_SQL / UNSUPPORTED_SQL_COMMAND]
    C -- sim --> D{Todo schema referenciado\né permitido e a tabela não é negada?}
    D -- não --> R3[UNAUTHORIZED_SCHEMA / UNAUTHORIZED_TABLE]
    D -- sim --> E[Executa via JDBC\nsetMaxRows / setQueryTimeout]
    E -- timeout --> R4[QUERY_TIMEOUT]
    E -- outro erro de BD --> R5[DATABASE_ERROR]
    E -- sucesso --> F[Mapeia linhas + aplica\nMaskingStrategy]
    F --> G[Emite evento de auditoria]
    R1 --> G
    R2 --> G
    R3 --> G
    R4 --> G
    R5 --> G
    G --> H[Retorna resultado estruturado\nou payload de erro seguro]
```

## As quatro ferramentas MCP principais

| Ferramenta | Finalidade | Entrada | Observações |
|---|---|---|---|
| `list_tables` | Descobre as tabelas acessíveis | *(nenhuma)* | Retorna apenas tabelas em um schema permitido e que não estejam na lista de negação; array vazio (nunca um erro) quando nada está visível. |
| `describe_table` | Inspeciona as colunas de uma tabela | `table` (obrigatório), `schema` (opcional) | Nome/tipo/tamanho/nulidade/posição ordinal da coluna, ordenados por posição. Um `table` sem schema é resolvido entre os schemas permitidos; correspondências ambíguas retornam `INVALID_INPUT` pedindo para o chamador desambiguar. |
| `find_columns` | Encontra tabelas que contêm uma coluna | `columnName` (obrigatório) | Busca sem diferenciação de maiúsculas/minúsculas em todas as tabelas autorizadas. |
| `execute_query` | Executa um único `SELECT` somente leitura | `sql` (obrigatório) | A única ferramenta que toca dados de consulta; executa o pipeline completo acima. Retorna `columns`/`rows`/`rowCount` estruturados, com `resultLimited: true` quando truncado por `max-rows`. |

Todas as ferramentas acima também aceitam um `connectionId` opcional — omita
para rotear para o perfil de conexão **ativo** no momento (veja abaixo).

Formatos completos de request/response e códigos de erro:
[specs/001-oracle-mcp-server/contracts/](specs/001-oracle-mcp-server/contracts/).

## Gerenciamento dinâmico de conexões

Os perfis de conexão Oracle são registrados, testados, ativados e removidos
em tempo de execução — sem reinício, sem configuração estática de um único
datasource.

| Ferramenta | Finalidade |
|---|---|
| `register_connection` | Registra um novo perfil (`host`/`port`/`serviceName`\|`sid` ou uma `connectionUrl` bruta, mais credenciais). Começa como `UNTESTED`; nunca é armazenado como pool ativo antes de ser testado. |
| `update_connection` | Atualiza os parâmetros/credenciais de um perfil existente e descarta seu pool (o status volta para `UNTESTED`). |
| `remove_connection` | Remove um perfil e fecha seu pool de conexões. |
| `list_connections` | Lista todos os perfis registrados com seu status de runtime (`UNTESTED`/`AVAILABLE`/`UNAVAILABLE`) e se está ativo. |
| `test_connection` | Testa a conectividade — de um perfil registrado por `id`, ou de parâmetros candidatos ad-hoc que nunca são persistidos. |
| `activate_connection` | Seleciona para qual perfil as chamadas seguintes de ferramentas serão roteadas quando omitirem `connectionId`. |

Cada perfil recebe seu próprio pool HikariCP e cache de metadados criados sob
demanda — trocar a conexão ativa, ou passar um `connectionId` explícito,
nunca contamina os dados de outro perfil. As credenciais são envolvidas em um
tipo `Secret` redigido e nunca aparecem nas respostas das ferramentas, nos
logs ou nos eventos de auditoria.

Na inicialização, as propriedades legadas `spring.datasource.*` (ainda
preenchidas por `ORACLE_URL`/`ORACLE_USERNAME`/`ORACLE_PASSWORD`) são
convertidas automaticamente em um perfil `"default"` e ativadas, de forma que
um cliente da era Spec 001 que nunca envia `connectionId` continua
funcionando sem qualquer reconfiguração.

## Configuração de provedores de LLM

Um subsistema separado e totalmente desacoplado para configurar os
provedores de LLM com os quais um cliente MCP (ou o próprio servidor)
conversa — as ferramentas Oracle funcionam com 100% de disponibilidade
independentemente de algum provedor de LLM estar configurado ou acessível.

| Ferramenta | Finalidade |
|---|---|
| `register_llm_provider` | Registra ou atualiza (upsert) um perfil de provedor: `OPENAI`, `OPENAI_COMPATIBLE`, `OLLAMA`, `ANTHROPIC` ou `GEMINI`, com um `baseUrl` opcional e a credencial apropriada ao provedor. |
| `list_llm_providers` | Lista todos os perfis de provedor registrados — chaves de API nunca são incluídas. |
| `remove_llm_provider` | Remove um perfil de provedor registrado. |
| `test_llm_provider` | Verificação de conectividade ao vivo. Implementado hoje para `OPENAI`, `OPENAI_COMPATIBLE` e `OLLAMA`; `ANTHROPIC`/`GEMINI` retornam `LLM_PROVIDER_NOT_FOUND` em vez de simular um sucesso. |

## Modelo de segurança

- **Estritamente somente leitura.** O SQL é analisado com JSqlParser (uma AST
  real, não comparação de strings); qualquer coisa além de um único comando
  `SELECT` — `INSERT`/`UPDATE`/`DELETE`/`MERGE`/DDL/PL-SQL/comandos
  administrativos, ou múltiplos comandos — é rejeitada com
  `UNSUPPORTED_SQL_COMMAND`/`INVALID_SQL` *antes* de chegar ao banco, e a
  resposta informa que o comando foi recebido mas nunca executado.
- **Autorização centralizada e fail-closed.** `AccessPolicy` é a única fonte
  de verdade sobre quais schemas/tabelas são visíveis: uma lista
  `allowed-schemas` vazia ou ausente nega tudo, e uma tabela em
  `denied-tables` é rejeitada mesmo quando seu schema é permitido
  (precedência de negação sobre permissão). Todas as ferramentas consultam a
  mesma política — a aplicação não pode ser contornada formulando a
  requisição de outro jeito.
- **Defesa em profundidade.** A autorização em nível de aplicação é reforçada
  por um **usuário Oracle somente leitura** em nível de banco, sem
  privilégios de escrita/DDL, de forma que um bug na camada de aplicação
  ainda assim não consegue alterar dados.
- **Limites de recursos, aplicados na camada JDBC.** `max-sql-length` rejeita
  SQL grande demais antes do parse; `max-rows` é aplicado via
  `Statement.setMaxRows` (buscando uma linha extra para detectar e sinalizar
  truncamento); `timeout-seconds` é aplicado via `Statement.setQueryTimeout`,
  traduzido para um `QUERY_TIMEOUT` seguro ao expirar.
- **Mascaramento de colunas sensíveis.** Colunas nomeadas em
  `masked-columns` sempre retornam um valor fixo (`***MASKED***`) nos
  resultados de `execute_query`, através de um ponto de extensão
  `MaskingStrategy` — novas regras de mascaramento são plugadas sem tocar no
  pipeline.
- **Erros seguros.** Nenhuma resposta ao cliente — sucesso ou erro — contém
  stack trace, texto de erro do Oracle (por exemplo, códigos `ORA-*` brutos),
  string de conexão ou credencial. O `ExceptionToErrorMapper` traduz toda
  exceção de domínio em um par estável `{errorCode, message}`.
- **Log de auditoria estruturado.** Toda invocação de ferramenta — permitida
  ou bloqueada — registra um `QueryAuditEvent` (timestamp, ferramenta,
  resultado permitido/bloqueado, tempo de execução, quantidade de linhas,
  tipo de erro) usando um `queryHash` SHA-256 em vez do texto completo do
  SQL, e nunca um valor mascarado.

Veja [specs/001-oracle-mcp-server/spec.md](specs/001-oracle-mcp-server/spec.md)
e a constituição do projeto (`.specify/memory/constitution.md`) para o
conjunto completo de requisitos.

## Configuração do Oracle

A aplicação se conecta usando um **usuário Oracle dedicado, com privilégios
mínimos e somente leitura**. Grants mínimos necessários:

```sql
GRANT CREATE SESSION TO mcp_reader;
GRANT SELECT ON <schema>.<tabela> TO mcp_reader;  -- para cada tabela exposta
GRANT SELECT ON ALL_TABLES TO mcp_reader;
GRANT SELECT ON ALL_TAB_COLUMNS TO mcp_reader;
GRANT SELECT ON ALL_CONSTRAINTS TO mcp_reader;
GRANT SELECT ON ALL_CONS_COLUMNS TO mcp_reader;
```

Nunca conceda privilégios de `INSERT`/`UPDATE`/`DELETE`/DDL a este usuário —
ele é a segunda camada de defesa, atrás da própria validação de SQL da
aplicação.

## Variáveis de ambiente

Copie `.env.example` para `.env` e preencha com valores reais (nunca faça
commit do `.env`):

| Variável | Obrigatória | Finalidade |
|---|---|---|
| `ORACLE_URL` | Não (bootstrap legado) | URL JDBC para o perfil de conexão `"default"` auto-registrado, ex.: `jdbc:oracle:thin:@//host:1521/service_name`. Deixe sem valor para configurar toda conexão dinamicamente via `register_connection`. |
| `ORACLE_USERNAME` | Não (bootstrap legado) | Usuário Oracle somente leitura do perfil `"default"` |
| `ORACLE_PASSWORD` | Não (bootstrap legado) | Senha do usuário Oracle somente leitura do perfil `"default"` |
| `ORACLE_SECURITY_ALLOWED_SCHEMAS` | Sim (fail-closed) | Schemas expostos por qualquer ferramenta, separados por vírgula |
| `ORACLE_SECURITY_DENIED_TABLES` | Não | Pares `SCHEMA.TABELA` sempre negados, separados por vírgula |
| `ORACLE_SECURITY_MASKED_COLUMNS` | Não | Nomes de colunas mascaradas nos resultados de `execute_query`, separados por vírgula |
| `ORACLE_SECURITY_MAX_SQL_LENGTH` | Não (padrão `10000`) | Tamanho máximo aceito do texto SQL |
| `ORACLE_SECURITY_MAX_ROWS` | Não (padrão `1000`) | Número máximo de linhas retornadas por consulta |
| `ORACLE_SECURITY_TIMEOUT_SECONDS` | Não (padrão `30`) | Número máximo de segundos que uma consulta pode rodar |

## Passo a passo: rodando localmente

1. **Pré-requisitos**: Java 21, Maven (ou use o wrapper `./mvnw` incluso),
   Docker (para os testes de integração com Testcontainers) e acesso a um
   banco Oracle (ou use o [fixture Docker](#rodando-com-docker) descartável
   incluído no projeto).

2. **Configure as variáveis de ambiente**:

   ```bash
   cp .env.example .env
   ```

   Edite `.env` e preencha `ORACLE_URL`/`ORACLE_USERNAME`/`ORACLE_PASSWORD`
   (para o bootstrap do perfil `"default"`) e
   `ORACLE_SECURITY_ALLOWED_SCHEMAS` (obrigatório — sem ele, nenhum schema é
   exposto). Se preferir configurar tudo dinamicamente via
   `register_connection` depois de subir o servidor, pode deixar as três
   primeiras variáveis vazias.

3. **Compile e rode a suíte de testes** (testes unitários + testes de
   integração com Testcontainers):

   ```bash
   ./mvnw clean verify
   ```

4. **Suba o servidor MCP** (transporte stdio):

   ```bash
   ./mvnw spring-boot:run
   ```

   O servidor sobe mesmo se o Oracle estiver inacessível — confira
   `/actuator/health` para ver o status do componente `oracle`/`db`.

5. **Conecte um cliente MCP** ao servidor — veja
   [Configuração de um cliente MCP](#configuração-de-um-cliente-mcp) abaixo
   para o exemplo do Claude Desktop.

6. **(Opcional) Registre mais conexões e provedores de LLM em tempo de
   execução**, pedindo ao cliente MCP para chamar as ferramentas descritas em
   [Gerenciamento dinâmico de conexões](#gerenciamento-dinâmico-de-conexões)
   e [Configuração de provedores de LLM](#configuração-de-provedores-de-llm)
   — por exemplo: *"Registre uma nova conexão de banco chamada 'staging'
   apontando para host:porta/serviço com usuário X."*

## Rodando com Docker

```bash
docker compose up --build
```

A configuração vem exclusivamente de variáveis de ambiente (via `.env`, que o
Docker Compose carrega automaticamente) — nenhuma credencial fica embutida na
imagem ou no arquivo compose. Para um teste manual ponta a ponta contra uma
instância Oracle local e descartável (schema + usuário somente leitura
`mcp_reader` já com script pronto), primeiro suba o fixture em
[docker/](docker/):

```bash
cd docker && cp .env.example .env && docker compose up --build
```

depois aponte o `ORACLE_URL` deste arquivo (o `.env` da raiz) para
`jdbc:oracle:thin:@//host.docker.internal:1521/academydb`.

## Observabilidade

```bash
curl -s localhost:8080/actuator/health | jq
curl -s localhost:8080/actuator/metrics/mcp.tool.invocations | jq
```

- `/actuator/health` reporta tanto a vivacidade da aplicação quanto o alcance
  do Oracle (um componente de saúde `oracle` dedicado, construído sobre o
  health check padrão de datasource do Spring Boot, com uma query de
  validação nativa do Oracle: `SELECT 1 FROM DUAL`).
- Métricas Micrometer, registradas ao redor de cada chamada de service da
  aplicação: `mcp.tool.invocations` (com as tags `tool`, `outcome`,
  `connection`) e — específicas do `execute_query` — `query.executions`,
  `query.rejections` (tag `reason`), `query.errors` (tag `type`),
  `query.timeouts`, `query.execution.time`, `query.rows.returned`, todas
  também com a tag `connection` do perfil que atendeu a chamada.

## Testes

```bash
./mvnw clean verify
```

- Testes unitários de domínio/application rodam **sem nenhuma conexão Oracle
  ao vivo** (portas mockadas).
- Testes de adapter/integração usam `testcontainers-oracle-free` e exigem
  Docker.
- A matriz de testes de segurança cobre: todo tipo de comando SQL rejeitado,
  autorização de schema/tabela (incluindo a precedência de negação sobre
  permissão e o comportamento fail-closed), tentativas de injeção via
  identificador, mascaramento, limites de recurso (tamanho/linhas/timeout),
  segurança das mensagens de erro e conteúdo de auditoria.

## Configuração de um cliente MCP

Aponte um cliente MCP (Claude Desktop, Claude Code) para o jar compilado como
um servidor stdio local, por exemplo no `claude_desktop_config.json` do
Claude Desktop:

```json
{
  "mcpServers": {
    "oracle": {
      "command": "java",
      "args": ["-jar", "/caminho/absoluto/para/target/mcp-oracle-0.0.1-SNAPSHOT.jar"],
      "env": {
        "ORACLE_URL": "jdbc:oracle:thin:@//host:1521/service_name",
        "ORACLE_USERNAME": "mcp_reader",
        "ORACLE_PASSWORD": "...",
        "ORACLE_SECURITY_ALLOWED_SCHEMAS": "APP"
      }
    }
  }
}
```

Compile o jar antes com `./mvnw clean package -DskipTests`.

## Assistente de Configuração Web (Setup Wizard)

O servidor inclui um assistente de configuração guiado via web, renderizado no servidor com Thymeleaf e Spring MVC:

- **URL**: `http://localhost:8080/setup` (ou `http://localhost:8080/` que redireciona automaticamente)
- **Passo 1 - Banco Oracle**: Configure host, porta, service name / SID (ou JDBC URL direta), usuário, senha e schema, com teste instantâneo de conectividade isolado (`SELECT 1 FROM DUAL`, timeout de 5s).
- **Passo 2 - Provedor de IA / LLM**: Adaptação dinâmica de campos para OpenAI, Anthropic, Google Gemini, Ollama (local) ou gateways compatíveis com OpenAI, com validação de conectividade.
- **Passo 3 - Conclusão do Setup**: Visualize o painel de resumo seguro (senhas e chaves de API protegidas com `[PROTECTED]`), e ative o runtime MCP para o estado `READY`.
- **Endpoint REST de Status**: `GET /api/v1/setup/status` retorna o status sanitizado em JSON sem expor segredos.

## Limitações conhecidas

- Não há autenticação/autorização de usuário na camada MCP — o controle de
  acesso é baseado apenas em schema/tabela (`AccessPolicy`), e a confiança em
  nível de transporte (quem pode iniciar/conectar ao processo stdio) é
  considerada responsabilidade externa a este sistema.
- Os perfis de conexão e de provedor de LLM ficam em memória apenas durante o
  tempo de vida do servidor — nada é persistido entre reinícios (os registros
  precisam ser refeitos após um restart, exceto o perfil Oracle `"default"`
  que é recriado automaticamente no bootstrap).
- A política de segurança (`AccessPolicy`, schemas permitidos/negados,
  mascaramento, limites) é global para todas as conexões, não por conexão.
- Sem resultados em streaming/paginados — `execute_query` retorna uma única
  resposta limitada por chamada (`max-rows`).
- O transporte MCP via HTTP/SSE não está implementado; apenas stdio.

## Documentação completa de design

**Spec 001 — servidor MCP Oracle somente leitura**:
[spec.md](specs/001-oracle-mcp-server/spec.md) ·
[plan.md](specs/001-oracle-mcp-server/plan.md) ·
[data-model.md](specs/001-oracle-mcp-server/data-model.md) ·
[contracts/](specs/001-oracle-mcp-server/contracts/) ·
[quickstart.md](specs/001-oracle-mcp-server/quickstart.md)

**Spec 002 — conexões Oracle dinâmicas e configuração de provedores de
LLM**:
[spec.md](specs/002-dynamic-oracle-llm-config/spec.md) ·
[plan.md](specs/002-dynamic-oracle-llm-config/plan.md) ·
[data-model.md](specs/002-dynamic-oracle-llm-config/data-model.md) ·
[contracts/](specs/002-dynamic-oracle-llm-config/contracts/) ·
[quickstart.md](specs/002-dynamic-oracle-llm-config/quickstart.md)

**Spec 003 — assistente de configuração web do MCP Oracle**:
[spec.md](specs/003-oracle-config-wizard/spec.md) ·
[plan.md](specs/003-oracle-config-wizard/plan.md) ·
[data-model.md](specs/003-oracle-config-wizard/data-model.md) ·
[contracts/](specs/003-oracle-config-wizard/contracts/) ·
[quickstart.md](specs/003-oracle-config-wizard/quickstart.md)
