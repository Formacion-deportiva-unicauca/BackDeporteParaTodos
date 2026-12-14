-- V5: lineas deportivas por instructor. El catalogo es tbl_deporte (el mismo de los cursos).

-- Relacion varios a varios instructor <-> linea.
CREATE TABLE tbl_instructor_deporte (
    PERF_ID     VARCHAR(50)  NOT NULL,
    DEPT_NOMBRE VARCHAR(100) NOT NULL,
    CONSTRAINT PK_TBL_INSTRUCTOR_DEPORTE PRIMARY KEY (PERF_ID, DEPT_NOMBRE),
    CONSTRAINT FK_INSTDEP_INSTRUCTOR FOREIGN KEY (PERF_ID) REFERENCES tbl_instructor (PERF_ID) ON DELETE CASCADE,
    CONSTRAINT FK_INSTDEP_DEPORTE FOREIGN KEY (DEPT_NOMBRE) REFERENCES tbl_deporte (DEPT_NOMBRE) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Catalogo de lineas. La collation no distingue tildes: las que ya existen no se duplican.
INSERT IGNORE INTO tbl_deporte (META_ELIMINADO, DEPT_NOMBRE) VALUES
    (0, 'Actividad Física Musicalizada'),
    (0, 'Ajedrez'),
    (0, 'Atletismo'),
    (0, 'Baloncesto'),
    (0, 'Fútbol'),
    (0, 'Futsal'),
    (0, 'Judo'),
    (0, 'Natación'),
    (0, 'Pesas'),
    (0, 'Ritmos Latinos'),
    (0, 'Taekwondo'),
    (0, 'Tenis de mesa'),
    (0, 'Voleibol');

-- Tildes: cambia la escritura de la llave y de los cursos que la referencian.
SET FOREIGN_KEY_CHECKS = 0;
UPDATE tbl_deporte SET DEPT_NOMBRE = 'Fútbol'   WHERE DEPT_NOMBRE = 'Futbol';
UPDATE tbl_curso   SET DEPT_NOMBRE = 'Fútbol'   WHERE DEPT_NOMBRE = 'Futbol';
UPDATE tbl_deporte SET DEPT_NOMBRE = 'Natación' WHERE DEPT_NOMBRE = 'Natacion';
UPDATE tbl_curso   SET DEPT_NOMBRE = 'Natación' WHERE DEPT_NOMBRE = 'Natacion';
SET FOREIGN_KEY_CHECKS = 1;

-- "Ping pong" pasa a "Tenis de mesa": primero los cursos, despues se quita el nombre anterior.
UPDATE tbl_curso SET DEPT_NOMBRE = 'Tenis de mesa' WHERE DEPT_NOMBRE = 'Ping pong';
DELETE FROM tbl_deporte WHERE DEPT_NOMBRE = 'Ping pong';

-- Las lineas del catalogo quedan activas aunque alguna estuviera marcada como eliminada.
UPDATE tbl_deporte SET META_ELIMINADO = 0
WHERE DEPT_NOMBRE IN ('Actividad Física Musicalizada', 'Ajedrez', 'Atletismo', 'Baloncesto', 'Fútbol', 'Futsal', 'Judo',
                      'Natación', 'Pesas', 'Ritmos Latinos', 'Taekwondo', 'Tenis de mesa', 'Voleibol');
