# ── Stage 1: Build ──────────────────────────────────────────────────────────
# Usa una imagen que ya tiene Maven y Java 21. Solo existe durante el build,
# no forma parte de la imagen final.
FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /app

# Copia el pom.xml primero y descarga las dependencias por separado.
# Docker cachea cada instrucción. Si el pom.xml no cambia, esta capa
# no se re-ejecuta aunque el código fuente sí haya cambiado.
COPY pom.xml .
RUN mvn dependency:go-offline -q

# Copia el código fuente y construye el .jar sin correr los tests.
COPY src ./src
RUN mvn clean package -DskipTests -q

# ── Stage 2: Run ─────────────────────────────────────────────────────────────
# Imagen final: solo el JRE (runtime), sin Maven ni el código fuente.
# Alpine es una distribución Linux mínima — la imagen resultante pesa ~200MB
# en vez de ~500MB con una imagen completa.
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# Copia únicamente el .jar generado en el stage anterior.
COPY --from=builder /app/target/*.jar app.jar

# Documenta qué puerto usa el contenedor. No abre el puerto por sí solo —
# eso se hace con -p al correr el contenedor.
EXPOSE 8081

# Comando que se ejecuta cuando el contenedor arranca.
ENTRYPOINT ["java", "-jar", "app.jar"]
