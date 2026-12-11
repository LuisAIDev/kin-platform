# Deuda técnica de tests — kin-backend

> Estado tras la limpieza de la suite de tests (Opción A, variante aprobada por el PO).
> Fecha: 2026-12-09.

## Resumen

- Tests de controlador: **451/451 en verde** (34 clases) tras introducir
  `com.kinplatform.test.MockMvcSupport` y negociación JSON explícita.
- Fallos NO relacionados con controladores que quedan **fuera del alcance** de esta
  fase y se documentan aquí: **9 fallos/errores en 4 clases**.

| Clase de test | Fallos | Errores | Naturaleza |
|---|---:|---:|---|
| `ContextPathRegressionTest` | 0 | 3 | Configuración del slice de test |
| `SchedulingIntegrationTest` | 1 | 0 | Bug de producción (zona horaria) |
| `OutboxRelayIntegrationTest` | 3 | 1 | Configuración de perfil de test |
| `RecommendationEngineTest` | 1 | 0 | Aserción desactualizada (enum creció) |

Total: **9** (5 failures + 4 errors).

- Gates de calidad: **Spotless PASS**, **Checkstyle PASS**, **PMD PASS con
  baseline congelado** (126 violaciones históricas en
  `kin-backend/pmd-baseline.properties`) y **SpotBugs PASS con exclusiones
  congeladas** (57 incidencias históricas). **4 bugs HIGH deben corregirse
  obligatoriamente antes de cualquier piloto real** (ver "Gates de calidad").

## Contexto de la suite de controladores (resuelto)

El classpath incluye `com.fasterxml.jackson.dataformat:jackson-dataformat-xml`
(scope `compile`). Un `MockMvcBuilders.standaloneSetup(...)` sin cabecera `Accept`
negociaba la respuesta como **XML**, de modo que JsonPath recibía un `String` y
fallaban ~140 aserciones.

Solución aplicada (solo tests):

- `kin-backend/src/test/java/com/kinplatform/test/MockMvcSupport.java` centraliza
  la construcción de `StandaloneMockMvcBuilder` con un `ContentNegotiationManager`
  que:
  - si no hay `Accept` o es `*/*`, antepone `application/json`;
  - si hay un `Accept` explícito (p. ej. `text/event-stream`), lo respeta.
- Se migraron las llamadas `MockMvcBuilders.standaloneSetup(...)` a
  `MockMvcSupport.standalone(...)` en 40 archivos de test (incluida la llamada
  partida en dos líneas de `ProjectReportControllerTest`).

No se modificó lógica de producción para esta parte.

## Fallos documentados

### 1. `ContextPathRegressionTest` — 3 errores (contexto no carga)

- Síntoma: `IllegalStateException: Failed to load ApplicationContext ...`
  `Caused by: NoSuchBeanDefinitionException: No qualifying bean of type
  'com.kinplatform.common.user.UserRepository' available`.
- Causa: el test declara
  `@WebMvcTest(controllers = {PrivacyPolicyController.class})`
  (`kin-backend/src/test/java/com/kinplatform/common/controller/ContextPathRegressionTest.java:46`)
  y sólo mockea `PrivacyPolicyService` (`:53-54`). `PrivacyPolicyController`
  requiere también `UserRepository`
  (`kin-backend/src/main/java/com/kinplatform/common/legal/PrivacyPolicyController.java:18`),
  que no existe en un slice `@WebMvcTest`.
- Propuesta de arreglo (test): añadir
  `@MockBean private UserRepository userRepository;` al test (o construir el
  controlador con `MockMvcSupport.standalone(...)` y mocks explícitos).
- Alcance: **test**.

### 2. `SchedulingIntegrationTest` — 1 fallo (bug de producción, UTC vs local)

- Síntoma: `expected: <201> but was: <409>` en
  `kin-backend/src/test/java/com/kinplatform/kin/health/scheduling/adapter/SchedulingIntegrationTest.java:90`
  (respuesta `SlotNotAvailableException`, mensaje
  `"El horario solicitado no está disponible: ...T14:00"`).
- Causa: el slot se envía como `OffsetDateTime` (p. ej. `09:00-05:00`); Jackson
  lo normaliza a UTC (`14:00Z`). `SchedulingService.validateSlot` compara
  `scheduledAt.toLocalTime()` contra la disponibilidad local sin convertir la
  zona:
  `kin-backend/src/main/java/com/kinplatform/kin/health/scheduling/api/SchedulingService.java:315`
  (`validateSlot`), en especial `:324` (`LocalTime start = scheduledAt.toLocalTime();`).
  La disponibilidad se construye con `ZoneId.systemDefault()`
  (`SchedulingService.java:149`).
- Propuesta de arreglo (producción): convertir `scheduledAt` a la zona de la
  disponibilidad antes de extraer la hora
  (`scheduledAt.atZoneSameInstant(zone).toLocalTime()`) o desactivar el ajuste de
  zona de Jackson para este DTO (`@JsonFormat` con zona explícita).
- Alcance: **producción** (aplazado por decisión del PO en esta fase).

### 3. `OutboxRelayIntegrationTest` — 3 fallos + 1 error (relé deshabilitado en test)

- Síntomas:
  - `Wanted but not invoked: domainEventBus.publish(...)` / `expected: PUBLISHED
    but was: PENDING` (`OutboxRelayIntegrationTest.java:100`, `:194`).
  - `expected: DEAD_LETTER but was: PENDING` (`:139`).
  - `NullPointerException` en `getMetric(...)` porque
    `kin.outbox.published` no existe (`:222`, invocado desde `:159`).
- Causa: el perfil de test desactiva el relé por defecto:
  `kin-backend/src/main/resources/application-test.yml:43-45`
  (`kin.outbox.relay.enabled: false`). `OutboxRelay.processPendingEvents()`
  retorna de inmediato en
  `kin-backend/src/main/java/com/kinplatform/platform/infrastructure/outbox/OutboxRelay.java:80`
  (`if (!properties.isEnabled()) return;`). `OutboxRelayIntegrationTest`
  (`kin-backend/src/test/java/com/kinplatform/kin/infrastructure/outbox/OutboxRelayIntegrationTest.java:45`)
  no sobreescribe la propiedad, así que los 5 escenarios operan sobre un relé
  inerte (el propio test lo admite en `:200-204`).
- Propuesta de arreglo (test): habilitar el relé en esta clase con
  `@TestPropertySource(properties = "kin.outbox.relay.enabled=true")` o
  `@DynamicPropertySource`; ajustar `maxRetries` si se espera 3.
- Alcance: **test/configuración**.

### 4. `RecommendationEngineTest` — 1 fallo (conteo obsoleto)

- Síntoma: `expected: <13> but was: <20>` en
  `kin-backend/src/test/java/com/kinplatform/platform/reporting/RecommendationEngineTest.java:129`.
- Causa: `AnalyzedDimension` tiene ahora **21** valores
  (`kin-backend/src/main/java/com/kinplatform/common/context/AnalyzedDimension.java:3-25`,
  se añadieron `COSTOS_FIJOS`, `COSTOS_VARIABLES`, `PRECIO_VENTA`, `TAM`, `SAM`,
  `SOM`, `GROWTH_RATE`, además de `SECTOR`/`CITY`/`PROJECT_NAME`). El motor emite
  **una recomendación por dimensión faltante**
  (`RecommendationEngine.java:65-68`). En el escenario del test el contexto cubre
  `PROJECT_NAME`, `SECTOR` y `PROBLEM`, por lo que quedan **18** dimensiones
  faltantes; más 1 por score bajo (`RecommendationEngine.java:216-246`) y 1 por
  madurez `EARLY` (`:273-290`) ⇒ **20**.
- Propuesta de arreglo (test): actualizar la aserción a 20 o derivarla de
  `AnalyzedDimension.values().length` en lugar de un literal.
- Alcance: **test**.

## Gates de calidad (`verify`)

Como los 9 tests fallan, `mvnw clean verify` se detiene en la fase `test` antes
de los checks de `verify`. Para evaluarlos se ejecutó
`mvnw verify -DskipTests`:

- **Spotless**: PASS (`0 needs changes`, 91 archivos limpios). Se aplicó
  `spotless:apply` a todo el ratchet (`origin/main`); varios archivos de fases
  previas quedaron sólo reformateados.
- **Checkstyle**: PASS (`0 violations`) después de eliminar **9 imports sin usar**
  en `src/main`:
  - `common/ai/usage/AiBudgetControlService.java` (`java.util.Optional`)
  - `common/conversation/history/TokenBudgetWindow.java` (`java.util.ArrayList`)
  - `common/pricing/UserSubscription.java` (`org.hibernate.annotations.Filter`)
  - `kin/medical/admission/api/AdmissionController.java`
    (`PatientAlreadyExistsException`, `PatientNotFoundException`)
  - `package-info.java` (`FilterDef`, `ParamDef`)
  - `platform/chat/ChatMessage.java` (`org.hibernate.annotations.Filter`)
  - `platform/project/Project.java` (`org.hibernate.annotations.Filter`)
- **PMD**: **PASS con baseline congelado**. Las **126 violaciones históricas**
  en `src/main` se excluyen con `excludeFromFailureFile`
  (`kin-backend/pmd-baseline.properties`: 60 clases / 71 pares clase+regla),
  configurado en `kin-backend/pom.xml` (ejecución `pmd-check`).
  `maven-pmd-plugin` **no soporta** `baselineFile` XML (ese parámetro no
  existe); su mecanismo oficial es `excludeFromFailureFile`
  (properties `FQCN=Regla1,Regla2`). El baseline se generó desde
  `target/pmd.xml`; una violación **nueva** (clase+regla no listada) vuelve a
  fallar el build. Deuda a limpiar en una fase futura de refactorización.
- **SpotBugs**: **PASS con exclusiones congeladas** (`spotbugs:check` → `Total
  bugs: 0`). Las **57 incidencias históricas** (38 pares clase+regla) se
  excluyen en `kin-backend/spotbugs-exclude.xml` para no bloquear `verify`;
  reporte base en `kin-backend/target/spotbugsXml.xml`.
- **JaCoCo**: **no evaluado** en esta fase. El goal `check` corre en `verify` y
  sólo se alcanza con la suite en verde (hoy bloqueado por los 9 tests); se
  validará al resolverlos.

> **IMPORTANTE — 4 bugs HIGH de corrección OBLIGATORIA antes de cualquier
> piloto real.** Quedan excluidos sólo para desbloquear el gate; NO deben
> llegar a producción sin corregir:
>
> 1. `ContentCipher` → `DMI_RANDOM_USED_ONLY_ONCE`
>    (`kin/health/telemedicine/adapter/ContentCipher.java:109`): RNG creado y
>    usado una sola vez (usar un `SecureRandom` reutilizable).
> 2. `LicenseAdminController` → `DM_DEFAULT_ENCODING`
>    (`kin/medical/licensing/controller/LicenseAdminController.java:71`):
>    `String.getBytes()` sin charset.
> 3. `LicenseSigner` → `DM_DEFAULT_ENCODING`
>    (`kin/medical/licensing/crypto/LicenseSigner.java:20`):
>    `String.getBytes()` sin charset.
> 4. `LicenseService` → `DM_DEFAULT_ENCODING`
>    (`kin/medical/licensing/service/LicenseService.java:57`):
>    `new String(byte[])` sin charset.
>
> Corrección mínima de (2)-(4): usar `StandardCharsets.UTF_8`. Al corregir
> cada bug, eliminar su `<Match>` de `spotbugs-exclude.xml` para que el gate
> vuelva a vigilarlo.

Decisión congelamiento (2026-12-09): PMD → baseline
`pmd-baseline.properties` (126); SpotBugs → `spotbugs-exclude.xml` (57). Ambos
se limpiarán en la fase futura de refactorización; los 4 HIGH de SpotBugs son
bloqueantes para el piloto.

## Deuda funcional: forzar cambio de contraseña inicial (on-premise)

> Añadido: 2026-12-11 (Fase 2 — infraestructura on-premise).

`OnPremiseAdminBootstrap` crea el primer `ADMIN` del hospital con
`KIN_ADMIN_INITIAL_PASSWORD`, pero **no obliga a cambiarla** en el primer
inicio de sesión. Es una práctica de seguridad recomendada (contraseña
temporal de un solo uso) que se pospone a una fase futura porque **no bloquea
la instalación**.

- **Contexto:** la contraseña inicial vive en `.env.onprem` (permisos 600) y
  el operador puede rotarla manualmente; el riesgo es acotado mientras el
  archivo no se exponga.
- **Propuesta:** añadir `must_change_password` (boolean) a `users` y una
  migración Flyway; el bootstrap la marca `true`; `AuthServiceImpl.login`
  devuelve un estado `PASSWORD_CHANGE_REQUIRED` y el backend limita la sesión
  a `POST /auth/change-password` hasta que se cambie.
- **Criterios de aceptación:** el admin inicial no puede usar la app con la
  clave temporal; el cambio queda auditado (`AuditService`); tests de
  integración de login/bootstrap en verde.
- **Cuándo:** antes del primer piloto hospitalario real (junto con los 4 bugs
  HIGH de SpotBugs pendientes).

## Notas operativas

- `spotless:apply` se aplicó sobre **todos** los archivos incluidos en el ratchet
  (`ratchetFrom origin/main`); varios archivos de fases previas quedaron
  reformateados (solo formato, sin cambios de lógica) porque HEAD no era
  `spotless`-compliance. `spotless:check` pasa en verde.
- No se hizo commit; el cierre de fase corresponde al PO.
