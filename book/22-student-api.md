# Capítulo 22. Student Management API en AWS

> **Laboratorio:** [`22-student-management-api-start`](../22-student-management-api-start) ·
> **Solución:** [`22-student-management-api-solution`](../22-student-management-api-solution)

Este proyecto reúne lo aprendido hasta aquí en un servicio completo: desde el diseño del contrato hasta su despliegue
automático en AWS.

**Al terminar podrás:**

- diseñar un contrato con recursos anidados;
- separar lo que entra de lo que se guarda;
- automatizar la construcción y el despliegue;
- reconocer qué falta para llegar a producción.

## Diseño

Un estudiante tiene calificaciones, y una calificación no existe sin su estudiante. La URL lo expresa:

| Operación | Ruta |
|---|---|
| Listar y crear estudiantes | `/students` |
| Consultar, actualizar y eliminar | `/students/{id}` |
| Listar y crear calificaciones | `/students/{studentId}/grades` |
| Una calificación concreta | `/students/{studentId}/grades/{gradeId}` |

Limita el anidamiento a dos niveles. `/schools/1/careers/3/students/7/grades/2` es difícil de usar y obliga a conocer
datos que no hacen falta.

## Decisiones que vale la pena observar

### Comprobar que el hijo pertenece al padre

```java
Grade grade = Grade.findById(gradeId);
if (grade == null || !grade.student.id.equals(studentId)) {
    throw new NotFoundException("Grade not found");
}
```

Sin la segunda condición, `/students/1/grades/99` mostraría una calificación de otro estudiante. Es el control de acceso
por objeto del capítulo 11. Responder 404, y no 403, evita además confirmar que ese dato existe.

### Un tipo para la entrada

```java
public class GradeInput {
    @NotBlank @Size(max = 32)
    public String courseCode;

    @NotNull @DecimalMin("0.0") @DecimalMax("20.0")
    public BigDecimal score;
}
```

`GradeInput` contiene solo lo que el cliente puede enviar. Si el endpoint recibiera la entidad `Grade`, alguien podría
incluir `student` en el JSON y cambiar a quién pertenece. Ese ataque se llama *mass assignment*.

Compáralo con `StudentResource`, que sí recibe la entidad y se protege a mano:

```java
student.id = null;
student.grades.clear();
```

Funciona, hasta que alguien agregue un campo y olvide limpiarlo. El tipo de entrada es más seguro porque **no hay nada
que recordar**.

### La restricción también vive en la base de datos

```java
@Column(name = "code", nullable = false, unique = true, length = 32)
```

Comprobar en Java que el código no exista no basta: dos peticiones simultáneas pueden pasar la comprobación a la vez. Solo
la base de datos puede garantizarlo.

## Pruebas

El test recorre el ciclo completo contra un PostgreSQL real que inicia Dev Services. En el perfil `test` se desactiva la
telemetría, porque no hay a dónde enviarla:

```properties
%test.quarkus.datasource.devservices.enabled=true
%test.quarkus.otel.sdk.disabled=true
```

## Entrega continua

Cada cambio en `main` se construye y despliega con GitHub Actions:

| Paso | Qué hace |
|---|---|
| 1 | Descarga el código y prepara Java 25 |
| 2 | Compila y empaqueta |
| 3 | Construye la imagen y la publica en **ECR** |
| 4 | Actualiza la *task definition* con esa imagen |
| 5 | Despliega en **ECS** y espera a que se estabilice |

ECS inicia la versión nueva, comprueba su salud y solo entonces retira la anterior. Si no llega a estar sana, los usuarios
siguen en la versión antigua.

### Antes de llevarlo a producción

El flujo del laboratorio está simplificado. Estas mejoras serían las primeras:

- **Ejecutar los tests.** El laboratorio empaqueta con `-DskipTests` para ahorrar tiempo. En un proyecto real, un test que
  falla debe detener el despliegue.
- **Credenciales temporales.** En lugar de guardar claves de AWS en GitHub, usa OIDC: GitHub demuestra su identidad y AWS
  entrega credenciales que duran minutos. Es el mismo principio del capítulo 12.
- **Migraciones del esquema.** La solución usa `update` también en producción. Sirve para practicar, pero no controla ni
  registra los cambios. Usa Flyway y deja Hibernate en `validate`.
- **Swagger UI.** `always-include=true` lo publica en producción. Decide si es lo que quieres.
- **Paginación.** `GET /students` devuelve todos.

Encontrar carencias en un código que funciona es una habilidad tan valiosa como escribirlo.

### Costos

RDS, el balanceador y Fargate cobran por hora, se usen o no. Al terminar, ejecuta el script de limpieza:

```bash
./deploy/aws-teardown.sh
```

Configura también una alerta de presupuesto en tu cuenta antes de empezar.

## Lista de entrega

- [ ] El contrato está documentado en OpenAPI.
- [ ] Los datos inválidos reciben 400 con un mensaje útil.
- [ ] No se puede acceder a una calificación desde otro estudiante.
- [ ] Los tests usan PostgreSQL real.
- [ ] La imagen lleva la etiqueta del commit, no `latest`.
- [ ] Los secretos no están en el repositorio.
- [ ] Sé volver a la versión anterior.
- [ ] Eliminé los recursos de AWS.

## Laboratorio

Empieza por el [README del proyecto inicial](../22-student-management-api-start/README.md). Para el despliegue, sigue el
[README de la solución](../22-student-management-api-solution/README.md).

**Reto adicional:** agrega paginación a `GET /students` y sustituye la entidad por un tipo de entrada en `POST` y `PUT`.
