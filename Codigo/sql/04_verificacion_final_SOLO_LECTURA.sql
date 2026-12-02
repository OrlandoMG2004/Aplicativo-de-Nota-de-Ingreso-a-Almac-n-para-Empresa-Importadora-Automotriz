-- Verificación final de GDI, no hace INSERT/UPDATE/DELETE.
SELECT current_database() AS base_activa, current_user AS usuario_activo;
SELECT table_name FROM information_schema.tables
WHERE table_schema='public' AND table_type='BASE TABLE' ORDER BY table_name;
SELECT tc.table_name,tc.constraint_type,tc.constraint_name
FROM information_schema.table_constraints tc
WHERE tc.table_schema='public'
AND tc.constraint_type IN ('PRIMARY KEY','FOREIGN KEY')
ORDER BY tc.table_name,tc.constraint_type;
SELECT event_object_table,trigger_name
FROM information_schema.triggers
WHERE trigger_schema='public' ORDER BY event_object_table,trigger_name;
-- Si instalaste 01_auditoria_y_procedimientos_OPCIONAL.sql, ejecuta:
-- SELECT * FROM gdi_app.resumen_almacen();
-- SELECT * FROM gdi_app.auditoria ORDER BY fecha DESC LIMIT 10;
