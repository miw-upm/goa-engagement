# Guia de estilo y arquitectura - GOA Engagement

Documento normativo para contribuir en `goa-engagement`.

## Niveles de regla

- `DEBE`: obligatorio.
- `DEBERIA`: recomendado, salvo razon tecnica explicita.
- `PUEDE`: opcional.

## Responsabilidades arquitectónicas

Antes de editar, sigue la operación desde el consumidor hasta la persistencia. Identifica el microservicio dueño de la regla y reutiliza el caso de uso existente. Una regla debe tener una única implementación de referencia para todas las entradas. Angular presenta, recoge datos y puede anticipar errores. El servidor debe decidir y validar aunque se invoque directamente la API.

- **Resource y DTO** reciben la petición, aplican la seguridad HTTP, validan estructura y formato, convierten los datos y devuelven la respuesta. Delega el caso de uso. Mantén fuera de esta capa los cálculos, las decisiones de estado y la persistencia.
- **Service** coordina el caso de uso. Obtiene el actor y el estado vigente, comprueba los permisos sobre el recurso, invoca el modelo y coordina escrituras e integraciones. Si hay varios efectos, define cómo se manejan los fallos parciales y los reintentos.
- **Modelo de dominio** encapsula cálculos, valores de negocio predeterminados, invariantes y transiciones válidas. Sitúa las reglas entre varios objetos en una política o servicio de dominio cuando no pertenezcan a uno solo. Mantén las reglas puras independientes de HTTP, MongoDB y clientes externos.
- **Gateway o puerto de salida** expresa la operación que necesita el dominio en su propio vocabulario. El **adaptador** implementa consultas, persistencia, mapeos y llamadas externas. Puede ejecutar una escritura condicional para garantizar una regla definida por el dominio. Evita decidir la política en el repositorio, la entidad Mongo o el cliente remoto.

### Aplicación en goa-engagement

- El modelo establece las condiciones de presupuesto, los importes o propuestas admisibles, los intervinientes, los pagos y las reglas de firma. La plantilla PDF representa las condiciones que el dominio ya ha decidido.
- En la edición de hojas y autorizaciones, el servicio carga el documento persistido y consulta al modelo si admite cambios. Prueba el rechazo cuando ya existen firmas que impiden editar, incluso si la petición omite las firmas.
- Al firmar, comprueba en el servidor las condiciones de aceptación exigidas y la identidad del firmante. Distingue estos requisitos de la validación del enlace, que corresponde a goa-user.

## Comprobación antes de entregar

1. Comprueba que ninguna pantalla, DTO, plantilla o integración tenga que reproducir la regla. Reutiliza contratos compatibles. Justifica cualquier cambio de API o persistencia por una necesidad del caso de uso.
2. Para cambios de comportamiento, prueba la regla aislada y el caso de uso sin Angular. Cubre éxito, rechazo y límites relevantes. En actualizaciones, contrasta los datos recibidos con el estado guardado. Verifica que un rechazo no deje efectos indebidos.
3. Ejecuta las pruebas pertinentes del repositorio y revisa el diff. Informa de la capa responsable, la cobertura y las comprobaciones pendientes. Evita refactorizaciones o migraciones ajenas al encargo.

## Arquitectura general

Sistema de microservicios con Eureka + API Gateway + servicios Spring Boot.

```text
Cliente -> goa-gateway -> goa-engagement
goa-engagement -> goa-user / goa-support (Feign)

goa-gateway y microservicios <-> goa-eureka (registro y descubrimiento)
```

Los servicios incorporan `goa-commons` como biblioteca.

## Estructura real del microservicio

```text
es.upm.api/
  adapter/
    in/
      resources/
        dtos/
        httperrors/
    out/
      legal/mongo/
      user/feign/
      support/feign/
  configurations/
  domain/
    model/
      criteria/
      external/
    ports/out/
      legal/
      support/
      user/
    services/
      support/
```

Notas:
- El proyecto usa un enfoque de puertos y adaptadores.
- No hay capa `infrastructure` separada: los adaptadores de salida estan en `adapter.out`.

## Resources HTTP (`adapter.in.resources`)

- DEBE usar `@RestController` y sufijo `Resource`.
- DEBE delegar logica de negocio a `domain.services`.
- DEBE definir rutas base y subrutas como constantes `public static final String`.
- DEBE usar inyeccion por constructor con `@RequiredArgsConstructor`.
- DEBE aplicar seguridad con `@PreAuthorize` y constantes de `es.upm.miw.security.Security`.
- NO DEBE usar expresiones SpEL literales en anotaciones de seguridad.
- DEBERIA usar `@Valid` en cuerpos de entrada cuando aplique.
- DEBERIA usar `@ModelAttribute` para criterios de busqueda.

Resources actuales:

- `AdministrativeAuthorizationResource`
- `AuthorizationPurposeTemplateResource`
- `CustomerFileDownloadResource`
- `EngagementLetterResource`
- `LegalProcedureTemplateResource`
- `LegalTaskResource`
- `SystemResource`

## DTOs y contratos HTTP

- DEBE ubicar DTOs HTTP explicitos en `adapter.in.resources.dtos`.
- DEBE mantener DTOs de entrada separados de modelos de dominio cuando exista flujo publico con requisitos propios.
- NO DEBE incluir lógica de negocio en DTOs.

DTOs HTTP locales actuales:

- `AcceptanceEngagementCreationDto`
- `AccessLinkResponseDto`
- `AdministrativeAuthorizationAccessLinkCreationDto`
- `AdministrativeAuthorizationSignatureCreationDto`
- `EngagementAccessLinkCreationDto`
- `EngagementBudgetViewDto`
- `ReadStatusDto`

DTOs externos usados desde commons:
- `ApplicationInfoDto` (`/system`)

## Dominio (`domain`)

- DEBE ubicar modelo de negocio en `domain.model`.
- DEBE ubicar filtros de busqueda en `domain.model.criteria` con sufijo `FindCriteria`.
- DEBE ubicar snapshots de otros microservicios en `domain.model.external`.
- DEBE ubicar interfaces de salida en `domain.ports.out`.
- DEBE ubicar casos de uso en `domain.services`.

Modelos principales:

- `AcceptanceEngagement`
- `AdministrativeAuthorization`
- `AdministrativeAuthorizationSignature`
- `AuthorizationPurposeTemplate`
- `CustomerFileDownload`
- `EngagementLetter`
- `LegalProcedure`
- `LegalProcedureTemplate`
- `LegalTask`
- `PaymentMethod`

## Servicios (`domain.services`)

- DEBE usar `@Service` y sufijo `Service`.
- DEBE trabajar con modelo de dominio, no con entidades Mongo.
- DEBE acceder a infraestructura via puertos (`domain.ports.out`), no via repositories concretos.
- DEBERIA mantener nombres de operaciones consistentes: `create`, `read`, `update`, `delete`, `find`.
- DEBE generar IDs de agregados en capa de servicio cuando el flujo lo requiera.
- DEBE delegar las invariantes y cálculos al modelo. Los métodos privados del servicio pueden organizar la coordinación del caso de uso.
- DEBE codificar datos sensibles antes de persistirlos (ejemplo: token de firma/descarga, identidad, email, IP).

## Persistencia Mongo (`adapter.out.legal.mongo`)

- DEBE usar entidades con sufijo `Entity`.
- DEBE marcar colecciones con `@Document` e IDs con `@Id`.
- DEBERIA usar `@Indexed(unique = true)` para campos de unicidad funcional.
- PUEDE usar `@DBRef` cuando la relacion lo exija (ej. tareas en plantilla de procedimientos).
- DEBE mapear `Entity <-> Domain` dentro de la propia entidad/adaptador.
- DEBERIA reutilizar `BeanUtils.copyProperties` donde encaje con el modelo actual.

Regla de adaptadores:
- DEBE implementar los puertos de `domain.ports.out`.
- DEBE traducir errores de acceso en excepciones de dominio (`NotFoundException`, `ConflictException`, etc.).

## Integraciones externas (`adapter.out.user.feign`, `adapter.out.support.feign`)

- DEBE aislar llamadas a otros microservicios en clientes/adaptadores Feign.
- DEBE mantener contratos remotos fuera de servicios de dominio.
- En los clientes que usan `FeignConfig`, la cabecera `Authorization` lleva:
  - token del contexto JWT si existe;
  - token tecnico via `TokenManager` en caso contrario.

Clientes actuales:

- `GoaUserClient` (usuarios y access links)
- `GoaSupportClient` (perfil público, logo y envío de correo HTML con o sin adjunto)
- `GoaSupportCompanyClient` (perfil completo y sello, siempre con token técnico)

## Seguridad

- DEBE mantener coherencia entre:
  - reglas `@PreAuthorize` en resources;
  - reglas de `SecurityFilterChain` en `ResourceServerConfig`.
- DEBE mantener `SessionCreationPolicy.STATELESS`.
- DEBE permitir solo endpoints publicos definidos explicitamente (`/system`, docs OpenAPI, y rutas tokenizadas de lectura/firma).
- DEBERIA revisar cualquier nueva ruta publica en ambos niveles (filtro + metodo).

## Excepciones y manejo de errores

- DEBE usar excepciones de dominio de `es.upm.miw.exception`.
- DEBE centralizar mapeo HTTP en `adapter.in.resources.httperrors.ApiExceptionHandler`.
- NO DEBE introducir manejo de errores ad hoc en cada resource salvo casos puntuales.

## Configuracion y perfiles

- DEBE ubicar configuracion tecnica en `configurations`.
- DEBE usar perfiles para datos de prueba:
  - `DatabaseSeederDev` solo en `dev` y `test`.
- DEBERIA mantener IDs semiestables en seeder cuando los tests dependan de datos iniciales.

## Testing

Convencion actual:
- Integracion: `*IT`
- Unitario/repo puntual: `*Test`
- Verificacion puntual de PDF: `EngagementLetterPdfCheck`

Reglas:
- DEBE cubrir casos felices y de error.
- DEBE incluir pruebas de seguridad/autorizacion en endpoints sensibles.
- DEBERIA mockear dependencias remotas (`GoaUserClient`, `GoaSupportClient`) en IT de servicio/resource.
- DEBERIA evitar dependencia temporal fragil (`now`) salvo que sea necesaria por comportamiento.

## Tecnologia y build

- Java
- Spring Boot
- Spring Cloud
- Base de datos: MongoDB
- Cliente HTTP interno: OpenFeign
- Documentacion API: springdoc OpenAPI

Reglas de build:
- DEBE compilarse con la version de Java indicada en el `pom.xml`, que tambien define las versiones de Spring Boot y Spring Cloud.
- DEBERIA mantener annotation processing de Lombok correctamente habilitado en IDE/CI.

## Antipatrones prohibidos

- Logica de negocio en resources o en entities Mongo.
- Acceso directo a `MongoRepository` desde `domain.services`.
- SpEL literal en `@PreAuthorize`.
- Mezclar contratos de microservicios externos dentro del modelo de dominio.
- Exponer datos sensibles en claro despues de procesos de firma/descarga.

# Convención de nombres de modelos

## Dominio

Los modelos de dominio se nombran en singular y sin sufijo técnico.

Reglas:
- DEBE ubicarse en `domain.model`.
- DEBE representar conceptos de negocio.
- NO DEBE usar sufijos como `Model`, `Dto` o `Entity`.
- PUEDE utilizarse para devolver la respuesta.
- PUEDE utilizarse para entradas HTTP.

## DTOs

Los DTOs HTTP se nombran con el sufijo `Dto`.
Formato: `<Concepto><Accion>Dto`
- creation, updating...: entradas
- response: salida
- sin sufijo: E/S

Reglas:
- DEBE ubicarse en `adapter.in.resources.dtos`.
- DEBE usar sufijo `Dto`.
- DEBE representar contratos HTTP explícitos.
- DEBEN mantenerse separados del modelo de dominio cuando el contrato HTTP no coincida exactamente con el dominio.
- DEBE depender de modelos del dominio.
- NO DEBE contener lógica de negocio.

## Entidades Mongo

Las entidades Mongo se nombran con el sufijo `Entity`.
Formato: `<Modelo>Entity`

Reglas:
- DEBE ubicarse en `adapter.out.<contexto>.mongo.<agregado>`.
- DEBE representar la estructura persistida en MongoDB.
- DEBE usar `@Document` si no es embebida.
- El identificador persistido DEBE usar `@Id` si no es embebido.
- Las entidades embebidas DEBEN usar el sufijo `Entity`.
- DEBE encargarse del mapeo entre entidad y dominio cuando aplique.
- NO DEBE contener lógica de negocio.

## Criterios de búsqueda

Los criterios de búsqueda se nombran con el sufijo `FindCriteria`.
Formato: `<Modelo>FindCriteria`

Reglas:
- DEBE ubicarse en `domain.model.criteria`.
- DEBE representar filtros de consulta.
- DEBE usarse como criterios de búsqueda, normalmente con `@ModelAttribute`.
- Los campos DEBEN ser null-safe.
- NO DEBE contener lógica de negocio.

## Snapshots externos

Los modelos que representan datos de otros microservicios se nombran con el sufijo `Snapshot`.
Formato: `<Concepto>Snapshot`

Reglas:
- DEBE ubicarse en `domain.model.external`.
- DEBE representar una copia local de datos externos, solo de los campos que interesen en este microservicio.

