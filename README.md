# InventLab

InventLab es la aplicación de inventario de laboratorios del ecosistema LabConnect. Administrará equipos, categorías y laboratorios con almacenamiento y usuarios propios.

El repositorio se encuentra en preparación. La integración de lectura de nivel A y la sincronización de estados de nivel B todavía no están implementadas.

## Flujo de ramas

`main` conserva el commit inicial. El desarrollo se realiza en `develop` o en ramas cortas creadas desde ella. Los cambios se revisan mediante pull requests; la promoción sigue `develop` → `test` → `prod`, también mediante pull requests. No se hacen pushes directos a `test` ni `prod`.

Las ramas locales se crean desde el commit inicial. Su publicación, protección y los webhooks están pendientes de coordinación y configuración en GitHub.

## Preparación local

Se requieren Java 21, Maven, Node.js compatible con Vite y MySQL 8. Configurar `DB_URL`, `DB_USER` y `DB_PASSWORD` para una base local y un usuario sin privilegios de administrador. En `service/`, ejecutar `mvn verify` y `mvn spring-boot:run`. En `client/`, ejecutar `npm ci`, `npm run lint`, `npm run build` y `npm run dev`.

El backend todavía no implementa login ni funcionalidades de inventario. La configuración inicial de seguridad de Spring restringe las solicitudes. La configuración de contenedores y la verificación en EC2 están pendientes.

Se usa Spring Boot 3.5.16 por decisión explícita del responsable; la línea 3.5 ya terminó su soporte abierto. Debe acordarse una actualización antes de depender de ella para producción.
