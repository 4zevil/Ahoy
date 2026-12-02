#!/usr/bin/env bash
set -e
cd "$(dirname "$0")/.."

case "${1:-run}" in
  test)
    ./mvnw test
    ;;
  mysql)
    docker compose up -d
    ./mvnw spring-boot:run -Dspring-boot.run.profiles=mysql
    ;;
  *)
    ./mvnw spring-boot:run
    ;;
esac
