# Dockerfile de galos-auth-service: la "receta" de la imagen de contenedor (fase 2).
#
# Es MULTI-ETAPA: dos imágenes, una detrás de otra.
#   Etapa 1 "compilar": tiene el JDK completo y Maven (vía ./mvnw). Compila el código y genera el jar.
#   Etapa 2 (la final): solo tiene el JRE (lo justo para EJECUTAR Java) y el jar ya compilado.
# Así la imagen final NO lleva Maven, ni el código fuente, ni las herramientas de compilar:
# pesa menos y tiene menos cosas que un atacante pueda aprovechar (🛡️).
#
# Imágenes base fijadas (ADR 0008): UBI 9 con OpenJDK 21, versión 1.24 (comprobada el 2026-11-29).
# Las dos traen ya un usuario que NO es root: el 185.
#
# Cómo se construye:   docker build -t galos-auth-service:local .
# Cómo se ejecuta:     ver galos-bitacora/runbook.md (necesita base de datos y llave de firma).

# ============================================================ ETAPA 1: compilar
FROM registry.access.redhat.com/ubi9/openjdk-21:1.24 AS compilar

# La imagen arranca con el usuario 185. Para instalar unzip y crear la carpeta de trabajo hace falta
# root un momento; luego se le da la carpeta al 185 y se vuelve a él.
#
# ¿Por qué unzip? Sin él, ./mvnw descarga Maven en .tar.gz en vez de .zip, y la huella SHA-256 guardada
# en .mvn/wrapper/maven-wrapper.properties (la del .zip) NO coincide: el wrapper se niega a seguir con
# "Failed to validate Maven distribution SHA-256" (pasó el 2026-11-29). La solución NO es quitar la
# comprobación (es una protección, clase 04.5): es instalar unzip. microdnf es el instalador de UBI.
USER root
RUN microdnf install -y unzip && microdnf clean all \
 && mkdir /build && chown 185 /build
USER 185
WORKDIR /build

# 1º solo lo necesario para DESCARGAR las dependencias. Docker guarda cada paso en una CAPA:
# si el pom.xml no cambia, la próxima vez reutiliza esta capa y no vuelve a descargar nada.
COPY --chown=185 mvnw pom.xml ./
COPY --chown=185 .mvn .mvn
RUN ./mvnw -B -ntp quarkus:go-offline

# 2º el código. Cambia a menudo, por eso va DESPUÉS: así no invalida la capa de las dependencias.
COPY --chown=185 src src
# -DskipTests: las pruebas ya las pasó el CI justo antes (./mvnw verify). Aquí solo se empaqueta.
RUN ./mvnw -B -ntp package -DskipTests

# ============================================================ ETAPA 2: la imagen final
FROM registry.access.redhat.com/ubi9/openjdk-21-runtime:1.24

# Metadatos estándar (OCI). El CI rellena VERSION (la del pom) y REVISION (el commit).
ARG VERSION=dev
ARG REVISION=local
LABEL org.opencontainers.image.title="galos-auth-service" \
      org.opencontainers.image.description="Servicio de token OAuth 2.0 de GALOS-FT" \
      org.opencontainers.image.version="${VERSION}" \
      org.opencontainers.image.revision="${REVISION}" \
      org.opencontainers.image.source="https://github.com/GALOS-FT/galos-auth-service"

ENV LANGUAGE='en_US:en'

# Solo se copia el resultado de la etapa 1: la carpeta quarkus-app (el "fast-jar" de Quarkus),
# en cuatro partes, de la que cambia menos a la que cambia más, para aprovechar las capas.
COPY --from=compilar --chown=185 /build/target/quarkus-app/lib/ /deployments/lib/
COPY --from=compilar --chown=185 /build/target/quarkus-app/*.jar /deployments/
COPY --from=compilar --chown=185 /build/target/quarkus-app/app/ /deployments/app/
COPY --from=compilar --chown=185 /build/target/quarkus-app/quarkus/ /deployments/quarkus/

# El puerto en el que escucha Quarkus (solo documenta; lo que publica el puerto es "docker run -p").
EXPOSE 8080

# Corre como el usuario 185, NUNCA como root (🛡️): si alguien rompe el servicio, no tiene el contenedor entero.
USER 185

# -Dquarkus.http.host=0.0.0.0: escuchar en todas las interfaces del contenedor, no solo en "localhost"
# (dentro de un contenedor, localhost solo es el propio contenedor y nadie de fuera podría llegar).
ENV JAVA_OPTS_APPEND="-Dquarkus.http.host=0.0.0.0 -Djava.util.logging.manager=org.jboss.logmanager.LogManager"
ENV JAVA_APP_JAR="/deployments/quarkus-run.jar"

# run-java.sh viene en la imagen UBI: arranca Java con ajustes de memoria pensados para contenedores.
ENTRYPOINT [ "/opt/jboss/container/java/run/run-java.sh" ]
