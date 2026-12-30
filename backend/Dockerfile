# Imagen de producción del backend de Ideario.
#
# Dos etapas: la primera compila con Maven y la segunda solo lleva el JAR sobre
# un JRE. La imagen final no contiene el código fuente ni el compilador, que es
# lo que hay que hacer cuando la imagen va a vivir en un servidor público.
#
# Se usa la imagen oficial de Maven en vez del wrapper `mvnw` a propósito: el
# repositorio se clona en Windows y el wrapper es un script de shell; si viaja
# con finales de línea CRLF, dentro del contenedor falla con un error que no
# dice nada útil. La imagen de Maven evita ese problema por completo.

# ---------------------------------------------------------------- compilación
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /build

# Primero solo el pom: mientras las dependencias no cambien, Docker reutiliza
# esta capa y la compilación siguiente no vuelve a descargar medio Maven
# Central. Copiar el código antes de esto invalidaría la caché en cada cambio.
COPY pom.xml ./
RUN mvn -B dependency:go-offline

COPY src ./src

# Las pruebas no corren aquí. La suite necesita infraestructura propia y esta
# etapa solo construye el artefacto; la verificación se hace antes de subir,
# con `mvn verify` en la máquina o en integración continua.
RUN mvn -B clean package -DskipTests

# ---------------------------------------------------------------- ejecución
FROM eclipse-temurin:21-jre

# curl lo usan la comprobación de salud del compose y la de la plataforma.
RUN apt-get update \
    && apt-get install --no-install-recommends -y curl \
    && rm -rf /var/lib/apt/lists/*

# Usuario sin privilegios: si alguien logra ejecutar algo dentro del
# contenedor, no lo hace como root.
RUN useradd --system --create-home --uid 1001 ideario
USER ideario
WORKDIR /home/ideario

COPY --from=build --chown=ideario:ideario /build/target/*.jar app.jar

# MaxRAMPercentage en vez de -Xmx: la JVM lee el límite del contenedor y se
# ajusta sola. Con un -Xmx fijo, cambiar de plan de hosting obliga a reconstruir
# la imagen, y si el número queda por encima del límite el contenedor muere sin
# explicación. SerialGC porque en una sola CPU los recolectores paralelos
# gastan más de lo que ahorran.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError"

# El puerto es variable porque algunas plataformas —Render entre ellas— lo
# imponen por entorno y no lo puedes elegir. Con el valor por defecto funciona
# igual en local.
ENV PORT=8080
EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=90s --retries=5 \
    CMD curl -fsS "http://127.0.0.1:${PORT}/actuator/health" || exit 1

# Forma de shell para que ${PORT} se expanda; `exec` para que la JVM quede como
# PID 1 y reciba las señales de parada, sin lo cual el contenedor tarda diez
# segundos en morir y se le mata a la fuerza.
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Dserver.port=${PORT} -jar app.jar"]
