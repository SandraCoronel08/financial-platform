-- Aplicación que actuó en nombre del usuario (claim azp del token). NULL si el token no la informa.
ALTER TABLE audit_log ADD COLUMN client text;
