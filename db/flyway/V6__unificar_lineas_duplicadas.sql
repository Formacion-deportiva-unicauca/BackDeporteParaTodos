-- V6: la V5 agrego "Futsal" y "Pesas", pero el catalogo real ya tenia "Futbol sala" y "Halterofilia".
-- Se mueven cursos e instructores a los nombres nuevos y se borran los viejos. Idempotente: sin esos
-- nombres (base limpia o segunda ejecucion) no cambia nada. "Tenis" y "Defensa personal" no se tocan.

-- Los nombres nuevos deben existir y estar activos.
INSERT IGNORE INTO tbl_deporte (META_ELIMINADO, DEPT_NOMBRE) VALUES (0, 'Futsal'), (0, 'Pesas');
UPDATE tbl_deporte SET META_ELIMINADO = 0 WHERE DEPT_NOMBRE IN ('Futsal', 'Pesas');

-- Cursos.
UPDATE tbl_curso SET DEPT_NOMBRE = 'Futsal' WHERE DEPT_NOMBRE = 'Futbol sala';
UPDATE tbl_curso SET DEPT_NOMBRE = 'Pesas'  WHERE DEPT_NOMBRE = 'Halterofilia';

-- Instructores: la llave es (instructor, linea), asi que se copian al nombre nuevo (sin duplicar a quien ya
-- tenga ambos) y despues se quitan las filas viejas.
INSERT IGNORE INTO tbl_instructor_deporte (PERF_ID, DEPT_NOMBRE)
    SELECT PERF_ID, 'Futsal' FROM tbl_instructor_deporte WHERE DEPT_NOMBRE = 'Futbol sala';
INSERT IGNORE INTO tbl_instructor_deporte (PERF_ID, DEPT_NOMBRE)
    SELECT PERF_ID, 'Pesas' FROM tbl_instructor_deporte WHERE DEPT_NOMBRE = 'Halterofilia';
DELETE FROM tbl_instructor_deporte WHERE DEPT_NOMBRE IN ('Futbol sala', 'Halterofilia');

-- Ya sin referencias, se borran los nombres viejos.
DELETE FROM tbl_deporte WHERE DEPT_NOMBRE IN ('Futbol sala', 'Halterofilia');
