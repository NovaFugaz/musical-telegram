-- Datos semilla idempotentes para inventory-service (Sucursales, Productos, Stock por Sucursal, Alertas, Conteos, Solicitudes, Tareas y Jornadas)

-- 0. Sucursales y Productos de catálogo
INSERT INTO sucursales (id_sucursal, nombre_sucursal, direccion, latitud, longitud, ciudad, region)
VALUES
    (1, 'CD Pudahuel (Hub Central)', 'Av. Américo Vespucio 1234, Pudahuel', -33.4372, -70.7856, 'Santiago', 'Metropolitana'),
    (2, 'Santiago Centro Express', 'Av. Libertador Bernardo O''Higgins 567', -33.4489, -70.6693, 'Santiago', 'Metropolitana'),
    (3, 'Sucursal Viña del Mar', 'Av. Libertad 890', -33.0245, -71.5518, 'Viña del Mar', 'Valparaíso'),
    (4, 'Sucursal Concepción Sur', 'Av. Los Carrera 1450', -36.8270, -73.0503, 'Concepción', 'Biobío')
ON CONFLICT (id_sucursal) DO UPDATE
SET nombre_sucursal = EXCLUDED.nombre_sucursal,
    direccion = EXCLUDED.direccion,
    latitud = EXCLUDED.latitud,
    longitud = EXCLUDED.longitud,
    ciudad = EXCLUDED.ciudad,
    region = EXCLUDED.region;

INSERT INTO productos (sku, ean13, nombre, descripcion, unidad_medida, valor, stock_minimo, activo)
VALUES
    ('SKU-7704219', '7801234567890', 'Esmeril Angular 4 1/2" 850W Dewalt', 'Herramientas eléctricas pesadas', 'UN', 148420.0, 10, true),
    ('SKU-8841920', '7809482100412', 'Taladro Percutor Inalámbrico 20V Dewalt', 'Motor Brushless Industrial', 'UN', 95000.0, 8, true),
    ('SKU-3361284', '7805541299831', 'Disco de Corte Metal 4 1/2" Norton (x10)', 'Pack x10 unidades extra fino', 'CJ', 12500.0, 25, true),
    ('SKU-5519283', '7806543210987', 'Sierra Circular 7 1/4" 1800W Bosch', 'Sierra circular profesional para corte de madera', 'UN', 119990.0, 5, true),
    ('SKU-4409182', '7807654321098', 'Caja de Tornillos Autoperforantes 2" (x500)', 'Fijaciones galvanizadas de alta resistencia', 'CJ', 18900.0, 30, true)
ON CONFLICT (sku) DO NOTHING;

-- 1. Stock por Sucursal (inventario_sucursal para las 4 sucursales)
INSERT INTO inventario_sucursal (sku, sucursal_id, stock_tienda, zona, pasillo, estante, nivel)
VALUES
    ('SKU-7704219', 1, 24, 'Principal', 'B-04', '3', '2'),
    ('SKU-8841920', 1, 3,  'Principal', 'A-12', '1', '1'),
    ('SKU-3361284', 1, 0,  'Principal', 'B-02', '2', '1'),
    ('SKU-5519283', 1, 12, 'Principal', 'A-05', '4', '2'),
    ('SKU-4409182', 1, 45, 'Bodega',    'C-01', '2', '3'),

    ('SKU-7704219', 2, 15, 'Tienda',    'P-01', '2', '1'),
    ('SKU-8841920', 2, 2,  'Tienda',    'P-03', '1', '2'),
    ('SKU-3361284', 2, 0,  'Tienda',    'P-04', '3', '1'),
    ('SKU-5519283', 2, 9,  'Tienda',    'P-02', '1', '1'),

    ('SKU-7704219', 3, 18, 'Principal', 'A-01', '1', '2'),
    ('SKU-8841920', 3, 10, 'Principal', 'A-03', '2', '1'),
    ('SKU-3361284', 3, 0,  'Principal', 'B-01', '1', '1'),
    ('SKU-4409182', 3, 35, 'Bodega',    'C-02', '3', '2'),

    ('SKU-7704219', 4, 14, 'Principal', 'A-02', '2', '1'),
    ('SKU-5519283', 4, 7,  'Principal', 'A-04', '1', '2'),
    ('SKU-4409182', 4, 32, 'Bodega',    'B-03', '2', '2')
ON CONFLICT (sku, sucursal_id) DO NOTHING;

-- 2. Alertas iniciales con marca temporal actual
INSERT INTO alertas (id, titulo_alerta, sku, ean13, nombre_producto, stock_actual, stock_requerido, ubicacion_nombre, severidad, fecha_hora, atendida)
VALUES
    ('ALT-001', 'QUIEBRE ACTIVO', 'SKU-3361284', '7805541299831', 'Disco de Corte Metal 4 1/2" Norton (x10)', 0, 25, 'Santiago Centro Express - Pasillo 04-B', 'QUIEBRE_CRITICO', CURRENT_TIMESTAMP - INTERVAL '2 hours', false),
    ('ALT-002', 'STOCK CRÍTICO INMINENTE', 'SKU-8841920', '7809482100412', 'Taladro Percutor Inalámbrico 20V Dewalt', 3, 8, 'CD Pudahuel - Rack A-12', 'STOCK_CRITICO_INMINENTE', CURRENT_TIMESTAMP - INTERVAL '3 hours', false),
    ('ALT-003', 'DESCALCE EN CONTEO', 'SKU-7704219', '7801234567890', 'Esmeril Angular 4 1/2" 850W Dewalt', 21, 24, 'CD Pudahuel - Pasillo B-04', 'DESCALCE_CONTEO', CURRENT_TIMESTAMP - INTERVAL '1 day', false),
    ('ALT-004', 'STOCK PREVENTIVO', 'SKU-5519283', '7806543210987', 'Sierra Circular 7 1/4" 1800W Bosch', 6, 5, 'CD Pudahuel - Rack A-05', 'ADVERTENCIA_PREVENTIVA', CURRENT_TIMESTAMP - INTERVAL '1 day', false)
ON CONFLICT (id) DO NOTHING;

-- 3. Conteos físicos (Diferencias de stock actuales + mes previo para comparativa gerencial)
INSERT INTO conteos_fisicos (sku, stock_teorico, conteo_fisico, diferencia, motivo, operador_codigo, sucursal_id, fecha_hora, estado)
SELECT v.sku, v.stock_teorico, v.conteo_fisico, v.diferencia, v.motivo, v.operador_codigo, v.sucursal_id, v.fecha_hora, v.estado
FROM (VALUES
    ('SKU-7704219', 24, 21, -3, 'Merma / Daño',           'OP-1001', 1, CURRENT_TIMESTAMP - INTERVAL '4 hours',  'Pendiente'),
    ('SKU-8841920',  8,  3, -5, 'Error previo',           'OP-1001', 1, CURRENT_TIMESTAMP - INTERVAL '3 hours',  'Pendiente'),
    ('SKU-3361284', 25, 20, -5, 'Traspaso no registrado', 'OP-1004', 1, CURRENT_TIMESTAMP - INTERVAL '1 day',    'Pendiente'),
    ('SKU-8841920',  2,  1, -1, 'Error previo',           'OP-1005', 2, CURRENT_TIMESTAMP - INTERVAL '5 hours',  'Pendiente'),
    ('SKU-7704219', 15, 15,  0, 'Sin diferencia',         'OP-1005', 2, CURRENT_TIMESTAMP - INTERVAL '2 hours',  'Aprobado'),
    ('SKU-4409182', 40, 35, -5, 'Merma / Daño',           'OP-1007', 3, CURRENT_TIMESTAMP - INTERVAL '6 hours',  'Pendiente'),
    ('SKU-5519283', 10,  8, -2, 'Merma / Daño',           'OP-1001', 1, CURRENT_TIMESTAMP - INTERVAL '35 days',  'Aprobado')
) AS v(sku, stock_teorico, conteo_fisico, diferencia, motivo, operador_codigo, sucursal_id, fecha_hora, estado)
WHERE NOT EXISTS (
    SELECT 1 FROM conteos_fisicos c
    WHERE c.sku = v.sku
      AND c.operador_codigo = v.operador_codigo
      AND c.sucursal_id = v.sucursal_id
      AND c.motivo = v.motivo
);

-- 4. Solicitudes de reposición (idempotente)
INSERT INTO solicitudes_reposicion (sku, nombre_producto, cantidad, destino, prioridad, observacion, estado, fecha_iso, sucursal_id)
SELECT v.sku, v.nombre_producto, v.cantidad, v.destino, v.prioridad, v.observacion, v.estado, v.fecha_iso, v.sucursal_id
FROM (VALUES
    ('SKU-3361284', 'Disco de Corte Metal 4 1/2" Norton (x10)', 30, 'Bodega Central',    'Urgente', 'Stock en quiebre total en bodega local',       'Pendiente',   CURRENT_TIMESTAMP - INTERVAL '3 hours', 1),
    ('SKU-8841920', 'Taladro Percutor Inalámbrico 20V Dewalt',  15, 'Proveedor Directo', 'Normal',  'Stock actual (3 u.) bajo stock mínimo (8 u.)', 'En Tránsito', CURRENT_TIMESTAMP - INTERVAL '1 day',   1),
    ('SKU-3361284', 'Disco de Corte Metal 4 1/2" Norton (x10)', 25, 'Bodega Central',    'Urgente', 'Quiebre activo en sucursal centro',            'Pendiente',   CURRENT_TIMESTAMP - INTERVAL '2 hours', 2)
) AS v(sku, nombre_producto, cantidad, destino, prioridad, observacion, estado, fecha_iso, sucursal_id)
WHERE NOT EXISTS (
    SELECT 1 FROM solicitudes_reposicion s
    WHERE s.sku = v.sku
      AND s.sucursal_id = v.sucursal_id
      AND s.observacion = v.observacion
);

-- 5. Tareas iniciales de operadores
INSERT INTO tareas (operador_codigo, titulo, detalle, accion, tipo, sucursal_id, pasillo)
SELECT v.operador_codigo, v.titulo, v.detalle, v.accion, v.tipo, v.sucursal_id, v.pasillo
FROM (VALUES
    ('OP-1001', 'Conteo Diario Pasillo 04',        '12 SKUs pendientes de validación física',        'CONTINUAR', 'CONTEO',    1, 'B-04'),
    ('OP-1001', 'Verificar Quiebre SKU-3361284',   'Validar si quedan unidades en bodega posterior', 'REVISAR',   'RECONTEO',  1, 'B-02'),
    ('OP-1001', 'Recepción Camión Bodega Central', 'Revisión de bultos según Orden #44821',          'INICIAR',   'RECEPCION', 1, NULL),

    ('OP-1004', 'Conteo Pasillo: A-12',            '0 / 1 SKUs verificados',                         'INICIAR',   'CONTEO',    1, 'A-12'),
    ('OP-1004', 'Revisar Lote: #D207',             '1 SKU pendiente de revisión',                    'REVISAR',   'RECONTEO',  1, 'B-04'),
    ('OP-1004', 'Recepción Pallet MP-210',         'Muelle 1 · En espera de escaneo',                'INICIAR',   'RECEPCION', 1, NULL),

    ('OP-1005', 'Conteo Pasillo: B-02',            '0 / 1 SKUs verificados',                         'INICIAR',   'CONTEO',    2, 'B-02'),
    ('OP-1005', 'Recontar Lote: #F118',            'Discrepancia detectada (-1 u.)',                 'REVISAR',   'RECONTEO',  2, 'A-12'),

    ('OP-1007', 'Conteo Pasillo: A-12',            '0 / 1 SKUs verificados',                         'INICIAR',   'CONTEO',    3, 'A-12'),
    ('OP-1007', 'Conteo Pasillo: B-02',            '0 / 1 SKUs verificados',                         'INICIAR',   'CONTEO',    3, 'B-02'),
    ('OP-1007', 'Recepción Pallet MP-305',         'Muelle 3 · En espera de escaneo',                'INICIAR',   'RECEPCION', 3, NULL)
) AS v(operador_codigo, titulo, detalle, accion, tipo, sucursal_id, pasillo)
WHERE NOT EXISTS (
    SELECT 1 FROM tareas t
    WHERE t.operador_codigo = v.operador_codigo AND t.titulo = v.titulo
);

-- 6. Jornadas activas iniciales (alineadas con MockData de Android)
INSERT INTO jornadas (operador_codigo, sucursal_id, turno, fecha_inicio, fecha_fin)
SELECT v.operador_codigo, v.sucursal_id, v.turno, CURRENT_TIMESTAMP - INTERVAL '2 hours', NULL
FROM (VALUES
    ('OP-1001', 1, 'TARDE'),
    ('OP-1004', 1, 'MANANA'),
    ('OP-1005', 2, 'MANANA'),
    ('OP-1006', 2, 'TARDE')
) AS v(operador_codigo, sucursal_id, turno)
WHERE NOT EXISTS (
    SELECT 1 FROM jornadas j
    WHERE j.operador_codigo = v.operador_codigo AND j.fecha_fin IS NULL
);
