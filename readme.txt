Desarrollar una plataforma bancaria inteligente que permita gestionar cuentas, clientes y transacciones financieras, detectar operaciones sospechosas y explicar mediante agentes de inteligencia artificial los motivos por los que una transacción ha sido marcada como potencialmente fraudulenta.

La plataforma combinará un backend financiero desarrollado en Java y Spring Boot con un servicio independiente de inteligencia artificial en Python, FastAPI y LangGraph.

Los agentes podrán consultar herramientas bancarias mediante servidores MCP implementados con FastMCP, recuperar documentación mediante RAG y generar explicaciones fundamentadas sobre las alertas detectadas.

La plataforma tendrá una arquitectura multi-tenant para soportar distintas entidades financieras, con aislamiento de datos, usuarios, configuraciones y permisos.

2. Objetivos principales

Construir un backend financiero con arquitectura modular.

Implementar un sistema de análisis y detección de transacciones sospechosas.

Desarrollar agentes IA capaces de investigar y explicar alertas.

Implementar workflows de agentes con LangGraph.

Exponer herramientas bancarias mediante MCP.

Integrar diferentes modelos mediante LiteLLM y Vertex AI.

Implementar RAG sobre políticas y documentación financiera.

Incorporar observabilidad y evaluación de agentes.

Diseñar una arquitectura multi-tenant segura.

Desplegar la solución en GCP mediante infraestructura como código.

3. Stack tecnológico

Backend financiero

Java.

Spring Boot.

Spring Security.

Spring Data JPA.

PostgreSQL.

REST APIs.

Apigee X.

Inteligencia artificial

Python.

FastAPI.

LangGraph.

FastMCP.

LiteLLM.

Vertex AI / Gemini.

Vertex AI Embeddings.

Weaviate.

MongoDB.

Opik.

Infraestructura y DevOps

GCP.

Docker.

Terraform.

GitHub Actions.

GitHub Releases.

release-please.

Jira.

Comunicación en tiempo real

Server-Sent Events (SSE).

4. Arquitectura funcional

La solución estará dividida en los siguientes módulos:

A. Financial Core

Responsable de la lógica bancaria y las operaciones financieras.

Funcionalidades:

Registro y administración de clientes.

Gestión de cuentas bancarias.

Consulta de saldos.

Registro de transacciones.

Historial de movimientos.

Clasificación de transacciones.

Gestión de alertas.

Consulta de operaciones sospechosas.

B. Fraud Detection Engine

Motor de detección de operaciones sospechosas.

Funcionalidades:

Evaluación de reglas de riesgo.

Identificación de patrones anómalos.

Clasificación de alertas.

Asignación de niveles de riesgo.

Generación de casos para investigación.

La detección inicial deberá utilizar reglas deterministas y, opcionalmente, modelos de scoring. Los agentes IA se encargarán de investigar y explicar los resultados, no de sustituir los controles financieros.

C. AI Agent Service

Servicio independiente desarrollado con Python y FastAPI.

Implementará LangGraph para coordinar los siguientes agentes:

Transaction Analysis Agent: analiza las características de una transacción.

Risk Assessment Agent: consulta indicadores y reglas de riesgo.

Policy Research Agent: recupera políticas mediante RAG.

Customer Context Agent: consulta información contextual del cliente.

Fraud Explanation Agent: genera una explicación fundamentada.

Supervisor Agent: coordina el workflow y consolida los resultados.

D. MCP Tool Layer

Implementar servidores MCP con FastMCP para exponer herramientas controladas:

get_transaction

get_customer_profile

get_account_information

get_transaction_history

get_fraud_alert

search_financial_policies

retrieve_case_information

generate_risk_report

Los agentes no accederán directamente a las bases de datos financieras. Utilizarán herramientas autorizadas y contratos definidos.

E. RAG Engine

Utilizar Weaviate para almacenar embeddings y realizar búsquedas semánticas e híbridas sobre:

Políticas antifraude.

Manuales de procedimientos.

Normativas financieras de ejemplo.

Documentación de operaciones.

Protocolos de investigación.

MongoDB almacenará expedientes, contexto de casos y documentos asociados.

F. LLM Gateway

Implementar LiteLLM como punto centralizado de acceso a modelos.

Vertex AI proporcionará:

Modelos Gemini para razonamiento y generación.

Modelos de embeddings.

Integración con otros modelos cuando sea necesario.

G. Observability & Evaluation

Integrar Opik para:

Registrar trazas de LangGraph.

Observar llamadas a modelos.

Medir latencia y consumo.

Evaluar calidad de explicaciones.

Registrar errores y ejecuciones.

Implementar evaluaciones automáticas.

5. Arquitectura multi-tenant

La plataforma deberá soportar múltiples entidades financieras.

Cada tenant tendrá:

Identificador único.

Usuarios y roles.

Clientes y cuentas.

Transacciones.

Alertas.

Expedientes.

Documentación.

Configuraciones de IA.

Límites de consumo.

Requisitos:

Aislamiento de datos por tenant.

Autorización por roles y permisos.

Validación del tenant en cada operación.

Separación de contextos de ejecución.

Aislamiento de documentos y búsquedas vectoriales.

Registro de auditoría.

Protección frente a accesos cruzados.

6. Funcionalidades principales

Caso de uso principal: investigación de fraude

Un analista selecciona una transacción marcada como sospechosa y solicita una explicación.

El sistema deberá:

Recuperar los datos de la transacción.

Consultar el historial del cliente.

Analizar las reglas que generaron la alerta.

Recuperar las políticas financieras relacionadas.

Coordinar los agentes mediante LangGraph.

Generar una explicación con evidencias.

Presentar los factores de riesgo.

Registrar el resultado en el expediente.

Permitir la revisión y aprobación humana.

Ejemplo de resultado:

Transacción investigada.

Motivos de alerta.

Indicadores de riesgo.

Historial relacionado.

Políticas aplicables.

Evidencias recuperadas.

Nivel de confianza de la explicación.

Recomendación de revisión.

El agente deberá abstenerse de generar conclusiones cuando no disponga de evidencia suficiente.

7. Tiempo real con SSE

Implementar endpoints SSE para comunicar el progreso de las investigaciones.

Ejemplo de eventos:

investigation_started

transaction_retrieved

risk_assessment_completed

policy_search_completed

agent_execution_started

explanation_generated

investigation_completed

investigation_failed

El frontend deberá visualizar el avance de la investigación sin necesidad de realizar polling continuo.

8. API Management

Utilizar Apigee X para exponer y proteger las APIs del backend financiero.

Implementar:

Autenticación y autorización.

Validación de tokens.

Rate limiting.

Gestión de cuotas.

Versionado de APIs.

Políticas de seguridad.

Logging y control del tráfico.

9. Infraestructura y despliegue

Desplegar los servicios en GCP mediante Terraform.

Contemplar:

Servicios de backend.

Servicio de agentes.

Servidores MCP.

Bases de datos.

Almacenamiento documental.

Secret Manager.

Redes y permisos.

Monitorización.

Utilizar Docker para empaquetar los servicios y GitHub Actions para automatizar los procesos de integración y despliegue.

Integrar release-please para gestionar versiones, changelogs y releases.

10. Testing y calidad

Implementar:

Tests unitarios de Spring Boot.

Tests de integración.

Tests de APIs.

Tests de herramientas MCP.

Tests de workflows LangGraph.

Evaluación de respuestas IA.

Tests de aislamiento multi-tenant.

Tests de autorización.

Tests de recuperación ante errores.

Tests de streaming SSE.

Crear un dataset sintético de transacciones fraudulentas y legítimas para reproducir escenarios de evaluación.

11. Entregables

Repositorio documentado.

Diagrama de arquitectura.

Backend financiero funcional.

Servicio de agentes IA.

Servidores MCP.

Pipeline RAG.

Arquitectura multi-tenant.

Integración con Vertex AI y LiteLLM.

Instrumentación de Opik.

APIs protegidas mediante Apigee X.

Despliegue reproducible con Terraform.

Dockerfiles y CI/CD.

Suite de pruebas.

Documentación técnica y ejemplos de uso.

12. Criterios de aceptación

El proyecto se considerará funcional cuando:

Sea posible crear y consultar clientes, cuentas y transacciones.

El motor de reglas pueda generar alertas reproducibles.

Un agente pueda investigar una alerta utilizando herramientas MCP.

LangGraph coordine los distintos pasos del análisis.

Vertex AI pueda proporcionar modelos a través de LiteLLM.

Weaviate recupere documentación relevante.

MongoDB almacene expedientes.

Opik registre las ejecuciones.

SSE transmita el progreso al cliente.

Los tenants no puedan acceder a información de otras entidades.

El despliegue pueda reproducirse mediante Terraform.

Los workflows de CI/CD ejecuten las pruebas y validaciones.

Resultado esperado: una plataforma financiera de demostración que evidencie competencias en backend empresarial, arquitectura distribuida, AI Engineering, RAG, MCP, cloud, seguridad y DevOps.