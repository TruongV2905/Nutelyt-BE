#!/bin/bash

set -euo pipefail

# ============================================================
# Nutelyt backend feature skeleton generator
#
# Usage:
#   ./generate.sh EntityName [table_name]
#
# Example:
#   ./generate.sh Product products
#
# The script generates only the structural boilerplate.
# Business fields, validation rules, endpoints and business logic
# must be added afterwards according to the project conventions.
# ============================================================

if [ -z "${1:-}" ]; then
  echo "Usage: $0 EntityName [table_name]"
  exit 1
fi

ENTITY_NAME="$1"

if [[ ! "$ENTITY_NAME" =~ ^[A-Z][A-Za-z0-9]*$ ]]; then
  echo "Error: EntityName must be a valid PascalCase Java class name."
  echo "Example: Product, OrderItem, Category"
  exit 1
fi

# Convert PascalCase -> snake_case
ENTITY_SNAKE=$(echo "$ENTITY_NAME" \
  | sed -E 's/([a-z0-9])([A-Z])/\1_\2/g' \
  | tr '[:upper:]' '[:lower:]')

# Convert PascalCase -> kebab-case for REST path
ENTITY_KEBAB=$(echo "$ENTITY_NAME" \
  | sed -E 's/([a-z0-9])([A-Z])/\1-\2/g' \
  | tr '[:upper:]' '[:lower:]')

# lowerCamelCase variable name
ENTITY_VAR="$(tr '[:upper:]' '[:lower:]' <<< "${ENTITY_NAME:0:1}")${ENTITY_NAME:1}"

TABLE_NAME="${2:-$ENTITY_SNAKE}"

BASE_PACKAGE="com.nqt.nutelyt_be"
BASE_PATH="src/main/java/com/nqt/nutelyt_be"

ENTITY_DIR="${BASE_PATH}/entity"
CONTROLLER_DIR="${BASE_PATH}/controller"
SERVICE_INTERFACE_DIR="${BASE_PATH}/service/interfaces"
SERVICE_IMPLEMENT_DIR="${BASE_PATH}/service/implement"
REQUEST_DIR="${BASE_PATH}/model/request"
RESPONSE_DIR="${BASE_PATH}/model/response"
REPOSITORY_DIR="${BASE_PATH}/repository"
MAPPER_DIR="${BASE_PATH}/mapper"
SPECIFICATION_DIR="${BASE_PATH}/specification"

mkdir -p \
  "$ENTITY_DIR" \
  "$CONTROLLER_DIR" \
  "$SERVICE_INTERFACE_DIR" \
  "$SERVICE_IMPLEMENT_DIR" \
  "$REQUEST_DIR" \
  "$RESPONSE_DIR" \
  "$REPOSITORY_DIR" \
  "$MAPPER_DIR" \
  "$SPECIFICATION_DIR"

write_if_missing() {
  local file="$1"

  if [ -e "$file" ]; then
    echo "Skipped: $file already exists"
    return 1
  fi

  return 0
}

# ============================================================
# Entity
# ============================================================

ENTITY_FILE="${ENTITY_DIR}/${ENTITY_NAME}.java"

if write_if_missing "$ENTITY_FILE"; then
cat > "$ENTITY_FILE" <<EOF
package ${BASE_PACKAGE}.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.UuidGenerator;

import java.util.UUID;

@Entity
@Table(name = "${TABLE_NAME}")
@Builder
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ${ENTITY_NAME} {

    @Id
    @UuidGenerator
    UUID id;

    /*
     * Add domain fields here.
     *
     * Enum fields should use:
     * @Enumerated(EnumType.STRING)
     *
     * Request validation belongs in request DTOs,
     * not directly in this entity.
     */
}
EOF
echo "Created: $ENTITY_FILE"
fi

# ============================================================
# Repository
# ============================================================

REPOSITORY_FILE="${REPOSITORY_DIR}/${ENTITY_NAME}Repository.java"

if write_if_missing "$REPOSITORY_FILE"; then
cat > "$REPOSITORY_FILE" <<EOF
package ${BASE_PACKAGE}.repository;

import ${BASE_PACKAGE}.entity.${ENTITY_NAME};
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface ${ENTITY_NAME}Repository
        extends JpaRepository<${ENTITY_NAME}, UUID> {
}
EOF
echo "Created: $REPOSITORY_FILE"
fi

# ============================================================
# Request DTO
# ============================================================

REQUEST_FILE="${REQUEST_DIR}/${ENTITY_NAME}Request.java"

if write_if_missing "$REQUEST_FILE"; then
cat > "$REQUEST_FILE" <<EOF
package ${BASE_PACKAGE}.model.request;

import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ${ENTITY_NAME}Request {

    /*
     * Add client input fields here.
     *
     * Jakarta Validation annotations belong here.
     */
}
EOF
echo "Created: $REQUEST_FILE"
fi

# ============================================================
# Response DTO
# ============================================================

RESPONSE_FILE="${RESPONSE_DIR}/${ENTITY_NAME}Response.java"

if write_if_missing "$RESPONSE_FILE"; then
cat > "$RESPONSE_FILE" <<EOF
package ${BASE_PACKAGE}.model.response;

import lombok.*;
import lombok.experimental.FieldDefaults;
import com.fasterxml.jackson.annotation.JsonInclude;
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ${ENTITY_NAME}Response {

    /*
     * Add fields that are safe and necessary
     * to expose to API clients here.
     */
}
EOF
echo "Created: $RESPONSE_FILE"
fi

# ============================================================
# Mapper
# ============================================================

MAPPER_FILE="${MAPPER_DIR}/${ENTITY_NAME}Mapper.java"

if write_if_missing "$MAPPER_FILE"; then
cat > "$MAPPER_FILE" <<EOF
package ${BASE_PACKAGE}.mapper;

import ${BASE_PACKAGE}.entity.${ENTITY_NAME};
import ${BASE_PACKAGE}.model.request.${ENTITY_NAME}Request;
import ${BASE_PACKAGE}.model.response.${ENTITY_NAME}Response;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ${ENTITY_NAME}Mapper {

    ${ENTITY_NAME} toEntity(
            ${ENTITY_NAME}Request request
    );

    ${ENTITY_NAME}Response toResponse(
            ${ENTITY_NAME} ${ENTITY_VAR}
    );
}
EOF
echo "Created: $MAPPER_FILE"
fi

# ============================================================
# Service interface
# ============================================================

SERVICE_INTERFACE_FILE="${SERVICE_INTERFACE_DIR}/I${ENTITY_NAME}.java"

if write_if_missing "$SERVICE_INTERFACE_FILE"; then
cat > "$SERVICE_INTERFACE_FILE" <<EOF
package ${BASE_PACKAGE}.service.interfaces;

public interface I${ENTITY_NAME} {

    /*
     * Declare business operations here.
     */
}
EOF
echo "Created: $SERVICE_INTERFACE_FILE"
fi

# ============================================================
# Service implementation
# ============================================================

SERVICE_IMPLEMENT_FILE="${SERVICE_IMPLEMENT_DIR}/${ENTITY_NAME}Service.java"

if write_if_missing "$SERVICE_IMPLEMENT_FILE"; then
cat > "$SERVICE_IMPLEMENT_FILE" <<EOF
package ${BASE_PACKAGE}.service.implement;

import ${BASE_PACKAGE}.mapper.${ENTITY_NAME}Mapper;
import ${BASE_PACKAGE}.repository.${ENTITY_NAME}Repository;
import ${BASE_PACKAGE}.service.interfaces.I${ENTITY_NAME};
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@FieldDefaults(
        makeFinal = true,
        level = AccessLevel.PRIVATE
)
public class ${ENTITY_NAME}Service
        implements I${ENTITY_NAME} {

    ${ENTITY_NAME}Repository ${ENTITY_VAR}Repository;

    ${ENTITY_NAME}Mapper ${ENTITY_VAR}Mapper;

    /*
     * Business logic belongs here.
     *
     * Use GlobalException + ErrorCode for business errors.
     */
}
EOF
echo "Created: $SERVICE_IMPLEMENT_FILE"
fi

# ============================================================
# Controller
# ============================================================

CONTROLLER_FILE="${CONTROLLER_DIR}/${ENTITY_NAME}Controller.java"

if write_if_missing "$CONTROLLER_FILE"; then
cat > "$CONTROLLER_FILE" <<EOF
package ${BASE_PACKAGE}.controller;

import ${BASE_PACKAGE}.service.interfaces.I${ENTITY_NAME};
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/${ENTITY_KEBAB}")
@RequiredArgsConstructor
@FieldDefaults(
        makeFinal = true,
        level = AccessLevel.PRIVATE
)
public class ${ENTITY_NAME}Controller {

    I${ENTITY_NAME} ${ENTITY_VAR}Service;

    /*
     * Keep controllers thin:
     * - receive request
     * - validate input
     * - call service
     * - wrap result using APIResponse
     *
     * Do not put business logic here.
     *
     * Do not add @CrossOrigin here.
     * CORS is configured globally.
     */
}
EOF
echo "Created: $CONTROLLER_FILE"
fi

echo
echo "Successfully generated structural skeleton for: ${ENTITY_NAME}"
echo "Base package : ${BASE_PACKAGE}"
echo "Table        : ${TABLE_NAME}"
echo "REST path    : /${ENTITY_KEBAB}"
echo
echo "Next steps:"
echo "  1. Add domain fields to entity."
echo "  2. Add input fields + validation to request DTO."
echo "  3. Add output fields to response DTO."
echo "  4. Add mapper rules if automatic mapping is insufficient."
echo "  5. Declare business operations in I${ENTITY_NAME}."
echo "  6. Implement business logic in ${ENTITY_NAME}Service."
echo "  7. Add controller endpoints using APIResponse."
echo "  8. Add Specification only when search/filter requirements need it."
