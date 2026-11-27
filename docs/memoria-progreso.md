 Memoria de Progreso — Senior Cloud Architect Serverless

## Propósito del proyecto (revisado el 22-11-2026)
Sistema de gestión escolar (alumnos, cursos, asignaturas, matrículas y avisos masivos del
profesor), basado en el dominio del curso "Microservicios con Spring Cloud y Angular" pero
**sin el dominio de exámenes** (preguntas y respuestas), reimplementado en clave 100%
serverless AWS (Lambda, API Gateway, DynamoDB, S3, Cognito, SNS, SQS, SES) con Java + Maven,
y frontend Angular apuntando a API Gateway.

El propósito original (Fase 0) incluía exámenes, preguntas y respuestas de los alumnos; se
reabrió por decisión de José como cliente el 22-11-2026 (ver «Cambio de alcance»).

## Fase actual
Fase: 3 (Asignaturas) — **Día 1 cerrado y verificado en AWS el 27-11-2026**.
Fase 2 (Cursos) cerrada; cambio de alcance aprobado el 22-11-2026.
Siguiente: **Fase 3, Día 2** — módulo Maven `subjects-service` (pendiente del Día 1) y
dominio `Subject` con TDD — a confirmar con «continuar».

## Cambio de alcance (22-11-2026, decisión de José como cliente)
- **Se elimina** el dominio de exámenes: preguntas, respuestas y la corrección con IA de
  respuestas. Desaparecen las antiguas Fases 3 (Exámenes/Preguntas), 4 (Respuestas) y 4B
  (corrección asistida con Bedrock + SQS + Step Functions). Esto contradice el «propósito de
  negocio ya decidido» de las instrucciones del Project y el temario del curso; se toma como
  decisión nueva de José.
- **Se mantiene** la gestión de alumnos, cursos, asignaturas y matrículas.
- **Se añade** que el profesor pueda enviar avisos masivos a los inscritos en un curso o
  asignatura (por ejemplo «hoy no hay clase» o «entregar este trabajo»).
- **Modelo de matrícula: «escuela»** (decidido por José «por no rehacer todo lo hecho»): el
  alumno se matricula en el **curso** y hereda las asignaturas de ese curso. El modelo
  «academia» (matrícula directa en asignaturas sueltas) queda fuera de alcance y se podría
  añadir después como segunda forma de matrícula, sin tirar lo hecho.
- **Canales del aviso: los dos** — dentro de la app y por correo (SES). Criterio de José:
  al ser un proyecto solo de aprendizaje, cuantos más servicios se acomoden, mejor. Ambos
  canales son adaptadores de salida detrás de un mismo puerto.
- **IA**: se reserva una Fase 4B nueva con Bedrock (ver «Pendiente / próximo día»).
- **Lo ya construido no cambia**: las Fases 1 y 2 siguen como están, y el grupo `teacher` de
  Cognito es el que autorizará publicar avisos.

## Hoja de ruta revisada
| Fase | Alcance | Estado |
|---|---|---|
| 0 | Diagnóstico y setup | Cerrada |
| 1 | Alumnos (CRUD, DynamoDB, Lambda, API Gateway, pipeline CI/CD) | Cerrada, verificada en producción |
| 2 | Cursos, hexagonal, S3, Cognito, observabilidad, alarma | Cerrada |
| 3 | Asignaturas: relación curso-asignatura, GSI inverso, jerarquía `parentId`, paginación por cursor | En curso (Día 1 cerrado) |
| 4 | Avisos: vínculo usuario Cognito↔alumno, publicación + in-app, reparto SNS→SQS→worker con DLQ, SES, filtros SNS por canal/urgencia, alarma por DLQ | Pendiente |
| 4B | IA con Bedrock: borrador de avisos y clasificación de urgencia; Translate opcional | Propuesta |
| 5 | Frontend Angular (hexagonal frontend) — antes Fase 6 | Pendiente |

Servicios nuevos previstos: SNS, SES, Bedrock (+ Translate opcional); SQS/DLQ como
consolidación (ya usados en el repo anterior).

## Hecho hasta ahora
- Fase 0 — Diagnóstico (repo anterior vs. nivel senior), mapeo curso→AWS contrastado
  con el temario real, esqueleto de 6 fases definido, memoria de progreso creada.
- Fase 1, Día 1 — `StudentsTableConstruct` (CDK): tabla DynamoDB on-demand, clave
  compuesta PK/SK, tests de CDK `Template` assertions en verde.
- Fase 1, Día 2 — Dominio `Student` autovalidado (sin dependencias de AWS SDK), puerto
  `StudentRepository`, adaptador `DynamoDbStudentRepository` con SDK v2 de bajo nivel.
  Persistencia con `ConditionExpression` atómica para evitar duplicados.
- Fase 1, Día 3 — `RegisterStudentHandler` (Lambda, adaptador de entrada) + DTO
  `RegisterStudentRequest`. `StudentsApiConstruct` (CDK): Lambda Java 17 + HTTP API con
  ruta `POST /students`, permisos IAM de mínimo privilegio vía `grantWriteData`.
- Fase 1, Día 4 — Pipeline CI/CD self-mutating (CDK Pipelines): CodeStar Connection a
  GitHub, `PipelineStack`/`SchoolServerlessStage`/`StudentsStack`, CodeBuild con
  build/test/synth. **Desplegado y verificado en producción real**: `POST /students`
  responde 201 en la primera llamada y 409 (`ConditionExpression`) en la segunda,
  confirmado con `curl -i` contra el endpoint real de API Gateway.
  **Fase 1 completa cerrada.**
- Fase 2, Día 1 — Módulo `courses-service` creado con `maven-shade-plugin` configurado
  desde el inicio. `CoursesTableConstruct` (CDK): tabla DynamoDB con relación N:M
  Curso-Alumno modelada como adjacency list (Curso: PK=COURSE#<id>/SK=METADATA;
  Matrícula: PK=COURSE#<id>/SK=STUDENT#<id>), más GSI `StudentCoursesIndex`
  (GSI1PK/GSI1SK, proyección KEYS_ONLY). 3 tests de CDK assertions en verde.
- Fase 2, Día 2 — Dominio `Course` autovalidado (invariante `maxCapacity > 0`, primer
  invariante numérico del proyecto), puerto `CourseRepository`, adaptador
  `DynamoDbCourseRepository` con `ConditionExpression` atómica. 7 tests en verde.
  `CourseEnrollment` explícitamente fuera de alcance de ese día.
- Fase 2, Día 3 — `CourseEnrollment` (agregado de dominio independiente de `Course`,
  identidad = par courseId+studentId). Primer Domain Service del proyecto,
  `EnrollmentEligibilityService` (función pura sin estado, sin dependencias externas —
  corregido durante la sesión tras un intento inicial que violaba la regla de no
  importar Infrastructure desde Domain). `DynamoDbCourseEnrollmentRepository`: escritura
  condicional (mismo patrón que Alumnos/Cursos) + `countEnrollments()` vía Query con
  `begins_with(SK, "STUDENT#")` y `Select.COUNT` sobre el adjacency list del Día 1.
  16 tests en verde en `courses-service` en total.
- Fase 2, Día 4 (en curso) — `Id` (UUID real, en `commons`) adoptado en `Course`, con
  una variante propia: `Course.create(name, maxCapacity)` es un factory method que
  **genera el `Id` internamente** (constructor privado). Confirmado como alineado con
  `guidelinesHexagonal-serverless.md` §9.3 ("si hay lógica de validación al crear,
  mover a un factory method y hacer el constructor privado"). **Bloqueo de
  reconstitución desde persistencia resuelto**: se añade `Course.reconstitute(Id id,
  String name, int maxCapacity)`, segundo factory público sin revalidación (los datos
  vienen de la propia tabla DynamoDB, ya de confianza; la invariante ya se garantizó en
  el `create()` original) — nombre decidido tras valorar alternativas
  (`fromPersistence`, `restore`, `of`), José mantiene `reconstitute` (término DDD
  estándar, Vaughn Vernon). `InvalidCourseException`/`InvalidCourseEnrollmentException`
  se mantienen por ahora (migración a `ValidationError`/`DomainError` pospuesta
  explícitamente por José, sin fecha fija todavía — se aplica igual al
  `EnrollStudentInCourseUseCase` de hoy). `CourseEnrollment` y sus repositorios
  (`CourseEnrollmentRepository`/`InMemoryCourseEnrollmentRepository`/
  `DynamoDbCourseEnrollmentRepository`) migrados a `Id`. `findById` en
  `DynamoDbCourseRepository` usando `Course.reconstitute(...)`, con sus 2 tests
  (`findsCourseByIdWhenItExists`/`returnsEmptyWhenCourseDoesNotExist`) en verde.
  **`EnrollStudentInCourseUseCase` completo** (TODOs 10-13): orquesta
  `courseRepository.findById(courseId)` → `countEnrollments(courseId)` →
  `EnrollmentEligibilityService.canEnroll(...)` →
  `courseEnrollmentRepository.enroll(...)`, con sus 3 tests en verde
  (`enrollsStudentWhenCourseHasCapacity`, `doesNotAllowEnrollmentWhenCourseDoesNotExist`,
  `doesNotAllowEnrollmentWhenCourseIsAtFullCapacity`), todos declarando las
  dependencias por el tipo de puerto (`CourseRepository`/`CourseEnrollmentRepository`),
  nunca por la implementación `InMemory` concreta. **`CoursesServiceFactory`
  pospuesta**: sin ningún Lambda handler de Cursos todavía que la consuma, no se crea
  infraestructura sin consumidor real (misma regla de "microservicio a microservicio,
  no todo de golpe") — se implementará el día que se construya el endpoint HTTP de
  matrícula. `commons` compila con 5 tests en verde (`IdTest`). `courses-service`:
  21 tests en verde, `BUILD SUCCESS` en reactor completo.
- Fase 2, Día 5 — Definida la Skill `hexagonal-retrofit`: spec en
  `openspec/specs/hexagonal-retrofit.md` y Skill de Claude Code en
  `.claude/skills/hexagonal-retrofit/SKILL.md` (commiteadas: `docs: add
  hexagonal-retrofit OpenSpec and skill definition`). La CLI `openspec` no está
  instalada y se decide no instalarla (la spec funciona como documentación versionada,
  sin herramienta extra). Claude Code aplicó la Skill a `courses-service` en 11 pasos
  con `mvn clean install` en verde tras cada uno, sin tocar `students-service`,
  `commons` ni `infra`. Resultado: `Course`/`CourseEnrollment` en `domain/entities/`,
  puertos e InMemory en `domain/repositories/`, adaptadores en
  `infrastructure/adapters/`, `CourseCapacity` como Value Object en
  `domain/valueobjects/`, las 4 excepciones específicas sustituidas por
  `ValidationError`/`DomainError`, tests renombrados sin `should`. 21 tests en verde
  antes y después. **Desviación consciente de la regla de un commit por paso**: José
  decide comitear el retrofit como un único commit (`refactor(courses): apply
  hexagonal retrofit`) en vez de aplicar 11 parches uno a uno — los cambios ya estaban
  en el working tree y reconstruir el historial granular no le aportaba nada en un
  refactor mecánico sin Lambda desplegada. Para `students-service` (Lambda en
  producción) se mantiene el criterio de historial granular, pidiendo al agente que
  comitee él mismo cada paso.
  **Bug encontrado por el informe del agente**: `DynamoDbCourseRepository.save()` no
  escribía el atributo `id` que `findById()` lee (habría dado `NullPointerException`
  contra la tabla real). El test `findsCourseByIdWhenItExists` lo ocultaba porque
  mockea la respuesta de DynamoDB a mano. Corregido en un commit aparte
  (`fix(courses): persist id attribute in Course item`), con aserción nueva en
  `savesCourseWithCompositeKeyAndConditionExpression`. 21 tests en verde.
- Fase 2, Día 6 — **Retrofit hexagonal de `students-service`**, aplicado con la Skill
  `hexagonal-retrofit` por Claude Code. A diferencia del Día 5, con **un commit por
  paso y aprobación explícita de José antes de cada uno** (paso 8 de la Skill, añadido
  hoy mismo tras pedirlo José — ver decisión más abajo). 8 commits (`f4c4873`..
  `2ba81c1`), `mvn clean install` en verde tras cada uno; `students-service` pasa de
  10 a 12 tests. `infra/` no se tocó, sin `cdk deploy` del agente (verificado con
  `git diff f4c4873^ 004c6c2e -- infra/`, vacío).
  `migration_report`: `Student` → `domain/entities/`, `Id` generado en `create()`;
  `Email` extraído como Value Object; `StudentRepository` → `domain/repositories/` +
  `InMemoryStudentRepository`; `InvalidStudentException`/`StudentAlreadyExistsException`
  → `ValidationError`/`DomainError.createAlreadyExists`; `RegisterStudentUseCase`
  extraído del handler; `DynamoDbStudentRepository` (renombrado desde
  `DynamoDBStudentRepository`) → `infrastructure/adapters/`; `StudentsServiceFactory`
  nuevo; `RegisterStudentHandler` se queda en `infrastructure/` (no
  `infrastructure/lambda/`, su FQCN está hardcodeado en `StudentsApiConstruct`); tests
  renombrados sin `should`.
  **Decisión abierta del Día 5, resuelta → opción (B)**: `ValidationError` pasa de 400
  a **422** en `students-service`, sin excepción — José cambia de opinión en la propia
  sesión del Día 6 (había elegido mantener 400 primero) para ser coherente con la guía
  sin casos especiales. Duplicado sigue en 409; JSON malformado/body vacío siguen en
  400 (son errores de infraestructura, no `ValidationError`).
  **Segundo cambio de contrato, no discutido antes de hoy pero necesario**: el servidor
  genera el `id` (`Id.generateUniqueIdentifier()`); el cliente ya no lo envía
  (`RegisterStudentRequest` con `@JsonIgnoreProperties({"id"})`, lo ignora si lo
  manda); el `201` devuelve `{"id":"<uuid>"}` en el body (antes vacío) — sin esto el
  cliente no tendría forma de saber qué alumno se creó.
  **Verificado contra producción real** tras `git push` y `Deploy` en verde
  (CodePipeline, commit `004c6c2e`): `curl -i` con datos inválidos → `422
  firstName cannot be blank`; `curl -i` con datos válidos → `201
  {"id":"69a8726d-38f1-4267-a11e-a280a7a67f0d"}`. Mismo rigor de reverificación que
  cerró la Fase 1.
  **Incidente durante la verificación**: el primer intento de `curl` (local y en
  CloudShell) devolvió `403 Forbidden` con cabeceras de CloudFront — la URL usaba el ID
  de otra API REST del mismo account (`2ltxzx0x97`, `PortFolioApi`, otro proyecto), no
  el de `StudentsHttpApi` (`n3p81ul131`). No era un fallo de AWS ni del retrofit, solo
  un ID de API equivocado copiado de una sesión anterior.
  **Commits sueltos detectados en el `git log` y aclarados**: `fd4c498`/`251ea31`
  (mismo mensaje, 9s de diferencia) eran dos partes del mismo commit de docs partido
  por un `git add` incompleto (`docs/memoria-progreso.md`+`mvnj.bat` y `README.md`
  respectivamente) — sin pérdida de contenido. `da2b335` ("docs: does not needed
  anymore") borra `mvnj.bat`, comiteado por error y corregido enseguida — no toca
  `openspec/` ni `.claude/skills/`.
  **Nota de ubicación de ficheros**: `memoria-progreso.md` vive en `docs/`, no en la
  raíz (confirmado por José) — `README.md` sí en la raíz.
  **Nueva preferencia permanente, añadida en medio del Día 6**: aprobación humana
  explícita antes de cada `git commit` en cualquier trabajo delegado a un agente — ver
  entrada propia en "Decisiones técnicas".
  **Pendiente para el primer `findById` de `students-service`**: `Student.reconstitute`
  + `Email.reconstitute` (mismo patrón que `Course`), atributo `id` en el item de
  DynamoDB, y qué hacer con los alumnos ya guardados en Fase 1 con IDs no-UUID
  (`"s-001"`), que `Id.generateFromPlainTextIdentifier` rechazaría con `ValidationError`
  — dato real ya en la tabla de producción, no solo un caso hipotético.
- Fase 2, Día 7 (en curso) — **S3 presigned URL para foto de alumno**. Reordenado el
  día original "S3+Cognito" en tres: Día 7 = S3, Día 8 = Cognito, Día 9 = Observabilidad
  (confirmado por José). `StudentsPhotoBucketConstruct` (CDK, bucket privado,
  `BlockPublicAccess.BLOCK_ALL`), `PhotoStoragePort` (puerto en
  `application/ports/`), `RequestStudentPhotoUploadUseCase`, `S3PhotoStorageAdapter`
  (con `S3Presigner`, `signatureDuration` 10 min). 14 tests en verde en
  `students-service`, 7 en `infra`.
  **Bug real detectado por José, no por el test**: el `UseCase` construía la
  `objectKey` de S3 a partir del `studentId` recibido **sin validarlo como `Id`** —
  cualquier string, bien formado o no, generaba una presigned URL válida. El test de
  partida usaba `"s-abc-123"` como placeholder, que nunca sería un UUID real, y no lo
  detectó porque tampoco el propio `UseCase` validaba. Añadida regla explícita a
  `guidelinesHexagonal-serverless.md` (§8.3b nueva, y §13): toda fixture de
  identificador en tests usa `Id.generateUniqueIdentifier().toString()`, nunca un
  placeholder inventado; todo identificador recibido como `String` se convierte a `Id`
  antes de usarlo.
  **Firma de `RequestStudentPhotoUploadUseCase.execute`**: José probó primero
  `execute(Id)` (conversión y 422 en el handler, como excepción a §4.2) y, tras revisar
  el coste de dejar los UseCases no uniformes, **volvió a `execute(String)`** con la
  conversión a `Id` dentro. Los tres UseCases del proyecto reciben primitivos, sin
  excepciones. `doesNotAllowMalformedStudentId` vive en el test del UseCase; el test del
  handler solo verificará que `ValidationError` se traduce a 422.
  Estado al cierre de la sesión: **18 tests en verde en `students-service`**; el
  handler y todo el código de `students-service` del Día 7 están **cerrados**.
  Hecho: bucket CDK (test en verde), `PhotoStoragePort`, `RequestStudentPhotoUploadUseCase`
  (2 tests; construye la clave de S3 con el `Id` ya convertido, no con el `String`
  original, así un UUID en mayúsculas o minúsculas da la misma clave),
  `S3PhotoStorageAdapter`, `RequestStudentPhotoUploadHandler` (3 tests: 200, 400 sin
  parámetro, 422 con id mal formado), constructor sin argumentos y
  `StudentsServiceFactory.createRequestStudentPhotoUploadUseCase()`. La variable de
  entorno del bucket es **`PHOTO_BUCKET_NAME`** (renombrada desde `BUCKET_NAME`); la
  clave en el `.environment` de CDK tendrá que ser exactamente esa. El path parameter se
  llama **`studentId`**: la ruta de CDK debe ser `GET /students/{studentId}/
  photo-upload-url`, o el handler recibirá `null` en producción.
  **Forma final del handler**: guarda explícita antes de convertir nada (parámetro
  ausente o vacío → 400); `try` solo alrededor de la llamada al `UseCase`;
  `catch (ValidationError)` → 422; cualquier otro error no se captura y burbujea (500),
  según §6. La conversión a `Id` vive únicamente en el `UseCase`; el handler pasa el
  `String` del path tal cual. Respuestas serializadas con `ObjectMapper` mediante un
  método privado `response(...)` (la excepción comprobada se convierte en
  `IllegalStateException`).
  **Lecciones del proceso (TDD)**: (1) un test que pasaba tras cambiar su dato de
  entrada (`Map.of()` → `Map.of("studentId", "")`) dejó de comprobar lo que decía su
  nombre — se restauró; modificar un test para que pase la implementación está
  prohibido. (2) Un primer verde con `catch (Exception)` tapaba fallos técnicos como si
  fueran 400; el test siguiente (422) obligó a estrechar el `catch`. (3) La conversión
  doble a `Id` (handler y `UseCase`) se detectó y eliminó tras volver a `execute(String)`.
  **Huecos conocidos, sin test todavía**: `getPathParameters()` nulo lanza
  `NullPointerException` antes de la guarda (caso defensivo, API Gateway siempre envía el
  parámetro con esa ruta; sin decidir si cubrirlo con `returns400WhenPathParametersAreNull`);
  y en `commons`, `Id.generateFromPlainTextIdentifier(null)` lanza `NullPointerException`
  en vez de `ValidationError` (candidato a un test `failsFromNullIdentifier`).
  **Cableado de CDK realizado** (había sido pospuesto por José): `StudentsApiConstruct`
  recibe ahora el `Bucket` (constructor de 4 parámetros) y crea `PhotoUploadFunction`
  (mismo jar, handler `RequestStudentPhotoUploadHandler`, variable `PHOTO_BUCKET_NAME`),
  la ruta `GET /students/{studentId}/photo-upload-url` y una política con solo
  `s3:PutObject` sobre el bucket (ver la excepción a `grant*` en "Decisiones técnicas").
  `StudentsStack` crea `StudentsPhotoBucketConstruct` y lo pasa. Tests nuevos en
  `StudentsApiConstructTest`: `createsPhotoUploadFunctionAndRoute` y
  `grantsOnlyWriteAccessToPhotosBucket` (dos veces rojo→verde); `infra` pasa a **9 tests
  en verde**. Un primer `mvn test -pl infra` sin ninguna línea `T E S T S` parecía
  verde pero no ejecutaba nada: comprobar siempre que aparezcan `Running ...` y
  `Tests run:`. La primera versión llevaba una guarda `bucket != null ? ... : ""` que
  habría dejado la Lambda con el nombre del bucket vacío en producción sin avisar, y
  `grantReadWrite` en vez de un permiso solo de escritura; ambas se corrigieron antes de
  comitear. La Lambda de registro ya tiene `Tracing.ACTIVE` (X-Ray), adelantando parte
  del Día 9; la nueva lo copia.
  **Verificado en producción (10-10-2026, tras `git push` y `Deploy` en verde)** contra
  la API `n3p81ul131` (la misma URL de la Fase 1; el push no la cambió): (1) `GET
  /students/<uuid>/photo-upload-url` devuelve **200** con `uploadUrl` apuntando al bucket
  `deploy-studentsstack-studentsphotobucket2a1a3135-kgy2ckrbchw7` y la clave
  `students/<uuid>/photo`, firma de 10 minutos; (2) `PUT` del fichero a esa URL devuelve
  **200** directamente de S3 (cabeceras `x-amz-request-id`; cifrado `AES256` por
  defecto, por lo que no hacen falta permisos de KMS) — esto es lo que prueba que el
  permiso `s3:PutObject` sobre `students/*` funciona, porque el `GET` firma sin comprobar
  permisos; (3) id mal formado (`/students/abc/...`) devuelve **422** con
  `{"error":"Invalid UUID format."}`. **Día 7 cerrado.**
  Mejora detectada, sin hacer: las respuestas JSON salen con `Content-Type:
  text/plain`; los handlers deberían fijar `application/json` (con su test), también
  `RegisterStudentHandler`.
- Fase 2, Día 8 — **Autenticación y autorización con Cognito**. `StudentsUserPoolConstruct`
  (CDK): User Pool donde solo un administrador crea usuarios (`selfSignUpEnabled(false)`,
  inicio de sesión por email, recuperación solo por email), grupos `student`/`teacher`/
  `admin` mediante `addGroup`, un único cliente de aplicación con `USER_PASSWORD_AUTH`
  y sin secreto, el autorizador JWT (`HttpUserPoolAuthorizer`) y dos `CfnOutput`
  (`UserPoolId`, `UserPoolClientId`). En el código se detectó y corrigió un cliente
  duplicado (se creaba con `addClient` y de nuevo con el `Builder`, con el mismo id): el
  test `hasResourceProperties` pasaba porque basta que *algún* recurso cumpla, y el campo
  que usaba el autorizador apuntaba al cliente sin el flujo; lo detecta
  `createsOnlyOneUserPoolClient`. `StudentsApiConstruct` recibe ahora el autorizador y lo
  aplica a las dos rutas; `StudentsStack` crea el pool. Test
  `protectsBothRoutesWithTheJwtAuthorizer`, con una aserción **por ruta**, comprobado
  quitando el autorizador de una sola (`Expected JWT but received NONE`). `infra`: 14
  tests; el `@BeforeEach` construye el construct con sus dependencias en un `Stack`
  propio (opción B) y no el `StudentsStack` real, lo que elimina los avisos de
  "Resources section must exist".
  **`CallerGroups`** (`infrastructure/security`, 9 tests): lee el claim `cognito:groups`
  del evento y lo analiza de forma estricta (corchetes obligatorios, separación por
  espacios, nombres vacíos y repetidos tolerados, `Optional` en la cadena
  `requestContext → authorizer → jwt → claims`). Todo lo no reconocido da «sin grupos».
  **Handlers con lista de permitidos**: `RegisterStudentHandler` y
  `RequestStudentPhotoUploadHandler` comprueban `!hasAnyOf("teacher", "admin")` lo
  primero, antes de leer cuerpo o parámetros, y deniegan con 403; sin identidad o con un
  grupo desconocido también. Un primer intento con lista de **prohibidos**
  (`hasAnyOf("student")`) pasaba los tests y dejaba entrar a quien no tuviera identidad;
  lo destapó que los tres tests antiguos del handler *no* se pusieron en rojo al añadir la
  comprobación. Cada test de control de acceso se comprobó rompiendo el código a
  propósito (lista de prohibidos, añadir `"parent"`, quitar `"admin"`, comentar la
  guarda del cuerpo, que da `Errors: 1`). `students-service`: 37 tests.
  **Cambio de contrato deliberado**: las llamadas sin token dan 401 (API Gateway) y con un
  grupo no permitido, 403. Matriz: `POST /students` y `GET .../photo-upload-url` solo para
  `teacher` y `admin`; el grupo `student` no puede nada hasta enlazar usuario y alumno.
  **Verificado en producción (21-10-2026, tras `git push` y `Deploy` en verde)**: antes
  del push se comparó el identificador lógico de las dos Lambdas y las dos rutas con los
  de `Deploy-StudentsStack` (coincidieron; el refactor de `StudentsApiConstruct` con
  `createFunction`/`addRoute` no cambió ninguna identidad). Con usuarios de prueba en
  CloudShell: sin token 401, token falso 401, alumno `GET` 403, profesor `GET` 200,
  alumno `POST` 403, profesor `POST` 201. El 200/201 del profesor confirma que el formato
  real del claim coincide con el asumido (`["teacher"]` con un solo grupo). **Día 8
  cerrado.** Datos de prueba limpiados: los usuarios del pool se eliminaron y el alumno
  `Prueba Cognito` se borró de `StudentsTable` con el PK exacto devuelto por un `scan`
  (el `delete-item` no da error aunque la clave no exista; un primer intento con el
  marcador `<id del scan>` sin sustituir no borró nada).

- Fase 2, Día 9 — **Observabilidad** (cerrado y verificado en AWS el 6-11-2026).
  **`students-service` (51 tests)**: `AccessMetrics` (interfaz con `noop()`), `DenialReason`
  (`GROUP_NOT_ALLOWED("GroupNotAllowed")`, `NO_GROUPS("NoGroups")`) y `EmfAccessMetrics`
  (línea JSON EMF a la salida estándar mediante un `sink`; espacio de nombres
  `SchoolPlatform/Access`, métrica `AccessDenied`, dimensiones `Operation` y `Reason`, como
  mucho 4 métricas). 4 tests del formato: definición, valores y dimensiones en el nivel
  superior (detectó que se publicaba `reason.name()` y no la etiqueta), etiquetas fijas y
  una sola línea (comprobado activando `INDENT_OUTPUT`). `CallerGroups` gana `isEmpty()` y
  `denialReason()` (regla única, con test directo; al romperla fallan tres tests en tres
  sitios). Los dos handlers tienen tres constructores: el sin argumentos (Lambda) pide la
  métrica a `StudentsServiceFactory.createAccessMetrics()` → `EmfAccessMetrics.toStandardOutput()`;
  los de test usan `noop()` o un `RecordingAccessMetrics` (en `src/test`). Cuatro tests de
  métricas por handler (alumno, sin identidad, grupo desconocido `[parent]`, y «permitido
  no registra nada»), cada uno comprobado rompiendo el código. `OPERATION` es
  `private static final`. `S3PhotoStorageAdapter` ya no registra la URL firmada, solo la clave.
  **`infra` (22 tests)**: `logRetention(RetentionDays.TWO_WEEKS)` en `createFunction` (test
  `keepsEveryLambdaLogGroupForTwoWeeks`: dos `Custom::LogRetention` con 14 días; comprobado con
  `ONE_WEEK` y con una sola función). `StudentsAlertsConstruct`: un tema SNS
  `OperationalAlertsTopic` y una alarma `Errors` por Lambda (umbral 1, periodo de 5 minutos,
  1 evaluación, `NOT_BREACHING`, `SnsAction`), con 6 tests (una alarma por Lambda, todas usan
  `Errors`, cada una vigila una Lambda distinta, cada una notifica al tema, sin tráfico no
  alarma, umbral y periodo), todos comprobados rompiendo el código. `StudentsApiConstruct`
  expone `getPhotoUploadFunction()`. `StudentsStack` instancia el construct de alarmas y
  `StudentsStackTest` (nuevo) exige 2 alarmas y 1 tema en la pila real.
  **Dos fallos del despliegue**: (1) el pipeline falló cinco veces seguidas durante siete días
  porque `cdk synth` rechazaba el formato de ensamblado (librería 2.260.0 frente a la CLI
  fijada a `aws-cdk@2.1128.1`); arreglado editando el buildspec en la consola de CodeBuild
  (una vez, porque `Synth` usa la definición actual del pipeline y `SelfMutate` viene
  después), reintentando desde CodePipeline y corrigiendo `PipelineStack` a `aws-cdk@latest`
  (commit `fix: install the latest cdk cli in the pipeline`). Lo último desplegado hasta
  entonces era del Día 8. (2) Tras el primer despliegue CloudWatch mostraba 0 alarmas y SNS
  0 temas: `StudentsAlertsConstruct` tenía sus 6 tests en verde pero **ninguna pila lo
  instanciaba**; lo cubre `StudentsStackTest`.
  **Verificado en AWS**: pipeline en verde; 2 alarmas en `OK` con `Errors >= 1 for 1
  datapoints within 5 minutes`; 1 tema SNS; correo suscrito a mano (la dirección no entra en
  el repositorio) y confirmado, y `aws cloudwatch set-alarm-state` sobre la alarma de
  `PhotoUploadFunction` produjo un correo `OK -> ALARM` con los datos esperados; retención
  `2 weeks` en los grupos de las dos funciones (la Lambda auxiliar de CDK queda en `1 day`);
  con un usuario `student` de prueba y tres 403 por operación, `list-metrics` mostró las dos
  métricas (`RequestPhotoUpload` y `RegisterStudent`, ambas `GroupNotAllowed`) y cada una suma
  **3,0**; X-Ray, ventana de 3 horas: 6 trazas, **arranque en frío de 1,8 a 2,7 s** frente a
  **7 a 10 ms** en caliente; la HTTP API **no** aparece en las trazas. Usuario de prueba
  borrado (`list-users` vacío). **Día 9 cerrado.**
  **Libro de estudio**: PDF + EPUB en inglés (edición 4, 64 páginas) con un capítulo 7
  completo sobre este día; el MOBI y el zip del fuente ya no se entregan (el fuente se
  conserva en `.book-source/` dentro de la carpeta de salida).

- Fase 2, lección extra — **Alarma sobre `AccessDenied`** (cerrada y verificada en AWS el
  20-11-2026). Cierra el pendiente del Día 9. Siete pasos, un commit por test en verde:
  `648d705` alarma sobre la serie total; `550a811` umbral y regla 2 de 3; `17cf711` datos
  ausentes = no incumplen; `239f9ef` notifica al tema compartido; `2f3f5c4` refactor (import
  sin usar, antes `refactor; ...`, corregido con `git commit --amend` al no estar subido);
  `056f831` cableado en `StudentsStack`; `dfd77a2` serie total en `EmfAccessMetrics`.
  **Diseño (D-30)**: una alarma vigila **una sola serie**, y cada `DimensionSet` EMF crea una
  serie distinta; para alarmar sobre «todas las denegaciones» hace falta una serie agregada.
  Se añade un conjunto de dimensiones **vacío** (`List.of()`, válido según la especificación
  EMF), que publica la serie sin dimensiones. Alarma: `Sum`, periodo de 5 min, umbral 10 con
  `>=` (explícito), 3 periodos de evaluación y 2 para alarmar (2 de 3), `NOT_BREACHING`,
  `SnsAction` sobre el tema compartido `OperationalAlertsTopic` (solo acción en `ALARM`, sin
  correo de OK, a propósito). `StudentsAlertsConstruct` expone `getOperationalAlertsTopic()`.
  Series EMF: máximo 5 (4 con dimensiones + 1 total; hoy existen 3 con datos).
  **Tests**: `infra` 26 (4 nuevos en `AccessDeniedAlarmConstructTest` y
  `StudentsStackTest` ahora exige 3 alarmas y 1 tema); `students-service` 52 (nuevo
  `alsoPublishesTheTotalSeriesWithoutDimensions`); `commons` 5; `courses-service` 21.
  **Verificado en AWS (eu-west-1)**: pipeline `SchoolPipeline` en verde con `dfd77a2`;
  `list-metrics` muestra la serie con `"Dimensions": []`. Dos bucles viejos de 13
  denegaciones repartidas 7/6 en dos periodos **no** disparan la alarma. Dos ráfagas de 12
  separadas más de 5 min (21:31:51 y 21:37:46 UTC) sí: `OK → ALARM` a las 21:38:52, acción
  SNS ejecutada y correo recibido; `ALARM → OK` a las 21:57:52. Historial:
  creada 20:36:27; `INSUFFICIENT_DATA → OK` 20:36:52.
  **Lecciones**: (1) los periodos de una alarma **no están alineados al reloj**; solo
  importa que dos ráfagas queden a más de 5 min. (2) La vuelta a `OK` tardó ~19 min tras la
  última ráfaga, no 10-15 como estimé; comportamiento observado, sin causa verificada.
  (3) Un test que aserta una propiedad `Ref` de primer nivel daba un rojo falso
  (`Missing key 'Ref'`): se reescribió sobre `AlarmActions` = lista de un `Ref`; un rojo con un
  mensaje distinto del previsto delata un test mal escrito. (4) Un `git diff` no muestra
  ficheros nuevos sin seguir ni, tras comitear, la implementación: hacer `git add` **antes** de
  romper el código a propósito y comparar el diff preparado. (5) `curl -s` que imprime `000` =
  sin respuesta HTTP (variables de CloudShell vacías: se pierden por sesión). (6) El
  `Username` de un usuario del pool es el `sub`; para buscar por correo, `list-users
  --filter 'email = "..."'`. (7) Un comentario en español dentro del código es un error:
  reescrito en inglés como comentario del «porqué».
  **Datos de prueba**: usuario `alumno.prueba403@example.com` (grupo `student`) borrado con
  `admin-delete-user`; confirmado el 22-11-2026 con `list-users --filter 'email = ...'`
  (salida vacía).
  **Libro**: edición 6 (22-11-2026, 75 páginas, PDF + EPUB en inglés) con el capítulo 14 (esta
  lección, con una figura nueva y la recapitulación de pruebas con comandos y resultados),
  D-30, estado, pendientes, recuentos de tests y apéndice E actualizados. Se construyó sobre
  la edición 5 de Drive (9-11-2026: once diagramas con `figs.py` y cajas «Going deeper»), no
  sobre la 4 que quedaba en la carpeta de salida. Subida a la carpeta «Serverless School
  System - Book» de tirantvcia@gmail.com como `*-edition-6.pdf`, `*-edition-6.epub` y
  `book-source-edition-6.zip`; las de la edición 5 siguen ahí, sin sobrescribir (la
  herramienta de Drive no reemplaza contenido). Fuente: ahora incluye `ch7.py` y `figs.py`.

- **Cambio de alcance (22-11-2026)** — sin código nuevo. Se elimina el dominio de exámenes y
  se añaden avisos masivos; modelo de matrícula «escuela» y avisos por los dos canales (ver
  «Cambio de alcance» al principio). Hoja de ruta rehecha: Asignaturas (3), Avisos (4), IA
  con Bedrock (4B), Angular (5). `README.md` reescrito y apuntando a `docs/memoria-progreso.md`
  (el enlace anterior `./memoria-progreso.md` apuntaba a la raíz, donde el fichero no está).

- Fase 3, Día 1 — **Tabla de asignaturas y relación curso-asignatura** (cerrado y verificado
  en AWS el 27-11-2026). Sesión rehecha con el formato «una pieza por turno» (ver «Formato de
  sesión» en las decisiones): cada pieza con teoría en lenguaje sencillo, test con su motivo y
  evidencias (rojo, verde, roto a propósito, commit) antes de pasar a la siguiente.
  `SubjectsTableConstruct` (CDK): `SubjectsTable` on-demand con PK/SK (STRING); ficha de
  asignatura PK=`SUBJECT#id`/SK=`METADATA` (llega en el Día 2); relación curso-asignatura como
  adjacency list en esta misma tabla (PK=`COURSE#id`/SK=`SUBJECT#id`); GSI
  `SubjectCoursesIndex` (GSI1PK/GSI1SK, proyección `KEYS_ONLY`), **índice disperso**: solo los
  ítems de relación llevarán GSI1PK/GSI1SK, las fichas `METADATA` no entran en él.
  `SubjectsStack` (compone la tabla, mismo formato que `StudentsStack`) con
  `SubjectsStackTest` sobre la pila real (D-29), y `SubjectsStack` añadida a
  `SchoolServerlessStage` con `SchoolServerlessStageTest` (comprueba que el *stage* contiene
  `StudentsStack` y `SubjectsStack`). Javadoc del *stage* corregido (ya no menciona `ExamsStack`).
  Cuatro commits, uno por test en verde: `feat(infra): add subjects table and key schema`,
  `feat(infra): add subject-courses inverse GSI`, `feat(infra): add SubjectsStack with table`,
  `feat(infra): deploy SubjectsStack in the stage` (`7fe1ca3`). `infra`: **30 tests** en verde
  (antes 26).
  **Verificado en AWS (eu-west-1)**: `SchoolPipeline` en verde con `7fe1ca3`;
  `aws dynamodb describe-table --table-name SubjectsTable` devuelve `PAY_PER_REQUEST`, claves
  `PK` (HASH) y `SK` (RANGE) e índice `SubjectCoursesIndex` en `ACTIVE` con `KEYS_ONLY`. La
  tabla se crea con `DeletionPolicy: Retain` (por defecto de CDK): no se borra con la pila.
  **Decisión de diseño**: la relación curso-asignatura vive en la tabla de **asignaturas**, no
  en la de cursos (la operación «asignar asignatura a curso» pertenece a `subjects-service` y
  así no se toca `courses-service`). Coste asumido: los avisos de la Fase 4 leerán de dos
  tablas (matriculados en Cursos, asignaturas de cada curso en Asignaturas); se resolverá con
  un modelo de lectura o denormalización en escritura. Alternativa descartada: GSI «invertido»
  (PK=SK, SK=PK) sin atributos extra; se mantiene `GSI1PK/GSI1SK` explícito como en Cursos.
  **Lecciones**: (1) un rojo por la razón equivocada: la plantilla usaba el id de stage `Test`
  y el real era `TestStage`, así que el primer fallo era de nombre y no de pila ausente; se
  detectó imprimiendo los nombres de pila, y el rojo auténtico fue el de la prueba de rotura.
  (2) Antes de comitear un test: quitar el `println` de depuración, corregir los mensajes de
  aserción obsoletos y borrar comentarios que ya no son verdad. (3) Un test sin aserción
  pasa en verde sin comprobar nada: primero la aserción, luego la implementación.
  **Hallazgo**: `CoursesTableConstruct` no está instanciado en ninguna pila, así que la tabla
  de Cursos **nunca se ha desplegado** (mismo fallo que D-29 del Día 9). No se arregla en
  este día; ver «Pendiente».
  **Omisión reconocida**: al reordenar la sesión quedó fuera el módulo Maven `subjects-service`
  (pom con `maven-shade-plugin` y `<module>` en el pom raíz). Pasa a ser la primera pieza del
  Día 2, junto al dominio, para no dejar un módulo vacío.

## Decisiones técnicas ya tomadas (no reabrir sin motivo)
- Repo del proyecto: `proyecto-escolar-serverless`. Maven multi-módulo (`infra`,
  `commons`, `students-service`, `courses-service`), Java 17, CDK 2.260.0, AWS SDK v2
  2.25.0. Módulos futuros: `subjects-service` (Fase 3) y `announcements-service` (Fase 4).
- Un microservicio por bounded context → una tabla DynamoDB por microservicio (**4 tablas
  en total tras el cambio de alcance**: students, courses, subjects, announcements; antes 5).
  PK/SK overloading como convención de todo el proyecto desde el Día 1.
- Relaciones N:M se modelan con el patrón adjacency list: la entidad principal y su
  relación viven en la misma tabla/Item collection (misma PK), no en una tabla de
  unión separada. Un GSI resuelve la consulta inversa sin escanear, con proyección
  `KEYS_ONLY` cuando no se necesitan atributos completos duplicados en el índice.
- `Course` y `CourseEnrollment` se modelan como agregados de dominio independientes
  aunque compartan tabla física — el modelo de persistencia NoSQL no dicta el modelo
  de dominio.
- Invariantes de negocio (ej. `maxCapacity > 0`) se validan en el constructor de
  dominio, no solo en el frontend.
- Domain Services son funciones estáticas puras, sin estado, sin dependencias de
  Infrastructure ni de Application — regla verificada con un caso real corregido en
  Fase 2 Día 3 (`EnrollmentEligibilityService`).
- **(Retirada el 22-11-2026)** ~~Preguntas embebidas dentro del Item de Examen~~ — el
  dominio de exámenes ya no existe.
- Jerarquía Asignatura padre/hija resuelta con GSI sobre `parentId` (se mantiene, Fase 3).
- **(Retirada el 22-11-2026)** ~~Joins distribuidos (Alumno+Pregunta+Examen en Respuestas)
  con denormalización en escritura~~ — ya no hay Respuestas. El principio general
  (denormalizar en escritura en vez de joins síncronos entre servicios, sustituyendo Feign)
  sigue siendo válido para donde aplique, por ejemplo en los avisos.
- **Modelo de matrícula «escuela» (22-11-2026)**: el alumno se matricula en el curso y
  hereda las asignaturas de ese curso. Relación curso-asignatura N:M como adjacency list
  (`COURSE#id` / `SUBJECT#id`) más un GSI inverso asignatura→cursos. Las asignaturas de un
  alumno se **derivan** (consulta de sus cursos), no se guardan. Matrícula directa en
  asignaturas (modelo «academia»): fuera de alcance, ampliable después.
- **Destinatarios de un aviso (22-11-2026)**: aviso a un curso = sus matriculados; aviso a
  una asignatura = alumnos de todos los cursos que la incluyen, sin repetidos. La resolución
  es un Domain Service puro con TDD. Los matriculados de un curso salen de una Query
  (`begins_with(SK, "STUDENT#")`) sobre la misma Item collection.
- **Avisos por dos canales (22-11-2026)**: dentro de la app y por correo (SES), como
  adaptadores de salida detrás de un mismo puerto. SNS con suscripciones de correo por
  alumno no se usa: exige confirmación de cada suscriptor y no escala; el reparto es
  SNS/SQS + worker + SES.
- **IA: la IA propone, el profesor confirma (22-11-2026)**: nunca se publica un texto o una
  etiqueta generados sin revisión; los tests nunca llaman a Bedrock (generador falso en
  aplicación y cliente simulado en los tests de contrato); cada resultado guarda `modelId` y
  `promptVersion`; no se envían datos personales de alumnos en el prompt; AWS Budgets con
  alerta, un modelo pequeño y un máximo de tokens de salida antes de habilitarlo.
- **Relación curso-asignatura en la tabla de asignaturas (27-11-2026)**: los ítems de relación
  (PK=`COURSE#id`/SK=`SUBJECT#id`) y las fichas de asignatura (PK=`SUBJECT#id`/SK=`METADATA`)
  comparten `SubjectsTable`; el índice `SubjectCoursesIndex` es disperso y `KEYS_ONLY`. Un
  GSI nuevo por actualización de pila (límite de CloudFormation): el de `parentId`
  (jerarquía) será un día aparte, con su propio despliegue.
- **Formato de sesión (26-11-2026, preferencia de José)**: una sola pieza/test por turno;
  tras cada una se esperan las evidencias (rojo, verde, roto a propósito, commit propuesto)
  antes de dar la siguiente; cada sesión y cada test lleva una explicación teórica en
  lenguaje sencillo de qué se hace y qué se consigue. Un commit por test en verde.
- Persistencia con SDK v2 de bajo nivel (`DynamoDbClient`), no Enhanced Client.
- Escrituras con `ConditionExpression` (`attribute_not_exists(PK)`) en vez de
  leer-antes-de-escribir — verificado en producción (409 real) en Fase 1.
- Lecturas de conteo sobre adjacency list vía `Query` con `begins_with` + `Select.COUNT`
  (Fase 2 Día 3) — evita traer atributos completos cuando solo se necesita el número.
- DTOs de entrada propios por frontera, separados de las entidades de dominio.
- Integración Lambda-API Gateway de tipo proxy (no mapping templates VTL).
- Una Lambda por operación (no un router interno con varias rutas).
- Permisos IAM vía métodos `grant*` de CDK, nunca políticas manuales. **Excepción
  documentada (decisión de José, Fase 2 Día 7)**: `PhotoUploadFunction` usa una política
  explícita (`addToRolePolicy`) con solo `s3:PutObject`, en vez de `bucket.grantPut(...)`,
  porque `grantPut` añade además `PutObjectLegalHold`, `PutObjectRetention`,
  `PutObjectVersionTagging` y `Abort*`, que esa Lambda no necesita. La excepción es local
  a esta función, no una regla nueva: el resto de Lambdas siguen con `grant*`. Se mantiene
  el test `grantsOnlyWriteAccessToPhotosBucket`, con aserciones negativas sobre
  `s3:GetObject` y `s3:DeleteObject`, para que ese permiso no se amplíe sin que nadie lo
  note. Coste asumido: un nombre de acción o ARN mal escrito falla en ejecución sin
  avisar al desplegar, así que el test es obligatorio.
- Cognito con grupos de roles: implementado y verificado en el Día 8 (`student`, `teacher`,
  `admin`).
- Todo módulo de servicio con Lambdas incluye `maven-shade-plugin` desde su creación.
- Todo handler Lambda necesita un constructor público sin argumentos (runtime Lambda
  instancia por reflexión).
- **Guía de estilo de arquitectura hexagonal**: fichero `guidelinesHexagonal-serverless.md`
  (base de conocimiento del Project) — versión propia adaptada del original
  (`guidelinesHexagonal.md`, Spring/JPA) a este stack (CDK/Lambda/DynamoDB, sin
  framework). Cubre las 5 skills originales completas (arquitectura hexagonal, design
  principles, git strategy, testing standards, XP/TDD). Se activa formalmente al cierre
  de la Fase 2 (Día 4), aplicada retroactivamente a Alumnos y Cursos.
  **No se versiona** (decisión de José, Fase 2 Día 7): deriva de un documento ajeno cuyo
  autor pidió que no fuera público. Ya no está en el repositorio (`git rm --cached` +
  regla en `.gitignore`); solo se conserva en el disco de José y en la base de
  conocimiento privada del Project. Las versiones anteriores siguen en el historial de
  git (aceptado por José, sin reescribir). No sugerir comitearlo. En un equipo nuevo hay
  que copiarlo a mano a `docs/`; la Skill `hexagonal-retrofit` lo lee en local.
- **4 conflictos entre la guía hexagonal y el código ya escrito, resueltos por José**:
  (1) adoptar `Id` (UUID real, no string legible) — **con impacto de contrato de API
  no trivial**: el servidor pasa a generar el ID, el cliente deja de decidirlo; se
  aplica solo a `courses-service` por ahora (Fase 2 Día 4), la migración retroactiva de
  `students-service` (Lambda ya en producción) queda para un día dedicado futuro que
  deberá incluir el cambio de contrato; (2) `Optional<T>` para lecturas opcionales,
  sin migración retroactiva pendiente (no había `findById` implementado); (3) **dos
  tipos de error único, no uno solo**: `ValidationError` (formato/invariante, siempre
  HTTP 422) y `DomainError` (`notFound`→404, `alreadyExists`→409, `other`→400) —
  decisión final de José, ajustada respecto a la propuesta inicial de un único
  `DomainError` con `ErrorType.validation`; (4) naming de tests sin prefijo `should`
  para tests nuevos, renombrado retroactivo de los ya escritos pendiente. Migración de
  `Course`/`CourseEnrollment` a `Id`+`ValidationError`/`DomainError`: en curso, parcial
  (ver Día 4 arriba) — `Course` usa un factory method (`Course.create(name,
  maxCapacity)`) que genera el `Id` internamente (constructor privado), variante propia
  de José sobre lo propuesto originalmente (constructor público recibiendo `Id`).
- **Aprobación humana por commit, en cualquier trabajo delegado a un agente**: José no
  delega la decisión de comitear — antes de cada `git commit`, el agente debe presentar
  qué cambió, un resumen breve del porqué, y el mensaje de commit propuesto, y esperar
  confirmación explícita antes de ejecutar el commit. Aplica a toda la Skill
  `hexagonal-retrofit` (añadido como paso 8 obligatorio en
  `.claude/skills/hexagonal-retrofit/SKILL.md`, Fase 2 Día 6) y, por extensión, a
  cualquier Skill futura que comitee en nombre del usuario.
- **Autenticación y autorización**: Cognito (User Pool) autentica y API Gateway valida el
  JWT antes de invocar la Lambda; **autorizar es decisión del handler**, que lee los
  grupos con `CallerGroups`. Siempre con **lista de permitidos** y denegación por defecto
  (sin identidad, grupo desconocido o claim mal formado = 403), comprobada lo primero.
  Es un control de acceso grueso en infraestructura; las reglas finas (p. ej. «un alumno
  solo sube su foto») pertenecerán a la capa de aplicación cuando exista el vínculo entre
  usuario de Cognito y alumno. Cualquier test de control de acceso nuevo se comprueba
  rompiendo el código a propósito.
- **Cada test propuesto lleva su motivo** (decisión de José, Fase 2 Día 8): qué riesgo o
  decisión protege, por qué falla (o pasa) en ese momento, y qué no cubre. No se
  entregan tests sin esa explicación, ni se da por sabido para qué sirven.
- **Patrón de reconstitución de entidades desde persistencia**: cuando una entidad
  tiene un factory method público con constructor privado (ej. `Course.create(...)`,
  que valida y genera `Id`), la reconstrucción desde el adaptador de persistencia usa
  un **segundo factory público**, `reconstitute(Id, ...)`, sin revalidar (los datos ya
  son de confianza) — no un constructor público expuesto sin más. Decidido en Fase 2
  Día 4, apoyado en `guidelinesHexagonal-serverless.md` §9.3 ("Organización de clase":
  admite más de un constructor/factory público) y §9.1 (nombres autoexplicativos que
  distingan intención: `create` = nuevo, `reconstitute` = ya existente). Nombre
  evaluado frente a alternativas (`fromPersistence`, `restore`, `of`); José mantiene
  `reconstitute` (término DDD estándar, Vaughn Vernon). Patrón a repetir en cualquier
  entidad futura con factory method + Id autogenerado.
- **`CourseCapacity` (Value Object) y reorganización `domain/` en subpaquetes**:
  decisión tomada en Fase 2 Día 4, **programada para la migración retroactiva al
  cierre de Fase 2** (no aplicada hoy). La guía nombra explícitamente
  `Quantity`/`Percentage` (ej. `CourseCapacity`) como candidato de VO (§4.3) y ya
  define la estructura `domain/entities/`+`domain/valueobjects/`+`domain/services/`+
  `domain/repositories/` en §1 — hoy `Course`/`CourseEnrollment` viven planos en
  `domain/`, desviación pendiente de corregir. Alcance ampliado a `students-service`:
  `Email` (VO) para `Student`, ya anticipado por la guía como "candidato inmediato...
  si el campo se repite" (§4.3). `firstName`/`lastName` se quedan como `String` plano
  (sin regla propia más allá de no-blanco, no hay caso de VO todavía). *(Aplicado en los
  Días 5 y 6.)*
- **Git Strategy**: Conventional Commits con descripción ≤50 caracteres, adoptado desde
  ya para commits nuevos. **Granularidad reforzada (decisión de José, Fase 2 Día 4)**:
  un commit por cada test individual que pasa a verde, nunca agrupado por bloque/día —
  aplicación estricta de §10 de la guía (*"Commit en cada test en verde — historial
  granular y reversible"*), que hasta ahora se venía dando agrupado por feature/día.
  Feature branches: se mantiene el flujo actual de commits
  directos a `main`, porque el pipeline self-mutating de Fase 1 Día 4 tiene su etapa
  `Source` apuntando explícitamente a `main` — cambiarlo rompería el trigger automático
  por commit. Nota abierta si en el futuro se prefiere adoptar feature branches con
  merge por hito.
- Arquitectura hexagonal backend: se activa formalmente al cierre de la Fase 2 (Día 4),
  con `EnrollStudentInCourseUseCase` como primer UseCase real, aplicada
  retroactivamente a Alumnos y Cursos.
- Arquitectura hexagonal frontend: se activa de forma incremental al inicio de la **Fase 5**
  (antes Fase 6).
- Pipeline CI/CD (CodeStar Connection GitHub + CodeBuild + CDK Pipelines
  self-mutating): operativo y verificado desde el cierre de Fase 1.
- Control de costes: PoC formativo, criterio de sustituir (no eliminar) — DynamoDB en
  vez de Aurora Serverless v2/DocumentDB, API Gateway HTTP API en vez de REST API.
  CodePipeline+CodeBuild: único coste fijo del proyecto (~$1/mes + minutos de build),
  aceptado explícitamente. SES (precio por correo y modo sandbox) y Bedrock (por token)
  sin verificar en vivo: se estiman y se comprueban antes de habilitarlos.
- TDD reforzado en código con SDK de AWS: todo adaptador SDK lleva tests de contrato
  con mocks/stubs, sin dependencia real de AWS en los tests unitarios (no se reabre).
  Un getter que solo devuelve una constante literal no requiere test dedicado.
- `cdk.json` vive en la raíz del repo, invocando
  `mvn -e -q -f infra compile exec:java -Dexec.mainClass=...`.
- El buildspec del `CodeBuildStep` de síntesis usa `mvn clean install` (no `package`):
  el `-f infra` en modo aislado necesita que los módulos hermanos estén instalados en
  el repositorio Maven local/del contenedor.
- La ruta del asset del jar de Lambda (`Code.fromAsset(...)`) se resuelve probando dos
  candidatos (relativo a la raíz del repo, relativo al módulo `infra`), porque el
  directorio de trabajo del proceso difiere según el invocador.
- Entorno de desarrollo local: José ha pasado de Linux a Windows durante la Fase 2 —
  vigilar diferencias de comportamiento de rutas/`cdk.json` si reaparecen errores ya
  vistos en Linux al volver a tocar `infra`/`cdk synth`/`deploy`.

- **Observabilidad (Día 9)** — métricas propias con EMF y dimensiones acotadas (D-20 del libro);
  retención de logs con `logRetention` aunque esté obsoleta, porque `logGroup` cambia el nombre
  del grupo y deja el actual huérfano y sin historial (D-21, deuda anotada: migrar en un día
  dedicado); alarmas `Errors` por Lambda con un tema SNS compartido y correo suscrito a mano
  (D-28); arranque en frío de Java asumido en el PoC, sin SnapStart ni más memoria por ahora
  (D-27); CLI de CDK con `@latest` en el pipeline (D-26); toda pieza nueva de infraestructura
  lleva un test sobre **la pila real** (D-29).
- **Alarma sobre `AccessDenied` (D-30)**: serie agregada con `DimensionSet` vacío (no una
  alarma por combinación ni métricas matemáticas); `Sum` en 5 min, `>= 10`, 2 de 3,
  `NOT_BREACHING`, tema SNS compartido, sin acción en `OK`. Umbral 10 es un valor de PoC,
  sin base en tráfico real.
- **Idioma del libro de estudio**: inglés, desde la edición 4 (6-11-2026). La regla «código en
  inglés, explicación en español» sigue vigente para el resto del proyecto; esta memoria sigue
  en español. El libro se entrega solo en PDF y EPUB.

## Incidentes relevantes (lecciones operacionales, no repetir)
- `git clean -xfd` sin comprobar `git status` primero borró todo el trabajo no
  comiteado del Día 4 de Fase 1 (la flag `-x` ignora el `.gitignore`). Reconstruido
  íntegramente. Lección: comitear al cerrar cada bloque de TODOs resueltos; nunca usar
  `-x` sin verificar `git status` antes.
- Bloqueo circular (deadlock) de self-mutation: un buildspec roto en `Synth` impide
  que `UpdatePipeline/SelfMutate` llegue a ejecutarse — hay que romper el círculo con
  un `cdk deploy` manual del propio `PipelineStack`.
- Orden de build de Maven con `-f` (modo aislado): necesita `mvn clean install` (no
  `package`) antes de `cdk synth`, para que los módulos hermanos estén en `~/.m2`.
- Jar delgado sin dependencias desplegado a Lambda → `NoClassDefFoundError` en
  producción. Fix: `maven-shade-plugin`, configurado preventivamente desde la creación
  de cada módulo de servicio.
- Lambda sin constructor sin argumentos → fallo de inicialización silencioso en
  producción. Fix: todo handler expone un constructor público sin argumentos.
- Domain Service con dependencia de Infrastructure inyectada (Fase 2 Día 3): un primer
  intento de `EnrollmentEligibilityService` importaba
  `DynamoDbCourseEnrollmentRepository` directamente, violando la regla de dependencias
  y además no compilando (campo `static final` asignado desde constructor de
  instancia). Corregido a función estática pura sin estado. Lección: un Domain Service
  nunca resuelve sus propios datos — los recibe como parámetros de quien lo invoca
  (el futuro UseCase).
- Caché de compilación de Maven: una clase de test nueva puede no ejecutarse si
  Surefire reporta "Nothing to compile - all classes are up to date" sin haber
  recompilado de verdad. Verificar siempre el número total de tests ejecutados contra
  el esperado; si no cuadra, repetir con `mvn clean test`, no asumir que el build está
  realmente al día solo porque no dio error.

- Un test con la respuesta de DynamoDB mockeada a mano puede pasar en verde mientras el
  código real está roto: `findById` leía un atributo `id` que `save()` nunca escribía
  (Fase 2 Día 5). Los tests de adaptador que leen deben construir su respuesta a partir
  de lo que escribe el propio `save()`, o al menos aserciones cruzadas sobre los
  atributos escritos. Lo detectó el informe de Claude Code, no la suite.
- Parches generados por un agente sobre un working tree que ya contiene sus cambios no
  se pueden aplicar con `git apply` (el contexto "antes" ya no existe). Se comprueba con
  `git apply --reverse --check`. Si el árbol ya está en el estado final, lo más simple
  es comitear ese estado en vez de reconstruir el historial.
- Un `403 Forbidden` con cabeceras de CloudFront contra una HTTP API regional (que no
  debería pasar por CloudFront) es señal de estar llamando a la URL equivocada, no de
  un fallo de permisos real — José tenía varias APIs en la cuenta (`PortFolioApi` de
  otro proyecto) y copió el ID incorrecto (Fase 2 Día 6). Verificar el ID de API contra
  la consola (**API Gateway → APIs**) antes de asumir un problema de IAM/CORS/WAF.
- En Windows, con VS Code abierto, `mvn clean ...` puede fallar en `infra` con `Unable to
  create test class ... CoursesTableConstructTest` y, en el `.dump` de
  `target/surefire-reports`, `ClassNotFoundException` (Fase 2 Día 7). La clase existe: el
  servidor de Java de la extensión de Red Hat (o el antivirus) regenera `target/` a la
  vez que Surefire la carga. El aviso `Cannot use PPID ... NOOP events` del mismo
  fichero es ruido de Surefire 2.22 en Windows 11. Con VS Code cerrado, el mismo
  `mvn clean install` pasó (5 módulos). No es un fallo del proyecto: no tocar código ni
  `pom.xml` ante este síntoma; diagnóstico por el `.dump`, no por la consola.
- Verificación desde PowerShell en Windows (Fase 2 Día 7): `curl` es un alias de
  `Invoke-WebRequest` y no acepta `-i` (queda esperando el parámetro `Uri`); usar
  `curl.exe`. Una ventana abierta en `C:\WINDOWS\System32` no permite crear ficheros: el
  `PUT` falló solo porque `prueba.txt` no existía, antes de llegar a S3 — trabajar desde
  la carpeta de usuario. Para leer la respuesta JSON del handler (llega como
  `text/plain`) usar `Invoke-WebRequest` y `ConvertFrom-Json`, no `Invoke-RestMethod`. En
  este equipo no está instalado el CLI de CDK, y no hace falta: el pipeline ejecuta su
  propio `cdk synth`.
- Un `GET` que devuelve una URL firmada de S3 no prueba el permiso del bucket: firmar no
  llama a S3. El permiso solo se ejerce al hacer el `PUT`; esa es la comprobación que
  cierra el día.

- **CLI de CDK desfasada** (Día 9): `cdk synth` fallaba en CodeBuild con «Cloud assembly schema
  version mismatch» porque la CLI estaba fijada a una versión vieja. `Synth` usa la definición
  *actual* del pipeline, así que corregir el repositorio no basta: hay que editar el buildspec
  en la consola, reintentar **desde CodePipeline** (lanzar «Start build» desde el proyecto de
  CodeBuild se rechaza) y corregir el repositorio antes de que `SelfMutate` reescriba la
  versión vieja.
- **Construct sin instanciar** (Día 9): seis tests en verde y cero alarmas en AWS. Los tests de un
  construct lo montan a mano y no prueban la pila real. Un test `StudentsStackTest` por cada
  pieza de infraestructura.
- **Test sobre una pila vacía**: el primer `StudentsStackTest` falló con el mensaje correcto pero
  por la razón equivocada (un `Stack` vacío; la pista era el aviso «Resources section must exist
  and be non-empty»). Un rojo no vale si no se sabe por qué falla; se comentó el construct para
  ver el rojo auténtico.
- **Test en la clase equivocada**: un test de umbral cayó en la clase de la API; su `forEach`
  no iteró y los experimentos salían en verde. Cada test con `forEach` empieza comprobando
  cuántos recursos hay; y se cuadra el recuento de tests por clase.
- `Code.fromInline` se rechaza con un runtime de Java («Inline source not allowed for java17»);
  para dobles de prueba que no se ejecutan sirve un runtime de Node.js.
- La consola de trazas busca por defecto en los últimos 5 minutos: con 0 resultados, ensanchar la
  ventana antes de sospechar de la configuración.
- Credenciales de prueba: el usuario de prueba tenía grupo `student` y una contraseña conocida
  (pegada en la conversación); se borra al terminar y se comprueba con `list-users`.
- **Enlace roto en el README** (22-11-2026): apuntaba a `./memoria-progreso.md` en la raíz, pero
  el fichero vive en `docs/`. Corregido en la reescritura del README.
- **Rojo por la razón equivocada en el test del stage** (Fase 3 Día 1): el primer fallo decía
  `Expected stack not found: Test-StudentsStack`, es decir, un prefijo de nombre mal supuesto
  (`Test` frente a `TestStage`), no la pila que faltaba. Antes de implementar, comprobar que el
  rojo es por la causa prevista; ante la duda, imprimir los nombres reales.
- **Verde sin guardar** (Fase 3 Día 1): una ejecución de `mvn` corrió con el fichero de test
  modificado pero sin guardar (punto en la pestaña del editor) y devolvió el resultado viejo.
  Guardar antes de ejecutar.

## Servicios AWS de la hoja de ruta original ya acoplados
- DynamoDB — Fase 1, Día 1.
- AWS Lambda — Fase 1, Día 3.
- Amazon API Gateway (HTTP API) — Fase 1, Día 3.
- AWS CodePipeline + AWS CodeBuild — Fase 1, Día 4, operativo y verificado.
- Amazon S3 (URL prefirmada de subida) — Fase 2, Día 7, operativo y verificado.
- Amazon Cognito (User Pool, grupos, autorizador JWT) — Fase 2, Día 8, operativo y verificado.
- Amazon CloudWatch (retención de logs, métricas EMF, alarmas) + Amazon SNS + AWS X-Ray —
  Fase 2, Día 9, operativo y verificado.

**Previstos tras el cambio de alcance (aún sin acoplar):** Amazon SNS con filtros hacia SQS
(Fase 4; de la hoja de ruta, Días 23-24), Amazon SQS con DLQ y respuesta parcial de lote
(Fase 4, consolidación), Amazon SES (Fase 4), Amazon Bedrock (Fase 4B) y Amazon Translate
(opcional, Fase 4B).

## Pendiente / próximo día
**Fase 3, Día 1 — cerrado y verificado en AWS (27-11-2026).** Tabla `SubjectsTable` con la
relación curso-asignatura y el índice inverso `SubjectCoursesIndex`, desplegada por el
pipeline. `infra`: 30 tests. Detalle en «Hecho hasta ahora».

**Fase 3, Día 2 — siguiente (a confirmar con «continuar»), una pieza por turno:**
1. Módulo Maven `subjects-service` (pom con `maven-shade-plugin` desde el inicio y
   `<module>` en el pom raíz); commit `chore(subjects): add subjects-service module`.
2. Dominio `Subject` (autovalidado, `Id` generado en `create()`, `reconstitute()`), con TDD.

**Mini-lección pendiente, antes de la Fase 4:** instanciar `CoursesTableConstruct` en una pila
(`CoursesStack`) con su test sobre la pila real y añadirla al *stage*; hoy la tabla de Cursos
no existe en AWS y las matrículas la necesitan.

**Fase 3 — Asignaturas (alcance provisional):** relación curso-asignatura y GSI inverso
(**hecho en el Día 1**), jerarquía padre/hija con GSI sobre `parentId`, un día dedicado a
paginación por cursor.

**Fase 4 — Avisos (esqueleto provisional, el contenido se entrega día a día):**
1. Vínculo usuario de Cognito ↔ alumno (antes pendiente; sin él un alumno no puede leer sus
   avisos). Probablemente con un atributo del usuario o el `sub` guardado en el alumno.
2. Dominio `Announcement` y Domain Service de resolución de destinatarios (curso y
   asignatura, sin repetidos), con TDD.
3. Publicación por el profesor (grupo `teacher`/`admin`) y canal dentro de la app (el alumno
   consulta sus avisos).
4. Reparto asíncrono: SNS → SQS con DLQ → Lambda trabajadora (lote parcial con
   `ReportBatchItemFailures`, idempotencia, concurrencia limitada).
5. Canal de correo con SES como segundo adaptador de salida (ojo: modo sandbox y direcciones
   verificadas; comprobar el precio en vivo).
6. Filtros de SNS por canal/urgencia.
7. Observabilidad del flujo: métricas EMF y alarma por mensajes en la DLQ.

**Fase 4B — IA con Bedrock (propuesta, tras la Fase 4):**
- Borrador de avisos (el caso recomendado): el profesor escribe dos líneas y el modelo propone
  el aviso completo; puerto `AnnouncementDrafter`, adaptador de Bedrock; el profesor revisa
  y envía. No lleva datos de alumnos al prompt.
- Clasificación de urgencia: etiqueta `urgent`/`task`/`info` como atributo del mensaje, que
  los filtros de SNS usan para enrutar (urgentes por correo y app, informativos solo por la
  app); el profesor puede corregirla antes de enviar.
- Traducción de avisos (opcional) con Amazon Translate, más barato y determinista que un LLM.
- Reglas: ver «IA: la IA propone, el profesor confirma» en las decisiones. Puntos sin
  verificar: precio de Bedrock, qué modelos hay en eu-west-1 (o con perfil de inferencia
  entre regiones) y si hay que solicitar acceso.

**Fase 5 — Angular** (antes Fase 6): hexagonal frontend incremental. Necesitará CORS en el
bucket y en la API, SRP en vez de `USER_PASSWORD_AUTH`, y `Content-Type: application/json`.

**Cierres de los días anteriores (resumen, sin cambios):**

**Fase 2, Día 5 — cerrado** (Skill definida, `courses-service` migrado, bug del
atributo `id` corregido, mensaje duplicado limpiado).

**Resuelto, sin commit propio**: `EnrollStudentInCourseUseCase` ya llama a
`EnrollmentEligibilityService.canEnroll(...)` en vez de comparar
`currentEnrollments`/`maxCapacity` inline — el cambio quedó incluido dentro del commit
`refactor(courses): apply hexagonal retrofit` en vez de en un commit aparte (José lo
confirma tras revisar el código ya comiteado, no fue un paso deliberado de ese commit).

**Fase 2, Día 6 — cerrado.** Retrofit de `students-service` aplicado, commiteado paso a
paso con aprobación explícita, desplegado vía pipeline y verificado con `curl -i` real
(422 en validación, 201 con `id` generado por el servidor). Ver detalle completo en el
diario ("Hecho hasta ahora") y las dos decisiones que quedan ahí documentadas
(422 sin excepción; `id` en el body de respuesta).

**Cierre de las dos tareas menores, antes de abrir el Día 7:**
- **Javadoc de `CourseRepository`**: corregido — el texto ya no sugiere que las
  operaciones de matrícula son un pendiente ("not part of this port yet"), ahora explica
  que viven permanentemente en un puerto distinto (`CourseEnrollmentRepository`) por
  tratarse de un agregado independiente. Commit: `docs(courses): fix stale
  CourseRepository javadoc`.
- **`Student.reconstitute`/`Email.reconstitute`**: **pospuesto**, mismo criterio que
  `CoursesServiceFactory` (no se construye infraestructura sin consumidor real — hoy
  no hay ningún UseCase ni handler que llame a `findById` en `students-service`). Se
  implementará el día que exista ese consumidor.
- **Decisión sobre los alumnos de Fase 1 con IDs no-UUID** (`"s-001"` y similares):
  **resuelta**. Son datos de prueba generados con `curl` durante la verificación de la
  Fase 1, sin valor de negocio que preservar. Cuando se implemente `findById` en
  `students-service`, esos ítems antiguos simplemente no serán recuperables por ese
  método (`Id.generateFromPlainTextIdentifier` los rechazará con `ValidationError`) —
  se documenta como limitación conocida y aceptada, sin migración de datos. Si llegan a
  estorbar, se borran de la tabla a mano.

**Fase 2, Día 7 — cerrado y verificado en producción (10-10-2026)** — S3 presigned URL
(foto de alumno). `students-service` (18 tests) e `infra` (9 tests) en verde; desplegado
por el pipeline y comprobado con `GET` 200, `PUT` 200 directo a S3 y 422 con id mal
formado (detalle en "Hecho hasta ahora"). Revisado antes del push el `git diff
origin/main -- infra/`: solo el cableado del Día 7, sin tocar la tabla ni la ruta
`POST /students`; el permiso quedó acotado a `bucket.arnForObjects("students/*")`.

**Fase 2, Día 8 — cerrado y verificado en producción (21-10-2026)** — Cognito: User Pool,
grupos, autorizador JWT en las dos rutas y control de acceso por grupo en los dos
handlers. `students-service` (37 tests) e `infra` (14 tests) en verde; desplegado por el
pipeline y comprobado con las seis llamadas (401, 401, 403, 200, 403, 201). Detalle en
"Hecho hasta ahora".

**Fase 2, Día 9 — cerrado y verificado en AWS (6-11-2026)** — Observabilidad: métrica
`AccessDenied` con EMF, retención de logs de 2 semanas, alarmas de errores con tema SNS y aviso
por correo, alarmas cableadas en la pila real y trazas leídas. `students-service` (51 tests) e
`infra` (22 tests) en verde. Detalle en «Hecho hasta ahora».

**Pendientes que dejan los Días 7 y 8 (ninguno bloquea la Fase 3):**
- **Varios grupos en un mismo usuario**: los tests unitarios asumen `[teacher admin]`
  (separado por espacios). Prueba real con un usuario en `teacher` y `student`: **200**,
  que es evidencia débil, porque un 200 es compatible con una lista separada por comas
  siempre que `teacher` no vaya primero (`parse` separa solo por espacios y vería
  `teacher,`). No se conoce el orden en que llega el claim. El fallo posible es cerrado (un
  403 a un usuario legítimo) y hoy nadie tiene más de un grupo. Para resolverlo del todo
  hace falta ver el valor que recibe la Lambda con un log temporal o el orden de
  `cognito:groups` en el token; si llega con comas, ajustar `parse` y su test.
- **`USER_PASSWORD_AUTH`** envía la contraseña tal cual a Cognito (por TLS); aceptable para
  pruebas, pero el frontend de la Fase 5 debe usar SRP y cambiar el cliente.
- **Propiedad del recurso**: sin vínculo entre usuario de Cognito y alumno, el grupo
  `student` no puede nada. Se aborda como primera tarea de la Fase 4.
- **`Content-Type: application/json`** en las respuestas de los handlers (hoy salen como
  `text/plain`), con su test, en `RegisterStudentHandler` y `RequestStudentPhotoUploadHandler`.
- **Limpieza** en `RequestStudentPhotoUploadHandler`: constante `GROUPS_CLAIM` e import
  `Optional` sin usar. (`CallerGroups.isEmpty()` ya tiene consumidores y test desde el Día 9.)
- **Limitación conocida**: el endpoint de la foto firma una URL para cualquier UUID válido,
  exista o no ese alumno (el `UseCase` no consulta `StudentRepository`). Ya hay
  autenticación y solo `teacher` y `admin` pueden pedirla, pero un profesor podría dejar
  objetos huérfanos; comprobar la existencia del alumno queda para más adelante. Tampoco
  hay CORS en el bucket ni en la API: hará falta en la Fase 5.
- Opcionales: test `returns400WhenPathParametersAreNull`, test `failsFromNullIdentifier`
  en `commons`, un test que fije los identificadores lógicos de las dos Lambdas (con
  `functionName` fijo, cambiarlos hace fallar el despliegue con «ya existe»), y actualizar
  el Javadoc de `StudentsStack` (no menciona el bucket ni el pool).

**Pendientes que deja el Día 9 y la lección de la alarma:**
- ~~Sin alarma sobre `AccessDenied`~~ — **resuelto el 20-11-2026** (D-30).
- Sin probar en vivo: la alarma de `RegisterStudentFunction` y el motivo `NoGroups`
  (cubiertos por tests locales).
- **X-Ray**: no se sabe si DynamoDB y S3 aparecen en las trazas (los 403 salen antes de
  llamarlos); hace falta una llamada de un `teacher` que llegue a DynamoDB.
- **`logRetention` obsoleta** (D-21): migrar a `logGroup` en un día dedicado.
- Las alarmas `Errors` siguen con el test débil (solo comprueban `AlarmActions`; la alarma
  nueva comprueba el `Ref` del tema).
- Presentación: rellenar los corchetes de la diapositiva de X-Ray con 1,8 a 2,7 s (arranque en
  frío) y 7 a 10 ms (en caliente), con la salvedad de que miden solo rechazos 403.
- Actualizar la presentación y el libro en cada cierre (el libro crece como capítulo 14 y
  siguientes, y actualiza el 10, el 11, el 12, el 13 y el anexo E). **Revisar tras el cambio
  de alcance** los pasajes del libro y de la presentación que mencionan exámenes, respuestas
  o la corrección con IA.

**`CoursesServiceFactory`** sigue pospuesta hasta que exista el Lambda handler de
matrícula (no se crea infraestructura sin consumidor).

## Notas y dudas abiertas
- Race condition entre `countEnrollments()` y `enroll()` en `CourseEnrollment` (Fase 2
  Día 3): aceptada conscientemente para el volumen de tráfico de este PoC. Solución
  correcta identificada para el futuro: `TransactWriteItems` con contador atómico en el
  Item de Curso, si el proyecto evolucionara hacia tráfico concurrente real.
- Ningún recurso con coste fijo por tiempo salvo CodePipeline/CodeBuild (aceptado) —
  no aplica la salvaguarda de `cdk destroy` entre sesiones más allá de eso.
- Contrastado contra el material oficial de certificación AWS Developer (`Developing on
  AWS`, guía de estudiante v4.6.4): confirma compatibilidad total con el stack del
  proyecto (IAM, S3, DynamoDB con GSI, Lambda, API Gateway, Cognito, CloudWatch/X-Ray).
  Única discrepancia sin impacto: el curso usa AWS SAM como IaC de referencia en su
  capstone; este proyecto mantiene CDK (decisión ya fijada, no se reabre) — si el
  examen pregunta por sintaxis SAM específica, el código CDK no prepara para ese
  detalle, aunque los conceptos de IaC sí son transferibles.
- **Pendiente menor del Día 1**: mejorar los Javadoc de `SubjectsTableConstruct` y
  `SubjectsStack` (hoy solo repiten el nombre de la clase; deberían explicar el «porqué»).
- **Instrucciones del Project desactualizadas** (a ajustar a mano en la página del Project,
  si José quiere): el «propósito de negocio» y el mapeo curso→AWS aún mencionan exámenes y
  respuestas; la tabla de mapeo y el orden de fases del texto del Project quedan obsoletos
  frente a este documento.
