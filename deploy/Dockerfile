FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
COPY . .
RUN chmod +x gradlew && ./gradlew --no-daemon --console=plain -Pmnema.serverOnly=true :server:vault:app:installDist

FROM eclipse-temurin:25-jre
RUN useradd --system --home-dir /app --shell /usr/sbin/nologin mnema
WORKDIR /app
# Files from the build stage keep the owner-only modes Gradle gave them: open them to the runtime user.
COPY --from=build --chmod=755 /src/server/vault/app/build/install/mnema-vault /app
USER mnema
EXPOSE 8080
ENTRYPOINT ["/app/bin/mnema-vault"]
