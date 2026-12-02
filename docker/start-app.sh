#!/bin/sh
set -eu

if [ -z "${JWT_SECRET:-}" ]; then
    key_file=/var/lib/gdd/jwt-secret
    if [ ! -s "$key_file" ]; then
        umask 077
        key_temp=$(mktemp "$key_file.XXXXXX")
        head -c 32 /dev/urandom | base64 > "$key_temp"
        mv "$key_temp" "$key_file"
    fi
    JWT_SECRET=$(cat "$key_file")
    export JWT_SECRET
fi

exec java -jar /app/app.jar "$@"
