# Alma Animal — Backend

API REST para una tienda de preparados florales para animales. Primera base de desarrollo, no apta para producción ni para recibir pagos reales.

## Tecnologías

- Java 21 y Spring Boot 3.5.6
- Maven, Spring Security, JWT, Spring Data JPA
- MySQL 8 y Swagger / OpenAPI

## Configuración local

1. Crear la base de datos ejecutando en MySQL, con una cuenta administrativa y en orden, `sql/000_schema.sql`, `sql/001_descuentos.sql` y `sql/002_envios.sql`.
2. Crear el usuario MySQL `alma_animal_app` para localhost, con una contraseña privada y permisos SELECT, INSERT, UPDATE y DELETE sobre `alma_animal.*`. No utilizar root desde la aplicación.
3. Copiar `src/main/resources/application-local.properties.example` a `application-local.properties` en la raíz del repositorio. Completar la contraseña de MySQL y una clave JWT aleatoria de al menos 32 bytes (preferiblemente 64 bytes aleatorios codificados en Base64). No publicar ese archivo.
4. Para inicializar una base local vacía con las cuentas de demostración, configurar `app.seed.enabled=true` y `app.seed.password` con una contraseña privada de al menos 12 caracteres y como máximo 72 bytes UTF-8. Tras el primer inicio, desactivar el inicializador y quitar el valor de la contraseña de la configuración. Las cuentas de demostración no son aptas para producción.
5. Usar JDK 21 y Maven (puede ser el Maven integrado de IntelliJ IDEA). Ejecutar `mvn clean test` o Lifecycle > clean y test en IntelliJ.
6. Ejecutar `mvn spring-boot:run` o la clase `AlmaAnimalApiApplication` desde IntelliJ con el directorio de trabajo en la raíz del repositorio.
7. Abrir [Swagger](http://localhost:8080/swagger-ui/index.html).

## Funciones de esta versión

- Registro, autenticación JWT y roles Administrador, Vendedor y Cliente.
- Catálogo, categorías, administración de productos y desactivación lógica.
- Pedidos, inventario, reservas con vencimiento y cupones.
- Tarifas de despacho por región y seguimiento de pedidos.

Los endpoints de pedidos conservan la ruta `/api/v1/boletas` por compatibilidad; no emiten documentos tributarios. Para probar la creación de pedidos, habilitar explícitamente `app.orders.local-test-enabled=true` solo con perfil local y servidor vinculado a localhost. Las tarifas comienzan desactivadas y deben configurarse para las pruebas. No existe confirmación de pagos reales en esta versión.

## Pendientes

- Adaptación e integración del frontend React.
- Integración de pagos y conciliación de reservas con transacciones reales.
- Google OAuth (deshabilitado), recuperación de contraseña y gestión de contenido.
- Migraciones automáticas, pruebas de integración y revisión de seguridad para producción.

## Seguridad

No incluir claves JWT, contraseñas, tokens, configuraciones privadas ni datos reales de clientes en el repositorio. Las cuentas, tarifas y productos de prueba deben mantenerse separados de los datos comerciales. Swagger y la configuración local están destinados al desarrollo.

Código adaptado a partir de AQUA-T; este repositorio contiene la evolución del backend para Alma Animal.
