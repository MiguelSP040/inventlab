# InventLab

InventLab es la aplicación de inventario de laboratorios del ecosistema LabConnect. Administrará equipos, categorías y laboratorios con almacenamiento y usuarios propios.

El repositorio se encuentra en preparación. La integración de lectura de nivel A y la sincronización de estados de nivel B todavía no están implementadas.

## Flujo de ramas

`main` conserva el commit inicial. El desarrollo se realiza en `develop` o en ramas cortas creadas desde ella. Los cambios se revisan mediante pull requests; la promoción sigue `develop` → `test` → `prod`, también mediante pull requests. No se hacen pushes directos a `test` ni `prod`.

Las ramas locales se crean desde el commit inicial. Su publicación, protección y los webhooks están pendientes de coordinación y configuración en GitHub.
