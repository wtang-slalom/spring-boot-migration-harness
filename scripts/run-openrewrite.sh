#!/usr/bin/env bash
set -euo pipefail

SERVICE_DIR="${1:?Usage: $0 <service-dir>}"
cd "$SERVICE_DIR"

JAVA_21_HOME="${JAVA_21_HOME:-$HOME/.sdkman/candidates/java/21.0.13.1+2-tem}"
export JAVA_HOME="${JAVA_21_HOME}"
export PATH="${JAVA_21_HOME}/bin:${PATH}"

REWRITE_PLUGIN="org.openrewrite.maven:rewrite-maven-plugin:6.46.1"
SPRING_RECIPES="org.openrewrite.recipe:rewrite-spring:6.37.1"
MIGRATE_RECIPES="org.openrewrite.recipe:rewrite-migrate-java:3.42.1"

echo "==> Running OpenRewrite (Java 21 + Spring Boot 4.0 + Modular Starters) on ${SERVICE_DIR}"
mvn -B "${REWRITE_PLUGIN}:runNoFork" \
  -Drewrite.recipeArtifactCoordinates="${SPRING_RECIPES},${MIGRATE_RECIPES}" \
  -Drewrite.activeRecipes="org.openrewrite.java.migrate.UpgradeToJava21,org.openrewrite.java.spring.boot4.UpgradeSpringBoot_4_0,org.openrewrite.java.spring.boot4.MigrateToModularStarters"
