-- Se ejecuta en la misma transacción que la primera carga.
DO $$
DECLARE total integer;
BEGIN
 SELECT count(*) INTO total FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace
 WHERE n.nspname='public' AND c.relkind='r' AND c.relname IN ('producto','proveedor','nota_ingreso','detalle_nota','factura','guia_remision','encargado','transportista','observacion_nota');
 IF total<>9 THEN RAISE EXCEPTION 'Se esperaban nueve tablas de negocio'; END IF;
 SELECT count(*) INTO total FROM pg_trigger t JOIN pg_class c ON c.oid=t.tgrelid JOIN pg_namespace n ON n.oid=c.relnamespace
 WHERE n.nspname='public' AND NOT t.tgisinternal AND t.tgenabled IN ('O','A') AND t.tgname='tr_gdi_auditoria_'||c.relname AND t.tgtype=29;
 IF total<>9 THEN RAISE EXCEPTION 'Se esperaban nueve triggers AFTER INSERT UPDATE DELETE'; END IF;
 SELECT count(*) INTO total FROM pg_proc p JOIN pg_namespace n ON n.oid=p.pronamespace WHERE n.nspname='gdi_app' AND p.prokind='f';
 IF total<>3 THEN RAISE EXCEPTION 'Se esperaban tres funciones de auditoría'; END IF;
 SELECT count(*) INTO total FROM pg_proc p JOIN pg_namespace n ON n.oid=p.pronamespace WHERE n.nspname IN ('public','gdi_app') AND p.prokind='p';
 IF total<>5 THEN RAISE EXCEPTION 'Se esperaban cinco procedimientos'; END IF;
 IF (SELECT count(*) FROM public.producto)<>4 OR (SELECT count(*) FROM gdi_app.auditoria WHERE operacion='INSERT')<4 THEN RAISE EXCEPTION 'Carga o auditoría inicial incompleta'; END IF;
END $$;
-- Prueba funcional de auditoría y procedimientos con reversión deliberada.
DO $$
BEGIN
  BEGIN
    INSERT INTO public.producto VALUES ('DEMO-TEST-TRG','Unidad','Prueba automática',NULL,'Prueba');
    UPDATE public.producto SET descripcion='Prueba actualizada' WHERE cod_producto='DEMO-TEST-TRG';
    DELETE FROM public.producto WHERE cod_producto='DEMO-TEST-TRG';
    IF (SELECT count(DISTINCT operacion) FROM gdi_app.auditoria WHERE tabla='producto' AND (anterior->>'cod_producto'='DEMO-TEST-TRG' OR nuevo->>'cod_producto'='DEMO-TEST-TRG'))<>3 THEN
      RAISE EXCEPTION 'La auditoría no registró las tres operaciones';
    END IF;
    CALL public.sp_actualizar_cantidad_detalle('DEMO-N001'::varchar,'DEMO-P001'::varchar,13);
    IF (SELECT cantidad_productos FROM public.detalle_nota WHERE num_ingreso='DEMO-N001' AND cod_producto='DEMO-P001')<>13 THEN RAISE EXCEPTION 'Falló procedimiento de cantidad'; END IF;
    CALL public.sp_agregar_observacion('DEMO-N001'::varchar,'Prueba automática de instalación');
    IF NOT EXISTS (SELECT 1 FROM public.observacion_nota WHERE num_ingreso='DEMO-N001' AND observacion='Prueba automática de instalación') THEN RAISE EXCEPTION 'Falló procedimiento de observación'; END IF;
    CALL gdi_app.registrar_revision('Prueba automática de instalación');
    IF NOT EXISTS(SELECT 1 FROM gdi_app.registro_procedimientos WHERE detalle='Prueba automática de instalación') THEN RAISE EXCEPTION 'Falló registro de revisión'; END IF;
    CALL public.sp_eliminar_nota_ingreso('DEMO-N002'::varchar);
    IF EXISTS(SELECT 1 FROM public.nota_ingreso WHERE num_ingreso='DEMO-N002') THEN RAISE EXCEPTION 'Falló procedimiento de eliminación'; END IF;
    RAISE EXCEPTION USING ERRCODE='Z0001', MESSAGE='Revertir únicamente la prueba automática';
  EXCEPTION WHEN SQLSTATE 'Z0001' THEN
    RAISE NOTICE 'Pruebas funcionales de triggers y procedimientos aprobadas y revertidas';
  END;
END $$;
CREATE TABLE gdi_app.instalacion_local (version integer PRIMARY KEY, fecha timestamptz NOT NULL DEFAULT now());
INSERT INTO gdi_app.instalacion_local(version) VALUES(1);
