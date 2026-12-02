-- ===========================================================
-- NOTA DE INGRESO A ALMACÉN - DIAGNÓSTICO DE LA BASE DE DATOS (SOLO LECTURA)
-- Conectar ANTES a bd_nota_ingreso en el Query Tool.
-- No elimina ni modifica tablas ni registros.
-- ===========================================================

-- 1. Base de datos, usuario y versión
SELECT current_database() AS base_de_datos,
       current_user AS usuario,
       version() AS motor;

-- 2. Nueve tablas esperadas
SELECT table_name
FROM information_schema.tables
WHERE table_schema='public' AND table_type='BASE TABLE'
ORDER BY table_name;

-- 3. Columnas reales de cada tabla
SELECT table_name,column_name,data_type,is_nullable,column_default
FROM information_schema.columns
WHERE table_schema='public'
ORDER BY table_name,ordinal_position;

-- 4. Claves primarias y foráneas reales
SELECT cl.relname AS tabla,co.conname AS nombre_constraint,
       CASE co.contype WHEN 'p' THEN 'PRIMARY KEY'
                        WHEN 'f' THEN 'FOREIGN KEY'
                        WHEN 'u' THEN 'UNIQUE' END AS tipo,
       pg_get_constraintdef(co.oid) AS definicion
FROM pg_constraint co
JOIN pg_class cl ON cl.oid=co.conrelid
JOIN pg_namespace n ON n.oid=cl.relnamespace
WHERE n.nspname='public' AND co.contype IN ('p','f','u')
ORDER BY tabla,tipo;

-- 5. Verificación del número de registros en cada tabla
SELECT relname AS tabla, n_live_tup AS filas_aproximadas
FROM pg_stat_user_tables
WHERE schemaname='public'
ORDER BY relname;

-- 6. Triggers existentes
SELECT event_object_table AS tabla,trigger_name,action_timing,event_manipulation
FROM information_schema.triggers
WHERE trigger_schema='public'
ORDER BY event_object_table,trigger_name;
