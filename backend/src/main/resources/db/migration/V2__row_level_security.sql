-- Sin app.tenant_id definido la función devuelve NULL y no se ve ni se escribe ninguna fila.
-- NULLIF: al terminar una transacción, PostgreSQL deja el valor en '' y no en NULL.
CREATE FUNCTION current_tenant_id() RETURNS uuid
    LANGUAGE sql STABLE
    RETURN NULLIF(current_setting('app.tenant_id', true), '')::uuid;

ALTER TABLE tenant ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenant FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON tenant
    USING (id = current_tenant_id()) WITH CHECK (id = current_tenant_id());

DO $$
DECLARE
    t text;
BEGIN
    FOREACH t IN ARRAY ARRAY ['app_user', 'customer', 'account', 'transaction', 'audit_log'] LOOP
        EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', t);
        EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', t);
        EXECUTE format('CREATE POLICY tenant_isolation ON %I
                        USING (tenant_id = current_tenant_id())
                        WITH CHECK (tenant_id = current_tenant_id())', t);
    END LOOP;
END
$$;

-- Permisos mínimos: transacciones y auditoría son inmutables; de la cuenta solo cambia el saldo.
GRANT SELECT ON tenant, app_user TO "${app_role}";
GRANT SELECT, INSERT ON customer, account, transaction, audit_log TO "${app_role}";
GRANT UPDATE (balance) ON account TO "${app_role}";
