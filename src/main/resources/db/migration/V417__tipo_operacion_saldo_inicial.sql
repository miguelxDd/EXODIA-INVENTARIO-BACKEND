INSERT INTO inv_tipos_operacion (codigo, nombre, signo, descripcion)
VALUES ('SALDO_INICIAL', 'Saldo inicial de migración', 1, 'Saldos de apertura cargados desde otro sistema')
ON CONFLICT (codigo) DO NOTHING;
