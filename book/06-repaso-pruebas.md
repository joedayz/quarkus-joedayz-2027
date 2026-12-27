# Capítulo 06. Repaso de testing

> **Laboratorio:** [`06-test-review-start`](../06-test-review-start) ·
> **Solución:** [`06-test-review-solution`](../06-test-review-solution)

En este capítulo corriges las pruebas de un sistema de conferencias formado por tres servicios. Cada uno presenta un
problema distinto, y todos son habituales en proyectos reales.

| Servicio | Responsabilidad | Qué falla |
|---|---|---|
| `schedule` | Horarios y salas | Faltan anotaciones y la conexión a la base de datos |
| `speaker` | Ponentes | Identificadores aleatorios y datos que ya existían |
| `session` | Sesiones, con datos de `speaker` | Imagen de contenedor errónea y una llamada remota |

## Cómo leer una prueba que falla

Antes de cambiar código, clasifica el error:

1. **No compila.** Falta una dependencia o cambió una clase.
2. **La aplicación no arranca.** Es configuración: base de datos, imagen o una propiedad ausente. Fallan **todas** las
   pruebas de la clase.
3. **La comprobación falla.** La aplicación funciona, pero el resultado no es el esperado.

Lee la **primera** causa del log, no la última. Un contenedor que no inicia provoca decenas de errores posteriores que
solo distraen.

## Tres técnicas para tres problemas

### Hacer predecible lo aleatorio

`speaker` asigna un UUID a cada ponente, y una prueba no puede adivinarlo. La solución empieza en el diseño: el
generador es una interfaz, y así se puede reemplazar.

```java
@Mock
@Singleton
public class DeterministicIdGenerator implements IdGenerator {

    private UUID nextUUID = new UUID(0, 0);

    public String generate() {
        UUID result = nextUUID;
        nextUUID = null;
        return result.toString();
    }

    public void setNextUUID(UUID nextUUID) {
        this.nextUUID = nextUUID;
    }
}
```

Con `@Mock`, esta clase sustituye a la real en todas las pruebas. La misma idea sirve para la fecha actual: inyecta un
`Clock` en lugar de llamar a `LocalDateTime.now()`.

### Simular un estado de los datos

Para probar una lista vacía cuando la base ya tiene ponentes:

```java
PanacheMock.mock(Speaker.class);
Mockito.when(Speaker.listAll()).thenReturn(Collections.emptyList());
```

### Aislar un servicio remoto

`session` pide a `speaker` los datos del ponente. La prueba no debe depender de que ese servicio esté en marcha:

```java
@RestClient
@InjectMock
SpeakerService speakerService;

Mockito.when(speakerService.getById(Mockito.anyInt()))
        .thenReturn(new Speaker(12, "Pablo", "Solar"));
```

## Lo que estas pruebas no cubren

Las pruebas de `session` pasan aunque `speaker` cambie su API, porque el mock conserva el formato antiguo. Todo estará
en verde y la integración, rota.

Hay dos defensas:

- **Pruebas de contrato.** El consumidor declara qué espera y el proveedor lo verifica en su propio pipeline. Pact es
  la herramienta más conocida.
- **Pocas pruebas de extremo a extremo**, solo para los recorridos más importantes.

## Lista de verificación de la Parte II

- [ ] Distingo un fallo de configuración de uno de lógica al leer el log.
- [ ] Puedo ejecutar cualquier prueba por separado.
- [ ] Mis pruebas no dependen de la hora ni de valores aleatorios.
- [ ] Uso mocks solo para lo que no controlo o no puedo provocar.
- [ ] Pruebo contra la misma base de datos que uso en producción.
- [ ] Sé qué riesgo queda sin cubrir cuando simulo otro servicio.

## Laboratorio

Sigue la guía [LAB: Test Review](../06-test-review-start/LAB-TEST-REVIEW.md).

**Reto adicional:** en `session`, haz que el mock de `speaker` lance una excepción y observa qué responde el servicio.
En el capítulo 17 lo resolverás con tolerancia a fallos.
