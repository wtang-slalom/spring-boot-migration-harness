#!/usr/bin/env bash
set -euo pipefail

SERVICE_DIR="${1:?Usage: $0 <service-dir>}"
cd "$SERVICE_DIR"

REWRITE_PLUGIN="org.openrewrite.maven:rewrite-maven-plugin:6.2.0"
SPRING_RECIPES="org.openrewrite.recipe:rewrite-spring:6.5.0"
MIGRATE_RECIPES="org.openrewrite.recipe:rewrite-migrate-java:3.5.0"

echo "==> [Stage 1/3] JDK 8: Spring Boot 1.5 -> 2.7"
export JAVA_HOME="${JAVA_8_HOME}"
mvn -U "${REWRITE_PLUGIN}:run" \
  -Drewrite.recipeArtifactCoordinates="${SPRING_RECIPES}" \
  -Drewrite.activeRecipes="org.openrewrite.java.spring.boot2.UpgradeSpringBoot_2_7" \
  -Drewrite.exportDatatables=true
git add -A && git commit -m "chore(migration): stage 1 - Spring Boot 2.7 via OpenRewrite" || true

echo "==> [Stage 2/3] JDK 21: Java 21 + JUnit 5 + Spring Boot 3.5 (javax -> jakarta)"
export JAVA_HOME="${JAVA_21_HOME}"
mvn -U "${REWRITE_PLUGIN}:run" \
  -Drewrite.recipeArtifactCoordinates="${SPRING_RECIPES},${MIGRATE_RECIPES}" \
  -Drewrite.activeRecipes="org.openrewrite.java.migrate.UpgradeToJava21,org.openrewrite.java.spring.boot3.UpgradeSpringBoot_3_5"
git add -A && git commit -m "chore(migration): stage 2 - JDK 21 & Spring Boot 3.5 via OpenRewrite" || true

echo "==> [Stage 3/3] JDK 21: Spring Boot 4.0 + Modular Starters"
mvn -U "${REWRITE_PLUGIN}:run" \
  -Drewrite.recipeArtifactCoordinates="${SPRING_RECIPES}" \
  -Drewrite.activeRecipes="org.openrewrite.java.spring.boot4.UpgradeSpringBoot_4_0,org.openrewrite.java.spring.boot4.MigrateToModularStarters"
git add -A && git commit -m "chore(migration): stage 3 - Spring Boot 4.0 & modular starters via OpenRewrite" || true
