-- Las empresas que ya existen conservan NUNCA aunque todavía no tuvieran fila.
INSERT INTO inv_configuracion_empresa (empresa_id)
SELECT e.id FROM inv_empresas e
WHERE NOT EXISTS (SELECT 1 FROM inv_configuracion_empresa c WHERE c.empresa_id = e.id);

ALTER TABLE inv_configuracion_empresa ALTER COLUMN ajuste_aprobacion SET DEFAULT 'SIEMPRE';
