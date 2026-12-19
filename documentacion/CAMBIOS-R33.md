# R33 — Horarios y docentes
- Plantillas consultables por sede, nivel, grado o área y turno, aun sin ciclos registrados. Se mantienen las franjas de R32 y las personalizaciones por sede. Los cursos son orientativos y no se asignan automáticamente.
- En Asignar cursos, cada bloque admite su propio docente registrado en la sede. Los bloques sin docente quedan como borrador. Guardado transaccional y validación de cruces, incluso del mismo docente entre sedes.
- Pago por hora en soles con dos decimales en los formularios docentes; almacenamiento en céntimos sin migración. Se mantiene la remuneración existente por bloques (las plantillas son de una hora); las clases especiales conservan su cantidad de bloques.
- No se modifican horarios confirmados ni datos existentes. No se agregan usuarios.
- Verificación local: sintaxis JavaScript, prueba de plantillas y consulta SQLite de cruces. Maven y Windows pendientes.
