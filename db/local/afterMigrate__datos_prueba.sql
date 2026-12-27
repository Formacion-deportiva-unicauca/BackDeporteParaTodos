-- Datos de prueba, solo entorno local. 100% ficticios (nombres, correos e
-- identificadores inventados: ninguno corresponde a una persona real).
-- INSERT IGNORE: re-ejecutar este script no falla ni duplica filas.
INSERT IGNORE INTO tbl_perfil (META_ELIMINADO, PERF_ID, PERF_NOMBRE, PERF_CORREO, PERF_IMAGEN, PERF_TIPOID, PERF_SEXO) VALUES
    (0, '9000000001', 'Estudiante Ficticio 1',  'estudiante1@example.com',  NULL, 'CC', 'M'),
    (0, '9000000002', 'Administrativo Ficticio', 'administrativo1@example.com', NULL, 'CC', 'M'),
    (0, '9000000003', 'Docente Ficticio',        'docente1@example.com',     NULL, 'CC', 'M'),
    (0, '9000000004', 'Estudiante Ficticio 2',  'estudiante2@example.com',  NULL, 'CC', 'M'),
    (0, '9000000005', 'Estudiante Ficticio 3',  'estudiante3@example.com',  NULL, 'CC', 'M'),
    (0, '9000000006', 'Estudiante Ficticio 4',  'estudiante4@example.com',  NULL, 'CC', 'M'),
    (0, '9000000007', 'Estudiante Ficticio 5',  'estudiante5@example.com',  NULL, 'CC', 'M'),
    (0, '9000000008', 'Estudiante Ficticio 6',  'estudiante6@example.com',  NULL, 'TI', 'M'),
    (0, '9000000009', 'Instructor Ficticio 1',  'instructor1@example.com',  NULL, 'CC', 'M');

INSERT IGNORE INTO tbl_alumno (META_ELIMINADO, PERF_ID, ALM_CODIGO, ALM_TIPO, ALM_ESTADO) VALUES
    (0, '9000000001', NULL, 'Estudiante',     NULL),
    (0, '9000000002', NULL, 'Administrativo', NULL),
    (0, '9000000003', NULL, 'Docente',        NULL),
    (0, '9000000004', NULL, 'Estudiante',     NULL),
    (0, '9000000005', NULL, 'Estudiante',     NULL),
    (0, '9000000006', NULL, 'Estudiante',     NULL),
    (0, '9000000007', NULL, 'Estudiante',     NULL),
    (0, '9000000008', NULL, 'Estudiante',     NULL);

INSERT IGNORE INTO tbl_instructor (META_ELIMINADO, PERF_ID) VALUES (0, '9000000003'), (0, '9000000009');

INSERT IGNORE INTO tbl_coordinador (META_ELIMINADO, PERF_ID) VALUES (0, '9000000002');

INSERT IGNORE INTO tbl_curso (META_ELIMINADO, CUR_NOMBRE, DEPT_NOMBRE, CAT_TITULO, CUR_DESCRIPCION, CUR_IMAGEN) VALUES
    (0, 'futbol 1',             'Futbol',     'seleccionado ', 'Este curso es un programa competitivo que busca desarrollar las habilidades tecnicas, tacticas y fisicas de los jugadores para enfrentar a otras facultades e instituciones a nivel local y nacional.', NULL),
    (0, 'baloncesto',           'Baloncesto', 'seleccionado ', 'Este curso es ideal para hombres y mujeres que buscan competir a nivel superior en baloncesto. Se enfoca en la practica de tecnicas avanzadas y la mejora de la condicion fisica.', NULL),
    (0, 'natacion',              'Natacion',   'Semillero',     'Descr', NULL),
    (0, 'Baloncesto masculino', 'Baloncesto', 'Recreativo',    'El baloncesto recreativo es una modalidad del deporte del baloncesto que se enfoca en la diversion y el disfrute, mas que en la competencia. En este entorno, los jugadores pueden desarrollar habilidades tecnicas y tacticas, mientras que tambien se enfocan en la socializacion y la relacion con otros jugadores.', NULL),
    (0, 'baloncesto seleccionado', 'Baloncesto', 'seleccionado ', 'El curso de baloncesto seleccionado es un espacio dentro del programa de deporte competitivo de la Universidad del Cauca, disenado para atletas con un alto nivel de habilidad y dedicacion. En este entorno, los estudiantes seleccionados tienen la oportunidad de entrenar y competir en eventos deportivos universitarios de caracter local, nacional e internacional.', NULL),
    (0, 'ping pong',            'Tenis de mesa',  'Recreativo',    'El ping pong recreativo es una modalidad del deporte del ping pong que se enfoca en la diversion y el disfrute, mas que en la competencia. En este entorno, los jugadores pueden desarrollar habilidades tecnicas y tacticas, mientras que tambien se enfocan en la socializacion y la relacion con otros jugadores.', NULL);
