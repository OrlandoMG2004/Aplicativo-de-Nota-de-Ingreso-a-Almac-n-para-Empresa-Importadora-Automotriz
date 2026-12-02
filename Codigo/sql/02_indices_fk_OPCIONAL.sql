-- =====================================================================
-- NOTA DE INGRESO A ALMACÉN - ÍNDICES DE CLAVES FORÁNEAS
-- =====================================================================
-- Hacer backup antes de ejecutar cambios DDL.
-- NO cambia datos. Crea índices adicionales solo si las FK existen.
-- PostgreSQL no crea automáticamente índices del lado hijo de cada FK.
-- =====================================================================
DO $$
DECLARE r RECORD; nombre_indice TEXT;
BEGIN
    FOR r IN
        SELECT ns.nspname AS esquema, c.relname AS tabla, co.conname AS fk,
               string_agg(format('%I',a.attname),', ' ORDER BY k.ord) AS columnas
        FROM pg_constraint co
        JOIN pg_class c ON c.oid=co.conrelid
        JOIN pg_namespace ns ON ns.oid=c.relnamespace
        JOIN LATERAL unnest(co.conkey) WITH ORDINALITY k(num,ord) ON TRUE
        JOIN pg_attribute a ON a.attrelid=co.conrelid AND a.attnum=k.num
        WHERE co.contype='f' AND ns.nspname='public'
        GROUP BY ns.nspname,c.relname,co.conname
    LOOP
        nombre_indice := left('idx_gdi_'||r.tabla||'_'||md5(r.fk), 63);
        EXECUTE format('CREATE INDEX IF NOT EXISTS %I ON %I.%I (%s)',
          nombre_indice,r.esquema,r.tabla,r.columnas);
    END LOOP;
END;
$$;

-- Ver índices:
SELECT tablename,indexname,indexdef
FROM pg_indexes WHERE schemaname='public' ORDER BY tablename,indexname;
