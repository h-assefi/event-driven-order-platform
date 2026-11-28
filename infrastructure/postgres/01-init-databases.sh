
#!/usr/bin/env bash

set -Eeuo pipefail

create_database() {
    local db_name="$1"
    local db_user="$2"
    local db_password="$3"

    echo "Initializing database: ${db_name}"

    psql \
        --username "$POSTGRES_USER" \
        --dbname postgres \
        --set ON_ERROR_STOP=1 \
        --set db_name="$db_name" \
        --set db_user="$db_user" \
        --set db_password="$db_password" <<'SQL'

CREATE ROLE :"db_user"
    WITH LOGIN
    PASSWORD :'db_password'
    NOSUPERUSER
    NOCREATEDB
    NOCREATEROLE
    NOREPLICATION;

CREATE DATABASE :"db_name"
    OWNER :"db_user";

REVOKE ALL ON DATABASE :"db_name" FROM PUBLIC;

GRANT CONNECT ON DATABASE :"db_name" TO :"db_user";

SQL

    echo "Database ${db_name} initialized successfully."
}

create_database \
    "$ORDER_DB_NAME" \
    "$ORDER_DB_USER" \
    "$ORDER_DB_PASSWORD"

create_database \
    "$PAYMENT_DB_NAME" \
    "$PAYMENT_DB_USER" \
    "$PAYMENT_DB_PASSWORD"

create_database \
    "$NOTIFICATION_DB_NAME" \
    "$NOTIFICATION_DB_USER" \
    "$NOTIFICATION_DB_PASSWORD"

echo "All application databases initialized successfully."

