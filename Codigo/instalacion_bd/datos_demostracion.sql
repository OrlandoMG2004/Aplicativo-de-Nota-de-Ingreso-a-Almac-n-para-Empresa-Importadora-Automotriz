-- Datos nuevos y ficticios exclusivamente para la instalación académica.
-- No contienen los datos personales ni comerciales del respaldo original.
INSERT INTO public.proveedor VALUES ('00000000001','Proveedor de demostración A'),('00000000002','Proveedor de demostración B');
INSERT INTO public.transportista VALUES ('00000000003','Transportista de demostración');
INSERT INTO public.encargado VALUES ('00000001','Encargado de demostración');
INSERT INTO public.producto VALUES
('DEMO-P001','Unidad','Motocarga de demostración','MODELO A','Motocarguero'),
('DEMO-P002','Unidad','Motocarga de demostración','MODELO B','Motocarguero'),
('DEMO-P003','Unidad','Llanta de demostración',NULL,'Repuesto'),
('DEMO-P004','Unidad','Casco de demostración',NULL,'Accesorio');
INSERT INTO public.factura VALUES
('DEMO-F001',12000.00,'Puerto de origen A','Callao','2026-01-10','00000000001'),
('DEMO-F002',450.00,'Puerto de origen B','Callao','2026-01-12','00000000002');
INSERT INTO public.guia_remision VALUES
('DEMO-G001','2026-01-15','2026-01-14','Importación','DEMO-DAM-01','00000000003','DEMO-001'),
('DEMO-G002','2026-01-16','2026-01-15','Compra',NULL,'00000000003','DEMO-001');
INSERT INTO public.nota_ingreso VALUES
('DEMO-N001','2026-01-15','DEMO-G001','DEMO-F001','00000001'),
('DEMO-N002','2026-01-16','DEMO-G002','DEMO-F002','00000001');
INSERT INTO public.detalle_nota VALUES
('DEMO-P001','DEMO-N001',12),('DEMO-P002','DEMO-N001',8),('DEMO-P003','DEMO-N002',20),('DEMO-P004','DEMO-N002',10),('DEMO-P003','DEMO-N001',4);
INSERT INTO public.observacion_nota VALUES
('DEMO-N001','Recepción de demostración'),('DEMO-N002','Documentación verificada (demostración)');
-- La auditoría contiene los eventos reales de carga de estos datos ficticios.
