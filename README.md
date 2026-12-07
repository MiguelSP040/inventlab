# InventLab

InventLab es la aplicación de inventario de laboratorios del ecosistema LabConnect. Administrará equipos, categorías y laboratorios con almacenamiento y usuarios propios.

El servicio ofrece la API interna de lectura de nivel A. La sincronización de estados de nivel B no está implementada; la integración real con los consumidores está pendiente de verificación.

## Flujo de ramas

`main` conserva el commit inicial. El desarrollo se realiza en `develop` o en ramas cortas creadas desde ella. Los cambios se revisan mediante pull requests; la promoción sigue `develop` → `test` → `prod`, también mediante pull requests. No se hacen pushes directos a `test` ni `prod`.

Las ramas `main`, `develop`, `test` y `prod` están publicadas. La protección de ramas y los webhooks requieren verificación en GitHub.

## Preparación local

Se requieren Java 21, Maven, Node.js compatible con Vite y MySQL 8. Configurar `DB_URL`, `DB_USER` y `DB_PASSWORD` para una base local y un usuario sin privilegios de administrador, además de ambas claves de integración distintas y de alta entropía. En `service/`, ejecutar `mvn verify`, `./test-mysql.sh` para pruebas aisladas con Docker, Python 3 y OpenSSL, y `mvn spring-boot:run`. En `client/`, ejecutar `npm ci`, `npm run lint`, `npm test`, `npm run build` y `npm run dev`. El servidor Vite reenvía `/api` al backend local en el puerto 8080.

El backend ofrece autenticación y administración de categorías, laboratorios y equipos. La configuración de contenedores y la verificación en EC2 están pendientes.

Se usa Spring Boot 3.5.16 por decisión explícita del responsable; la línea 3.5 ya terminó su soporte abierto. Debe acordarse una actualización antes de depender de ella para producción.

## Autenticación inicial

Configurar `JWT_SECRET` con al menos 32 bytes aleatorios y diferentes por ambiente, además de `JWT_ISSUER` y `JWT_AUDIENCE`. Para inicializar una base vacía, proporcionar temporalmente `BOOTSTRAP_ADMIN_USERNAME` y `BOOTSTRAP_ADMIN_PASSWORD` (al menos 12 caracteres y como máximo 72 bytes UTF-8); el servicio crea un único usuario `SUPER_ADMIN` solo si aún no existen usuarios. Retirar ambas variables después del primer arranque. No se reemplazan contraseñas en arranques posteriores. Ejecutar la inicialización con una sola instancia.

`POST /api/v1/auth/login` recibe `username` y `password`; `GET /api/v1/auth/me` requiere el token Bearer. Los tokens duran 30 minutos y se comprueba la vigencia del usuario en cada solicitud. La administración de usuarios está restringida a `SUPER_ADMIN`.

## Catálogos

Las rutas `/api/v1/categories` y `/api/v1/laboratories` permiten consultar a ambos roles. Solo `SUPER_ADMIN` puede crear, editar o desactivar registros; DELETE los desactiva sin eliminarlos. Los nombres duplicados se rechazan con 409.

## Equipos

`/api/v1/equipment` permite buscar por `search` y filtrar por `categoryId`, `laboratoryId` y `status`. Ambos roles consultan; `SUPER_ADMIN` crea, edita y retira; ambos roles pueden trasladar mediante `PATCH /api/v1/equipment/{id}/location`. El código es inmutable y los equipos se retiran sin eliminarlos. El nivel A aún no sincroniza estados con otras aplicaciones.

## Contenedores y ambientes

Copiar `.env.test.example` o `.env.prod.example` a un archivo privado y proporcionar las contraseñas y claves reales del ambiente. `.env.example` equivale al ejemplo TEST. El Compose utiliza las redes externas `labconnect-<ambiente>-edge` y `labconnect-<ambiente>-db`, previamente creadas por infraestructura; no publica puertos de las aplicaciones ni crea la base de datos compartida. Para validar sin imprimir secretos: `docker compose -p inventlab-test --env-file <archivo-privado> config --quiet`. Las imágenes se construyen con `docker compose --env-file <archivo-privado> build`.

TEST y PROD requieren bases, usuarios y secretos distintos. Antes de usar EC2 quedan pendientes la configuración de redes, proxy, credenciales y validación de salud y rutas en cada ambiente.

## Usuarios

`SUPER_ADMIN` puede consultar y crear usuarios en `/api/v1/users`, editar sus datos y cambiar su estado mediante `PATCH /api/v1/users/{id}/status`. No se permite desactivar ni cambiar el rol del último administrador activo. Las contraseñas se guardan con BCrypt y nunca se devuelven en las respuestas.

## Interfaz

La sesión se mantiene solo en memoria. El administrador dispone de usuarios, catálogos y equipos; el almacenista consulta inventario y catálogos y puede trasladar equipos. El dashboard cuenta equipos por categoría y laboratorio a partir de los datos del API.

## Pipeline

`Jenkinsfile` ejecuta Maven, instalación reproducible, lint, pruebas y build del cliente; valida Compose y construye imágenes etiquetadas con ambiente y SHA. Solo contempla despliegue desde los jobs confiables de las ramas `test` y `prod`, nunca desde PR. Se proponen los IDs de credenciales de archivo `inventlab-test-env` e `inventlab-prod-env` y la variable del job `INVENTLAB_SMOKE_URL` con la URL HTTPS del frontend del ambiente; infraestructura debe configurarlos y validarlos. El pipeline valida redes, alias, rutas, base y usuario antes de construir o desplegar; no imprime las claves. No se han ejecutado los jobs, webhooks ni despliegues en Jenkins o EC2.

Antes de habilitar los jobs, comprobar aislamiento de credenciales, redes, bases y URL por ambiente, y que el Jenkinsfile de PR no pueda acceder a credenciales de despliegue. Ante una recuperación, seleccionar explícitamente una imagen de un SHA conocido; las migraciones no se revierten automáticamente.

## API interna de integración

`GET /api/v1/integrations/equipment` admite el filtro opcional `status`; `GET /api/v1/integrations/equipment/{id}` devuelve la ficha o 404. Ambos requieren `X-Integration-Key` con la clave de PrestaLab o SoporteLab. Configurar `PRESTALAB_INTEGRATION_KEY` y `SOPORTELAB_INTEGRATION_KEY` con valores distintos por consumidor y ambiente. El proxy público debe bloquear estas rutas. La lectura de nivel A no sincroniza estados ni garantiza exclusión global.
