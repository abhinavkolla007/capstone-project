FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /build
COPY . .
RUN mvn -B -ntp package -DskipTests
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /build/user-service/target/user-service-1.0.0.jar user-service.jar
COPY --from=build /build/order-service/target/order-service-1.0.0.jar order-service.jar
COPY --from=build /build/payment-service/target/payment-service-1.0.0.jar payment-service.jar
USER app
ENV JAVA_TOOL_OPTIONS="-Xmx128m"
CMD ["sh","-c","exec java -jar /app/$SERVICE_NAME.jar"]
