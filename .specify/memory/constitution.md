<!--
Sync Impact Report
==================
Version change: [TEMPLATE] → 1.0.1 (initial ratification)
Bump rationale: Constitution filled in from an unfilled template for the first time.
  Version 1.0.1 was explicitly specified by the project owner rather than derived by
  semantic-versioning inference (which would default an initial ratification to 1.0.0).
Modified principles: N/A (first concrete version; all 20 principles are newly defined)
Added sections:
  - Princípios Fundamentais I–XX (Segurança em Primeiro Lugar; Arquitetura Hexagonal;
    Acesso ao Banco de Dados Apenas para Leitura; MCP como uma Fronteira de Aplicação;
    Casos de Uso Explícitos; Isolamento Oracle; Defesa em Profundidade; Consultas
    Determinísticas e Limitadas; Observabilidade e Auditabilidade; Segurança Orientada
    a Testes; Testabilidade; Java Moderno; Spring Boot e Spring AI; Configuração e
    Segredos; Código Limpo e SOLID; Tratamento de Erros; Estabilidade de Contratos de
    API e Ferramentas; Documentação como Entregável; Reprodutibilidade da
    Infraestrutura; Desenvolvimento Incremental)
  - Gates de Qualidade (Build, Testes, Arquitetura, Segurança, Qualidade de Código,
    Documentação)
  - Governança
Removed sections: N/A (generic template placeholders replaced with concrete content)
Templates requiring updates:
  - .specify/templates/plan-template.md ✅ no change needed (already generic;
    "Constitution Check" gate derives from this file at plan time)
  - .specify/templates/spec-template.md ✅ no change needed (generic, no
    constitution-specific references)
  - .specify/templates/tasks-template.md ✅ no change needed (generic, no
    constitution-specific references)
  - .specify/templates/checklist-template.md ✅ no change needed (generic)
  - AGENTS.md / CLAUDE.md ✅ no change needed (managed Spec Kit pointer only,
    no embedded constitution content)
  - README.md ⚠ pending — no README.md exists yet in the repository; principle
    XVIII/XIX require one once implementation begins. Not blocking for this
    constitution amendment.
Follow-up TODOs:
  - TODO(RATIFICATION_DATE): original ratification date was not supplied by the
    project owner; must be confirmed and back-filled before the constitution is
    considered final.
-->

# Constituição do Servidor Oracle MCP

## Princípios Fundamentais

### I. Segurança em Primeiro Lugar

A segurança é um requisito arquitetônico não negociável.

O sistema DEVE tratar toda instrução SQL recebida por meio de uma ferramenta MCP como
entrada não confiável.

O sistema DEVE:

* Permitir apenas operações de leitura explicitamente autorizadas.
* Rejeitar a execução de DML, DDL, PL/SQL, comandos administrativos e execução de
  múltiplas instruções.
* O MCP PODE retornar o comando recebido como parte da resposta (ex.: para fins de
  auditoria ou depuração), mas NUNCA DEVE aplicar ou executar qualquer comando dos
  tipos DML, DDL, PL/SQL, administrativos ou de múltiplas instruções.
* Validar esquemas, tabelas e colunas de acordo com as políticas de acesso
  configuradas.
* Aplicar tempos limite de consulta configuráveis.
* Aplicar limites de tamanho de resultado configuráveis.
* Aplicar limites de tamanho de SQL configuráveis.
* Nunca expor credenciais de banco de dados, strings de conexão, rastreamentos de
  pilha ou detalhes de infraestrutura interna por meio de respostas MCP.
* Nunca armazenar credenciais de banco de dados em código-fonte ou configuração
  versionada.
* Suportar mascaramento configurável de colunas sensíveis.
* Evitar registrar dados sensíveis ou instruções SQL completas por padrão.
* Falhar de forma fechada sempre que uma decisão de segurança não puder ser
  determinada de forma confiável.

Qualquer recurso que enfraqueça essas garantias DEVE ser explicitamente justificado e
aprovado antes da implementação.

### II. Arquitetura Hexagonal

O projeto DEVE seguir a Arquitetura Hexagonal (Portas e Adaptadores).

A direção da dependência DEVE sempre apontar para o domínio e o núcleo da aplicação.

A arquitetura DEVE manter o seguinte fluxo conceitual:

```text
Adaptador MCP
    ↓
Porta de Entrada
    ↓
Serviço de Aplicação / Caso de Uso
    ↓
Porta de Saída
    ↓
Adaptador Oracle
    ↓
Banco de Dados Oracle
```

As camadas de domínio e aplicação NÃO DEVEM depender diretamente de:

* Spring Framework;
* Spring Boot;
* Spring AI;
* detalhes de implementação do MCP;
* JDBC;
* Oracle JDBC;
* infraestrutura específica de banco de dados.

Preocupações de infraestrutura e específicas de framework DEVEM permanecer dentro dos
adaptadores e módulos/pacotes de infraestrutura.

As ferramentas MCP NÃO DEVEM conter lógica de negócio ou acesso direto ao banco de
dados.

### III. Acesso ao Banco de Dados Apenas para Leitura

A versão inicial do sistema DEVE ser estritamente somente leitura.

O Servidor Oracle MCP NUNCA DEVE executar:

```text
INSERT
UPDATE
DELETE
MERGE
DROP
ALTER
TRUNCATE
CREATE
GRANT
REVOKE
COMMIT
ROLLBACK
EXECUTE
CALL
PL/SQL
```

ou operações equivalentes.

O MCP PODE retornar o texto do comando recebido em sua resposta (por exemplo, para
fins de registro, auditoria ou depuração), mas SOB NENHUMA CIRCUNSTÂNCIA DEVE
executar, aplicar, confirmar ou disparar a execução de tais comandos no banco de
dados.

O usuário do banco de dados TAMBÉM DEVE ser configurado com permissões em nível de
banco de dados apropriadas para acesso somente leitura.

A validação de SQL em nível de aplicação NÃO DEVE ser considerada um substituto para
as permissões do banco de dados Oracle.

A defesa em profundidade DEVE ser usada sempre que possível.

Qualquer capacidade futura de escrita DEVE ser tratada como um recurso arquitetônico
separado, exigindo autorização explícita, revisão de segurança e especificação.

### IV. MCP como uma Fronteira de Aplicação

MCP é uma interface externa e DEVE ser tratado como um adaptador, não como o núcleo
da aplicação.

As ferramentas MCP DEVEM:

* Ter contratos claros.
* Validar suas entradas.
* Delegar a execução aos casos de uso da aplicação.
* Retornar resultados estruturados.
* Retornar erros seguros e significativos.
* Evitar vazar detalhes de infraestrutura.

A camada MCP NÃO DEVE conter:

* código JDBC;
* lógica de execução SQL;
* detalhes de implementação específicos do Oracle;
* políticas de autorização;
* regras de negócio.

A implementação do protocolo MCP DEVE permanecer substituível sem exigir alterações
no modelo de domínio.

### V. Casos de Uso Explícitos

Toda capacidade significativa da aplicação DEVE ser representada por um caso de uso
explícito.

Os casos de uso iniciais DEVEM incluir:

```text
ListarTabelas
DescreverTabela
EncontrarColunas
ExecutarConsulta
```

Os casos de uso DEVEM ter definidos claramente:

* Entrada;
* Saída;
* Regras de validação;
* Políticas de negócio/segurança;
* Erros esperados.

Os casos de uso DEVEM depender de portas em vez de implementações de infraestrutura
concretas.

### VI. Isolamento Oracle

O comportamento específico do Oracle DEVE ser isolado atrás de portas de saída e
adaptadores.

SQL específico do Oracle, consultas de metadados, configuração JDBC e tratamento de
exceções específicas do Oracle DEVEM permanecer fora do domínio.

Exemplos de preocupações de infraestrutura incluem:

```text
ALL_TABLES
ALL_TAB_COLUMNS
ALL_CONSTRAINTS
ALL_CONS_COLUMNS
JDBC Oracle
Códigos de erro Oracle
HikariCP
JdbcTemplate
```

O núcleo da aplicação DEVE interagir com abstrações como:

```text
PortaDeExecuçãoDeConsulta
PortaDeMetadados
PortaDeRepositórioDeTabelas
```

em vez de classes específicas do Oracle.

Isso garante que o núcleo possa ser testado independentemente do Oracle e que futuros
adaptadores de banco de dados permaneçam possíveis.

### VII. Defesa em Profundidade

A segurança NÃO DEVE depender de um único mecanismo de validação.

O projeto DEVE implementar múltiplas camadas de proteção:

```text
Entrada MCP
   ↓
Validação de Entrada
   ↓
Análise / Validação de SQL
   ↓
Autorização de Esquema
   ↓
Autorização de Tabela
   ↓
Política de Consulta
   ↓
Limites de Resultado
   ↓
Tempo Limite
   ↓
Usuário Oracle Somente Leitura
   ↓
Banco de Dados Oracle
```

Nenhuma camada isolada deve ser considerada suficiente para garantir a segurança.

### VIII. Consultas Determinísticas e Limitadas

Toda consulta executada por meio do servidor MCP DEVE ter limites de recursos
previsíveis.

O sistema DEVE fornecer limites configuráveis para:

* Tamanho máximo do SQL;
* Número máximo de linhas retornadas;
* Tempo limite da consulta;
* Tempo máximo de execução;
* Uso do pool de conexões.

O servidor DEVE impedir que conjuntos de resultados não controlados consumam memória
ou recursos excessivos.

A configuração padrão DEVE favorecer a segurança em vez do acesso irrestrito ao banco
de dados.

### IX. Observabilidade e Auditabilidade

O sistema DEVE ser observável em ambientes semelhantes aos de produção.

O projeto DEVE fornecer:

* Logs de aplicação estruturados;
* Verificações de saúde;
* Métricas;
* Temporização de execução de consultas;
* Métricas de sucesso/fracasso de consultas;
* Métricas de rejeição por segurança;
* Informações de conectividade com o banco de dados;
* Visibilidade das operações MCP.

Informações sensíveis NÃO DEVEM ser expostas por meio de logs.

Os registros de auditoria DEVEM conter metadados seguros, como:

```text
timestamp
ferramenta
operação
hashDaConsulta
tempoDeExecução
quantidadeDeLinhas
sucesso
tipoDeErro
```

A instrução SQL completa NÃO DEVE ser registrada por padrão.

### X. Segurança Orientada a Testes

O comportamento crítico para a segurança DEVE ser coberto por testes automatizados.

Testes DEVEM existir, no mínimo, para:

```text
SELECT válido
SELECT com JOIN
SELECT com subconsulta
SELECT com WHERE
SELECT com ORDER BY

INSERT → rejeitado (NUNCA executado)
UPDATE → rejeitado (NUNCA executado)
DELETE → rejeitado (NUNCA executado)
MERGE → rejeitado (NUNCA executado)
DROP → rejeitado (NUNCA executado)
ALTER → rejeitado (NUNCA executado)
TRUNCATE → rejeitado (NUNCA executado)
CREATE → rejeitado (NUNCA executado)
PL/SQL → rejeitado (NUNCA executado)
Múltiplas instruções → rejeitado (NUNCA executado)

Esquema não autorizado → rejeitado
Tabela não autorizada → rejeitado
Consulta excedendo limite de tamanho → rejeitado
Consulta excedendo limite de linhas → rejeitado
Tempo limite da consulta → tratado com segurança
```

Os testes DEVEM verificar que comandos não autorizados são rejeitados ANTES de
qualquer tentativa de execução no banco de dados e que, sob nenhuma circunstância,
tais comandos são aplicados.

As regras de segurança DEVEM ser testadas independentemente do transporte MCP.

Testes de integração DEVEM verificar o fluxo completo:

```text
MCP
 ↓
Caso de Uso
 ↓
Adaptador
 ↓
Oracle
```

quando um ambiente de teste Oracle apropriado estiver disponível.

### XI. Testabilidade

A arquitetura DEVE permitir que a maioria dos testes da aplicação seja executada sem
exigir um banco de dados Oracle.

As camadas de domínio e aplicação DEVEM ser testáveis por unidade de forma
independente.

Testes de integração de infraestrutura DEVEM ser isolados dos testes unitários.

Dependências externas DEVEM ser abstraídas por meio de portas sempre que afetarem o
comportamento da aplicação.

Mocks DEVEM ser usados nas fronteiras arquitetônicas, enquanto testes de integração
DEVEM verificar o comportamento real dos adaptadores.

### XII. Java Moderno

O projeto DEVE usar Java 21.

Recursos modernos do Java DEVEM ser adotados quando melhorarem a legibilidade,
correção, manutenibilidade ou segurança.

Os recursos preferenciais incluem:

* Records;
* Pattern Matching;
* Switch Expressions;
* Sealed Classes;
* Text Blocks;
* Virtual Threads quando apropriado para cargas de trabalho com I/O intensivo.

Recursos modernos da linguagem NÃO DEVEM ser introduzidos apenas por novidade.

O projeto DEVE favorecer estruturas de dados imutáveis e limites de tipo claros.

### XIII. Spring Boot e Spring AI

O Spring Boot DEVE ser usado como framework de execução da aplicação.

O Spring AI DEVE ser usado para integração MCP em vez de implementar o protocolo MCP
manualmente quando houver suporte oficial disponível.

O código específico do framework DEVE permanecer na fronteira de
infraestrutura/adaptador.

A injeção de dependência do Spring NÃO DEVE vazar para o modelo de domínio.

O projeto DEVE usar APIs suportadas e não obsoletas sempre que possível.

As versões das dependências DEVEM ser compatíveis com Java 21 e entre si.

### XIV. Configuração e Segredos

A configuração DEVE ser externalizada.

As credenciais do banco de dados DEVEM ser fornecidas por meio de variáveis de
ambiente, gerenciamento de segredos ou configuração externa equivalente.

O repositório NÃO DEVE conter:

```text
senhas reais
credenciais de banco de dados
chaves privadas
tokens
strings de conexão de produção
```

Um `.env.example` ou configuração de exemplo equivalente DEVE ser fornecido.

A configuração DEVE distinguir entre:

```text
configuração da aplicação
políticas de segurança
configuração do banco de dados
configuração de observabilidade
```

As configurações padrão DEVEM favorecer o comportamento seguro.

### XV. Código Limpo e SOLID

O projeto DEVE seguir princípios de engenharia de software estabelecidos:

* SOLID;
* DRY;
* KISS;
* Separação de Preocupações;
* Falhe Rápido;
* Dependências explícitas;
* Alta coesão;
* Baixo acoplamento.

As classes DEVEM ter uma única responsabilidade clara.

Os métodos DEVEM permanecer pequenos e com nomes que revelam sua intenção.

Lógica de validação ou segurança duplicada DEVE ser evitada.

As exceções DEVEM representar condições de falha significativas.

Blocos genéricos `catch (Exception)` DEVEM ser evitados, a menos que haja uma razão
documentada.

### XVI. Tratamento de Erros

Os erros DEVEM ser categorizados e representados explicitamente.

A aplicação DEVE definir erros como:

```text
InvalidSqlException
UnauthorizedSchemaException
UnauthorizedTableException
QueryLimitExceededException
QueryTimeoutException
OracleQueryException
InvalidToolInputException
UnsupportedSqlCommandException
```

As respostas MCP DEVEM expor mensagens de erro seguras e acionáveis.

Para comandos não suportados (DML, DDL, PL/SQL, administrativos, múltiplas
instruções), a resposta DEVE indicar claramente que o comando foi recebido, mas NUNCA
foi executado, e DEVE retornar uma mensagem informando que o servidor opera
exclusivamente em modo somente leitura.

Detalhes internos de implementação DEVEM permanecer apenas nos logs do servidor.

Erros específicos do Oracle DEVEM ser traduzidos em erros em nível de aplicação
sempre que cruzarem a fronteira da aplicação.

### XVII. Estabilidade de Contratos de API e Ferramentas

Os contratos das ferramentas MCP DEVEM ser explícitos e documentados.

Nomes, entradas, saídas e semântica de erros das ferramentas DEVEM ser tratados como
interfaces públicas.

Alterações que quebram a compatibilidade das ferramentas MCP DEVEM exigir uma
especificação explícita e atualização da documentação.

As respostas das ferramentas DEVEM usar modelos estruturados estáveis em vez de
expor estruturas específicas de infraestrutura.

Por exemplo, a camada MCP NÃO DEVE expor:

```text
ResultSet
Connection
JdbcTemplate
SQLException
```

como parte de seu contrato público.

### XVIII. Documentação como Entregável

Toda decisão arquitetônica significativa DEVE ser documentada.

O projeto DEVE manter documentação cobrindo:

* Arquitetura;
* Ferramentas MCP;
* Modelo de segurança;
* Estratégia de validação de SQL;
* Configuração do Oracle;
* Variáveis de ambiente;
* Execução local;
* Execução com Docker;
* Testes;
* Configuração do cliente;
* Limitações conhecidas.

Diagramas de arquitetura DEVEM usar Mermaid quando apropriado.

O README DEVE ser suficiente para que um desenvolvedor não familiarizado com o
projeto possa construir e executá-lo.

### XIX. Reprodutibilidade da Infraestrutura

O projeto DEVE ser reproduzível a partir de um ambiente limpo.

Um desenvolvedor DEVE ser capaz de:

1. Clonar o repositório.
2. Configurar as variáveis de ambiente.
3. Iniciar a infraestrutura necessária.
4. Construir o projeto.
5. Executar os testes.
6. Iniciar o Servidor MCP.
7. Conectar um cliente MCP.

Docker e Docker Compose DEVEM ser usados para simplificar a execução local.

### XX. Desenvolvimento Incremental

A implementação DEVE seguir uma abordagem incremental.

Os recursos DEVEM ser implementados em fatias verticais, em vez de criar grandes
quantidades de infraestrutura não utilizada.

Cada fase de implementação DEVE deixar o projeto em um estado construível e
testável.

A sequência de desenvolvimento preferencial é:

```text
Inicialização do Projeto
        ↓
Arquitetura
        ↓
Conectividade Oracle
        ↓
Casos de Uso de Metadados
        ↓
Validação de SQL
        ↓
Executar Consulta
        ↓
Ferramentas MCP
        ↓
Políticas de Segurança
        ↓
Observabilidade
        ↓
Testes de Integração
        ↓
Docker
        ↓
Documentação
```

Todo recurso concluído DEVE ter testes automatizados apropriados.

## Gates de Qualidade

Cada alteração DEVE satisfazer os seguintes gates de qualidade antes de ser
considerada concluída:

### Build

```bash
mvn clean verify
```

DEVE ser bem-sucedido sem erros de compilação.

### Testes

Todos os testes automatizados DEVEM passar.

Testes críticos para a segurança DEVEM estar presentes antes da implementação da
funcionalidade que executa SQL.

Os testes DEVEM verificar explicitamente que comandos DML, DDL, PL/SQL,
administrativos e de múltiplas instruções são rejeitados e NUNCA executados.

### Arquitetura

A implementação DEVE preservar:

```text
MCP → Aplicação → Portas → Adaptadores → Oracle
```

Nenhum atalho pode contornar a camada de aplicação.

### Segurança

Nenhum recurso pode introduzir um caminho não validado para a execução Oracle.

É terminantemente proibido que qualquer comando DML, DDL, PL/SQL, administrativo ou
de múltiplas instruções seja executado no banco de dados, independentemente da fonte
ou contexto.

### Qualidade de Código

A implementação DEVE evitar:

* código morto;
* lógica duplicada;
* abstrações desnecessárias;
* APIs obsoletas;
* credenciais codificadas;
* vazamento de infraestrutura para o domínio.

### Documentação

Alterações nas ferramentas MCP públicas, configuração, políticas de segurança ou
arquitetura DEVEM atualizar a documentação relevante.

## Governança

Esta constituição é o documento de governança técnica de mais alto nível para o
projeto.

Todas as especificações, planos de implementação, tarefas e código DEVEM estar em
conformidade com estes princípios.

Quando uma implementação proposta entrar em conflito com esta constituição, o
conflito DEVE ser identificado e resolvido explicitamente antes da implementação.

Qualquer emenda a esta constituição DEVE:

1. Descrever claramente a motivação.
2. Identificar os princípios afetados.
3. Explicar o impacto arquitetônico.
4. Atualizar a documentação afetada.
5. Garantir que as garantias de segurança existentes não sejam enfraquecidas sem
   justificativa explícita.

O versionamento da constituição segue o versionamento semântico:

* MAJOR: remoções ou redefinições de princípios/governança incompatíveis com
  versões anteriores.
* MINOR: adição de um novo princípio ou expansão material de uma orientação
  existente.
* PATCH: esclarecimentos, correções de redação ou refinamentos não semânticos.

Detalhes práticos de implementação pertencem a especificações e planos, não a esta
constituição.

A constituição define **o que deve ser sempre verdadeiro**.

As especificações definem **o que o sistema deve fazer**.

Os planos definem **como o recurso será implementado**.

As tarefas definem **o trabalho concreto necessário**.

**Tecnologia Primária:** Java 21 · **Framework:** Spring Boot + Spring AI ·
**Arquitetura:** Arquitetura Hexagonal · **Banco de Dados:** Oracle Database ·
**Protocolo de Integração:** Model Context Protocol (MCP)

**Version**: 1.0.1 | **Ratified**: TODO(RATIFICATION_DATE): data de ratificação original não informada | **Last Amended**: 2026-08-27
