# Guia de estilo y arquitectura - GOA Engagement

Documento normativo para contribuir en `goa-engagement`.

## Niveles de regla

- `DEBE`: obligatorio.
- `DEBERIA`: recomendado, salvo razon tecnica explicita.
- `PUEDE`: opcional.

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
- DEBERIA evitar logica de negocio en DTOs.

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
- DEBE encapsular reglas de negocio en metodos privados cuando la regla no sea trivial.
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

