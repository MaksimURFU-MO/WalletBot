# Берем только среду выполнения (Java Runtime), без Maven
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# Копируем уже готовый JAR из папки target
COPY target/TelegramBot-1.0-SNAPSHOT.jar app.jar

# Запускаем бота
ENTRYPOINT ["java", "-jar", "app.jar", "telegram"]