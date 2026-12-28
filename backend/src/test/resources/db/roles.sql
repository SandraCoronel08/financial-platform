-- Roles solo para pruebas y ejecución local. En un entorno real los crea la infraestructura.
CREATE ROLE platform_owner LOGIN PASSWORD 'local-test-owner';
CREATE ROLE platform_app LOGIN PASSWORD 'local-test-app';
GRANT CREATE, USAGE ON SCHEMA public TO platform_owner;
