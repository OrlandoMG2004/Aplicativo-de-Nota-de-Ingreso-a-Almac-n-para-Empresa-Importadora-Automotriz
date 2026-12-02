-- DDL recuperado de los campos de definicion del respaldo PostgreSQL 18.6.
-- SHA256 de origen: 603352d2da3091d84151ee41dec59e6802db09c67d7f05129e1928687e14956a
-- Sin datos, propietarios originales ni CREATE DATABASE; se ejecuta en la BD privada nueva.
SET client_encoding = 'UTF8';
SET check_function_bodies = false;
SET search_path = public, pg_catalog;

CREATE SCHEMA gdi_app;

CREATE FUNCTION gdi_app.contar_registros(p_tabla text) RETURNS bigint
    LANGUAGE plpgsql
    AS $$
DECLARE resultado BIGINT;
BEGIN
    IF p_tabla IS NULL OR p_tabla <> ALL (ARRAY[
        'detalle_nota','encargado','factura','guia_remision','nota_ingreso',
        'observacion_nota','producto','proveedor','transportista'
    ]) THEN
        RAISE EXCEPTION 'Tabla no permitida: %',p_tabla;
    END IF;
    IF to_regclass(format('public.%I',p_tabla)) IS NULL THEN
        RAISE EXCEPTION 'La tabla % no existe',p_tabla;
    END IF;
    EXECUTE format('SELECT COUNT(*) FROM public.%I',p_tabla)
      INTO resultado;
    RETURN resultado;
END;
$$;

CREATE PROCEDURE gdi_app.registrar_actividad(IN p_modulo text, IN p_detalle text)
    LANGUAGE plpgsql
    AS $$
BEGIN
    IF NULLIF(TRIM(p_modulo),'') IS NULL OR NULLIF(TRIM(p_detalle),'') IS NULL THEN
        RAISE EXCEPTION 'El módulo y el detalle son obligatorios';
    END IF;
    INSERT INTO gdi_app.registro_procedimientos(modulo,detalle)
    VALUES(p_modulo,p_detalle);
END;
$$;

CREATE FUNCTION gdi_app.registrar_cambio() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    IF TG_OP='INSERT' THEN
        INSERT INTO gdi_app.auditoria(tabla, operacion, nuevo)
        VALUES(TG_TABLE_NAME, 'INSERT', to_jsonb(NEW));
        RETURN NEW;
    ELSIF TG_OP='UPDATE' THEN
        INSERT INTO gdi_app.auditoria(tabla, operacion, anterior, nuevo)
        VALUES(TG_TABLE_NAME, 'UPDATE', to_jsonb(OLD), to_jsonb(NEW));
        RETURN NEW;
    ELSIF TG_OP='DELETE' THEN
        INSERT INTO gdi_app.auditoria(tabla, operacion, anterior)
        VALUES(TG_TABLE_NAME, 'DELETE', to_jsonb(OLD));
        RETURN OLD;
    END IF;
    RETURN NULL;
END;
$$;

CREATE PROCEDURE gdi_app.registrar_revision(IN p_revision text)
    LANGUAGE plpgsql
    AS $$
BEGIN
    IF NULLIF(TRIM(p_revision),'') IS NULL THEN
        RAISE EXCEPTION 'La descripción de la revisión es obligatoria';
    END IF;
    CALL gdi_app.registrar_actividad('REVISIÓN GDI',p_revision);
END;
$$;

CREATE FUNCTION gdi_app.resumen_almacen() RETURNS TABLE(tabla text, registros bigint)
    LANGUAGE plpgsql
    AS $$
DECLARE t TEXT;
BEGIN
    FOREACH t IN ARRAY ARRAY[
        'detalle_nota','encargado','factura','guia_remision','nota_ingreso',
        'observacion_nota','producto','proveedor','transportista'
    ] LOOP
        IF to_regclass(format('public.%I',t)) IS NOT NULL THEN
            tabla := t;
            registros := gdi_app.contar_registros(t);
            RETURN NEXT;
        END IF;
    END LOOP;
END;
$$;

CREATE PROCEDURE public.sp_actualizar_cantidad_detalle(IN p_num_ingreso character varying, IN p_cod_producto character varying, IN p_cantidad integer)
    LANGUAGE plpgsql
    AS $$
BEGIN
    IF p_cantidad IS NULL OR p_cantidad <= 0 THEN
        RAISE EXCEPTION 'La cantidad debe ser mayor que cero';
    END IF;
    UPDATE detalle_nota SET cantidad_productos = p_cantidad
    WHERE num_ingreso = p_num_ingreso AND cod_producto = p_cod_producto;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'El detalle de nota indicado no existe';
    END IF;
END;
$$;

CREATE PROCEDURE public.sp_agregar_observacion(IN p_num_ingreso character varying, IN p_observacion text)
    LANGUAGE plpgsql
    AS $$
BEGIN
    IF p_observacion IS NULL OR length(btrim(p_observacion))=0 THEN
        RAISE EXCEPTION 'Escribe una observación válida';
    END IF;
    IF length(btrim(p_observacion))>500 THEN
        RAISE EXCEPTION 'La observación supera los 500 caracteres';
    END IF;
    INSERT INTO observacion_nota(num_ingreso, observacion)
    VALUES (p_num_ingreso, btrim(p_observacion));
END;
$$;

CREATE PROCEDURE public.sp_eliminar_nota_ingreso(IN p_num_ingreso character varying)
    LANGUAGE plpgsql
    AS $$
BEGIN
    -- Protege cabecera y detalle de accesos concurrentes durante el borrado.
    PERFORM 1 FROM nota_ingreso WHERE num_ingreso=p_num_ingreso FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'No existe la nota de ingreso %', p_num_ingreso;
    END IF;
    DELETE FROM observacion_nota WHERE num_ingreso=p_num_ingreso;
    DELETE FROM detalle_nota WHERE num_ingreso=p_num_ingreso;
    DELETE FROM nota_ingreso WHERE num_ingreso=p_num_ingreso;
END;
$$;

CREATE TABLE gdi_app.auditoria (
    id bigint NOT NULL,
    tabla text NOT NULL,
    operacion text NOT NULL,
    fecha timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    usuario_bd text DEFAULT CURRENT_USER NOT NULL,
    anterior jsonb,
    nuevo jsonb,
    CONSTRAINT auditoria_operacion_check CHECK ((operacion = ANY (ARRAY['INSERT'::text, 'UPDATE'::text, 'DELETE'::text])))
);

ALTER TABLE gdi_app.auditoria ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME gdi_app.auditoria_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);

CREATE TABLE gdi_app.registro_procedimientos (
    id bigint NOT NULL,
    modulo text NOT NULL,
    detalle text NOT NULL,
    fecha timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);

ALTER TABLE gdi_app.registro_procedimientos ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME gdi_app.registro_procedimientos_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);

CREATE TABLE public.detalle_nota (
    cod_producto character varying(20) NOT NULL,
    num_ingreso character varying(20) NOT NULL,
    cantidad_productos integer NOT NULL,
    CONSTRAINT detalle_nota_cantidad_productos_check CHECK ((cantidad_productos > 0))
);

CREATE TABLE public.encargado (
    dni character(8) NOT NULL,
    nombre_completo character varying(150) NOT NULL
);

CREATE TABLE public.factura (
    num_factura character varying(30) NOT NULL,
    precio_total numeric(12,2) NOT NULL,
    puerto_carga character varying(100) NOT NULL,
    puerto_descarga character varying(100) NOT NULL,
    fecha_emision date NOT NULL,
    ruc_proveedor character(11) NOT NULL,
    CONSTRAINT factura_precio_total_check CHECK ((precio_total >= (0)::numeric))
);

CREATE TABLE public.guia_remision (
    num_guia character varying(20) NOT NULL,
    fecha_traslado date NOT NULL,
    fecha_emision date NOT NULL,
    motivo_traslado character varying(100) NOT NULL,
    num_dam character varying(20),
    ruc_transportista character(11) NOT NULL,
    placa_vehiculo character varying(10) NOT NULL
);

CREATE TABLE public.nota_ingreso (
    num_ingreso character varying(20) NOT NULL,
    fecha_ingreso date NOT NULL,
    num_guia character varying(20) NOT NULL,
    num_factura character varying(30) NOT NULL,
    dni_encargado character(8) NOT NULL
);

CREATE TABLE public.observacion_nota (
    num_ingreso character varying(20) NOT NULL,
    observacion text NOT NULL
);

CREATE TABLE public.producto (
    cod_producto character varying(20) NOT NULL,
    unid_medida character varying(20) NOT NULL,
    descripcion character varying(150) NOT NULL,
    modelo character varying(50),
    categoria character varying(50) NOT NULL
);

CREATE TABLE public.proveedor (
    ruc character(11) NOT NULL,
    razon_social character varying(150) NOT NULL
);

CREATE TABLE public.transportista (
    ruc_transportista character(11) NOT NULL,
    nombre_transportista character varying(150) NOT NULL
);

ALTER TABLE ONLY gdi_app.auditoria
    ADD CONSTRAINT auditoria_pkey PRIMARY KEY (id);

ALTER TABLE ONLY gdi_app.registro_procedimientos
    ADD CONSTRAINT registro_procedimientos_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.detalle_nota
    ADD CONSTRAINT detalle_nota_pkey PRIMARY KEY (cod_producto, num_ingreso);

ALTER TABLE ONLY public.encargado
    ADD CONSTRAINT encargado_pkey PRIMARY KEY (dni);

ALTER TABLE ONLY public.factura
    ADD CONSTRAINT factura_pkey PRIMARY KEY (num_factura);

ALTER TABLE ONLY public.guia_remision
    ADD CONSTRAINT guia_remision_pkey PRIMARY KEY (num_guia);

ALTER TABLE ONLY public.nota_ingreso
    ADD CONSTRAINT nota_ingreso_num_guia_key UNIQUE (num_guia);

ALTER TABLE ONLY public.nota_ingreso
    ADD CONSTRAINT nota_ingreso_pkey PRIMARY KEY (num_ingreso);

ALTER TABLE ONLY public.observacion_nota
    ADD CONSTRAINT observacion_nota_pkey PRIMARY KEY (num_ingreso, observacion);

ALTER TABLE ONLY public.producto
    ADD CONSTRAINT producto_pkey PRIMARY KEY (cod_producto);

ALTER TABLE ONLY public.proveedor
    ADD CONSTRAINT proveedor_pkey PRIMARY KEY (ruc);

ALTER TABLE ONLY public.transportista
    ADD CONSTRAINT transportista_pkey PRIMARY KEY (ruc_transportista);

CREATE INDEX idx_gdi_auditoria_fecha ON gdi_app.auditoria USING btree (fecha DESC);

CREATE INDEX idx_detalle_num_ingreso ON public.detalle_nota USING btree (num_ingreso);

CREATE INDEX idx_factura_ruc_proveedor ON public.factura USING btree (ruc_proveedor);

CREATE INDEX idx_guia_ruc_transportista ON public.guia_remision USING btree (ruc_transportista);

CREATE INDEX idx_nota_dni_encargado ON public.nota_ingreso USING btree (dni_encargado);

CREATE INDEX idx_nota_fecha_ingreso ON public.nota_ingreso USING btree (fecha_ingreso);

CREATE INDEX idx_nota_num_factura ON public.nota_ingreso USING btree (num_factura);

CREATE TRIGGER tr_gdi_auditoria_detalle_nota AFTER INSERT OR DELETE OR UPDATE ON public.detalle_nota FOR EACH ROW EXECUTE FUNCTION gdi_app.registrar_cambio();

CREATE TRIGGER tr_gdi_auditoria_encargado AFTER INSERT OR DELETE OR UPDATE ON public.encargado FOR EACH ROW EXECUTE FUNCTION gdi_app.registrar_cambio();

CREATE TRIGGER tr_gdi_auditoria_factura AFTER INSERT OR DELETE OR UPDATE ON public.factura FOR EACH ROW EXECUTE FUNCTION gdi_app.registrar_cambio();

CREATE TRIGGER tr_gdi_auditoria_guia_remision AFTER INSERT OR DELETE OR UPDATE ON public.guia_remision FOR EACH ROW EXECUTE FUNCTION gdi_app.registrar_cambio();

CREATE TRIGGER tr_gdi_auditoria_nota_ingreso AFTER INSERT OR DELETE OR UPDATE ON public.nota_ingreso FOR EACH ROW EXECUTE FUNCTION gdi_app.registrar_cambio();

CREATE TRIGGER tr_gdi_auditoria_observacion_nota AFTER INSERT OR DELETE OR UPDATE ON public.observacion_nota FOR EACH ROW EXECUTE FUNCTION gdi_app.registrar_cambio();

CREATE TRIGGER tr_gdi_auditoria_producto AFTER INSERT OR DELETE OR UPDATE ON public.producto FOR EACH ROW EXECUTE FUNCTION gdi_app.registrar_cambio();

CREATE TRIGGER tr_gdi_auditoria_proveedor AFTER INSERT OR DELETE OR UPDATE ON public.proveedor FOR EACH ROW EXECUTE FUNCTION gdi_app.registrar_cambio();

CREATE TRIGGER tr_gdi_auditoria_transportista AFTER INSERT OR DELETE OR UPDATE ON public.transportista FOR EACH ROW EXECUTE FUNCTION gdi_app.registrar_cambio();

ALTER TABLE ONLY public.detalle_nota
    ADD CONSTRAINT fk_detalle_ingreso FOREIGN KEY (num_ingreso) REFERENCES public.nota_ingreso(num_ingreso);

ALTER TABLE ONLY public.detalle_nota
    ADD CONSTRAINT fk_detalle_producto FOREIGN KEY (cod_producto) REFERENCES public.producto(cod_producto);

ALTER TABLE ONLY public.factura
    ADD CONSTRAINT fk_factura_proveedor FOREIGN KEY (ruc_proveedor) REFERENCES public.proveedor(ruc);

ALTER TABLE ONLY public.guia_remision
    ADD CONSTRAINT fk_guia_transportista FOREIGN KEY (ruc_transportista) REFERENCES public.transportista(ruc_transportista);

ALTER TABLE ONLY public.nota_ingreso
    ADD CONSTRAINT fk_nota_encargado FOREIGN KEY (dni_encargado) REFERENCES public.encargado(dni);

ALTER TABLE ONLY public.nota_ingreso
    ADD CONSTRAINT fk_nota_factura FOREIGN KEY (num_factura) REFERENCES public.factura(num_factura);

ALTER TABLE ONLY public.nota_ingreso
    ADD CONSTRAINT fk_nota_guia FOREIGN KEY (num_guia) REFERENCES public.guia_remision(num_guia);

ALTER TABLE ONLY public.observacion_nota
    ADD CONSTRAINT fk_observacion_ingreso FOREIGN KEY (num_ingreso) REFERENCES public.nota_ingreso(num_ingreso);
