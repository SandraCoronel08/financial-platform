# Financial Platform

Plataforma bancaria multi-tenant de demostración: gestiona clientes, cuentas y transacciones, detecta operaciones sospechosas con reglas y usa agentes de IA para investigar y explicar las alertas.

La especificación completa (casos de uso, entregables, criterios de aceptación) está en `readme.txt`.

**Estado:** existen `backend/` (clientes, cuentas, transacciones y motor de fraude) y `mcp-server/` (cinco herramientas de lectura). El resto describe el diseño objetivo, no lo implementado. Al crear cada servicio, agregar acá su ruta y sus comandos de build, test y ejecución.

## Backend (`backend/`)

Java 25, Spring Boot 4.2, Maven (con wrapper), Flyway y Testcontainers. Requiere `JAVA_HOME` apuntando a un JDK 25 y Docker en marcha. Desde `backend/`:

| Acción | Comando |
|---|---|
| Compilar y ejecutar todos los tests | `./mvnw verify` |
| Un solo test | `./mvnw test -Dtest=RowLevelSecurityTest` |
| Ejecución local, con PostgreSQL efímero y tokens de prueba en la consola | `./mvnw spring-boot:test-run` |

Fuera de la ejecución local, la configuración llega por variables de entorno; ver `src/main/resources/application.yaml`.

Reglas al modificarlo:

- **Tablas nuevas:** llevan `tenant_id`, clave primaria y foráneas compuestas con `tenant_id`, RLS con `ENABLE` y `FORCE`, una política y permisos mínimos para el rol de la aplicación. `RowLevelSecurityTest` falla si falta RLS.
- **Entidades nuevas:** extienden `TenantEntity`.
- **Tenant:** sale solo del token (claim `tenant_id`), nunca de un header, la URL o el body. `TenantContext` se abre antes de iniciar la transacción y no se propaga a otros hilos.
- **Permisos del token:** además del rol, leer exige `bank:read` y escribir `bank:write`. Solo se aceptan tokens emitidos para el backend (claim `aud`).
- **Agentes:** entran con la identidad del analista y un token sin `bank:write`. Solo pueden usar endpoints con `@AgentReadable`, que audita cada consulta. No anotar listados ni endpoints que modifiquen datos.
- **Roles de base de datos:** la aplicación usa un rol sin privilegios, distinto del dueño de las tablas que ejecuta Flyway. No arranca si su rol ignora RLS.
- **Saldo:** se modifica solo con la cuenta bloqueada (`AccountService.lock`). Las transacciones y la auditoría son inmutables.
- **Migraciones:** no editar una ya aplicada; agregar otra.

### Motor de fraude (`fraud/`)

Cada movimiento se evalúa al registrarse, en su misma transacción. Una alerta marca la operación para revisión, no la bloquea.

- **Reglas (`RuleEngine`):** deterministas y sin estado. Comparan contra la actividad previa de la misma cuenta, con ventanas que parten de `occurredAt` y nunca del reloj.
- **Evidencia:** cada señal guarda lo observado y los umbrales aplicados. Riesgo y evidencia son inmutables; de una alerta solo cambia la revisión.
- **Umbrales:** por tenant y moneda, con valores por defecto en `FraudThresholds`. Sin `structuringLimit`, la regla de fraccionamiento no se evalúa.
- **Roles:** `OPERATOR` registra movimientos y `ANALYST` revisa alertas; `ADMIN` hace ambas cosas y ajusta umbrales.
- **Al cambiar o agregar una regla:** cubrir sus límites en `RuleEngineTest` y sumar escenarios legítimos y fraudulentos a `src/test/resources/fraud/scenarios.csv`.

## Servidor MCP (`mcp-server/`)

Python 3.14, `uv` y FastMCP. Da a los agentes acceso de solo lectura a la API de Java; no se conecta a ninguna base de datos. Desde `mcp-server/`:

| Acción | Comando |
|---|---|
| Instalar dependencias | `uv sync` |
| Tests, con backend y emisor simulados | `uv run pytest` |
| Estilo | `uv run ruff check .` y `uv run ruff format .` |
| Ejecución | `uv run python -m financial_mcp`; variables en `config.py` |

El recorrido completo (`uv run pytest -m e2e`) necesita antes `docker compose up -d` en la raíz, que inicia Keycloak, y `./mvnw spring-boot:test-run -Dspring-boot.run.profiles=keycloak` en `backend/`.

- **Identidad:** el servidor acepta solo tokens emitidos para él (`aud` `mcp-server`, permiso `mcp:use`) y los cambia en Keycloak por otro para el backend, del mismo usuario y con solo `bank:read`. Nunca reenvía el token recibido.
- **Tenant:** ninguna herramienta lo recibe como parámetro.
- **Contratos (`contracts.py`):** cada herramienta declara los campos que expone. Los datos personales van enmascarados y el texto de terceros, en `UntrustedText`.
- **Errores:** distinguir `NOT_FOUND`, `ACCESS_DENIED` y `SERVICE_UNAVAILABLE`. Un fallo técnico nunca se presenta como falta de evidencia.
- **Herramienta nueva sobre el backend:** requiere un endpoint con `@AgentReadable` y sumarla a `CALLS` en `test_tools.py`.
- **`keycloak/realm.json`:** solo para desarrollo local. `tenant_id` solo lo edita un administrador; si un usuario pudiera cambiarlo, elegiría su entidad.

## Stack

| Área | Tecnologías |
|---|---|
| Backend financiero | Java, Spring Boot, Spring Security, Spring Data JPA, PostgreSQL, REST |
| Identidad | Keycloak |
| API management | Apigee X |
| Servicio de IA | Python, FastAPI, LangGraph, FastMCP |
| Modelos | LiteLLM como gateway; Vertex AI (Gemini y embeddings) |
| Datos de IA | Weaviate (vectores), MongoDB (expedientes) |
| Observabilidad de IA | Opik |
| Tiempo real | Server-Sent Events (SSE) |
| Infraestructura | GCP, Docker, Terraform, Secret Manager |
| CI/CD y gestión | GitHub Actions, GitHub Releases, release-please, Jira |

## Arquitectura

Dos servicios independientes: el backend financiero (Java) y el servicio de agentes (Python). Se comunican mediante herramientas MCP con contratos definidos.

| Módulo | Responsabilidad |
|---|---|
| Financial Core | Clientes, cuentas, saldos, transacciones, movimientos y gestión de alertas |
| Fraud Detection Engine | Reglas de riesgo deterministas (scoring opcional), patrones anómalos, niveles de riesgo y generación de casos |
| AI Agent Service | Workflow de LangGraph que investiga y explica alertas |
| MCP Tool Layer | Único acceso de los agentes a los datos bancarios |
| RAG Engine | Búsqueda semántica e híbrida en Weaviate sobre políticas, manuales, normativas y protocolos |
| LLM Gateway | LiteLLM, punto único de acceso a modelos |
| Observability & Evaluation | Trazas, latencia, consumo, errores y evaluación de explicaciones en Opik |

**Agentes:** Supervisor (coordina y consolida), Transaction Analysis, Risk Assessment, Policy Research (RAG), Customer Context y Fraud Explanation.

**Herramientas MCP:** `get_transaction`, `get_customer_profile`, `get_account_information`, `get_transaction_history`, `get_fraud_alert`, `search_financial_policies`, `retrieve_case_information`, `generate_risk_report`.

### Flujo de investigación

1. El motor de reglas marca una transacción y genera la alerta.
2. Un analista pide una explicación.
3. LangGraph coordina a los agentes, que obtienen por MCP la transacción, el historial, las reglas activadas y las políticas relacionadas.
4. Se genera una explicación con evidencias, factores de riesgo, nivel de confianza y recomendación de revisión.
5. El resultado se registra en el expediente (MongoDB).
6. Una persona lo revisa y aprueba.

El progreso se transmite por SSE, sin polling: `investigation_started`, `transaction_retrieved`, `risk_assessment_completed`, `policy_search_completed`, `agent_execution_started`, `explanation_generated`, `investigation_completed`, `investigation_failed`.

### Multi-tenancy

- En PostgreSQL, aislamiento por fila: `tenant_id` en cada tabla y Row-Level Security.
- Validar el tenant y los permisos del usuario en cada operación, también en las herramientas MCP.
- Aislar por tenant los datos, los documentos, las búsquedas vectoriales y los contextos de ejecución de los agentes.
- Cada tenant tiene su propia configuración de IA y sus límites de consumo.
- Registrar auditoría y cubrir el acceso cruzado entre tenants con tests.

## Límites de la IA

Estos límites se aplican a los agentes de la plataforma. No relajarlos sin acuerdo explícito.

- **No sustituyen los controles financieros.** La detección inicial es de las reglas deterministas y, opcionalmente, del scoring. Los agentes solo investigan y explican.
- **No acceden directamente a las bases de datos financieras.** Solo usan herramientas MCP autorizadas.
- **No concluyen sin evidencia suficiente.** En ese caso deben abstenerse e indicarlo.
- **Fundamentan sus explicaciones** en las evidencias recuperadas e informan un nivel de confianza.
- **No tienen la última palabra.** Recomiendan; una persona revisa y aprueba.
- **No cruzan tenants**, ni en datos, ni en documentos, ni en contexto.
- **Llaman a los modelos solo a través de LiteLLM**, y cada ejecución queda trazada en Opik.

## Testing

- Backend: tests unitarios, de integración, de APIs y de autorización.
- IA: tests de herramientas MCP y de workflows LangGraph, y evaluación de respuestas.
- Transversales: aislamiento multi-tenant, recuperación ante errores y streaming SSE.
- Usar un dataset sintético de transacciones fraudulentas y legítimas, nunca datos reales de clientes.
- Las alertas del motor de reglas deben ser reproducibles: misma entrada, misma alerta.

## Sin definir

La especificación no cubre estos puntos. Consultar antes de asumirlos:

- Despliegue y configuración de Keycloak fuera del entorno local.
- Tecnología del frontend.
- Carpetas del repositorio fuera de `backend/`, `mcp-server/` y `keycloak/`.
- Mecanismo de aislamiento por tenant en MongoDB y Weaviate.
- Qué componente escribe el resultado en el expediente: ninguna herramienta MCP listada lo hace de forma explícita.
